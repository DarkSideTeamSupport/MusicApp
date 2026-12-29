from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends
from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.deps import get_cache, get_db, get_queue, require_admin
from app.core.errors import NotFoundError
from app.models.track import Track
from app.models.user import User
from app.repositories.album_repo import AlbumRepository
from app.repositories.artist_repo import ArtistRepository
from app.repositories.genre_repo import GenreRepository
from app.schemas.admin import AlbumWriteRequest, ArtistWriteRequest, GenreWriteRequest
from app.schemas.track_detail import AlbumDetail, ArtistDetail
from app.schemas.track_list import GenreItem
from app.services.admin_service import AdminService
from app.services.youtube_autosync import YOUTUBE_SOURCE_TAG, autosync_queries
from app.workers.queue import JobQueue

router = APIRouter(prefix="/admin", tags=["admin"])


@router.post("/artists", response_model=ArtistDetail, status_code=201)
async def create_artist(
    payload: ArtistWriteRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    _: Annotated[User, Depends(require_admin)],
) -> ArtistDetail:
    artist = await AdminService(session, cache).create_artist(payload)
    await session.refresh(artist)
    return ArtistDetail.model_validate(artist)


@router.delete("/artists/{artist_id}", status_code=204)
async def delete_artist(
    artist_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    _: Annotated[User, Depends(require_admin)],
) -> None:
    repo = ArtistRepository(session)
    if await repo.get(artist_id) is None:
        raise NotFoundError("Artist not found")
    await repo.delete(artist_id)
    await session.commit()


@router.post("/albums", status_code=201)
async def create_album(
    payload: AlbumWriteRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    _: Annotated[User, Depends(require_admin)],
) -> dict[str, str]:
    album = await AdminService(session, cache).create_album(payload)
    return {"id": str(album.id)}


@router.delete("/albums/{album_id}", status_code=204)
async def delete_album(
    album_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    _: Annotated[User, Depends(require_admin)],
) -> None:
    repo = AlbumRepository(session)
    if await repo.get(album_id) is None:
        raise NotFoundError("Album not found")
    await repo.delete(album_id)
    await session.commit()


@router.post("/genres", response_model=GenreItem, status_code=201)
async def create_genre(
    payload: GenreWriteRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    _: Annotated[User, Depends(require_admin)],
) -> GenreItem:
    genre = await AdminService(session, cache).create_genre(payload)
    return GenreItem.model_validate(genre)


@router.delete("/genres/{genre_id}", status_code=204)
async def delete_genre(
    genre_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    _: Annotated[User, Depends(require_admin)],
) -> None:
    repo = GenreRepository(session)
    if await repo.get(genre_id) is None:
        raise NotFoundError("Genre not found")
    await repo.delete(genre_id)
    await session.commit()
    await cache.delete("v1:genres")


@router.get("/youtube/autosync")
async def youtube_autosync_status(
    session: Annotated[AsyncSession, Depends(get_db)],
    settings: Annotated[Settings, Depends(get_settings)],
    _: Annotated[User, Depends(require_admin)],
) -> dict[str, object]:
    total = await session.scalar(
        select(func.count()).select_from(Track).where(Track.source == YOUTUBE_SOURCE_TAG)
    )
    return {
        "enabled": settings.youtube_autosync_enabled,
        "youtube_tracks": int(total or 0),
        "batch": settings.youtube_autosync_batch,
        "interval_minutes": settings.youtube_autosync_interval_minutes,
        "queries": autosync_queries(settings),
    }


@router.post("/youtube/autosync", status_code=202)
async def trigger_youtube_autosync(
    queue: Annotated[JobQueue, Depends(get_queue)],
    _: Annotated[User, Depends(require_admin)],
) -> dict[str, bool]:
    await queue.enqueue("autosync_youtube")
    return {"queued": True}
