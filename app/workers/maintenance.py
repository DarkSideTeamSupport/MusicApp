import logging

from app.core.database import get_session_factory
from app.repositories.idempotency_repo import IdempotencyRepository
from app.repositories.reco_repo import RecoRepository

logger = logging.getLogger(__name__)


async def cleanup_idempotency(ctx: dict) -> None:
    factory = get_session_factory()
    async with factory() as session:
        deleted = await IdempotencyRepository(session).delete_expired()
        await session.commit()
        logger.info("idempotency_cleanup", extra={"deleted": deleted})


async def refresh_colikes(ctx: dict) -> None:
    factory = get_session_factory()
    async with factory() as session:
        await RecoRepository(session).rebuild_colikes()
        await session.commit()
        logger.info("colikes_refreshed")
