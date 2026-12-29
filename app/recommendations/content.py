from uuid import UUID

from app.repositories.like_repo import LikeRepository
from app.repositories.reco_repo import RecoRepository


class ContentBasedEngine:
    def __init__(self, likes: LikeRepository, reco: RecoRepository) -> None:
        self._likes = likes
        self._reco = reco

    async def recommend(self, user_id: UUID, exclude: set[UUID], limit: int) -> list[UUID]:
        liked = await self._likes.liked_ids_for_user(user_id)
        genre_ids = await self._reco.genre_ids_for_tracks(liked)
        artist_ids = await self._reco.artist_ids_for_tracks(liked)
        by_genre = await self._reco.tracks_by_genres(genre_ids, list(exclude), limit)
        by_artist = await self._reco.tracks_by_artists(artist_ids, list(exclude), limit)
        ranked: list[UUID] = []
        seen: set[UUID] = set()
        for track_id in by_genre + by_artist:
            if track_id in seen or track_id in exclude:
                continue
            seen.add(track_id)
            ranked.append(track_id)
            if len(ranked) >= limit:
                break
        return ranked
