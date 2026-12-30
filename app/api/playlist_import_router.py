from __future__ import annotations

import json
from typing import Annotated
from uuid import uuid4

from fastapi import APIRouter, Depends, Request
from pydantic import Field
from redis.asyncio import Redis

from app.core.config import Settings, get_settings
from app.core.deps import get_current_user, get_queue, get_redis
from app.core.errors import AppError, ForbiddenError, NotFoundError, ValidationAppError
from app.middleware.rate_limit import enforce_rate_limit, limit_for
from app.models.user import User
from app.schemas.common import StrictModel
from app.services.playlist_import import (
    PlaylistEntry,
    PlaylistSnapshot,
    fetch_playlist,
    parse_playlist_url,
)
from app.workers.queue import JobQueue

router = APIRouter(prefix="/import", tags=["import"])

JOB_KEY = "import:job:{job_id}"
JOB_TTL_SECONDS = 86_400


class PlaylistImportTrack(StrictModel):
    title: str = Field(min_length=1, max_length=200)
    artist: str = Field(default="Unknown artist", max_length=200)


class PlaylistImportRequest(StrictModel):
    url: str | None = Field(default=None, max_length=500)
    source: str | None = Field(default=None, max_length=20)
    title: str | None = Field(default=None, max_length=200)
    tracks: list[PlaylistImportTrack] | None = Field(default=None, max_length=500)
    limit: int | None = Field(default=None, ge=1, le=500)


class PlaylistImportStart(StrictModel):
    job_id: str
    source: str
    title: str
    total: int


class PlaylistImportStatus(StrictModel):
    job_id: str
    status: str
    source: str
    title: str
    total: int
    done: int
    added: int
    failed: int
    skipped: int = 0
    current: str | None = None
    error: str | None = None


@router.post("/playlist", response_model=PlaylistImportStart, status_code=202)
async def start_playlist_import(
    payload: PlaylistImportRequest,
    request: Request,
    user: Annotated[User, Depends(get_current_user)],
    settings: Annotated[Settings, Depends(get_settings)],
    queue: Annotated[JobQueue, Depends(get_queue)],
    redis: Annotated[Redis, Depends(get_redis)],
) -> PlaylistImportStart:
    if not settings.playlist_import_enabled:
        raise ForbiddenError("Playlist import is disabled")
    await enforce_rate_limit(request, "upload", limit_for(settings, "upload"))
    if payload.tracks:
        source = (payload.source or "yandex").strip().lower()
        if source not in {"spotify", "yandex"}:
            raise ValidationAppError("Неизвестный источник плейлиста")
        snapshot = PlaylistSnapshot(
            source=source,
            key="client",
            title=(payload.title or ("Плейлист Spotify" if source == "spotify" else "Плейлист Яндекс.Музыки"))[:200],
            entries=[
                PlaylistEntry(track.title[:200], (track.artist or "Unknown artist")[:200])
                for track in payload.tracks
            ],
        )
    else:
        if not payload.url:
            raise ValidationAppError("Нужна ссылка на плейлист")
        ref = parse_playlist_url(payload.url)
        try:
            snapshot = await fetch_playlist(ref, settings)
        except ValidationAppError as exc:
            if exc.details.get("status") == 451:
                raise AppError("PLAYLIST_SOURCE_UNAVAILABLE", exc.message, 503) from None
            raise
    max_tracks = settings.playlist_import_max_tracks
    if payload.limit is not None:
        max_tracks = min(max_tracks, payload.limit)
    entries = snapshot.entries[:max_tracks]
    if not entries:
        raise ValidationAppError("В плейлисте нет треков")
    job_id = uuid4().hex
    state = {
        "job_id": job_id,
        "user_id": str(user.id),
        "status": "queued",
        "source": snapshot.source,
        "title": snapshot.title,
        "total": len(entries),
        "done": 0,
        "added": 0,
        "failed": 0,
        "skipped": 0,
        "current": None,
        "error": None,
    }
    await redis.set(JOB_KEY.format(job_id=job_id), json.dumps(state, ensure_ascii=False), ex=JOB_TTL_SECONDS)
    entries_payload = json.dumps(
        [
            {"title": entry.title, "artist": entry.artist, "duration_sec": entry.duration_sec}
            for entry in entries
        ],
        ensure_ascii=False,
    )
    await queue.enqueue("import_playlist", job_id, str(user.id), entries_payload)
    return PlaylistImportStart(
        job_id=job_id,
        source=snapshot.source,
        title=snapshot.title,
        total=len(entries),
    )


@router.get("/playlist/{job_id}", response_model=PlaylistImportStatus)
async def playlist_import_status(
    job_id: str,
    user: Annotated[User, Depends(get_current_user)],
    redis: Annotated[Redis, Depends(get_redis)],
) -> PlaylistImportStatus:
    raw = await redis.get(JOB_KEY.format(job_id=job_id))
    if raw is None:
        raise NotFoundError("Импорт не найден")
    data = json.loads(raw)
    if data.get("user_id") != str(user.id) and user.role != "admin":
        raise ForbiddenError("Forbidden")
    return PlaylistImportStatus(
        job_id=job_id,
        status=str(data.get("status") or "queued"),
        source=str(data.get("source") or ""),
        title=str(data.get("title") or ""),
        total=int(data.get("total") or 0),
        done=int(data.get("done") or 0),
        added=int(data.get("added") or 0),
        failed=int(data.get("failed") or 0),
        skipped=int(data.get("skipped") or 0),
        current=data.get("current"),
        error=data.get("error"),
    )
