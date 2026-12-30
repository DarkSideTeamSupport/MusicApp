from uuid import UUID

from sqlalchemy import select, text, update
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.album import Album
from app.models.artist import Artist
from app.models.track import Track, TrackArtist, TrackGenre


class TrackRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def get(self, track_id: UUID) -> Track | None:
        return await self._session.get(Track, track_id)

    async def get_for_update(self, track_id: UUID) -> Track | None:
        stmt = select(Track).where(Track.id == track_id).with_for_update()
        result = await self._session.execute(stmt)
        return result.scalar_one_or_none()

    async def add(self, track: Track) -> Track:
        self._session.add(track)
        await self._session.flush()
        return track

    async def add_genre(self, track_id: UUID, genre_id: UUID) -> None:
        self._session.add(TrackGenre(track_id=track_id, genre_id=genre_id))

    async def add_artist_link(self, track_id: UUID, artist_id: UUID, role: str = "primary") -> None:
        self._session.add(TrackArtist(track_id=track_id, artist_id=artist_id, role=role))

    async def increment_likes(self, track_id: UUID, delta: int) -> int:
        stmt = (
            update(Track)
            .where(Track.id == track_id)
            .values(likes_count=Track.likes_count + delta)
            .returning(Track.likes_count)
        )
        result = await self._session.execute(stmt)
        value = result.scalar_one()
        return int(value)

    async def increment_plays(self, track_id: UUID) -> int:
        stmt = (
            update(Track)
            .where(Track.id == track_id)
            .values(plays_count=Track.plays_count + 1)
            .returning(Track.plays_count)
        )
        result = await self._session.execute(stmt)
        return int(result.scalar_one())

    async def find_duplicate(self, title: str, artist_name: str) -> tuple[UUID, str] | None:
        """Ищет уже существующий трек с тем же названием и исполнителем."""
        stmt = text(
            """
            SELECT t.id, t.status
            FROM tracks t
            JOIN artists a ON a.id = t.artist_id
            WHERE lower(btrim(t.title)) = lower(btrim(:title))
              AND lower(btrim(a.name)) = lower(btrim(:artist))
              AND t.status = 'approved'
            ORDER BY t.created_at
            LIMIT 1
            """
        )
        row = (
            await self._session.execute(stmt, {"title": title, "artist": artist_name})
        ).first()
        return (row[0], row[1]) if row is not None else None

    async def get_by_external_id(self, source: str, external_id: str) -> Track | None:
        stmt = (
            select(Track)
            .where(Track.source == source, Track.external_id == external_id)
            .limit(1)
        )
        result = await self._session.execute(stmt)
        return result.scalar_one_or_none()

    async def get_detail_row(self, track_id: UUID) -> tuple[Track, str, str | None] | None:
        stmt = (
            select(Track, Artist.name, Album.title)
            .join(Artist, Artist.id == Track.artist_id)
            .outerjoin(Album, Album.id == Track.album_id)
            .where(Track.id == track_id)
        )
        result = await self._session.execute(stmt)
        row = result.first()
        if row is None:
            return None
        return row[0], row[1], row[2]

    async def set_status(self, track_id: UUID, status: str, reason: str | None) -> None:
        await self._session.execute(
            update(Track)
            .where(Track.id == track_id)
            .values(status=status, moderation_reason=reason)
        )
