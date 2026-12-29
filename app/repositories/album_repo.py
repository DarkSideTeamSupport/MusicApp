from datetime import datetime
from uuid import UUID

from sqlalchemy import delete, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.album import Album
from app.models.artist import Artist


class AlbumRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def get(self, album_id: UUID) -> Album | None:
        return await self._session.get(Album, album_id)

    async def get_by_title_artist(self, title: str, artist_id: UUID) -> Album | None:
        result = await self._session.execute(
            select(Album).where(Album.title == title, Album.artist_id == artist_id).limit(1)
        )
        return result.scalar_one_or_none()

    async def add(self, album: Album) -> Album:
        self._session.add(album)
        await self._session.flush()
        return album

    async def delete(self, album_id: UUID) -> None:
        await self._session.execute(delete(Album).where(Album.id == album_id))

    async def list_page(
        self, limit: int, cursor_created: datetime | None, cursor_id: UUID | None
    ) -> list[tuple[Album, str]]:
        stmt = (
            select(Album, Artist.name)
            .join(Artist, Artist.id == Album.artist_id)
            .order_by(Album.created_at.desc(), Album.id.desc())
            .limit(limit)
        )
        if cursor_created is not None and cursor_id is not None:
            stmt = stmt.where(
                (Album.created_at < cursor_created)
                | ((Album.created_at == cursor_created) & (Album.id < cursor_id))
            )
        result = await self._session.execute(stmt)
        return [(row[0], row[1]) for row in result.all()]
