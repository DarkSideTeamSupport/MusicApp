from __future__ import annotations

import re
from typing import Any

import httpx

from app.core.config import Settings
from app.core.errors import ValidationAppError
from app.services.sources.protocol import RemoteTrack

TRACK_ITEM_RE = re.compile(r"<[a-z]+[^>]*\bjs-trc\b[^>]*>", re.S | re.I)
ATTR_RE = re.compile(r"([\w:-]+)\s*=\s*\"([^\"]*)\"", re.S)
SEARCH_URL = "https://tunemir.com/index.php?do=search"
EMPTY_SEARCH_MARKER = "не дал никаких результатов"

AUDIO_EXT_MIME = {".mp3": "audio/mpeg", ".m4a": "audio/mp4", ".flac": "audio/flac"}


def _clean(value: str) -> str:
    return " ".join(value.split())


def parse_duration(value: str | None) -> int | None:
    if not value:
        return None
    parts = value.strip().split(":")
    try:
        total = 0
        for part in parts:
            total = total * 60 + int(part)
    except ValueError:
        return None
    return total or None


def parse_items(html: str, base_url: str) -> list[RemoteTrack]:
    base = base_url.rstrip("/")
    items: list[RemoteTrack] = []
    seen: set[str] = set()
    for tag in TRACK_ITEM_RE.findall(html):
        attrs: dict[str, Any] = {key.lower(): _clean(value) for key, value in ATTR_RE.findall(tag)}
        link = attrs.get("data-link", "")
        remote_id = link.rstrip("/").rsplit("/track/", 1)[-1] if "/track/" in link else ""
        if not remote_id:
            remote_id = attrs.get("data-id", "")
        title = attrs.get("data-title", "")
        if not remote_id or not title or remote_id in seen:
            continue
        seen.add(remote_id)
        audio = attrs.get("data-src") or attrs.get("data-dl") or ""
        if audio.startswith("/"):
            audio = base + audio
        mime = AUDIO_EXT_MIME.get("." + audio.rsplit(".", 1)[-1].split("?")[0].lower(), None)
        page = link or f"{base}/track/{remote_id}/"
        items.append(
            RemoteTrack(
                provider=TunemirSource.name,
                remote_id=remote_id,
                title=title[:200],
                artist=(attrs.get("data-subtitle") or "Unknown artist")[:200],
                source_url=audio if mime else page,
                mime_type=mime,
                duration_sec=parse_duration(attrs.get("data-time")),
            )
        )
    return items


class TunemirSource:
    name = "tunemir"

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None) -> None:
        self._settings = settings
        self._base = settings.external_download_base_url_tunemir.rstrip("/")
        self._client = client

    def _headers(self) -> dict[str, str]:
        return {
            "User-Agent": self._settings.external_download_user_agent,
            "Accept": "text/html,application/xhtml+xml",
            "Accept-Language": "ru-RU,ru;q=0.9",
            "Referer": f"{self._base}/",
        }

    async def _request(
        self,
        method: str,
        url: str,
        data: dict[str, str] | None = None,
        params: dict[str, str] | None = None,
    ) -> str:
        timeout = self._settings.external_download_timeout_seconds
        client = self._client or httpx.AsyncClient(timeout=timeout, follow_redirects=True)
        try:
            response = await client.request(
                method, url, data=data, params=params, headers=self._headers(), timeout=timeout
            )
        finally:
            if self._client is None:
                await client.aclose()
        if response.status_code >= 400:
            raise ValidationAppError("External source did not return a track page", {"status": response.status_code})
        return response.text

    async def _search_word(self, word: str) -> list[RemoteTrack]:
        html = await self._request(
            "POST",
            SEARCH_URL,
            data={
                "do": "search",
                "subaction": "search",
                "story": word,
                "search_start": "0",
                "full_search": "1",
                "result_from": "1",
                "dosearch": "1",
            },
        )
        return parse_items(html, self._base)

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        cleaned = " ".join(query.split())[:120]
        items = await self._search_word(cleaned)
        if not items and " " in cleaned:
            words = sorted(cleaned.split(), key=len, reverse=True)
            for word in words[:2]:
                items = await self._search_word(word)
                if items:
                    break
        return items[:limit]

    async def resolve(self, remote_id: str) -> RemoteTrack | None:
        slug = remote_id.strip("/")
        html = await self._request("GET", f"{self._base}/track/{slug}/")
        items = parse_items(html, self._base)
        for item in items:
            if item.remote_id == slug:
                return item
        return items[0] if items else None

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes:
        timeout = self._settings.external_download_timeout_seconds
        client = self._client or httpx.AsyncClient(timeout=timeout, follow_redirects=True)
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
