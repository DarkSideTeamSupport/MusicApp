from typing import Annotated

from fastapi import APIRouter, Depends, Query
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings, get_settings
from app.core.deps import get_db, get_queue, get_storage, require_admin
from app.core.errors import ForbiddenError
from app.models.user import User
from app.schemas.import_request import (
    ImportProvidersResponse,
    ImportResult,
    ImportSearchResponse,
    ImportTrackRequest,
)
from app.services.catalog_import import CatalogImportService
from app.services.sources.registry import provider_names
from app.storage.protocol import StorageClient
from app.workers.queue import JobQueue

router = APIRouter(prefix="/admin/import", tags=["admin"])

MAX_QUERY_LENGTH = 120


def _ensure_enabled(settings: Settings) -> None:
    if not settings.import_enabled:
        raise ForbiddenError("Import is disabled")


@router.get("/providers", response_model=ImportProvidersResponse)
async def list_providers(
    settings: Annotated[Settings, Depends(get_settings)],
    _: Annotated[User, Depends(require_admin)],
) -> ImportProvidersResponse:
    _ensure_enabled(settings)
    return ImportProvidersResponse(providers=provider_names())


@router.get("/search", response_model=ImportSearchResponse)
async def search_candidates(
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    queue: Annotated[JobQueue, Depends(get_queue)],
    settings: Annotated[Settings, Depends(get_settings)],
    _: Annotated[User, Depends(require_admin)],
    provider: str = Query(min_length=1, max_length=40),
    q: str = Query(min_length=1, max_length=MAX_QUERY_LENGTH),
    limit: int = Query(default=10, ge=1, le=20),
) -> ImportSearchResponse:
    _ensure_enabled(settings)
    items = await CatalogImportService(session, storage, settings, queue).search(provider, q, limit)
    return ImportSearchResponse(provider=provider, items=items)


@router.post("/tracks", response_model=ImportResult)
async def import_track(
    payload: ImportTrackRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    queue: Annotated[JobQueue, Depends(get_queue)],
    settings: Annotated[Settings, Depends(get_settings)],
    admin: Annotated[User, Depends(require_admin)],
) -> ImportResult:
    _ensure_enabled(settings)
    return await CatalogImportService(session, storage, settings, queue).import_track(admin, payload)
