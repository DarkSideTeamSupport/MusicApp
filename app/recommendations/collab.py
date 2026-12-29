from uuid import UUID

from app.repositories.like_repo import LikeRepository
from app.repositories.reco_repo import RecoRepository


class CollaborativeEngine:
    def __init__(self, likes: LikeRepository, reco: RecoRepository) -> None:
        self._likes = likes
        self._reco = reco

    async def recommend(self, user_id: UUID, exclude: set[UUID], limit: int) -> list[UUID]:
        liked = await self._likes.liked_ids_for_user(user_id)
        related = await self._reco.related_by_colike(liked, list(exclude), limit)
        return [track_id for track_id in related if track_id not in exclude][:limit]
