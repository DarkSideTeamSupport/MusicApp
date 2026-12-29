from uuid import UUID

from app.recommendations.protocol import RecommendationEngine


class HybridRecommendationEngine:
    def __init__(
        self,
        content: RecommendationEngine,
        collaborative: RecommendationEngine,
        popular: RecommendationEngine,
    ) -> None:
        self._content = content
        self._collaborative = collaborative
        self._popular = popular

    async def recommend(self, user_id: UUID, exclude: set[UUID], limit: int) -> list[UUID]:
        content_ids = await self._content.recommend(user_id, exclude, limit)
        collab_ids = await self._collaborative.recommend(user_id, exclude, limit)
        scores: dict[UUID, float] = {}
        for index, track_id in enumerate(content_ids):
            scores[track_id] = scores.get(track_id, 0.0) + 0.8 * (1.0 / (index + 1))
        for index, track_id in enumerate(collab_ids):
            scores[track_id] = scores.get(track_id, 0.0) + 0.2 * (1.0 / (index + 1))
        ranked = [track_id for track_id, _ in sorted(scores.items(), key=lambda item: item[1], reverse=True)]
        if len(ranked) < limit:
            fallback = await self._popular.recommend(user_id, exclude | set(ranked), limit)
            for track_id in fallback:
                if track_id not in ranked:
                    ranked.append(track_id)
                if len(ranked) >= limit:
                    break
        return ranked[:limit]
