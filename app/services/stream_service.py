from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import presign_key
from app.cache.layered import LayeredCache
from app.core.config import Settings
from app.core.errors import NotFoundError
from app.models.user import User
from app.repositories.track_repo import TrackRepository
from app.storage.protocol import StorageClient


class StreamService:
    def __init__(
        self,
        session: AsyncSession,
        storage: StorageClient,
        cache: LayeredCache,
        settings: Settings,
    ) -> None:
        self._storage = storage
        self._cache = cache
        self._settings = settings
        self._tracks = TrackRepository(session)

    async def resolve_url(self, track_id: UUID, user: User | None) -> str:
        track = await self._tracks.get(track_id)
        if track is None or not track.file_key:
            raise NotFoundError("Track not found")
        if track.status != "approved":
            allowed = user is not None and (user.role == "admin" or user.id == track.uploaded_by)
            if not allowed:
                raise NotFoundError("Track not found")
        cached = await self._cache.get(presign_key(track.file_key))
        if isinstance(cached, str):
            return cached
        url = await self._storage.presign_get(track.file_key, self._settings.r2_presign_ttl_seconds)
        await self._cache.set(presign_key(track.file_key), url, self._settings.r2_presign_cache_seconds)
        return url

    async def open_object(self, track_id: UUID, user: User | None) -> tuple[str, dict[str, str | int]]:
        track = await self._tracks.get(track_id)
        if track is None or not track.file_key:
            raise NotFoundError("Track not found")
        if track.status != "approved":
            allowed = user is not None and (user.role == "admin" or user.id == track.uploaded_by)
            if not allowed:
                raise NotFoundError("Track not found")
        head = await self._storage.head(track.file_key)
        if head is None:
            raise NotFoundError("Track file not found")
        return track.file_key, head

