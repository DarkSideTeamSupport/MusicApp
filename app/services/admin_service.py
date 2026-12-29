from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import genres_key, track_key
from app.cache.layered import LayeredCache
from app.core.errors import NotFoundError
from app.core.pagination import clamp_limit, cursor_datetime, cursor_uuid, decode_cursor, encode_cursor
from app.models.album import Album
from app.models.artist import Artist
from app.models.genre import Genre
from app.repositories.album_repo import AlbumRepository
from app.repositories.artist_repo import ArtistRepository
from app.repositories.genre_repo import GenreRepository
from app.repositories.track_list_repo import TrackListRepository
from app.repositories.track_repo import TrackRepository
from app.repositories.user_repo import UserRepository
from app.schemas.admin import AlbumWriteRequest, ArtistWriteRequest, GenreWriteRequest
from app.schemas.auth_response import UserResponse
from app.schemas.common import CursorPage
from app.schemas.track_list import TrackListItem
from app.services.mappers import track_item_from_row


class AdminService:
    def __init__(self, session: AsyncSession, cache: LayeredCache) -> None:
        self._session = session
        self._cache = cache
        self._tracks = TrackRepository(session)
        self._lists = TrackListRepository(session)
        self._artists = ArtistRepository(session)
        self._albums = AlbumRepository(session)
        self._genres = GenreRepository(session)
        self._users = UserRepository(session)

    async def pending_tracks(self, cursor: str | None, limit: int) -> CursorPage[TrackListItem]:
        limit = clamp_limit(limit)
        decoded = decode_cursor(cursor)
        created = cursor_datetime(decoded) if decoded else None
        ident = cursor_uuid(decoded) if decoded else None
        rows = await self._lists.list_pending(limit + 1, created, ident)
        page = rows[:limit]
        next_cursor = None
        if len(rows) > limit:
            last = page[-1]
            next_cursor = encode_cursor({"t": last[8].isoformat(), "id": str(last[0])})
        return CursorPage(items=[track_item_from_row(row) for row in page], next_cursor=next_cursor)

    async def set_track_status(self, track_id: UUID, status: str, reason: str | None) -> None:
        track = await self._tracks.get(track_id)
        if track is None:
            raise NotFoundError("Track not found")
        await self._tracks.set_status(track_id, status, reason)
        await self._session.commit()
        await self._cache.delete(track_key(str(track_id)))
        await self._cache.delete_prefix("v1:search:")
        await self._cache.delete_prefix("v1:reco:")

    async def create_artist(self, payload: ArtistWriteRequest) -> Artist:
        artist = await self._artists.add(Artist(name=payload.name, bio=payload.bio))
        await self._session.commit()
        return artist

    async def create_album(self, payload: AlbumWriteRequest) -> Album:
        album = await self._albums.add(
            Album(title=payload.title, artist_id=payload.artist_id, release_date=payload.release_date)
        )
        await self._session.commit()
        return album

    async def create_genre(self, payload: GenreWriteRequest) -> Genre:
        genre = await self._genres.add(Genre(name=payload.name, slug=payload.slug))
        await self._session.commit()
        await self._cache.delete(genres_key())
        return genre

    async def list_users(self, cursor: str | None, limit: int) -> CursorPage[UserResponse]:
        limit = clamp_limit(limit)
        decoded = decode_cursor(cursor)
        created = cursor_datetime(decoded) if decoded else None
        ident = cursor_uuid(decoded) if decoded else None
        rows = await self._users.list_users(limit + 1, created, ident)
        page = rows[:limit]
        next_cursor = None
        if len(rows) > limit:
            last = page[-1]
            next_cursor = encode_cursor({"t": last.created_at.isoformat(), "id": str(last.id)})
        return CursorPage(items=[UserResponse.model_validate(row) for row in page], next_cursor=next_cursor)

    async def set_role(self, user_id: UUID, role: str) -> None:
        user = await self._users.get_by_id(user_id)
        if user is None:
            raise NotFoundError("User not found")
        await self._users.set_role(user_id, role)
        await self._session.commit()
