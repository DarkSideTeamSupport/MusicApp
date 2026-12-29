from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import reco_key, track_key
from app.cache.layered import LayeredCache
from app.core.errors import NotFoundError
from app.core.pagination import clamp_limit, cursor_datetime, cursor_uuid, decode_cursor, encode_cursor
from app.models.user import User
from app.repositories.like_repo import LikeRepository
from app.repositories.track_list_repo import TrackListRepository
from app.repositories.track_repo import TrackRepository
from app.schemas.common import CursorPage
from app.schemas.like import LikeResponse
from app.schemas.track_list import TrackListItem
from app.services.mappers import track_item_from_row


class LikeService:
    def __init__(self, session: AsyncSession, cache: LayeredCache) -> None:
        self._session = session
        self._cache = cache
        self._likes = LikeRepository(session)
        self._tracks = TrackRepository(session)
        self._lists = TrackListRepository(session)

    async def like(self, user: User, track_id: UUID) -> LikeResponse:
        track = await self._tracks.get(track_id)
        if track is None or track.status != "approved":
            raise NotFoundError("Track not found")
        inserted = await self._likes.add_if_absent(user.id, track_id)
        likes_count = track.likes_count
        if inserted:
            likes_count = await self._tracks.increment_likes(track_id, 1)
        await self._session.commit()
        await self._invalidate(user.id, track_id)
        return LikeResponse(liked=True, likes_count=likes_count)

    async def unlike(self, user: User, track_id: UUID) -> LikeResponse:
        track = await self._tracks.get(track_id)
        if track is None:
            raise NotFoundError("Track not found")
        removed = await self._likes.remove(user.id, track_id)
        likes_count = track.likes_count
        if removed:
            likes_count = await self._tracks.increment_likes(track_id, -1)
        await self._session.commit()
        await self._invalidate(user.id, track_id)
        return LikeResponse(liked=False, likes_count=max(likes_count, 0))

    async def list_likes(self, user: User, cursor: str | None, limit: int) -> CursorPage[TrackListItem]:
        limit = clamp_limit(limit)
        decoded = decode_cursor(cursor)
        created = cursor_datetime(decoded) if decoded else None
        ident = cursor_uuid(decoded) if decoded else None
        pairs = await self._likes.list_liked_track_ids(user.id, limit + 1, created, ident)
        page = pairs[:limit]
        rows = await self._lists.list_by_ids([track_id for track_id, _ in page])
        next_cursor = None
        if len(pairs) > limit:
            last_id, last_created = page[-1]
            next_cursor = encode_cursor({"t": last_created.isoformat(), "id": str(last_id)})
        return CursorPage(items=[track_item_from_row(row) for row in rows], next_cursor=next_cursor)

    async def _invalidate(self, user_id: UUID, track_id: UUID) -> None:
        await self._cache.delete(track_key(str(track_id)))
        await self._cache.delete_prefix(f"v1:reco:{user_id}:")
