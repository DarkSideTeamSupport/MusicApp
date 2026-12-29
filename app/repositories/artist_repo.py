from datetime import datetime
from uuid import UUID

from sqlalchemy import delete, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.artist import Artist


class ArtistRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def get(self, artist_id: UUID) -> Artist | None:
        return await self._session.get(Artist, artist_id)

    async def get_by_name(self, name: str) -> Artist | None:
        result = await self._session.execute(select(Artist).where(Artist.name == name).limit(1))
        return result.scalar_one_or_none()

    async def get_many(self, artist_ids: list[UUID]) -> list[Artist]:
        if not artist_ids:
            return []
        result = await self._session.execute(select(Artist).where(Artist.id.in_(artist_ids)))
        return list(result.scalars().all())

    async def add(self, artist: Artist) -> Artist:
        self._session.add(artist)
        await self._session.flush()
        return artist

    async def delete(self, artist_id: UUID) -> None:
        await self._session.execute(delete(Artist).where(Artist.id == artist_id))

    async def list_page(
        self, limit: int, cursor_created: datetime | None, cursor_id: UUID | None
    ) -> list[Artist]:
        stmt = select(Artist).order_by(Artist.created_at.desc(), Artist.id.desc()).limit(limit)
        if cursor_created is not None and cursor_id is not None:
            stmt = stmt.where(
                (Artist.created_at < cursor_created)
                | ((Artist.created_at == cursor_created) & (Artist.id < cursor_id))
            )
        result = await self._session.execute(stmt)
        return list(result.scalars().all())
