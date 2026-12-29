from datetime import datetime
from uuid import UUID

from sqlalchemy import delete, select, update
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.playlist import Playlist


class PlaylistRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def get(self, playlist_id: UUID) -> Playlist | None:
        return await self._session.get(Playlist, playlist_id)

    async def add(self, playlist: Playlist) -> Playlist:
        self._session.add(playlist)
        await self._session.flush()
        return playlist

    async def delete(self, playlist_id: UUID) -> None:
        await self._session.execute(delete(Playlist).where(Playlist.id == playlist_id))

    async def list_owned(
        self, owner_id: UUID, limit: int, cursor_created: datetime | None, cursor_id: UUID | None
    ) -> list[Playlist]:
        stmt = (
            select(Playlist)
            .where(Playlist.owner_id == owner_id)
            .order_by(Playlist.created_at.desc(), Playlist.id.desc())
            .limit(limit)
        )
        if cursor_created is not None and cursor_id is not None:
            stmt = stmt.where(
                (Playlist.created_at < cursor_created)
                | ((Playlist.created_at == cursor_created) & (Playlist.id < cursor_id))
            )
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def touch(self, playlist_id: UUID) -> None:
        await self._session.execute(
            update(Playlist).where(Playlist.id == playlist_id).values(updated_at=datetime.now(UTC))
        )

