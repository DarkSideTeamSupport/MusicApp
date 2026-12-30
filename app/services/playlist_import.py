from __future__ import annotations

import json
import re
from dataclasses import dataclass, field
from urllib.parse import urlparse

import httpx

from app.core.config import Settings
from app.core.errors import ValidationAppError

SPOTIFY_HOSTS = {"open.spotify.com", "play.spotify.com"}
YANDEX_HOSTS = {
    "music.yandex.ru",
    "music.yandex.by",
    "music.yandex.kz",
    "music.yandex.uz",
    "music.yandex.com",
}
YANDEX_CLIENT_HEADER = "YandexMusicDesktopAppWindows/5.0.0"
NEXT_DATA_RE = re.compile(r'<script id="__NEXT_DATA__" type="application/json">(.*?)</script>', re.S)
YANDEX_KEY_RE = re.compile(r"^[A-Za-z0-9._-]{3,80}(/[0-9]{1,12})?$")
SPOTIFY_ID_RE = re.compile(r"^[A-Za-z0-9]{10,40}$")


@dataclass(frozen=True)
class PlaylistRef:
    source: str
    key: str


@dataclass(frozen=True)
class PlaylistEntry:
    title: str
    artist: str
    duration_sec: int | None = None


@dataclass(frozen=True)
class PlaylistSnapshot:
    source: str
    key: str
    title: str
    entries: list[PlaylistEntry] = field(default_factory=list)


def parse_playlist_url(value: str) -> PlaylistRef:
    text = (value or "").strip()
    if not text:
        raise ValidationAppError("Ссылка на плейлист пустая")
    if text.startswith("spotify:playlist:"):
        key = text.split(":", 2)[2].split("?")[0]
        if SPOTIFY_ID_RE.match(key):
            return PlaylistRef("spotify", key)
        raise ValidationAppError("Не удалось разобрать ссылку Spotify")
    parsed = urlparse(text if "://" in text else f"https://{text}")
    host = (parsed.hostname or "").lower()
    parts = [part for part in parsed.path.strip("/").split("/") if part]
    if host in SPOTIFY_HOSTS:
        if "playlist" in parts:
            index = parts.index("playlist")
            if index + 1 < len(parts) and SPOTIFY_ID_RE.match(parts[index + 1]):
                return PlaylistRef("spotify", parts[index + 1])
        raise ValidationAppError("Не удалось разобрать ссылку Spotify")
    if host in YANDEX_HOSTS:
        if "playlists" in parts:
            index = parts.index("playlists")
            if index + 1 < len(parts):
                key = parts[index + 1]
                if index + 2 < len(parts) and parts[index + 2].isdigit():
                    key = f"{key}/{parts[index + 2]}"
                if YANDEX_KEY_RE.match(key):
                    return PlaylistRef("yandex", key)
        raise ValidationAppError("Не удалось разобрать ссылку Яндекс.Музыки")
    raise ValidationAppError("Поддерживаются ссылки на плейлисты Spotify и Яндекс.Музыки")


def parse_spotify_embed(html: str) -> tuple[str, list[PlaylistEntry]]:
    match = NEXT_DATA_RE.search(html)
    if match is None:
        raise ValidationAppError("Spotify вернул неожиданный ответ")
    try:
        data = json.loads(match.group(1))
    except ValueError:
        raise ValidationAppError("Spotify вернул неожиданный ответ") from None
    props = data.get("props") or {}
    page_props = props.get("pageProps") or {}
    state = page_props.get("state") or {}
    data_node = state.get("data") or {}
    entity = data_node.get("entity") or {}
    if not isinstance(entity, dict):
        raise ValidationAppError("Spotify вернул неожиданный ответ")
    title = str(entity.get("title") or entity.get("name") or "Плейлист Spotify")
    entries: list[PlaylistEntry] = []
    for item in entity.get("trackList") or []:
        if not isinstance(item, dict):
            continue
        name = str(item.get("title") or "").strip()
        if not name:
            continue
        artist = str(item.get("subtitle") or "").strip() or "Unknown artist"
        duration_ms = item.get("duration")
        duration_sec = (
            int(duration_ms / 1000)
            if isinstance(duration_ms, (int, float)) and duration_ms > 0
            else None
        )
        entries.append(PlaylistEntry(name[:200], artist[:200], duration_sec))
    return title[:200], entries


def parse_yandex_playlist(payload: object) -> tuple[str, list[PlaylistEntry]]:
    result = payload.get("result") if isinstance(payload, dict) else None
    if not isinstance(result, dict):
        raise ValidationAppError("Яндекс.Музыка вернула неожиданный ответ")
    title = str(result.get("title") or "Плейлист Яндекс.Музыки")
    entries: list[PlaylistEntry] = []
    for raw in result.get("tracks") or []:
        track = raw.get("track") if isinstance(raw, dict) else None
        if not isinstance(track, dict):
            continue
        name = str(track.get("title") or "").strip()
        if not name:
            continue
        artists = [
            str(artist.get("name"))
            for artist in (track.get("artists") or [])
            if isinstance(artist, dict) and artist.get("name")
        ]
        duration_ms = track.get("durationMs")
        duration_sec = (
            int(duration_ms / 1000)
            if isinstance(duration_ms, (int, float)) and duration_ms > 0
            else None
        )
        entries.append(
            PlaylistEntry(name[:200], (", ".join(artists) or "Unknown artist")[:200], duration_sec)
        )
    return title[:200], entries


async def fetch_playlist(ref: PlaylistRef, settings: Settings) -> PlaylistSnapshot:
    timeout = settings.external_download_timeout_seconds
    headers = {
        "User-Agent": settings.external_download_user_agent,
        "Accept-Language": "ru-RU,ru;q=0.9",
    }
    if ref.source == "spotify":
        url = f"{settings.spotify_embed_base_url.rstrip('/')}/embed/playlist/{ref.key}"
        proxy = settings.external_download_proxy.strip() or None
        async with httpx.AsyncClient(timeout=timeout, follow_redirects=True, proxy=proxy) as client:
            response = await client.get(url, headers=headers)
        if response.status_code >= 400:
            raise ValidationAppError(
                "Не удалось получить плейлист Spotify", {"status": response.status_code}
            )
        title, entries = parse_spotify_embed(response.text)
        return PlaylistSnapshot("spotify", ref.key, title, entries)

    proxy = settings.yandex_music_proxy.strip() or settings.external_download_proxy.strip() or None
    base = settings.yandex_music_api_base_url.rstrip("/")
    path = f"playlists/{ref.key}" if "/" in ref.key else f"playlist/{ref.key}"
    yandex_headers = {**headers, "Accept": "*/*", "X-Yandex-Music-Client": YANDEX_CLIENT_HEADER}
    async with httpx.AsyncClient(timeout=timeout, follow_redirects=True, proxy=proxy) as client:
        response = await client.get(f"{base}/{path}", headers=yandex_headers)
    if response.status_code == 451:
        raise ValidationAppError(
            "Яндекс.Музыка недоступна с сервера: нужен российский IP или прокси",
            {"status": 451},
        )
    if response.status_code >= 400:
        raise ValidationAppError(
            "Не удалось получить плейлист Яндекс.Музыки", {"status": response.status_code}
        )
    try:
        payload = response.json()
    except ValueError:
        raise ValidationAppError("Яндекс.Музыка вернула неожиданный ответ") from None
    title, entries = parse_yandex_playlist(payload)
    return PlaylistSnapshot("yandex", ref.key, title, entries)
