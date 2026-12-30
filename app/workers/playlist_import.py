from __future__ import annotations

import asyncio
import json
import logging
from uuid import UUID

from redis.asyncio import Redis

from app.cache.layered import LayeredCache
from app.cache.memory import MemoryCache
from app.cache.redis_cache import RedisCache
from app.core.config import get_settings
from app.core.database import get_session_factory
from app.models.user import User
from app.services.external_download import ExternalDownloadService
from app.services.sources.youtube import YoutubeSource
from app.storage.factory import build_storage
from app.workers.queue import ArqJobQueue

logger = logging.getLogger(__name__)

JOB_KEY = "import:job:{job_id}"
JOB_TTL_SECONDS = 86_400


async def _save(redis: Redis, job_id: str, state: dict) -> None:
    payload = json.dumps(state, ensure_ascii=False)
    await redis.set(JOB_KEY.format(job_id=job_id), payload, ex=JOB_TTL_SECONDS)


async def import_playlist(ctx: dict, job_id: str, user_id: str, entries_json: str) -> None:
    """Ищет треки плейлиста на YouTube и складывает их в каталог (параллельно, в несколько потоков)."""
    settings = get_settings()
    redis: Redis = ctx["redis"]
    entries = json.loads(entries_json)
    key = JOB_KEY.format(job_id=job_id)
    raw = await redis.get(key)
    state = json.loads(raw) if raw else {
        "job_id": job_id,
        "source": "",
        "title": "",
        "total": len(entries),
        "done": 0,
        "added": 0,
        "failed": 0,
        "skipped": 0,
    }
    state.update({"user_id": user_id, "status": "running", "error": None})
    await _save(redis, job_id, state)

    youtube = YoutubeSource(settings)
    storage = build_storage(settings)
    cache_client = Redis.from_url(settings.redis_url, decode_responses=True)
    factory = get_session_factory()
    semaphore = asyncio.Semaphore(max(1, settings.playlist_import_concurrency))
    lock = asyncio.Lock()
    try:
        async with factory() as session:
            user = await session.get(User, UUID(user_id))
        if user is None:
            state.update({"status": "failed", "error": "user not found"})
            await _save(redis, job_id, state)
            return

        async def handle(entry: dict) -> None:
            async with semaphore:
                title = str(entry.get("title") or "").strip()
                artist = str(entry.get("artist") or "").strip()
                query = " ".join(part for part in (artist, title) if part)[:120]
                added = False
                skipped = False
                if query:
                    async with lock:
                        state["current"] = query
                        await _save(redis, job_id, state)
                    try:
                        candidates = await youtube.search(query, 1)
                    except Exception as exc:  # noqa: BLE001 - один трек не должен ломать импорт
                        logger.warning(
                            "playlist_import_search_failed",
                            extra={"query": query, "error": repr(exc)},
                        )
                        candidates = []
                    if candidates:
                        try:
                            async with factory() as session:
                                cache = LayeredCache(MemoryCache(), RedisCache(cache_client))
                                service = ExternalDownloadService(
                                    session, storage, settings, ArqJobQueue(redis), cache
                                )
                                result = await service.download_remote(
                                    user,
                                    "youtube",
                                    candidates[0],
                                    title=title or None,
                                    artist=artist or None,
                                )
                            skipped = result.deduplicated
                            added = not skipped
                        except Exception as exc:  # noqa: BLE001
                            logger.warning(
                                "playlist_import_download_failed",
                                extra={"query": query, "error": repr(exc)},
                            )
                async with lock:
                    if added:
                        state["added"] += 1
                    elif skipped:
                        state["skipped"] += 1
                    else:
                        state["failed"] += 1
                    state["done"] += 1
                    await _save(redis, job_id, state)

        await asyncio.gather(*(handle(entry) for entry in entries))
        state.update({"status": "done", "current": None})
        await _save(redis, job_id, state)
        logger.info(
            "playlist_import_finished",
            extra={"job_id": job_id, "added": state["added"], "failed": state["failed"]},
        )
    except Exception as exc:  # noqa: BLE001
        state.update({"status": "failed", "error": repr(exc)[:200]})
        await _save(redis, job_id, state)
        raise
    finally:
        await cache_client.aclose()
