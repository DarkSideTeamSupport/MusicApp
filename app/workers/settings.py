from arq.connections import RedisSettings
from arq.cron import cron

from app.core.config import get_settings
from app.core.database import init_engine
from app.workers.catalog import autosync_youtube
from app.workers.features import analyze_track_features, backfill_track_features
from app.workers.maintenance import cleanup_idempotency, refresh_colikes
from app.workers.metadata import extract_track_metadata
from app.workers.playlist_import import import_playlist, resume_stale_imports
from app.workers.queue import QUEUE_NAME


async def startup(ctx: dict) -> None:
    init_engine(get_settings())


def autosync_minutes() -> set[int]:
    interval = max(1, get_settings().youtube_autosync_interval_minutes)
    return set(range(0, 60, interval))


class WorkerSettings:
    functions = [extract_track_metadata, analyze_track_features, autosync_youtube, import_playlist]
    cron_jobs = [
        cron(cleanup_idempotency, minute={0, 15, 30, 45}),
        cron(refresh_colikes, minute={5}),
        cron(autosync_youtube, minute=autosync_minutes()),
        cron(resume_stale_imports, minute=set(range(0, 60, 2))),
        cron(backfill_track_features, minute=set(range(0, 60, 5))),
    ]
    on_startup = startup
    redis_settings = RedisSettings.from_dsn(get_settings().redis_url)
    max_jobs = 8
    job_timeout = 3600
    max_tries = 3
    queue_name = QUEUE_NAME
