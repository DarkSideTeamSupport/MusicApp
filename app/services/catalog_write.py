from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.models.album import Album
from app.models.artist import Artist
from app.repositories.album_repo import AlbumRepository
from app.repositories.artist_repo import ArtistRepository


class CatalogWriteService:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session
        self._artists = ArtistRepository(session)
        self._albums = AlbumRepository(session)

    async def get_or_create_artist(self, name: str) -> Artist:
        existing = await self._artists.get_by_name(name)
        if existing is not None:
            return existing
        artist = Artist(name=name)
        return await self._artists.add(artist)

    async def get_or_create_album(self, title: str, artist_id: UUID) -> Album:
        existing = await self._albums.get_by_title_artist(title, artist_id)
        if existing is not None:
            return existing
        album = Album(title=title, artist_id=artist_id)
        return await self._albums.add(album)
