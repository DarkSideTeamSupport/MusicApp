from uuid import UUID

from sqlalchemy import delete, select, text
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.colike import TrackColike
from app.models.track import Track, TrackGenre


class RecoRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def genre_ids_for_tracks(self, track_ids: list[UUID]) -> list[UUID]:
        if not track_ids:
            return []
        result = await self._session.execute(
            select(TrackGenre.genre_id).where(TrackGenre.track_id.in_(track_ids)).distinct()
        )
        return list(result.scalars().all())

    async def artist_ids_for_tracks(self, track_ids: list[UUID]) -> list[UUID]:
        if not track_ids:
            return []
        result = await self._session.execute(
            select(Track.artist_id).where(Track.id.in_(track_ids)).distinct()
        )
        return list(result.scalars().all())

    async def tracks_by_genres(self, genre_ids: list[UUID], exclude: list[UUID], limit: int) -> list[UUID]:
        if not genre_ids:
            return []
        stmt = (
            select(Track.id)
            .join(TrackGenre, TrackGenre.track_id == Track.id)
            .where(Track.status == "approved", TrackGenre.genre_id.in_(genre_ids))
            .order_by(Track.likes_count.desc(), Track.plays_count.desc())
            .limit(limit)
        )
        if exclude:
            stmt = stmt.where(Track.id.notin_(exclude))
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def tracks_by_artists(self, artist_ids: list[UUID], exclude: list[UUID], limit: int) -> list[UUID]:
        if not artist_ids:
            return []
        stmt = (
            select(Track.id)
            .where(Track.status == "approved", Track.artist_id.in_(artist_ids))
            .order_by(Track.likes_count.desc())
            .limit(limit)
        )
        if exclude:
            stmt = stmt.where(Track.id.notin_(exclude))
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def related_by_colike(self, track_ids: list[UUID], exclude: list[UUID], limit: int) -> list[UUID]:
        if not track_ids:
            return []
        stmt = (
            select(TrackColike.related_track_id)
            .where(TrackColike.track_id.in_(track_ids))
            .order_by(TrackColike.score.desc())
            .limit(limit)
        )
        if exclude:
            stmt = stmt.where(TrackColike.related_track_id.notin_(exclude))
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def popular_ids(self, exclude: list[UUID], limit: int) -> list[UUID]:
        stmt = (
            select(Track.id)
            .where(Track.status == "approved")
            .order_by(Track.plays_count.desc(), Track.likes_count.desc())
            .limit(limit)
        )
        if exclude:
            stmt = stmt.where(Track.id.notin_(exclude))
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def rebuild_colikes(self) -> None:
        await self._session.execute(delete(TrackColike))
        await self._session.execute(
            text(
                """
                INSERT INTO track_colikes (track_id, related_track_id, score, overlap, updated_at)
                SELECT a.track_id, b.track_id,
                       COUNT(*)::float / GREATEST(1, (
                           SELECT COUNT(*) FROM likes l3 WHERE l3.track_id = a.track_id
                       )),
                       COUNT(*)::int,
                       now()
                FROM likes a
                JOIN likes b ON a.user_id = b.user_id AND a.track_id <> b.track_id
                GROUP BY a.track_id, b.track_id
                HAVING COUNT(*) >= 1
                """
            )
        )
