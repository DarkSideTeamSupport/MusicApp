from uuid import UUID

from sqlalchemy import delete, func, select, update
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.playlist import PlaylistTrack


class PlaylistTrackRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def next_position(self, playlist_id: UUID) -> int:
        result = await self._session.execute(
            select(func.coalesce(func.max(PlaylistTrack.position), 0)).where(
                PlaylistTrack.playlist_id == playlist_id
            )
        )
        return int(result.scalar_one()) + 1

    async def add_if_absent(self, playlist_id: UUID, track_id: UUID, position: int) -> bool:
        stmt = (
            insert(PlaylistTrack)
            .values(playlist_id=playlist_id, track_id=track_id, position=position)
            .on_conflict_do_nothing(index_elements=["playlist_id", "track_id"])
            .returning(PlaylistTrack.track_id)
        )
        result = await self._session.execute(stmt)
        return result.scalar_one_or_none() is not None

    async def remove(self, playlist_id: UUID, track_id: UUID) -> bool:
        result = await self._session.execute(
            delete(PlaylistTrack)
            .where(PlaylistTrack.playlist_id == playlist_id, PlaylistTrack.track_id == track_id)
            .returning(PlaylistTrack.track_id)
        )
        return result.scalar_one_or_none() is not None

    async def list_track_ids(self, playlist_id: UUID) -> list[UUID]:
        stmt = (
            select(PlaylistTrack.track_id)
            .where(PlaylistTrack.playlist_id == playlist_id)
            .order_by(PlaylistTrack.position.asc())
        )
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def set_position(self, playlist_id: UUID, track_id: UUID, position: int) -> None:
        await self._session.execute(
            update(PlaylistTrack)
            .where(PlaylistTrack.playlist_id == playlist_id, PlaylistTrack.track_id == track_id)
            .values(position=position)
        )
