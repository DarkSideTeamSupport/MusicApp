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

ITEM_MARKER = '<div class="music-popular__item'
AUDIO_RE = re.compile(r'data-url="(https?://[^"]+\.mp3[^"]*)"')
TITLE_RE = re.compile(r'class="popular-play-author"[^>]*>(.*?)</a>', re.S)
ARTIST_RE = re.compile(r"popular-play-composition[^>]*>\s*<a[^>]*>(.*?)</a>", re.S)
PAGE_LINK_RE = re.compile(r'href="/?([a-z0-9_-]+)/(\d+)-([a-z0-9_%-]+)\.html"', re.I)
H1_RE = re.compile(r"<h1[^>]*>(.*?)</h1>", re.S)
TIME_RE = re.compile(r'class="popular-download-number">\s*([\d:]+)\s*<')
PAGE_TIME_RE = re.compile(
    r"class=\"[^\"]*(?:time|duration)[^\"]*\"[^>]*>\s*([\d:]{3,8})\s*<", re.I
)
TAG_RE = re.compile(r"<[^>]+>")


def clean_text(value: str) -> str:
    return " ".join(TAG_RE.sub(" ", value).split())


def split_label(label: str) -> tuple[str, str]:
    if " - " in label:
        artist, _, title = label.partition(" - ")
        return artist.strip() or "Unknown artist", title.strip() or label
    return "Unknown artist", label


def _items_html(html: str) -> list[str]:
    return html.split(ITEM_MARKER)[1:]


def _track_from_block(block: str, base_url: str) -> RemoteTrack | None:
    link = PAGE_LINK_RE.search(block)
    audio = AUDIO_RE.search(block)
    if link is None and audio is None:
        return None
    title_match = TITLE_RE.search(block)
    artist_match = ARTIST_RE.search(block)
    title = clean_text(title_match.group(1)) if title_match else ""
    artist = clean_text(artist_match.group(1)) if artist_match else ""
    if not title:
        return None
    if link is not None:
        remote_id = f"{link.group(1)}/{link.group(2)}-{link.group(3)}"
        page_url = f"{base_url}/{remote_id}.html"
    else:
        remote_id = audio.group(1).rsplit("/", 1)[-1].split("?")[0]
        page_url = f"{base_url}/{remote_id}"
    audio_url = audio.group(1) if audio is not None else None
    time_match = TIME_RE.search(block)
    return RemoteTrack(
        provider=DrivemusicSource.name,
        remote_id=remote_id,
        title=title[:200],
        artist=(artist or "Unknown artist")[:200],
        source_url=audio_url or page_url,
        mime_type=audio_mime_for_url(audio_url),
        duration_sec=parse_time_label(time_match.group(1)) if time_match else None,
    )


def parse_search_html(html: str, base_url: str, limit: int) -> list[RemoteTrack]:
    base = base_url.rstrip("/")
    items: list[RemoteTrack] = []
    seen: set[str] = set()
    for block in _items_html(html):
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
    slug = remote_id.strip("/").rsplit("/", 1)[-1]
    slug_part = slug.split("-", 1)[-1] if slug[:1].isdigit() else slug
    audio_urls = AUDIO_RE.findall(html)
    if not audio_urls:
        return None
    audio_url = next((url for url in audio_urls if slug_part and slug_part in url), audio_urls[0])
    heading = H1_RE.search(html)
    label = clean_text(heading.group(1)) if heading else slug.replace("-", " ")
    artist, title = split_label(label)
    time_match = PAGE_TIME_RE.search(html)
    return RemoteTrack(
        provider=DrivemusicSource.name,
        remote_id=remote_id.strip("/"),
        title=title[:200],
        artist=artist[:200],
        source_url=audio_url,
        mime_type=audio_mime_for_url(audio_url),
        duration_sec=parse_time_label(time_match.group(1)) if time_match else None,
    )


class DrivemusicSource:
    name = "drivemusic"

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None) -> None:
        self._settings = settings
        self._base = settings.external_download_base_url_drivemusic.rstrip("/")
        self._proxy = proxy_for(settings)
        self._client = client

    def _headers(self) -> dict[str, str]:
        return source_headers(self._settings, self._base)

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        url = f"{self._base}/?do=search&subaction=search&story={quote(query.strip()[:120])}"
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
