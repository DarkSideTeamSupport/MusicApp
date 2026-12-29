from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.deps import get_cache, get_current_user, get_db
from app.models.user import User
from app.schemas.playlist import PlaylistDetail, PlaylistReorderRequest, PlaylistTrackAddRequest
from app.services.playlist_service import PlaylistService
from app.services.playlist_tracks_service import PlaylistTracksService

router = APIRouter(prefix="/playlists", tags=["playlists"])


def _svc(session: AsyncSession, cache: LayeredCache) -> PlaylistTracksService:
    return PlaylistTracksService(session, cache, PlaylistService(session, cache))


@router.post("/{playlist_id}/tracks", response_model=PlaylistDetail)
async def add_track(
    playlist_id: UUID,
    payload: PlaylistTrackAddRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
) -> PlaylistDetail:
    return await _svc(session, cache).add(user, playlist_id, payload.track_id)


@router.delete("/{playlist_id}/tracks/{track_id}", response_model=PlaylistDetail)
async def remove_track(
    playlist_id: UUID,
    track_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
) -> PlaylistDetail:
    return await _svc(session, cache).remove(user, playlist_id, track_id)


@router.put("/{playlist_id}/tracks", response_model=PlaylistDetail)
async def reorder_tracks(
    playlist_id: UUID,
    payload: PlaylistReorderRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    user: Annotated[User, Depends(get_current_user)],
) -> PlaylistDetail:
    return await _svc(session, cache).reorder(user, playlist_id, payload.track_ids)
