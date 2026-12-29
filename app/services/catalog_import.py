from __future__ import annotations

from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.errors import NotFoundError, ValidationAppError
from app.models.genre import Genre
from app.models.track import Track
from app.models.user import User
from app.repositories.genre_repo import GenreRepository
from app.repositories.track_repo import TrackRepository
from app.schemas.import_request import ImportCandidate, ImportResult, ImportTrackRequest
from app.services.catalog_write import CatalogWriteService
from app.services.sources.licensing import (
    import_block_reason,
    license_block_reason,
    media_block_reason,
)
from app.services.sources.protocol import RemoteTrack
from app.services.sources.registry import get_source
from app.storage.keys import track_object_key
from app.storage.mime import audio_ext, detect_audio_mime
from app.storage.protocol import StorageClient
from app.workers.queue import JobQueue


class CatalogImportService:
    def __init__(
        self,
        session: AsyncSession,
        storage: StorageClient,
        settings: Settings,
        queue: JobQueue,
    ) -> None:
        self._session = session
        self._storage = storage
        self._settings = settings
        self._queue = queue
        self._tracks = TrackRepository(session)
        self._genres = GenreRepository(session)
        self._catalog = CatalogWriteService(session)

    async def search(self, provider: str, query: str, limit: int) -> list[ImportCandidate]:
        source = get_source(self._settings, provider)
        capped = max(1, min(limit, self._settings.import_max_tracks_per_request))
        remotes = await source.search(query, capped)
        return [self._candidate(remote) for remote in remotes]

    async def import_track(self, admin: User, payload: ImportTrackRequest) -> ImportResult:
        source = get_source(self._settings, payload.provider)
        remote = await source.resolve(payload.remote_id)
        if remote is None:
            raise NotFoundError("Remote track not found")
        reason = import_block_reason(remote, self._settings)
        if reason is not None:
            raise ValidationAppError("Track is not importable", {"reason": reason})
        genres = await self._genres.get_many(payload.genre_ids)
        if len(genres) != len(set(payload.genre_ids)):
            raise ValidationAppError("Unknown genre")
        source_tag = self._source_tag(source.name)
        existing = await self._tracks.get_by_external_id(source_tag, remote.remote_id)
        if existing is not None:
            return ImportResult(id=existing.id, status=existing.status, deduplicated=True)
        body = await source.download(remote, self._settings.upload_max_track_bytes)
        if not body:
            raise ValidationAppError("Empty file")
        detected = detect_audio_mime(body[:32])
        if detected is None:
            raise ValidationAppError("Invalid media type")
        track = await self._create_track(admin, remote, source_tag, detected, body, genres)
        try:
            await self._storage.put_bytes(str(track.file_key), body, detected)
            await self._session.commit()
        except IntegrityError:
            await self._session.rollback()
            duplicate = await self._tracks.get_by_external_id(source_tag, remote.remote_id)
            if duplicate is None:
                raise ValidationAppError("Track already imported") from None
            return ImportResult(id=duplicate.id, status=duplicate.status, deduplicated=True)
        await self._queue.enqueue("extract_track_metadata", str(track.id))
        return ImportResult(id=track.id, status=track.status)

    async def _create_track(
        self,
        admin: User,
        remote: RemoteTrack,
        source_tag: str,
        mime_type: str,
        body: bytes,
        genres: list[Genre],
    ) -> Track:
        artist = await self._catalog.get_or_create_artist(remote.artist or "Unknown artist")
        track = Track(
            title=remote.title,
            artist_id=artist.id,
            album_id=None,
            mime_type=mime_type,
            size_bytes=len(body),
            duration_sec=remote.duration_sec,
            status="pending",
            uploaded_by=admin.id,
            source=source_tag,
            external_id=remote.remote_id,
        )
        await self._tracks.add(track)
        track.file_key = track_object_key(track.id, audio_ext(mime_type))
        await self._tracks.add_artist_link(track.id, artist.id)
        for genre in genres:
            await self._tracks.add_genre(track.id, genre.id)
        return track

    def _candidate(self, remote: RemoteTrack) -> ImportCandidate:
        reason = license_block_reason(remote.license_url)
        if reason is None and remote.mime_type is not None:
            reason = media_block_reason(remote, self._settings)
        return ImportCandidate(
            provider=remote.provider,
            remote_id=remote.remote_id,
            title=remote.title,
            artist=remote.artist,
            source_url=remote.source_url,
            license_url=remote.license_url,
            mime_type=remote.mime_type,
            size_bytes=remote.size_bytes,
            duration_sec=remote.duration_sec,
            importable=reason is None,
            block_reason=reason,
        )

    @staticmethod
    def _source_tag(provider: str) -> str:
        return f"import:{provider}"[:32]
