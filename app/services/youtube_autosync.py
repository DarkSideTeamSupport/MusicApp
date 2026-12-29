from __future__ import annotations

import logging

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings
from app.models.user import User
from app.repositories.track_repo import TrackRepository
from app.schemas.external_download import ExternalDownloadRequest
from app.services.external_download import ExternalDownloadService
from app.services.sources.protocol import RemoteTrack
from app.services.sources.youtube import YoutubeSource
from app.storage.protocol import StorageClient
from app.workers.queue import JobQueue

logger = logging.getLogger(__name__)

YOUTUBE_SOURCE_TAG = "external:youtube"


def autosync_queries(settings: Settings) -> list[str]:
    return [item.strip() for item in settings.youtube_autosync_queries.split(",") if item.strip()]


def select_candidates(
    remotes: list[RemoteTrack],
    existing_ids: set[str],
    max_duration_sec: int,
    limit: int,
) -> list[RemoteTrack]:
    chosen: list[RemoteTrack] = []
    if limit <= 0:
        return chosen
    for remote in remotes:
        if remote.remote_id in existing_ids:
            continue
        if remote.duration_sec is not None and remote.duration_sec > max_duration_sec:
            continue
        chosen.append(remote)
        if len(chosen) >= limit:
            break
    return chosen


class YoutubeAutoSyncService:
    """Фоновая заливка новинок 2026 года с YouTube в каталог.

    Идёт по списку запросов, пропускает уже скачанное (source + external_id),
    за один запуск добавляет не больше batch треков. Так как уже добавленные
    ролики пропускаются, следующие запуски продолжают список с того же места.
    """

    def __init__(
        self,
        session: AsyncSession,
        storage: StorageClient,
        settings: Settings,
        queue: JobQueue,
        cache: LayeredCache | None = None,
    ) -> None:
        self._session = session
        self._storage = storage
        self._settings = settings
        self._queue = queue
        self._cache = cache
        self._tracks = TrackRepository(session)

    async def run(self, batch: int | None = None) -> int:
        limit = self._settings.youtube_autosync_batch if batch is None else batch
        if limit <= 0:
            return 0
        owner = await self._owner()
        if owner is None:
            logger.warning("youtube_autosync_no_owner")
            return 0
        source = YoutubeSource(self._settings)
        downloader = ExternalDownloadService(
            self._session, self._storage, self._settings, self._queue, self._cache
        )
        added = 0
        for query in autosync_queries(self._settings):
            if added >= limit:
                break
            try:
                remotes = await source.search(query, self._settings.youtube_autosync_search_limit)
            except Exception as exc:  # noqa: BLE001 - один запрос не должен ломать синк
                logger.warning(
                    "youtube_autosync_search_failed", extra={"query": query, "error": repr(exc)}
                )
                continue
            existing = {
                remote.remote_id
                for remote in remotes
                if await self._tracks.get_by_external_id(YOUTUBE_SOURCE_TAG, remote.remote_id)
                is not None
            }
            candidates = select_candidates(
                remotes, existing, self._settings.upload_max_duration_sec, limit - added
            )
            for remote in candidates:
                if added >= limit:
                    break
                try:
                    result = await downloader.download(
                        owner,
                        ExternalDownloadRequest(
                            provider="youtube",
                            remote_id=remote.remote_id,
                            title=remote.title,
                            artist=remote.artist,
                        ),
                    )
                except Exception as exc:  # noqa: BLE001 - пропускаем проблемный ролик
                    logger.warning(
                        "youtube_autosync_download_failed",
                        extra={"video_id": remote.remote_id, "error": repr(exc)},
                    )
                    continue
                if result.deduplicated:
                    continue
                added += 1
                logger.info(
                    "youtube_autosync_added",
                    extra={
                        "video_id": remote.remote_id,
                        "title": result.title,
                        "artist": result.artist,
                    },
                )
        return added

    async def _owner(self) -> User | None:
        stmt = select(User).where(User.role == "admin").order_by(User.created_at).limit(1)
        user = (await self._session.execute(stmt)).scalar_one_or_none()
        if user is not None:
            return user
        stmt = select(User).order_by(User.created_at).limit(1)
        return (await self._session.execute(stmt)).scalar_one_or_none()
