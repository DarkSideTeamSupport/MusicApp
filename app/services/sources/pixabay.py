from __future__ import annotations

import asyncio
import json
import re
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from typing import Any, Iterator
from urllib.parse import quote, unquote, urljoin

import httpx

from app.core.config import Settings
from app.core.errors import ValidationAppError
from app.services.sources.protocol import RemoteTrack
from app.services.sources.web import (
    audio_mime_for_url,
    download_audio,
    fetch_text,
    proxy_for,
    source_headers,
)

MAX_ATTEMPTS = 3
RETRY_DELAY_SECONDS = 0.6
RETRY_STATUSES = {403, 429, 503}

BOOTSTRAP_RE = re.compile(r"BOOTSTRAP_URL__\s*=\s*['\"]([^'\"]+)['\"]")
MP3_RE = re.compile(r"https://cdn\.pixabay\.com/(?:download/)?audio/[^\"'<> ]+?\.mp3(?:\?[^\"'<> ]*)?")
PAGE_SLUG_RE = re.compile(r"/music/([^/?#]+)/?", re.I)
ISO_DURATION_RE = re.compile(r"PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?")
LD_JSON_RE = re.compile(r"<script[^>]*application/ld\+json[^>]*>(.*?)</script>", re.S)
TITLE_TAG_RE = re.compile(r"<title[^>]*>(.*?)</title>", re.S)
H1_RE = re.compile(r"<h1[^>]*>(.*?)</h1>", re.S)


def _iter_dicts(node: Any) -> Iterator[dict[str, Any]]:
    if isinstance(node, dict):
        yield node
        for value in node.values():
            yield from _iter_dicts(value)
    elif isinstance(node, list):
        for item in node:
            yield from _iter_dicts(item)


def slug_from_href(href: str | None) -> str | None:
    match = PAGE_SLUG_RE.search(href or "")
    return unquote(match.group(1)) if match else None


def parse_iso_duration(value: Any) -> int | None:
    if not isinstance(value, str):
        return None
    match = ISO_DURATION_RE.fullmatch(value.strip())
    if match is None:
        return None
    hours, minutes, seconds = (int(part) if part else 0 for part in match.groups())
    total = hours * 3600 + minutes * 60 + seconds
    return total or None


def _track(
    *,
    remote_id: str,
    title: str,
    artist: str | None,
    source_url: str,
    duration_sec: int | None,
) -> RemoteTrack:
    return RemoteTrack(
        provider=PixabaySource.name,
        remote_id=remote_id,
        title=title[:200],
        artist=(artist or "Unknown artist")[:200],
        source_url=source_url,
        mime_type=audio_mime_for_url(source_url) or "audio/mpeg",
        duration_sec=duration_sec,
    )



def parse_results(payload: Any, limit: int) -> list[RemoteTrack]:
    page = payload.get("page") if isinstance(payload, dict) else None
    results = page.get("results") if isinstance(page, dict) else None
    if not isinstance(results, list):
        return []
    items: list[RemoteTrack] = []
    seen: set[str] = set()
    for entry in results:
        if not isinstance(entry, dict):
            continue
        slug = slug_from_href(str(entry.get("href") or ""))
        sources = entry.get("sources")
        source_url = sources.get("src") if isinstance(sources, dict) else None
        title = entry.get("name") or entry.get("alt") or entry.get("title")
        user = entry.get("user")
        artist = user.get("username") if isinstance(user, dict) else None
        if not slug or not isinstance(source_url, str) or not title or slug in seen:
            continue
        duration = entry.get("duration")
        seen.add(slug)
        items.append(
            _track(
                remote_id=slug,
                title=str(title),
                artist=str(artist) if artist else None,
                source_url=source_url,
                duration_sec=duration if isinstance(duration, int) and duration > 0 else None,
            )
        )
        if len(items) >= limit:
            break
    return items


