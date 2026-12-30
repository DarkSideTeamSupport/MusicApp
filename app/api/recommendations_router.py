from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.deps import get_cache, get_current_user, get_db, get_optional_user
from app.core.errors import NotFoundError
from app.models.user import User
from app.schemas.track_list import TrackListItem
from app.services.recommendation_service import RecommendationService
from app.services.wave_service import CHARACTERS, LANGUAGES, MOODS, OCCUPATIONS, WaveFilters, WaveService

router = APIRouter(tags=["recommendations"])


@router.get("/recommendations", response_model=list[TrackListItem], response_model_exclude_none=True)
async def recommendations(
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    user: Annotated[User, Depends(get_current_user)],
    limit: int = Query(default=20, ge=1, le=50),
) -> list[TrackListItem]:
    return await RecommendationService(session, cache, settings).recommend(user, limit)


@router.get("/wave", response_model=list[TrackListItem], response_model_exclude_none=True)
async def wave(
    session: Annotated[AsyncSession, Depends(get_db)],
    settings: Annotated[Settings, Depends(get_settings)],
    user: Annotated[User | None, Depends(get_optional_user)],
    limit: int = Query(default=30, ge=1, le=50),
    occupation: str | None = Query(default=None),
    character: str | None = Query(default=None),
    mood: str | None = Query(default=None),
    language: str | None = Query(default=None),
) -> list[TrackListItem]:
    filters = WaveFilters(
        occupation=occupation if occupation in OCCUPATIONS else None,
        character=character if character in CHARACTERS else None,
        mood=mood if mood in MOODS else None,
        language=language if language in LANGUAGES else None,
    )
    return await WaveService(session, settings).build(user, filters, limit)


@router.get("/wave/track/{track_id}", response_model=list[TrackListItem], response_model_exclude_none=True)
async def wave_by_track(
    track_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    settings: Annotated[Settings, Depends(get_settings)],
    user: Annotated[User | None, Depends(get_optional_user)],
    limit: int = Query(default=30, ge=1, le=50),
) -> list[TrackListItem]:
    items = await WaveService(session, settings).build_from_track(track_id, user, limit)
    if not items:
        raise NotFoundError("Track not found")
    return items
