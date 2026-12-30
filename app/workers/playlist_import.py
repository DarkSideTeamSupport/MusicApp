from __future__ import annotations

import asyncio
import json
import logging
import time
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
STALE_AFTER_SECONDS = 150
NO_ENTRIES_FAIL_AFTER_SECONDS = 600


async def _save(redis: Redis, job_id: str, state: dict) -> None:
    state["updated_at"] = time.time()
    payload = json.dumps(state, ensure_ascii=False)
    await redis.set(JOB_KEY.format(job_id=job_id), payload, ex=JOB_TTL_SECONDS)


async def import_playlist(ctx: dict, job_id: str, user_id: str, entries_json: str) -> None:
    """Ищет треки плейлиста на YouTube и складывает их в каталог (параллельно, с возобновлением)."""
    settings = get_settings()
    redis: Redis = ctx["redis"]
    entries = json.loads(entries_json)
    key = JOB_KEY.format(job_id=job_id)
    raw = await redis.get(key)
    state: dict = json.loads(raw) if raw else {
        "job_id": job_id,
        "source": "",
        "title": "",
        "total": len(entries),
        "done": 0,
        "added": 0,
        "failed": 0,
        "skipped": 0,
    }
    processed_set: set[int] = {int(index) for index in (state.get("processed") or [])}
    state.update(
        {
            "user_id": user_id,
            "status": "running",
            "error": None,
            "entries": entries_json,
            "processed": sorted(processed_set),
            "total": len(entries),
            "done": len(processed_set),
        }
    )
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

        async def handle(index: int, entry: dict) -> None:
            async with semaphore:
                title = str(entry.get("title") or "").strip()
                artist = str(entry.get("artist") or "").strip()
                query = " ".join(part for part in (artist, title) if part)[:120]
                added = False
                skipped = False
                reason = "not found on youtube"
                if query:
                    async with lock:
                        state["current"] = query
                        await _save(redis, job_id, state)
                    try:
                        candidates = await youtube.search(query, 1)
                    except Exception as exc:  # noqa: BLE001 - один трек не должен ломать импорт
                        candidates = []
                        reason = f"search: {exc!r}"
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
                            reason = ""
                        except Exception as exc:  # noqa: BLE001
                            reason = f"download: {exc!r}"
                async with lock:
                    if index not in processed_set:
                        processed_set.add(index)
                        state["processed"].append(index)
                    if added:
                        state["added"] += 1
                    elif skipped:
                        state["skipped"] += 1
                    else:
                        state["failed"] += 1
                        logger.warning(
                            "playlist_import_track_failed job=%s query=%s reason=%s",
                            job_id,
                            query,
                            reason,
                        )
                    state["done"] = len(state["processed"])
                    await _save(redis, job_id, state)

        pending = [(index, entry) for index, entry in enumerate(entries) if index not in processed_set]
        await asyncio.gather(*(handle(index, entry) for index, entry in pending))
        state.update({"status": "done", "current": None})
        await _save(redis, job_id, state)
        logger.info(
            "playlist_import_finished job=%s added=%s failed=%s skipped=%s",
            job_id,
            state["added"],
            state["failed"],
            state["skipped"],
        )
    except Exception as exc:  # noqa: BLE001
        state.update({"status": "failed", "error": repr(exc)[:200]})
        await _save(redis, job_id, state)
        raise
    finally:
        await cache_client.aclose()


async def resume_stale_imports(ctx: dict) -> None:
    """Watchdog: возвращает в очередь импорты, застрявшие в статусе running (рестарт/сбой воркера)."""
    redis = ctx["redis"]
    now = time.time()
    resumed = 0
    async for key in redis.scan_iter(match="import:job:*"):
        raw = await redis.get(key)
        if not raw:
            continue
        try:
            state = json.loads(raw)
        except ValueError:
            continue
        if state.get("status") != "running":
            continue
        updated = float(state.get("updated_at") or 0)
        if now - updated < STALE_AFTER_SECONDS:
            continue
        entries = state.get("entries")
        job_id = str(state.get("job_id") or "")
        user_id = str(state.get("user_id") or "")
        if not entries or not job_id or not user_id:
            if now - updated >= NO_ENTRIES_FAIL_AFTER_SECONDS:
                state.update(
                    {
                        "status": "failed",
                        "error": "Импорт был прерван — запустите его заново",
                        "current": None,
                    }
                )
                await redis.set(key, json.dumps(state, ensure_ascii=False), ex=JOB_TTL_SECONDS)
            continue
        state["updated_at"] = now
        state["current"] = state.get("current")
        await redis.set(key, json.dumps(state, ensure_ascii=False), ex=JOB_TTL_SECONDS)
        await redis.enqueue_job("import_playlist", job_id, user_id, entries)
        resumed += 1
        logger.info("playlist_import_resumed job=%s", job_id)
    if resumed:
        logger.info("playlist_import_resume_done count=%s", resumed)
