from __future__ import annotations

import re
from urllib.parse import quote

import httpx

from app.core.config import Settings
from app.services.sources.protocol import RemoteTrack
from app.services.sources.web import (
    audio_mime_for_url,
    download_audio,
    fetch_text,
    parse_time_label,
    proxy_for,
    source_headers,
)

ITEM_MARKER = '<div class="muzv-item'
TRACK_RE = re.compile(r'data-track="([^"]+)"')
TITLE_RE = re.compile(r'data-title="([^"]*)"')
ARTIST_RE = re.compile(r'data-artist="([^"]*)"')
PAGE_RE = re.compile(r'href="(?:https?://[^"]+/)?(\d+-[a-z0-9_-]+)\.html"', re.I)
TIME_RE = re.compile(r'class="muzv-time">\s*([\d:]+)\s*<')
PAGE_DURATION_RE = re.compile(r"Продолжительность:\s*</span>\s*<span>\s*([\d:]+)\s*<")


def _normalize(value: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", value.lower()).strip("-")


def _slug_part(remote_id: str) -> str:
    return _normalize(remote_id.split("-", 1)[-1])


def _track_slug(source_url: str) -> str:
    name = source_url.rsplit("/", 1)[-1].split("?")[0]
    return _normalize(name.rsplit(".", 1)[0])


def _track_from_block(block: str, base_url: str) -> RemoteTrack | None:
    track = TRACK_RE.search(block)
    title_match = TITLE_RE.search(block)
    if track is None or title_match is None:
        return None
    title = " ".join(title_match.group(1).split())
    if not title:
        return None
    page = PAGE_RE.search(block)
    audio_url = track.group(1)
    remote_id = page.group(1) if page is not None else audio_url.rsplit("/", 1)[-1].split("?")[0]
    artist_match = ARTIST_RE.search(block)
    artist = " ".join(artist_match.group(1).split()) if artist_match else ""
    time_match = TIME_RE.search(block)
    return RemoteTrack(
        provider=MuzkitSource.name,
        remote_id=remote_id,
        title=title[:200],
        artist=(artist or "Unknown artist")[:200],
        source_url=audio_url,
        mime_type=audio_mime_for_url(audio_url),
        duration_sec=parse_time_label(time_match.group(1)) if time_match else None,
    )


def parse_search_html(html: str, base_url: str, limit: int) -> list[RemoteTrack]:
    base = base_url.rstrip("/")
    items: list[RemoteTrack] = []
    seen: set[str] = set()
    for block in html.split(ITEM_MARKER)[1:]:
        track = _track_from_block(block, base)
        if track is None or track.remote_id in seen:
            continue
        seen.add(track.remote_id)
        items.append(track)
        if len(items) >= limit:
            break
    return items


def parse_track_page(html: str, base_url: str, remote_id: str) -> RemoteTrack | None:
    base = base_url.rstrip("/")
    slug = remote_id.strip("/")
    slug_part = _slug_part(slug)
    page_duration = PAGE_DURATION_RE.search(html)
    duration = parse_time_label(page_duration.group(1)) if page_duration else None
    match: RemoteTrack | None = None
    for block in html.split(ITEM_MARKER)[1:]:
        track = _track_from_block(block, base)
        if track is None:
            continue
        if track.remote_id == slug or (slug_part and _track_slug(track.source_url) == slug_part):
            match = track
            break
    if match is None:
        return None
    return RemoteTrack(
        provider=MuzkitSource.name,
        remote_id=slug,
        title=match.title,
        artist=match.artist,
        source_url=match.source_url,
        mime_type=match.mime_type,
        duration_sec=match.duration_sec or duration,
    )


class MuzkitSource:
    name = "muzkit"

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None) -> None:
        self._settings = settings
        self._base = settings.external_download_base_url_muzkit.rstrip("/")
        self._proxy = proxy_for(settings)
        self._client = client

    def _headers(self) -> dict[str, str]:
        return source_headers(self._settings, self._base)

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        html = await fetch_text(
            f"{self._base}/index.php?do=search",
            headers=self._headers(),
            timeout=self._settings.external_download_timeout_seconds,
            client=self._client,
            method="POST",
            data={"do": "search", "subaction": "search", "story": query.strip()[:120]},
            proxy=self._proxy,
        )
        return parse_search_html(html, self._base, limit)

    async def resolve(self, remote_id: str) -> RemoteTrack | None:
        slug = remote_id.strip("/")
        html = await fetch_text(
            f"{self._base}/{quote(slug)}.html",
            headers=self._headers(),
            timeout=self._settings.external_download_timeout_seconds,
            client=self._client,
            proxy=self._proxy,
        )
        return parse_track_page(html, self._base, slug)

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes:
        return await download_audio(
            remote.source_url,
            headers=self._headers(),
            timeout=self._settings.external_download_timeout_seconds,
            max_bytes=max_bytes,
            client=self._client,
            proxy=self._proxy,
        )
