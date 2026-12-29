from datetime import datetime
from uuid import UUID

from sqlalchemy import delete, select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.like import Like
from app.models.track import Track


class LikeRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def add_if_absent(self, user_id: UUID, track_id: UUID) -> bool:
        stmt = (
            insert(Like)
            .values(user_id=user_id, track_id=track_id)
            .on_conflict_do_nothing(index_elements=["user_id", "track_id"])
            .returning(Like.track_id)
        )
        result = await self._session.execute(stmt)
        return result.scalar_one_or_none() is not None

    async def remove(self, user_id: UUID, track_id: UUID) -> bool:
        result = await self._session.execute(
            delete(Like).where(Like.user_id == user_id, Like.track_id == track_id).returning(Like.track_id)
        )
        return result.scalar_one_or_none() is not None

    async def list_liked_track_ids(
        self, user_id: UUID, limit: int, cursor_created: datetime | None, cursor_id: UUID | None
    ) -> list[tuple[UUID, datetime]]:
        stmt = (
            select(Like.track_id, Like.created_at)
            .join(Track, Track.id == Like.track_id)
            .where(Like.user_id == user_id, Track.status == "approved")
            .order_by(Like.created_at.desc(), Like.track_id.desc())
            .limit(limit)
        )
        if cursor_created is not None and cursor_id is not None:
            stmt = stmt.where(
                (Like.created_at < cursor_created)
                | ((Like.created_at == cursor_created) & (Like.track_id < cursor_id))
            )
        result = await self._session.execute(stmt)
        return [(row[0], row[1]) for row in result.all()]

    async def liked_ids_for_user(self, user_id: UUID, limit: int = 200) -> list[UUID]:
        stmt = (
            select(Like.track_id)
            .where(Like.user_id == user_id)
            .order_by(Like.created_at.desc())
            .limit(limit)
        )
        result = await self._session.execute(stmt)
        return list(result.scalars().all())
