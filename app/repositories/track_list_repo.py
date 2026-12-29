from datetime import datetime
from uuid import UUID

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.artist import Artist
from app.models.track import Track


class TrackListRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    def _base(self):
        return (
            select(
                Track.id,
                Track.title,
                Track.artist_id,
                Artist.name,
                Track.album_id,
                Track.duration_sec,
                Track.likes_count,
                Track.plays_count,
                Track.created_at,
            )
            .join(Artist, Artist.id == Track.artist_id)
        )

    async def list_approved(
        self, limit: int, cursor_created: datetime | None, cursor_id: UUID | None
    ) -> list[tuple]:
        stmt = (
            self._base()
            .where(Track.status == "approved")
            .order_by(Track.created_at.desc(), Track.id.desc())
            .limit(limit)
        )
        if cursor_created is not None and cursor_id is not None:
            stmt = stmt.where(
                (Track.created_at < cursor_created)
                | ((Track.created_at == cursor_created) & (Track.id < cursor_id))
            )
        result = await self._session.execute(stmt)
        return list(result.all())

    async def list_pending(
        self, limit: int, cursor_created: datetime | None, cursor_id: UUID | None
    ) -> list[tuple]:
        stmt = (
            self._base()
            .where(Track.status == "pending")
            .order_by(Track.created_at.desc(), Track.id.desc())
            .limit(limit)
        )
        if cursor_created is not None and cursor_id is not None:
            stmt = stmt.where(
                (Track.created_at < cursor_created)
                | ((Track.created_at == cursor_created) & (Track.id < cursor_id))
            )
        result = await self._session.execute(stmt)
        return list(result.all())

    async def list_by_ids(self, track_ids: list[UUID]) -> list[tuple]:
        if not track_ids:
            return []
        stmt = self._base().where(Track.id.in_(track_ids), Track.status == "approved")
        result = await self._session.execute(stmt)
        rows = {row[0]: row for row in result.all()}
        return [rows[track_id] for track_id in track_ids if track_id in rows]
