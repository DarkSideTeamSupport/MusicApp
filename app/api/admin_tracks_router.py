from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.deps import get_cache, get_db, require_admin
from app.models.user import User
from app.schemas.admin import TrackStatusUpdateRequest
from app.schemas.common import CursorPage
from app.schemas.track_list import TrackListItem
from app.services.admin_service import AdminService

router = APIRouter(prefix="/admin", tags=["admin"])


@router.get("/tracks/pending", response_model=CursorPage[TrackListItem], response_model_exclude_none=True)
async def pending_tracks(
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    _: Annotated[User, Depends(require_admin)],
    cursor: str | None = None,
    limit: int = Query(default=20, ge=1, le=50),
) -> CursorPage[TrackListItem]:
    return await AdminService(session, cache).pending_tracks(cursor, limit)


@router.patch("/tracks/{track_id}/status")
async def update_track_status(
    track_id: UUID,
    payload: TrackStatusUpdateRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    _: Annotated[User, Depends(require_admin)],
) -> dict[str, str]:
    await AdminService(session, cache).set_track_status(track_id, payload.status, payload.moderation_reason)
    return {"status": payload.status}
