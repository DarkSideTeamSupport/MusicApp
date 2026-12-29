from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.core.errors import NotFoundError
from app.models.user import User
from app.repositories.play_repo import PlayRepository
from app.repositories.track_repo import TrackRepository
from app.schemas.play import PlayResponse


class PlayService:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session
        self._plays = PlayRepository(session)
        self._tracks = TrackRepository(session)

    async def record(self, user: User, track_id: UUID, play_id: str) -> PlayResponse:
        track = await self._tracks.get(track_id)
        if track is None or track.status != "approved":
            raise NotFoundError("Track not found")
        inserted = await self._plays.insert_if_absent(user.id, track_id, play_id)
        plays_count = track.plays_count
        if inserted:
            plays_count = await self._tracks.increment_plays(track_id)
        await self._session.commit()
        return PlayResponse(counted=inserted, plays_count=plays_count)
