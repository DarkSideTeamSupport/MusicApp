from uuid import UUID

from sqlalchemy import delete, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.genre import Genre
from app.models.track import TrackGenre


class GenreRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def list_all(self) -> list[Genre]:
        result = await self._session.execute(select(Genre).order_by(Genre.name.asc()))
        return list(result.scalars().all())

    async def get(self, genre_id: UUID) -> Genre | None:
        return await self._session.get(Genre, genre_id)

    async def get_many(self, genre_ids: list[UUID]) -> list[Genre]:
        if not genre_ids:
            return []
        result = await self._session.execute(select(Genre).where(Genre.id.in_(genre_ids)))
        return list(result.scalars().all())

    async def add(self, genre: Genre) -> Genre:
        self._session.add(genre)
        await self._session.flush()
        return genre

    async def delete(self, genre_id: UUID) -> None:
        await self._session.execute(delete(Genre).where(Genre.id == genre_id))

    async def list_for_tracks(self, track_ids: list[UUID]) -> list[tuple[UUID, Genre]]:
        if not track_ids:
            return []
        stmt = (
            select(TrackGenre.track_id, Genre)
            .join(Genre, Genre.id == TrackGenre.genre_id)
            .where(TrackGenre.track_id.in_(track_ids))
        )
        result = await self._session.execute(stmt)
        return [(row[0], row[1]) for row in result.all()]
