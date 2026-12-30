from uuid import UUID

from sqlalchemy import select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.album import Album
from app.models.artist import Artist
from app.models.track import Track
from app.models.track_features import TrackFeatures


class FeatureRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def get(self, track_id: UUID) -> TrackFeatures | None:
        return await self._session.get(TrackFeatures, track_id)

    async def map_for_tracks(self, track_ids: list[UUID]) -> dict[UUID, TrackFeatures]:
        if not track_ids:
            return {}
        stmt = select(TrackFeatures).where(TrackFeatures.track_id.in_(track_ids))
        rows = (await self._session.execute(stmt)).scalars().all()
        return {row.track_id: row for row in rows}

    async def upsert(
        self,
        track_id: UUID,
        *,
        language: str,
        instrumental: bool,
        energy: float,
        brightness: float,
        tempo_bpm: float,
        vocal_ratio: float,
        analyzed_audio: bool,
    ) -> None:
        stmt = (
            insert(TrackFeatures)
            .values(
                track_id=track_id,
                language=language,
                instrumental=instrumental,
                energy=energy,
                brightness=brightness,
                tempo_bpm=tempo_bpm,
                vocal_ratio=vocal_ratio,
                analyzed_audio=analyzed_audio,
            )
            .on_conflict_do_update(
                index_elements=["track_id"],
                set_={
                    "language": language,
                    "instrumental": instrumental,
                    "energy": energy,
                    "brightness": brightness,
                    "tempo_bpm": tempo_bpm,
                    "vocal_ratio": vocal_ratio,
                    "analyzed_audio": analyzed_audio,
                },
            )
        )
        await self._session.execute(stmt)

    async def list_wave_rows(self) -> list[tuple]:
        stmt = (
            select(
                Track.id,
                Track.title,
                Track.artist_id,
                Artist.name,
                Track.album_id,
                Album.title,
                Track.duration_sec,
                Track.likes_count,
                Track.plays_count,
                Track.created_at,
                Track.file_key,
            )
            .join(Artist, Artist.id == Track.artist_id)
            .outerjoin(Album, Album.id == Track.album_id)
            .where(Track.status == "approved")
            .order_by(Track.plays_count.desc(), Track.created_at.desc())
        )
        result = await self._session.execute(stmt)
        return list(result.all())

    async def list_missing_audio(self, limit: int = 40) -> list[UUID]:
        stmt = (
            select(Track.id)
            .outerjoin(TrackFeatures, TrackFeatures.track_id == Track.id)
            .where(
                Track.status == "approved",
                Track.file_key.is_not(None),
                (TrackFeatures.track_id.is_(None)) | (TrackFeatures.analyzed_audio.is_(False)),
            )
            .limit(limit)
        )
        result = await self._session.execute(stmt)
        return list(result.scalars().all())