def parse_search_ld(html: str, base_url: str, limit: int) -> list[RemoteTrack]:
    base = base_url.rstrip("/")
    items: list[RemoteTrack] = []
    seen: set[str] = set()
    for blob in LD_JSON_RE.findall(html):
        try:
            data = json.loads(blob)
        except ValueError:
            continue
        for node in _iter_dicts(data):
            types = node.get("@type")
            node_types = types if isinstance(types, list) else [types]
            if "MusicRecording" not in node_types:
                continue
            slug = slug_from_href(str(node.get("url") or ""))
            title = node.get("name")
            if not slug or not title or slug in seen:
                continue
            author = node.get("author")
            artist = author.get("name") if isinstance(author, dict) else None
            seen.add(slug)
            items.append(
                _track(
                    remote_id=slug,
                    title=str(title),
                    artist=str(artist) if artist else None,
                    source_url=f"{base}/music/{slug}/",
                    duration_sec=parse_iso_duration(node.get("duration")),
                )
            )
            if len(items) >= limit:
                return items
    return items


def parse_item_page(html: str, base_url: str, remote_id: str) -> RemoteTrack | None:
    slug = remote_id.strip("/")
    for blob in LD_JSON_RE.findall(html):
        try:
            data = json.loads(blob)
        except ValueError:
            continue
        for node in _iter_dicts(data):
            content = node.get("contentUrl")
            if not isinstance(content, str) or ".mp3" not in content:
                continue
            author = node.get("author")
            artist = author.get("name") if isinstance(author, dict) else None
            title = node.get("name") or slug.replace("-", " ")
            return _track(
                remote_id=slug,
                title=str(title),
                artist=str(artist) if artist else None,
                source_url=content,
                duration_sec=parse_iso_duration(node.get("duration")),
            )
    match = MP3_RE.search(html)
    if match is None:
        return None
    heading = H1_RE.search(html) or TITLE_TAG_RE.search(html)
    title = " ".join(heading.group(1).split()) if heading else slug.replace("-", " ")
    return _track(remote_id=slug, title=title, artist=None, source_url=match.group(0), duration_sec=None)


class PixabaySource:
    name = "pixabay"

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None) -> None:
        self._settings = settings
        self._base = settings.external_download_base_url_pixabay.rstrip("/")
        self._proxy = proxy_for(settings)
        self._client = client

    def _headers(self) -> dict[str, str]:
        return source_headers(
            self._settings,
            self._base,
            accept="text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            extra={
                "Accept-Encoding": "gzip, deflate",
                "Accept-Language": "ru-RU,ru;q=0.9,en;q=0.8",
                "Upgrade-Insecure-Requests": "1",
            },
        )

    @asynccontextmanager
    async def _session(self) -> AsyncIterator[httpx.AsyncClient]:
        if self._client is not None:
            yield self._client
            return
        async with httpx.AsyncClient(
            headers=self._headers(),
            timeout=self._settings.external_download_timeout_seconds,
            follow_redirects=True,
            proxy=self._proxy,
        ) as client:
            yield client

    async def _fetch_text(self, client: httpx.AsyncClient, url: str) -> str:
        for attempt in range(MAX_ATTEMPTS):
            try:
                return await fetch_text(
                    url,
                    headers=self._headers(),
                    timeout=self._settings.external_download_timeout_seconds,
                    client=client,
                )
            except ValidationAppError as exc:
                status = exc.details.get("status")
                if status not in RETRY_STATUSES or attempt == MAX_ATTEMPTS - 1:
                    raise
            await asyncio.sleep(RETRY_DELAY_SECONDS * (attempt + 1))
        raise ValidationAppError("External source is unavailable")  # pragma: no cover

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        async with self._session() as client:
            html = await self._fetch_text(client, f"{self._base}/music/search/{quote(query.strip()[:120])}/")
            bootstrap = BOOTSTRAP_RE.search(html)
            if bootstrap is not None:
                url = urljoin(f"{self._base}/", bootstrap.group(1))
                payload: Any = None
                try:
                    payload = json.loads(await self._fetch_text(client, url))
                except (ValidationAppError, ValueError):
                    payload = None
                items = parse_results(payload, limit)
                if items:
                    return items
        return parse_search_ld(html, self._base, limit)

    async def resolve(self, remote_id: str) -> RemoteTrack | None:
        slug = remote_id.strip("/")
        async with self._session() as client:
            html = await self._fetch_text(client, f"{self._base}/music/{quote(slug)}/")
        return parse_item_page(html, self._base, slug)

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes:
        return await download_audio(
            remote.source_url,
            headers=self._headers(),
            timeout=self._settings.external_download_timeout_seconds,
            max_bytes=max_bytes,
            client=self._client,
            proxy=self._proxy,
        )
