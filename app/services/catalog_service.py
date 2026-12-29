from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import album_key, artist_key, genres_key
from app.cache.layered import LayeredCache
from app.core.config import Settings
from app.core.errors import NotFoundError
from app.core.pagination import clamp_limit, cursor_datetime, cursor_uuid, decode_cursor, encode_cursor
from app.repositories.album_repo import AlbumRepository
from app.repositories.artist_repo import ArtistRepository
from app.repositories.genre_repo import GenreRepository
from app.schemas.common import CursorPage
from app.schemas.track_detail import AlbumDetail, ArtistDetail
from app.schemas.track_list import AlbumListItem, ArtistListItem, GenreItem


class CatalogService:
    def __init__(self, session: AsyncSession, cache: LayeredCache, settings: Settings) -> None:
        self._session = session
        self._cache = cache
        self._settings = settings
        self._artists = ArtistRepository(session)
        self._albums = AlbumRepository(session)
        self._genres = GenreRepository(session)

    async def list_genres(self) -> list[GenreItem]:
        cached = await self._cache.get(genres_key())
        if cached is not None:
            return [GenreItem.model_validate(item) for item in cached]
        rows = await self._genres.list_all()
        items = [GenreItem.model_validate(row) for row in rows]
        await self._cache.set(
            genres_key(),
            [item.model_dump(mode="json") for item in items],
            self._settings.cache_genre_ttl,
        )
        return items

    async def list_artists(self, cursor: str | None, limit: int) -> CursorPage[ArtistListItem]:
        limit = clamp_limit(limit)
        decoded = decode_cursor(cursor)
        created = cursor_datetime(decoded) if decoded else None
        ident = cursor_uuid(decoded) if decoded else None
        rows = await self._artists.list_page(limit + 1, created, ident)
        page = rows[:limit]
        next_cursor = None
        if len(rows) > limit:
            last = page[-1]
            next_cursor = encode_cursor({"t": last.created_at.isoformat(), "id": str(last.id)})
        return CursorPage(items=[ArtistListItem.model_validate(row) for row in page], next_cursor=next_cursor)

    async def get_artist(self, artist_id: UUID) -> ArtistDetail:
        cached = await self._cache.get(artist_key(str(artist_id)))
        if cached is not None:
            return ArtistDetail.model_validate(cached)
        artist = await self._artists.get(artist_id)
        if artist is None:
            raise NotFoundError("Artist not found")
        detail = ArtistDetail.model_validate(artist)
        await self._cache.set(artist_key(str(artist_id)), detail.model_dump(mode="json"), self._settings.cache_detail_ttl)
        return detail

    async def list_albums(self, cursor: str | None, limit: int) -> CursorPage[AlbumListItem]:
        limit = clamp_limit(limit)
        decoded = decode_cursor(cursor)
        created = cursor_datetime(decoded) if decoded else None
        ident = cursor_uuid(decoded) if decoded else None
        rows = await self._albums.list_page(limit + 1, created, ident)
        page = rows[:limit]
        next_cursor = None
        if len(rows) > limit:
            last = page[-1][0]
            next_cursor = encode_cursor({"t": last.created_at.isoformat(), "id": str(last.id)})
        items = [
            AlbumListItem(id=album.id, title=album.title, artist_id=album.artist_id, artist_name=name)
            for album, name in page
        ]
        return CursorPage(items=items, next_cursor=next_cursor)

    async def get_album(self, album_id: UUID) -> AlbumDetail:
        cached = await self._cache.get(album_key(str(album_id)))
        if cached is not None:
            return AlbumDetail.model_validate(cached)
        album = await self._albums.get(album_id)
        if album is None:
            raise NotFoundError("Album not found")
        artist = await self._artists.get(album.artist_id)
        detail = AlbumDetail(
            id=album.id,
            title=album.title,
            artist_id=album.artist_id,
            artist_name=artist.name if artist else "",
            release_date=album.release_date,
            created_at=album.created_at,
        )
        await self._cache.set(album_key(str(album_id)), detail.model_dump(mode="json"), self._settings.cache_detail_ttl)
        return detail
