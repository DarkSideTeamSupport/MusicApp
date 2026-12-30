from __future__ import annotations

import asyncio

import httpx
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings
from app.core.errors import ValidationAppError
from app.models.track import Track
from app.models.user import User
from app.repositories.track_repo import TrackRepository
from app.schemas.external_download import (
    ExternalCandidate,
    ExternalDownloadRequest,
    ExternalDownloadResult,
    ProviderError,
)
from app.services.catalog_write import CatalogWriteService
from app.services.genre_tagger import assign_genres
from app.services.sources.licensing import media_block_reason
from app.services.sources.protocol import RemoteTrack, TrackSource
from app.services.sources.registry import external_provider_names, get_external_source
from app.storage.keys import track_object_key
from app.storage.mime import audio_ext, detect_audio_mime
from app.storage.protocol import StorageClient
from app.workers.queue import JobQueue


class ExternalDownloadService:
    def __init__(
        self,
        session: AsyncSession,
        storage: StorageClient,
        settings: Settings,
        queue: JobQueue,
        cache: LayeredCache | None = None,
    ) -> None:
        self._session = session
        self._storage = storage
        self._settings = settings
        self._queue = queue
        self._cache = cache
        self._tracks = TrackRepository(session)
        self._catalog = CatalogWriteService(session)

    async def search(self, query: str, limit: int) -> tuple[list[ExternalCandidate], list[ProviderError]]:
        cleaned = " ".join(query.strip().split())
        if len(cleaned) < 2:
            raise ValidationAppError("Query is too short")
        providers = external_provider_names(self._settings)
        deadline = self._settings.external_download_search_deadline_seconds
        tasks = {
            provider: asyncio.create_task(self._search_provider(provider, cleaned, limit))
            for provider in providers
        }
        _, pending = await asyncio.wait(tasks.values(), timeout=deadline)
        for task in pending:
            task.cancel()
        errors: list[ProviderError] = []
        queues: list[list[RemoteTrack]] = []
        for provider in providers:
            task = tasks[provider]
            if task in pending:
                continue
            remotes, reason = task.result()
            if reason is not None:
                errors.append(ProviderError(provider=provider, reason=reason))
                continue
            if remotes:
                queues.append(list(remotes))
        return _interleave(queues, limit), errors

    async def _search_provider(
        self, provider: str, query: str, limit: int
    ) -> tuple[list[RemoteTrack], str | None]:
        timeout = self._settings.external_download_search_timeout_seconds
        try:
            source = get_external_source(self._settings, provider)
            remotes = await asyncio.wait_for(self._search_queries(source, query, limit), timeout=timeout)
        except Exception as exc:  # noqa: BLE001 - один источник не должен ломать поиск
            return [], _error_reason(exc)
        return remotes, None

    @staticmethod
    async def _search_queries(source: TrackSource, query: str, limit: int) -> list[RemoteTrack]:
        remotes = await source.search(query, limit)
        if remotes or " " not in query:
            return remotes
        words = sorted({word for word in query.split() if len(word) >= 2}, key=len, reverse=True)[:2]
        if not words:
            return []
        attempts = await asyncio.gather(
            *(source.search(word, limit) for word in words), return_exceptions=True
        )
        for attempt in attempts:
            if isinstance(attempt, Exception):
                continue
            if attempt:
                return attempt
        return []

    async def download(self, user: User, payload: ExternalDownloadRequest) -> ExternalDownloadResult:
        provider = payload.provider or external_provider_names(self._settings)[0]
        source = get_external_source(self._settings, provider)
        remote = await source.resolve(payload.remote_id)
        if remote is None or remote.mime_type is None:
            raise ValidationAppError("Track file is not available on external source")
        return await self.download_remote(
            user, provider, remote, title=payload.title, artist=payload.artist
        )

    async def download_remote(
        self,
        user: User,
        provider: str,
        remote: RemoteTrack,
        *,
        title: str | None = None,
        artist: str | None = None,
    ) -> ExternalDownloadResult:
        """Скачивает уже разобранный трек (без повторного resolve) — быстрее для импорта."""
        if remote.mime_type is None:
            raise ValidationAppError("Track file is not available on external source")
        reason = media_block_reason(remote, self._settings)
        if reason is not None:
            raise ValidationAppError("Track is not importable", {"reason": reason})
        source = get_external_source(self._settings, provider)
        title = (title or remote.title)[:200]
        artist = (artist or remote.artist)[:200]
        source_tag = self._source_tag(provider)
        existing = await self._tracks.get_by_external_id(source_tag, remote.remote_id)
        if existing is not None:
            return ExternalDownloadResult(
                id=existing.id,
                status=existing.status,
                title=title,
                artist=artist,
                deduplicated=True,
            )
        duplicate = await self._tracks.find_duplicate(title, artist)
        if duplicate is not None:
            return ExternalDownloadResult(
                id=duplicate[0],
                status=duplicate[1],
                title=title,
                artist=artist,
                deduplicated=True,
            )
        body = await source.download(remote, self._settings.upload_max_track_bytes)
        if not body:
            raise ValidationAppError("Empty file")
        detected = detect_audio_mime(body[:32])
        if detected is None:
            raise ValidationAppError("Invalid media type")
        approved = self._settings.external_download_auto_approve or user.role == "admin"
        track = await self._create_track(
            user, source_tag, remote.remote_id, title, artist, detected, len(body), approved
        )
        try:
            await self._storage.put_bytes(str(track.file_key), body, detected)
            await self._session.commit()
        except IntegrityError:
            await self._session.rollback()
            duplicate = await self._tracks.get_by_external_id(source_tag, remote.remote_id)
            if duplicate is None:
                raise ValidationAppError("Track already imported") from None
            return ExternalDownloadResult(
                id=duplicate.id,
                status=duplicate.status,
                title=title,
                artist=artist,
                deduplicated=True,
            )
        await self._queue.enqueue("extract_track_metadata", str(track.id))
        await self._invalidate_caches()
        return ExternalDownloadResult(id=track.id, status=track.status, title=title, artist=artist)

    async def _create_track(
        self,
        user: User,
        source_tag: str,
        remote_id: str,
        title: str,
        artist: str,
        mime_type: str,
        size_bytes: int,
        approved: bool,
    ) -> Track:
        artist_row = await self._catalog.get_or_create_artist(artist or "Unknown artist")
        track = Track(
            title=title,
            artist_id=artist_row.id,
            album_id=None,
            mime_type=mime_type,
            size_bytes=size_bytes,
            status="approved" if approved else "pending",
            uploaded_by=user.id,
            source=source_tag,
            external_id=remote_id,
        )
        await self._tracks.add(track)
        track.file_key = track_object_key(track.id, audio_ext(mime_type))
        await self._tracks.add_artist_link(track.id, artist_row.id)
        await assign_genres(self._session, self._tracks, track.id, title, artist)
        return track

    async def _invalidate_caches(self) -> None:
        if self._cache is None:
            return
        await self._cache.delete_prefix("v1:search:")
        await self._cache.delete_prefix("v1:reco:")

    @staticmethod
    def _source_tag(provider: str) -> str:
        return f"external:{provider}"[:32]


def _interleave(queues: list[list[RemoteTrack]], limit: int) -> list[ExternalCandidate]:
    """Чередует выдачу источников: 1-й из каждого, потом 2-й из каждого и т.д."""
    items: list[ExternalCandidate] = []
    seen: set[tuple[str, str]] = set()
    position = 0
    while len(items) < limit:
        added = False
        for queue in queues:
            if position >= len(queue):
                continue
            added = True
            remote = queue[position]
            key = (remote.provider, remote.remote_id)
            if key in seen:
                continue
            seen.add(key)
            items.append(
                ExternalCandidate(
                    provider=remote.provider,
                    remote_id=remote.remote_id,
                    title=remote.title,
                    artist=remote.artist,
                    duration_sec=remote.duration_sec,
                    album=remote.album,
                )
            )
            if len(items) >= limit:
                break
        if not added:
            break
        position += 1
    return items


def _error_reason(exc: Exception) -> str:
    if isinstance(exc, (TimeoutError, asyncio.TimeoutError)):
        return "timeout"
    if isinstance(exc, ValidationAppError):
        status = exc.details.get("status")
        if status in {401, 403, 451}:
            return "blocked"
        return "unavailable"
    if isinstance(exc, httpx.HTTPError):
        return "network"
    return "error"
