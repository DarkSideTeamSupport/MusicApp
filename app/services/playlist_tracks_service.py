from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import playlist_key
from app.cache.layered import LayeredCache
from app.core.errors import NotFoundError, ValidationAppError
from app.models.user import User
from app.repositories.playlist_track_repo import PlaylistTrackRepository
from app.repositories.track_repo import TrackRepository
from app.schemas.playlist import PlaylistDetail
from app.services.playlist_service import PlaylistService


class PlaylistTracksService:
    def __init__(self, session: AsyncSession, cache: LayeredCache, playlists: PlaylistService) -> None:
        self._session = session
        self._cache = cache
        self._playlists = playlists
        self._items = PlaylistTrackRepository(session)
        self._tracks = TrackRepository(session)

    async def add(self, user: User, playlist_id: UUID, track_id: UUID) -> PlaylistDetail:
        await self._playlists._require_owner(playlist_id, user)
        track = await self._tracks.get(track_id)
        if track is None or track.status != "approved":
            raise NotFoundError("Track not found")
        position = await self._items.next_position(playlist_id)
        await self._items.add_if_absent(playlist_id, track_id, position)
        await self._session.commit()
        await self._cache.delete(playlist_key(str(playlist_id)))
        return await self._playlists.get(playlist_id, user)

    async def remove(self, user: User, playlist_id: UUID, track_id: UUID) -> PlaylistDetail:
        await self._playlists._require_owner(playlist_id, user)
        await self._items.remove(playlist_id, track_id)
        await self._session.commit()
        await self._cache.delete(playlist_key(str(playlist_id)))
        return await self._playlists.get(playlist_id, user)

    async def reorder(self, user: User, playlist_id: UUID, track_ids: list[UUID]) -> PlaylistDetail:
        await self._playlists._require_owner(playlist_id, user)
        current = await self._items.list_track_ids(playlist_id)
        if set(current) != set(track_ids) or len(current) != len(track_ids):
            raise ValidationAppError("Reorder list must contain the same tracks")
        for index, track_id in enumerate(track_ids, start=1):
            await self._items.set_position(playlist_id, track_id, index)
        await self._session.commit()
        await self._cache.delete(playlist_key(str(playlist_id)))
        return await self._playlists.get(playlist_id, user)
