from typing import Annotated

from fastapi import APIRouter, Depends, Query, Request
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.deps import get_cache, get_current_user, get_db, get_queue, get_storage
from app.core.errors import ForbiddenError
from app.middleware.rate_limit import enforce_rate_limit, limit_for
from app.models.user import User
from app.schemas.external_download import (
    ExternalDownloadRequest,
    ExternalDownloadResult,
    ExternalSearchResponse,
)
from app.services.external_download import ExternalDownloadService
from app.storage.protocol import StorageClient
from app.workers.queue import JobQueue

router = APIRouter(prefix="/search/external", tags=["external"])


def _ensure_enabled(settings: Settings) -> None:
    if not settings.external_download_enabled:
        raise ForbiddenError("External download is disabled")


@router.get("", response_model=ExternalSearchResponse)
async def external_search(
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    queue: Annotated[JobQueue, Depends(get_queue)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    _: Annotated[User, Depends(get_current_user)],
    q: str = Query(min_length=2, max_length=120),
    limit: int = Query(default=10, ge=1, le=20),
) -> ExternalSearchResponse:
    _ensure_enabled(settings)
    await enforce_rate_limit(request, "default", limit_for(settings, "default"))
    items, errors = await ExternalDownloadService(session, storage, settings, queue, cache).search(q, limit)
    return ExternalSearchResponse(items=items, provider_errors=errors)


@router.post("/download", response_model=ExternalDownloadResult)
async def external_download(
    payload: ExternalDownloadRequest,
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    queue: Annotated[JobQueue, Depends(get_queue)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    user: Annotated[User, Depends(get_current_user)],
) -> ExternalDownloadResult:
    _ensure_enabled(settings)
    await enforce_rate_limit(request, "upload", limit_for(settings, "upload"))
    service = ExternalDownloadService(session, storage, settings, queue, cache)
    return await service.download(user, payload)
