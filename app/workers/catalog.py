from __future__ import annotations

import logging

from redis.asyncio import Redis

from app.cache.layered import LayeredCache
from app.cache.memory import MemoryCache
from app.cache.redis_cache import RedisCache
from app.core.config import get_settings
from app.core.database import get_session_factory
from app.services.youtube_autosync import YoutubeAutoSyncService
from app.storage.factory import build_storage
from app.workers.queue import ArqJobQueue

logger = logging.getLogger(__name__)

LOCK_KEY = "youtube:autosync:lock"
LOCK_TTL_SECONDS = 900


async def autosync_youtube(ctx: dict) -> None:
    settings = get_settings()
    if not settings.youtube_autosync_enabled:
        logger.info("youtube_autosync_disabled")
        return
    redis = ctx.get("redis")
    if redis is not None and not await redis.set(LOCK_KEY, "1", nx=True, ex=LOCK_TTL_SECONDS):
        logger.info("youtube_autosync_locked")
        return
    try:
        factory = get_session_factory()
        cache_client = Redis.from_url(settings.redis_url, decode_responses=True)
        try:
            async with factory() as session:
                storage = build_storage(settings)
                cache = LayeredCache(MemoryCache(), RedisCache(cache_client))
                queue = ArqJobQueue(redis) if redis is not None else None
                added = await YoutubeAutoSyncService(
                    session, storage, settings, queue, cache
                ).run()
            logger.info("youtube_autosync_finished", extra={"added": added})
        finally:
            await cache_client.aclose()
    finally:
        if redis is not None:
            await redis.delete(LOCK_KEY)
