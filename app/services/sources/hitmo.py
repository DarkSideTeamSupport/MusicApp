from __future__ import annotations

import json
import re
from typing import Any, Iterator
from urllib.parse import quote, urljoin, urlsplit

import httpx

from app.core.config import Settings
from app.core.errors import ValidationAppError
from app.services.sources.protocol import RemoteTrack

AUDIO_EXT_MIME = {
    ".mp3": "audio/mpeg",
    ".m4a": "audio/mp4",
    ".aac": "audio/aac",
    ".flac": "audio/flac",
    ".ogg": "audio/ogg",
}

AUDIO_URL_RE = re.compile(
    r"(?:https?:)?//[^\s\"'<>\\]+?\.(?:mp3|m4a|aac|flac|ogg)(?:\?[^\s\"'<>\\]*)?", re.I
)
TRACK_HREF_RE = re.compile(r"href=[\"']([^\"']*?/(?:tracks?|songs?|music)/(\d+)[^\"']*)[\"']", re.I)
AUDIO_ATTR_RE = re.compile(
    r"(?:src|href|data-src|data-url|data-audio)=[\"']([^\"']+\.(?:mp3|m4a|aac|flac|ogg)(?:\?[^\"']*)?)[\"']",
    re.I,
)
JSON_SCRIPT_RE = re.compile(
    r"<script[^>]+type=[\"']application/json[\"'][^>]*>(.*?)</script>", re.S | re.I
)
DOWNLOAD_BUTTON = "__adv_download"
BUTTON_TITLE_RE = re.compile(r"title=[\"']Скачать трек\s+([^\"']+)[\"']")
DATA_ID_RE = re.compile(r"data-(?:track-)?id=[\"'](\d+)[\"']")
TITLE_TAG_RE = re.compile(r"<title[^>]*>(.*?)</title>", re.S | re.I)


def _iter_dicts(node: Any) -> Iterator[dict[str, Any]]:
    if isinstance(node, dict):
        yield node
        for value in node.values():
            yield from _iter_dicts(value)
    elif isinstance(node, list):
        for item in node:
            yield from _iter_dicts(item)


def _first_str(value: Any) -> str | None:
    if isinstance(value, list):
        for item in value:
            found = _first_str(item)
            if found:
                return found
        return None
    if isinstance(value, dict):
        for key in ("name", "title", "artist"):
            found = _first_str(value.get(key))
            if found:
                return found
        return None
    if value is None:
        return None
    text = str(value).strip()
    return text or None


def audio_url_in(text: str) -> str | None:
    match = AUDIO_URL_RE.search(text)
    if match is None:
        return None
    url = match.group(0)
    return "https:" + url if url.startswith("//") else url


def audio_url_in_html(html: str, base_url: str) -> str | None:
    url = audio_url_in(html)
    if url is not None:
        return url
    match = AUDIO_ATTR_RE.search(html)
    if match is None:
        return None
    value = match.group(1)
    if value.startswith("//"):
        return "https:" + value
    return urljoin(base_url.rstrip("/") + "/", value.lstrip("/"))


def mime_for_url(url: str) -> str | None:
    path = urlsplit(url).path.lower()
    for ext, mime in AUDIO_EXT_MIME.items():
        if path.endswith(ext):
            return mime
    return None


def _int_or_none(value: Any) -> int | None:
    try:
        number = int(float(value))
    except (TypeError, ValueError):
        return None
    return number if number > 0 else None


def _audio_from_node(node: dict[str, Any], base_url: str) -> str | None:
    for key in ("audio_url", "audio", "download_url", "download", "file", "url", "src"):
        value = node.get(key)
        if not isinstance(value, str):
            continue
        url = audio_url_in(value)
        if url is not None:
            return url
        path = value.split("?")[0].lower()
        if any(path.endswith(ext) for ext in AUDIO_EXT_MIME):
            return urljoin(base_url.rstrip("/") + "/", value.lstrip("/"))
    return None


def tracks_from_json(html: str, base_url: str) -> list[RemoteTrack]:
    items: list[RemoteTrack] = []
    for blob in JSON_SCRIPT_RE.findall(html):
        try:
            data = json.loads(blob)
        except (ValueError, TypeError):
            continue
        for node in _iter_dicts(data):
            ident = node.get("id") or node.get("track_id")
            title = _first_str(node.get("title")) or _first_str(node.get("name"))
            if ident is None or not title:
                continue
            artist = _first_str(node.get("artists")) or _first_str(node.get("artist"))
            artist = artist or _first_str(node.get("performer")) or "Unknown artist"
            audio = _audio_from_node(node, base_url)
            duration = _int_or_none(node.get("duration") or node.get("duration_sec") or node.get("length"))
            items.append(
                RemoteTrack(
                    provider=HitmoSource.name,
                    remote_id=str(ident),
                    title=title[:200],
                    artist=artist[:200],
                    source_url=audio or f"{base_url}/tracks/{ident}",
                    mime_type=mime_for_url(audio) if audio else None,
                    duration_sec=duration,
                    album=_first_str(node.get("album")) or _first_str(node.get("album_title")),
                )
            )
    return items


