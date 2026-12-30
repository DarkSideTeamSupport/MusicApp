import logging
from uuid import UUID

from app.core.config import get_settings
from app.core.database import get_session_factory
from app.services.wave_service import WaveService

logger = logging.getLogger(__name__)


async def analyze_track_features(ctx: dict, track_id: str) -> None:
    factory = get_session_factory()
    async with factory() as session:
        await WaveService(session, get_settings()).analyze_track(UUID(track_id))
        logger.info("track_features_analyzed", extra={"track_id": track_id})


async def backfill_track_features(ctx: dict) -> None:
    factory = get_session_factory()
    async with factory() as session:
        done = await WaveService(session, get_settings()).backfill(limit=12)
        if done:
            logger.info("track_features_backfill", extra={"count": done})
