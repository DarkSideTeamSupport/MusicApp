from __future__ import annotations

import asyncio
import json
import os
import re
import sys
import tempfile
from pathlib import Path
from typing import Any

import httpx

from app.core.config import Settings
from app.core.errors import ValidationAppError
from app.services.sources.protocol import RemoteTrack

WATCH_URL = "https://www.youtube.com/watch?v={video_id}"
SEARCH_QUERY = "ytsearch{limit}:{query}"
VIDEO_ID_RE = re.compile(r"^[A-Za-z0-9_-]{6,20}$")
OUTPUT_TEMPLATE = "%(id)s.%(ext)s"

_DOWNLOAD_SEMAPHORE: asyncio.Semaphore | None = None


def download_semaphore(limit: int) -> asyncio.Semaphore:
    """Ограничивает число одновременных yt-dlp на процесс (параллельные скачивания)."""
    global _DOWNLOAD_SEMAPHORE
    if _DOWNLOAD_SEMAPHORE is None:
        _DOWNLOAD_SEMAPHORE = asyncio.Semaphore(max(1, limit))
    return _DOWNLOAD_SEMAPHORE


def ytdlp_command() -> list[str]:
    return [sys.executable, "-m", "yt_dlp"]


async def run_ytdlp(args: list[str], timeout: int) -> tuple[int, str, str]:
    process = await asyncio.create_subprocess_exec(
        *ytdlp_command(),
        *args,
        stdout=asyncio.subprocess.PIPE,
        stderr=asyncio.subprocess.PIPE,
    )
    try:
        stdout, stderr = await asyncio.wait_for(process.communicate(), timeout=timeout)
    except TimeoutError:
        process.kill()
        await process.wait()
        raise
    return process.returncode or 0, stdout.decode("utf-8", "replace"), stderr.decode("utf-8", "replace")


def normalize_video_id(value: str) -> str:
    text = value.strip()
    if "v=" in text:
        text = text.split("v=", 1)[1]
    text = text.split("&", 1)[0].split("?", 1)[0].rstrip("/")
    if "/" in text:
        text = text.rsplit("/", 1)[-1]
    return text


def split_artist_title(title: str, channel: str | None) -> tuple[str, str]:
    cleaned = " ".join(title.split())
    for separator in (" - ", " — ", " – "):
        if separator not in cleaned:
            continue
        artist, _, rest = cleaned.partition(separator)
        if artist.strip() and rest.strip():
            return artist.strip()[:200], rest.strip()[:200]
    fallback = (channel or "").strip() or "Unknown artist"
    return fallback[:200], cleaned[:200]


def _track(video_id: str, title: str, channel: str | None, duration: Any) -> RemoteTrack:
    artist, clean_title = split_artist_title(title, channel)
    seconds = int(duration) if isinstance(duration, (int, float)) and duration > 0 else None
    return RemoteTrack(
        provider=YoutubeSource.name,
        remote_id=video_id,
        title=clean_title,
        artist=artist,
        source_url=WATCH_URL.format(video_id=video_id),
        mime_type="audio/mpeg",
        duration_sec=seconds,
    )


def parse_search_payload(payload: Any, limit: int) -> list[RemoteTrack]:
    entries = payload.get("entries") if isinstance(payload, dict) else None
    if not isinstance(entries, list):
        return []
    items: list[RemoteTrack] = []
    seen: set[str] = set()
    for entry in entries:
        if not isinstance(entry, dict):
            continue
        video_id = str(entry.get("id") or "")
        title = entry.get("title")
        if not VIDEO_ID_RE.match(video_id) or not isinstance(title, str) or not title.strip():
            continue
        if video_id in seen:
            continue
        seen.add(video_id)
        channel = entry.get("channel") or entry.get("uploader")
        items.append(_track(video_id, title, channel, entry.get("duration")))
        if len(items) >= limit:
            break
    return items


def parse_video_payload(payload: Any, video_id: str) -> RemoteTrack | None:
    if not isinstance(payload, dict):
        return None
    title = payload.get("title")
    if not isinstance(title, str) or not title.strip():
        return None
    channel = payload.get("channel") or payload.get("uploader")
    return _track(video_id, title, channel, payload.get("duration"))


class YoutubeSource:
    name = "youtube"

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None) -> None:
        self._settings = settings

    def _common_args(self) -> list[str]:
        args = ["--no-warnings", "--no-playlist", "--socket-timeout", "15", "--retries", "2"]
        proxy = self._settings.external_download_proxy.strip()
        if proxy:
            args += ["--proxy", proxy]
        return args

    def _keep_fitting(self, items: list[RemoteTrack], limit: int) -> list[RemoteTrack]:
        max_duration = self._settings.upload_max_duration_sec
        fitting = [
            item for item in items if item.duration_sec is None or item.duration_sec <= max_duration
        ]
        return fitting[:limit]

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        cleaned = " ".join(query.split())[:120]
        args = self._common_args() + [
            "--flat-playlist",
            "--dump-single-json",
            SEARCH_QUERY.format(limit=limit, query=cleaned),
        ]
        code, out, err = await run_ytdlp(args, self._settings.external_download_timeout_seconds)
        if code != 0:
            raise ValidationAppError(
                "YouTube search failed", {"status": 502, "detail": err.strip()[-300:]}
            )
        try:
            payload = json.loads(out)
        except ValueError:
            raise ValidationAppError("YouTube search failed", {"status": 502}) from None
        return self._keep_fitting(parse_search_payload(payload, limit), limit)

    async def resolve(self, remote_id: str) -> RemoteTrack | None:
        video_id = normalize_video_id(remote_id)
        if not VIDEO_ID_RE.match(video_id):
            return None
        args = self._common_args() + ["--dump-single-json", WATCH_URL.format(video_id=video_id)]
        code, out, _ = await run_ytdlp(args, self._settings.external_download_timeout_seconds)
        if code != 0:
            return None
        try:
            payload = json.loads(out)
        except ValueError:
            return None
        return parse_video_payload(payload, video_id)

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes:
        video_id = normalize_video_id(remote.remote_id)
        if not VIDEO_ID_RE.match(video_id):
            raise ValidationAppError("Invalid YouTube video id")
        async with download_semaphore(self._settings.youtube_max_concurrent_downloads):
            with tempfile.TemporaryDirectory(prefix="misuc-yt-") as folder:
                args = self._common_args() + [
                    "-f",
                    "bestaudio/best",
                    "-x",
                    "--audio-format",
                    "mp3",
                    "--audio-quality",
                    "0",
                    "--no-progress",
                    "-o",
                    os.path.join(folder, OUTPUT_TEMPLATE),
                    WATCH_URL.format(video_id=video_id),
                ]
                code, _, err = await run_ytdlp(args, self._settings.youtube_download_timeout_seconds)
                if code != 0:
                    raise ValidationAppError(
                        "YouTube download failed", {"status": 502, "detail": err.strip()[-300:]}
                    )
                files = sorted(Path(folder).glob("*.mp3"))
                if not files:
                    raise ValidationAppError("Empty file")
                data = files[0].read_bytes()
        if len(data) > max_bytes:
            raise ValidationAppError("File is too large")
        return data
