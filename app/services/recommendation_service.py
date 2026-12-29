from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import reco_key
from app.cache.layered import LayeredCache
from app.core.config import Settings
from app.core.pagination import clamp_limit
from app.models.user import User
from app.recommendations.collab import CollaborativeEngine
from app.recommendations.content import ContentBasedEngine
from app.recommendations.hybrid import HybridRecommendationEngine
from app.recommendations.popular import PopularEngine
from app.repositories.like_repo import LikeRepository
from app.repositories.play_repo import PlayRepository
from app.repositories.reco_repo import RecoRepository
from app.repositories.track_list_repo import TrackListRepository
from app.schemas.track_list import TrackListItem
from app.services.mappers import track_item_from_row


class RecommendationService:
    def __init__(self, session: AsyncSession, cache: LayeredCache, settings: Settings) -> None:
        self._cache = cache
        self._settings = settings
        likes = LikeRepository(session)
        reco = RecoRepository(session)
        self._plays = PlayRepository(session)
        self._likes = likes
        self._lists = TrackListRepository(session)
        self._engine = HybridRecommendationEngine(
            ContentBasedEngine(likes, reco),
            CollaborativeEngine(likes, reco),
            PopularEngine(reco),
        )

    async def recommend(self, user: User, limit: int) -> list[TrackListItem]:
        limit = clamp_limit(limit)
        key = reco_key(str(user.id), limit)
        cached = await self._cache.get(key)
        if cached is not None:
            return [TrackListItem.model_validate(item) for item in cached]
        liked = set(await self._likes.liked_ids_for_user(user.id))
        recent = set(await self._plays.recent_track_ids(user.id))
        ids = await self._engine.recommend(user.id, liked | recent, limit)
        rows = await self._lists.list_by_ids(ids)
        items = [track_item_from_row(row) for row in rows]
        await self._cache.set(
            key,
            [item.model_dump(mode="json") for item in items],
            self._settings.cache_reco_ttl,
        )
        return items
