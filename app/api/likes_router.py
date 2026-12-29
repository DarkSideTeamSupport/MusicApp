from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.deps import get_cache, get_current_user, get_db
from app.models.user import User
from app.schemas.common import CursorPage
from app.schemas.like import LikeResponse
from app.schemas.track_list import TrackListItem
from app.services.like_service import LikeService

router = APIRouter(tags=["likes"])


@router.post("/tracks/{track_id}/like", response_model=LikeResponse)
async def like_track(
    track_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
) -> LikeResponse:
    return await LikeService(session, cache).like(user, track_id)


@router.delete("/tracks/{track_id}/like", response_model=LikeResponse)
async def unlike_track(
    track_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
) -> LikeResponse:
    return await LikeService(session, cache).unlike(user, track_id)


@router.get("/me/likes", response_model=CursorPage[TrackListItem], response_model_exclude_none=True)
async def my_likes(
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
    cursor: str | None = None,
    limit: int = Query(default=20, ge=1, le=50),
) -> CursorPage[TrackListItem]:
    return await LikeService(session, cache).list_likes(user, cursor, limit)
