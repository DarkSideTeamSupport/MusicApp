from datetime import datetime
from uuid import UUID

from sqlalchemy import select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.play_history import PlayHistory


class PlayRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def insert_if_absent(self, user_id: UUID, track_id: UUID, play_id: str) -> bool:
        stmt = (
            insert(PlayHistory)
            .values(user_id=user_id, track_id=track_id, play_id=play_id)
            .on_conflict_do_nothing(constraint="uq_play_history_play_id")
            .returning(PlayHistory.id)
        )
        result = await self._session.execute(stmt)
        return result.scalar_one_or_none() is not None

    async def heard_track_ids(self, user_id: UUID) -> list[UUID]:
        stmt = select(PlayHistory.track_id).where(PlayHistory.user_id == user_id).distinct()
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def recent_track_ids(self, user_id: UUID, limit: int = 50) -> list[UUID]:
        stmt = (
            select(PlayHistory.track_id)
            .where(PlayHistory.user_id == user_id)
            .order_by(PlayHistory.played_at.desc())
            .limit(limit)
        )
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def list_history(
        self, user_id: UUID, limit: int, cursor_played: datetime | None, cursor_id: UUID | None
    ) -> list[PlayHistory]:
        stmt = (
            select(PlayHistory)
            .where(PlayHistory.user_id == user_id)
            .order_by(PlayHistory.played_at.desc(), PlayHistory.id.desc())
            .limit(limit)
        )
        if cursor_played is not None and cursor_id is not None:
            stmt = stmt.where(
                (PlayHistory.played_at < cursor_played)
                | ((PlayHistory.played_at == cursor_played) & (PlayHistory.id < cursor_id))
            )
        result = await self._session.execute(stmt)
        return list(result.scalars().all())