def split_artist_title(label: str) -> tuple[str, str]:
    cleaned = label.replace("Скачать трек", "").strip()
    if " - " in cleaned:
        artist, _, title = cleaned.partition(" - ")
        return artist.strip() or "Unknown artist", title.strip() or cleaned
    return "Unknown artist", cleaned


def tracks_from_buttons(html: str, base_url: str) -> list[RemoteTrack]:
    items: list[RemoteTrack] = []
    for match in re.finditer(DOWNLOAD_BUTTON, html):
        start = max(0, match.start() - 1500)
        window = html[start : match.end() + 500]
        id_match = DATA_ID_RE.search(window)
        if id_match:
            ident = id_match.group(1)
        else:
            href_match = TRACK_HREF_RE.search(window)
            ident = href_match.group(2) if href_match else None
        if ident is None:
            continue
        title_match = BUTTON_TITLE_RE.search(window)
        artist, title = (
            split_artist_title(title_match.group(1))
            if title_match
            else ("Unknown artist", f"track-{ident}")
        )
        audio = audio_url_in_html(window, base_url)
        items.append(
            RemoteTrack(
                provider=HitmoSource.name,
                remote_id=ident,
                title=title[:200],
                artist=artist[:200],
                source_url=audio or f"{base_url}/tracks/{ident}",
                mime_type=mime_for_url(audio) if audio else None,
            )
        )
    return items


def parse_search_html(html: str, base_url: str, limit: int) -> list[RemoteTrack]:
    merged: dict[str, RemoteTrack] = {}
    for item in tracks_from_json(html, base_url):
        merged.setdefault(item.remote_id, item)
    for item in tracks_from_buttons(html, base_url):
        current = merged.get(item.remote_id)
        if current is None:
            merged[item.remote_id] = item
        elif current.mime_type is None and item.mime_type is not None:
            merged[item.remote_id] = RemoteTrack(
                provider=current.provider,
                remote_id=current.remote_id,
                title=current.title,
                artist=current.artist,
                source_url=item.source_url,
                mime_type=item.mime_type,
                duration_sec=current.duration_sec,
                album=current.album,
            )
    return list(merged.values())[:limit]


def parse_track_page(html: str, base_url: str, remote_id: str) -> RemoteTrack | None:
    for item in tracks_from_json(html, base_url):
        if item.remote_id == remote_id and item.mime_type is not None:
            return item
    for item in tracks_from_buttons(html, base_url):
        if item.remote_id == remote_id and item.mime_type is not None:
            return item
    audio = audio_url_in_html(html, base_url)
    if audio is None:
        return None
    title_match = TITLE_TAG_RE.search(html)
    label = title_match.group(1).strip() if title_match else f"track-{remote_id}"
    artist, title = split_artist_title(label)
    return RemoteTrack(
        provider=HitmoSource.name,
        remote_id=remote_id,
        title=title[:200],
        artist=artist[:200],
        source_url=audio,
        mime_type=mime_for_url(audio),
    )


class HitmoSource:
    name = "hitmo"

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None) -> None:
        self._settings = settings
        self._base = settings.external_download_base_url.rstrip("/")
        self._proxy = settings.external_download_proxy.strip() or None
        self._client = client

    def _headers(self) -> dict[str, str]:
        return {
            "User-Agent": self._settings.external_download_user_agent,
            "Accept": "text/html,application/xhtml+xml",
            "Accept-Language": "ru-RU,ru;q=0.9",
            "Referer": f"{self._base}/",
        }

    async def _get_text(self, url: str) -> str:
        timeout = self._settings.external_download_timeout_seconds
        if self._client is not None:
            response = await self._client.get(url, headers=self._headers(), timeout=timeout)
        else:
            async with httpx.AsyncClient(
                timeout=timeout, follow_redirects=True, proxy=self._proxy
            ) as client:
                response = await client.get(url, headers=self._headers())
        text = response.text
        if DOWNLOAD_BUTTON not in text and TRACK_HREF_RE.search(text) is None:
            raise ValidationAppError(
                "External source did not return a track page",
                {"status": response.status_code},
            )
        return text

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        url = f"{self._base}/search?q={quote(query.strip()[:120])}"
        return parse_search_html(await self._get_text(url), self._base, limit)

    async def resolve(self, remote_id: str) -> RemoteTrack | None:
        html = await self._get_text(f"{self._base}/tracks/{quote(remote_id, safe='')}")
        return parse_track_page(html, self._base, remote_id)

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes:
        timeout = self._settings.external_download_timeout_seconds
        client = self._client or httpx.AsyncClient(
            timeout=timeout, follow_redirects=True, proxy=self._proxy
        )
        try:
            async with client.stream("GET", remote.source_url, headers=self._headers()) as response:
                response.raise_for_status()
                body = bytearray()
                async for chunk in response.aiter_bytes():
                    body.extend(chunk)
                    if len(body) > max_bytes:
                        raise ValidationAppError("File is too large")
                return bytes(body)
        finally:
            if self._client is None:
                await client.aclose()

