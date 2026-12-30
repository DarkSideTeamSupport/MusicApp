from uuid import UUID

from sqlalchemy import text
from sqlalchemy.ext.asyncio import AsyncSession


class SearchRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def search_tracks(
        self, query: str, limit: int, genre_id: UUID | None = None
    ) -> list[tuple]:
        genre_join = (
            "JOIN track_genres tg ON tg.track_id = t.id AND tg.genre_id = :genre_id"
            if genre_id is not None
            else ""
        )
        stmt = text(
            f"""
            SELECT t.id, t.title, t.artist_id, a.name, t.album_id, t.duration_sec,
                   t.likes_count, t.plays_count, t.created_at
            FROM tracks t
            JOIN artists a ON a.id = t.artist_id
            {genre_join}
            WHERE t.status = 'approved'
              AND (
                    t.title ILIKE :like
                    OR a.name ILIKE :like
                    OR t.title % :q
                  )
            ORDER BY similarity(t.title, :q) DESC, t.created_at DESC
            LIMIT :limit
            """
        )
        params: dict[str, object] = {"q": query, "like": f"%{query}%", "limit": limit}
        if genre_id is not None:
            params["genre_id"] = genre_id
        result = await self._session.execute(stmt, params)
        return list(result.all())

    async def search_artists(self, query: str, limit: int) -> list[tuple]:
        stmt = text(
            """
            SELECT id, name
            FROM artists
            WHERE name ILIKE :like OR name % :q
            ORDER BY similarity(name, :q) DESC, created_at DESC
            LIMIT :limit
            """
        )
        result = await self._session.execute(
            stmt, {"q": query, "like": f"%{query}%", "limit": limit}
        )
        return list(result.all())

    async def search_albums(self, query: str, limit: int) -> list[tuple]:
        stmt = text(
            """
            SELECT al.id, al.title, al.artist_id, ar.name
            FROM albums al
            JOIN artists ar ON ar.id = al.artist_id
            WHERE al.title ILIKE :like OR al.title % :q
            ORDER BY similarity(al.title, :q) DESC, al.created_at DESC
            LIMIT :limit
            """
        )
        result = await self._session.execute(
            stmt, {"q": query, "like": f"%{query}%", "limit": limit}
        )
        return list(result.all())
