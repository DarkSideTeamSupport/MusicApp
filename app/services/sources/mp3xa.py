from __future__ import annotations

import re
from urllib.parse import quote, urlsplit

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

ITEM_MARKER = '<div class="plyr-item'
ID_RE = re.compile(r'data-id="(\d+)"')
SLUG_ID_RE = re.compile(r"(?:^|/)(\d+)(?:-|$)")
ARTIST_RE = re.compile(r'js-song-artist-name[^>]*>\s*<a[^>]*>(.*?)</a>', re.S)
ARTIST_FALLBACK_RE = re.compile(r'<div class="name">.*?<a[^>]*>(.*?)</a>', re.S)
SONG_MAIN_RE = re.compile(r'js-song-song-name[^>]*>\s*<a\s+href="([^"]+)"[^>]*>(.*?)</a>', re.S)
SONG_RE = re.compile(r'<div class="song_name">\s*<a\s+href="([^"]+)"[^>]*>(.*?)</a>', re.S)
AUDIO_RE = re.compile(r'class="play"\s+data-url="([^"]+)"', re.S)
TIME_RE = re.compile(r'class="duration">\s*([\d:]+)\s*<')
TAG_RE = re.compile(r"<[^>]+>")


def clean_text(value: str) -> str:
    return " ".join(TAG_RE.sub(" ", value).split())


def slug_from_href(href: str) -> str:
    path = urlsplit(href).path.strip("/")
    return path[:-5] if path.endswith(".html") else path


def _track_from_block(block: str, base_url: str) -> RemoteTrack | None:
    song = SONG_MAIN_RE.search(block) or SONG_RE.search(block)
    audio = AUDIO_RE.search(block)
    if song is None or audio is None:
        return None
    title = clean_text(song.group(2))
    if not title:
        return None
    href = song.group(1)
    id_match = ID_RE.search(block)
    remote_id = slug_from_href(href) or (id_match.group(1) if id_match else "")
    if not remote_id:
        return None
    artist_match = ARTIST_RE.search(block) or ARTIST_FALLBACK_RE.search(block)
    artist = clean_text(artist_match.group(1)) if artist_match else ""
    time_match = TIME_RE.search(block)
    return RemoteTrack(
        provider=Mp3xaSource.name,
        remote_id=remote_id,
        title=title[:200],
        artist=(artist or "Unknown artist")[:200],
        source_url=audio.group(1),
        mime_type=audio_mime_for_url(audio.group(1)) or "audio/mpeg",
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


def parse_track_page(html: str, remote_id: str) -> RemoteTrack | None:
    slug = remote_id.strip("/")
    track_id = SLUG_ID_RE.search(slug)
    fallback: RemoteTrack | None = None
    for block in html.split(ITEM_MARKER)[1:]:
        track = _track_from_block(block, "")
        if track is None:
            continue
        if track.remote_id == slug:
            return RemoteTrack(
                provider=Mp3xaSource.name,
                remote_id=slug,
                title=track.title,
                artist=track.artist,
                source_url=track.source_url,
                mime_type=track.mime_type,
                duration_sec=track.duration_sec,
            )
        if fallback is None and track_id is not None and f'data-id="{track_id.group(1)}"' in block:
            fallback = track
    if fallback is None:
        return None
    return RemoteTrack(
        provider=Mp3xaSource.name,
        remote_id=slug,
        title=fallback.title,
        artist=fallback.artist,
        source_url=fallback.source_url,
        mime_type=fallback.mime_type,
        duration_sec=fallback.duration_sec,
    )


class Mp3xaSource:
    name = "mp3xa"

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None) -> None:
        self._settings = settings
        self._base = settings.external_download_base_url_mp3xa.rstrip("/")
        self._proxy = proxy_for(settings)
        self._client = client

    def _headers(self) -> dict[str, str]:
        return source_headers(self._settings, self._base)

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        url = f"{self._base}/index.php?do=search&subaction=search&story={quote(query.strip()[:120])}"
        html = await fetch_text(
            url,
            headers=self._headers(),
            timeout=self._settings.external_download_timeout_seconds,
            client=self._client,
            proxy=self._proxy,
        )
        return parse_search_html(html, self._base, limit)

    async def resolve(self, remote_id: str) -> RemoteTrack | None:
        slug = remote_id.strip("/")
        html = await fetch_text(
            f"{self._base}/{quote(slug, safe='/')}.html",
            headers=self._headers(),
            timeout=self._settings.external_download_timeout_seconds,
            client=self._client,
            proxy=self._proxy,
        )
        return parse_track_page(html, slug)

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes:
        return await download_audio(
            remote.source_url,
            headers=self._headers(),
            timeout=self._settings.external_download_timeout_seconds,
            max_bytes=max_bytes,
            client=self._client,
            proxy=self._proxy,
        )
