from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import playlist_key
from app.cache.layered import LayeredCache
from app.core.errors import ForbiddenError, NotFoundError
from app.core.pagination import clamp_limit, cursor_datetime, cursor_uuid, decode_cursor, encode_cursor
from app.models.playlist import Playlist
from app.models.user import User
from app.repositories.playlist_repo import PlaylistRepository
from app.repositories.playlist_track_repo import PlaylistTrackRepository
from app.repositories.track_list_repo import TrackListRepository
from app.schemas.common import CursorPage
from app.schemas.playlist import (
    PlaylistCreateRequest,
    PlaylistDetail,
    PlaylistListItem,
    PlaylistUpdateRequest,
)
from app.services.mappers import track_item_from_row


class PlaylistService:
    def __init__(self, session: AsyncSession, cache: LayeredCache) -> None:
        self._session = session
        self._cache = cache
        self._playlists = PlaylistRepository(session)
        self._items = PlaylistTrackRepository(session)
        self._lists = TrackListRepository(session)

    async def create(self, user: User, payload: PlaylistCreateRequest) -> PlaylistDetail:
        playlist = Playlist(
            owner_id=user.id,
            title=payload.title,
            description=payload.description,
            is_public=payload.is_public,
        )
        await self._playlists.add(playlist)
        await self._session.commit()
        await self._session.refresh(playlist)
        return PlaylistDetail.model_validate(playlist)

    async def list_mine(self, user: User, cursor: str | None, limit: int) -> CursorPage[PlaylistListItem]:
        limit = clamp_limit(limit)
        decoded = decode_cursor(cursor)
        created = cursor_datetime(decoded) if decoded else None
        ident = cursor_uuid(decoded) if decoded else None
        rows = await self._playlists.list_owned(user.id, limit + 1, created, ident)
        page = rows[:limit]
        next_cursor = None
        if len(rows) > limit:
            last = page[-1]
            next_cursor = encode_cursor({"t": last.created_at.isoformat(), "id": str(last.id)})
        return CursorPage(items=[PlaylistListItem.model_validate(row) for row in page], next_cursor=next_cursor)

    async def get(self, playlist_id: UUID, user: User | None) -> PlaylistDetail:
        playlist = await self._require_visible(playlist_id, user)
        track_ids = await self._items.list_track_ids(playlist_id)
        rows = await self._lists.list_by_ids(track_ids)
        detail = PlaylistDetail.model_validate(playlist)
        detail.tracks = [track_item_from_row(row) for row in rows]
        return detail

    async def update(self, user: User, playlist_id: UUID, payload: PlaylistUpdateRequest) -> PlaylistDetail:
        playlist = await self._require_owner(playlist_id, user)
        if payload.title is not None:
            playlist.title = payload.title
        if payload.description is not None:
            playlist.description = payload.description
        if payload.is_public is not None:
            playlist.is_public = payload.is_public
        await self._session.commit()
        await self._cache.delete(playlist_key(str(playlist_id)))
        return await self.get(playlist_id, user)

    async def delete(self, user: User, playlist_id: UUID) -> None:
        await self._require_owner(playlist_id, user)
        await self._playlists.delete(playlist_id)
        await self._session.commit()
        await self._cache.delete(playlist_key(str(playlist_id)))

    async def _require_visible(self, playlist_id: UUID, user: User | None) -> Playlist:
        playlist = await self._playlists.get(playlist_id)
        if playlist is None:
            raise NotFoundError("Playlist not found")
        if playlist.is_public:
            return playlist
        if user is None or (user.id != playlist.owner_id and user.role != "admin"):
            raise ForbiddenError("Playlist is private")
        return playlist

    async def _require_owner(self, playlist_id: UUID, user: User) -> Playlist:
        playlist = await self._playlists.get(playlist_id)
        if playlist is None:
            raise NotFoundError("Playlist not found")
        if playlist.owner_id != user.id and user.role != "admin":
            raise ForbiddenError("Playlist is private")
        return playlist
