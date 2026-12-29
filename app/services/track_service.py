from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import track_key
from app.cache.layered import LayeredCache
from app.core.config import Settings
from app.core.errors import ForbiddenError, NotFoundError
from app.core.pagination import clamp_limit, cursor_datetime, cursor_uuid, decode_cursor, encode_cursor
from app.models.user import User
from app.repositories.genre_repo import GenreRepository
from app.repositories.track_list_repo import TrackListRepository
from app.repositories.track_repo import TrackRepository
from app.schemas.common import CursorPage
from app.schemas.track_detail import TrackDetail
from app.schemas.track_list import GenreItem, TrackListItem
from app.services.mappers import track_item_from_row


class TrackService:
    def __init__(self, session: AsyncSession, cache: LayeredCache, settings: Settings) -> None:
        self._cache = cache
        self._settings = settings
        self._tracks = TrackRepository(session)
        self._lists = TrackListRepository(session)
        self._genres = GenreRepository(session)

    async def list_tracks(self, cursor: str | None, limit: int) -> CursorPage[TrackListItem]:
        limit = clamp_limit(limit)
        decoded = decode_cursor(cursor)
        created = cursor_datetime(decoded) if decoded else None
        ident = cursor_uuid(decoded) if decoded else None
        rows = await self._lists.list_approved(limit + 1, created, ident)
        page = rows[:limit]
        next_cursor = None
        if len(rows) > limit:
            last = page[-1]
            next_cursor = encode_cursor({"t": last[8].isoformat(), "id": str(last[0])})
        return CursorPage(items=[track_item_from_row(row) for row in page], next_cursor=next_cursor)

    async def get_track(self, track_id: UUID, user: User | None) -> TrackDetail:
        cached = await self._cache.get(track_key(str(track_id)))
        if cached is not None:
            detail = TrackDetail.model_validate(cached)
            self._ensure_visible(detail.status, detail.id, user, uploaded_by=None)
            if detail.status == "approved" or (user and user.role == "admin"):
                return detail
        row = await self._tracks.get_detail_row(track_id)
        if row is None:
            raise NotFoundError("Track not found")
        track, artist_name, album_title = row
        self._ensure_visible(track.status, track.id, user, track.uploaded_by)
        genre_rows = await self._genres.list_for_tracks([track.id])
        detail = TrackDetail(
            id=track.id,
            title=track.title,
            artist_id=track.artist_id,
            artist_name=artist_name,
            album_id=track.album_id,
            album_title=album_title,
            duration_sec=track.duration_sec,
            mime_type=track.mime_type,
            bitrate=track.bitrate,
            status=track.status,
            likes_count=track.likes_count,
            plays_count=track.plays_count,
            source=track.source,
            genres=[GenreItem.model_validate(genre) for _, genre in genre_rows],
            created_at=track.created_at,
        )
        if track.status == "approved":
            await self._cache.set(
                track_key(str(track_id)),
                detail.model_dump(mode="json"),
                self._settings.cache_detail_ttl,
            )
        return detail

    def _ensure_visible(
        self, status: str, track_id: UUID, user: User | None, uploaded_by: UUID | None
    ) -> None:
        if status == "approved":
            return
        if user is None:
            raise NotFoundError("Track not found")
        if user.role == "admin":
            return
        if uploaded_by is not None and uploaded_by == user.id:
            return
        raise ForbiddenError("Track is not available")
