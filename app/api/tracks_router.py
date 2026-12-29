from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query, Request
from fastapi.responses import ORJSONResponse
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.deps import get_cache, get_db, get_optional_user
from app.core.etag import apply_public_cache, make_etag, maybe_not_modified
from app.models.user import User
from app.schemas.common import CursorPage
from app.schemas.track_detail import TrackDetail
from app.schemas.track_list import TrackListItem
from app.services.track_service import TrackService

router = APIRouter(prefix="/tracks", tags=["tracks"])


@router.get("", response_model=CursorPage[TrackListItem], response_model_exclude_none=True)
async def list_tracks(
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    cursor: str | None = None,
    limit: int = Query(default=20, ge=1, le=50),
) -> CursorPage[TrackListItem] | ORJSONResponse:
    page = await TrackService(session, cache, settings).list_tracks(cursor, limit)
    etag = make_etag(page.model_dump(mode="json"))
    not_modified = maybe_not_modified(request, etag)
    if not_modified is not None:
        return not_modified
    return page


@router.get("/{track_id}", response_model=TrackDetail, response_model_exclude_none=True)
async def get_track(
    track_id: UUID,
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    user: Annotated[User | None, Depends(get_optional_user)],
) -> TrackDetail | ORJSONResponse:
    detail = await TrackService(session, cache, settings).get_track(track_id, user)
    if detail.status == "approved":
        etag = make_etag(detail.model_dump(mode="json"))
        not_modified = maybe_not_modified(request, etag)
        if not_modified is not None:
            return not_modified
    return detail
