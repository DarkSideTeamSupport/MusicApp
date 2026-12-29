from typing import Annotated

from fastapi import APIRouter, Depends, Query
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.deps import get_cache, get_db
from app.schemas.search import SearchResponse
from app.services.search_service import SearchService

router = APIRouter(tags=["search"])


@router.get("/search", response_model=SearchResponse, response_model_exclude_none=True)
async def search(
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    q: str = Query(min_length=2, max_length=80),
    type: str = Query(default="all", pattern="^(all|track|artist|album)$"),
    limit: int = Query(default=20, ge=1, le=50),
) -> SearchResponse:
    return await SearchService(session, cache, settings).search(q, type, limit)
