from arq.connections import RedisSettings
from arq.cron import cron

from app.core.config import get_settings
from app.core.database import init_engine
from app.workers.maintenance import cleanup_idempotency, refresh_colikes
from app.workers.metadata import extract_track_metadata
from app.workers.queue import QUEUE_NAME


async def startup(ctx: dict) -> None:
    init_engine(get_settings())


class WorkerSettings:
    functions = [extract_track_metadata]
    cron_jobs = [
        cron(cleanup_idempotency, minute={0, 15, 30, 45}),
        cron(refresh_colikes, minute={5}),
    ]
    on_startup = startup
    redis_settings = RedisSettings.from_dsn(get_settings().redis_url)
    max_jobs = 8
    queue_name = QUEUE_NAME
