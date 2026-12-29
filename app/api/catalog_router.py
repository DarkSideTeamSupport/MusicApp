from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query, Request
from fastapi.responses import ORJSONResponse
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.deps import get_cache, get_db
from app.core.etag import make_etag, maybe_not_modified
from app.schemas.common import CursorPage
from app.schemas.track_detail import AlbumDetail, ArtistDetail
from app.schemas.track_list import AlbumListItem, ArtistListItem, GenreItem
from app.services.catalog_service import CatalogService

router = APIRouter(tags=["catalog"])


def _svc(session: AsyncSession, cache: LayeredCache, settings: Settings) -> CatalogService:
    return CatalogService(session, cache, settings)


@router.get("/genres", response_model=list[GenreItem])
async def list_genres(
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> list[GenreItem] | ORJSONResponse:
    items = await _svc(session, cache, settings).list_genres()
    etag = make_etag([item.model_dump(mode="json") for item in items])
    not_modified = maybe_not_modified(request, etag)
    if not_modified is not None:
        return not_modified
    return items


@router.get("/artists", response_model=CursorPage[ArtistListItem], response_model_exclude_none=True)
async def list_artists(
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    cursor: str | None = None,
    limit: int = Query(default=20, ge=1, le=50),
) -> CursorPage[ArtistListItem]:
    return await _svc(session, cache, settings).list_artists(cursor, limit)


@router.get("/artists/{artist_id}", response_model=ArtistDetail, response_model_exclude_none=True)
async def get_artist(
    artist_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> ArtistDetail:
    return await _svc(session, cache, settings).get_artist(artist_id)


@router.get("/albums", response_model=CursorPage[AlbumListItem], response_model_exclude_none=True)
async def list_albums(
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    cursor: str | None = None,
    limit: int = Query(default=20, ge=1, le=50),
) -> CursorPage[AlbumListItem]:
    return await _svc(session, cache, settings).list_albums(cursor, limit)


@router.get("/albums/{album_id}", response_model=AlbumDetail, response_model_exclude_none=True)
async def get_album(
    album_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> AlbumDetail:
    return await _svc(session, cache, settings).get_album(album_id)
