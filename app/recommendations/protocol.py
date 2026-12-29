from typing import Protocol
from uuid import UUID


class RecommendationEngine(Protocol):
    async def recommend(self, user_id: UUID, exclude: set[UUID], limit: int) -> list[UUID]: ...
