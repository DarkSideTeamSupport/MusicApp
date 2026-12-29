from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.deps import get_cache, get_current_user, get_db, get_idempotency_key, get_optional_user
from app.models.user import User
from app.schemas.common import CursorPage
from app.schemas.playlist import PlaylistCreateRequest, PlaylistDetail, PlaylistListItem, PlaylistUpdateRequest
from app.services.idempotency_service import IdempotencyService
from app.services.playlist_service import PlaylistService

router = APIRouter(prefix="/playlists", tags=["playlists"])


@router.post("", response_model=PlaylistDetail, status_code=201)
async def create_playlist(
    payload: PlaylistCreateRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
    settings: Annotated[Settings, Depends(get_settings)],
    idem_key: Annotated[str | None, Depends(get_idempotency_key)],
) -> PlaylistDetail:
    idem = IdempotencyService(session, settings)
    row_id, cached, status = await idem.begin(user.id, idem_key, "POST /playlists", payload.model_dump(mode="json"))
    if cached is not None:
        return PlaylistDetail.model_validate(cached)
    detail = await PlaylistService(session, cache).create(user, payload)
    if row_id is not None:
        await idem.finish(row_id, 201, detail.model_dump(mode="json"))
    return detail


@router.get("", response_model=CursorPage[PlaylistListItem], response_model_exclude_none=True)
async def list_playlists(
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
    cursor: str | None = None,
    limit: int = Query(default=20, ge=1, le=50),
) -> CursorPage[PlaylistListItem]:
    return await PlaylistService(session, cache).list_mine(user, cursor, limit)


@router.get("/{playlist_id}", response_model=PlaylistDetail, response_model_exclude_none=True)
async def get_playlist(
    playlist_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User | None, Depends(get_optional_user)],
) -> PlaylistDetail:
    return await PlaylistService(session, cache).get(playlist_id, user)


@router.patch("/{playlist_id}", response_model=PlaylistDetail)
async def update_playlist(
    playlist_id: UUID,
    payload: PlaylistUpdateRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
) -> PlaylistDetail:
    return await PlaylistService(session, cache).update(user, playlist_id, payload)


@router.delete("/{playlist_id}", status_code=204)
async def delete_playlist(
    playlist_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
) -> None:
    await PlaylistService(session, cache).delete(user, playlist_id)
