from uuid import UUID

from app.repositories.reco_repo import RecoRepository


class PopularEngine:
    def __init__(self, reco: RecoRepository) -> None:
        self._reco = reco

    async def recommend(self, user_id: UUID, exclude: set[UUID], limit: int) -> list[UUID]:
        return await self._reco.popular_ids(list(exclude), limit)
