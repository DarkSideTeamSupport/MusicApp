from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.keys import search_key
from app.cache.layered import LayeredCache
from app.core.config import Settings
from app.core.errors import ValidationAppError
from app.core.pagination import clamp_limit
from app.repositories.search_repo import SearchRepository
from app.schemas.search import SearchResponse
from app.services.mappers import album_item_from_row, artist_item_from_row, track_item_from_row


def normalize_query(query: str) -> str:
    cleaned = " ".join(query.strip().split())
    return cleaned.replace("%", "").replace("_", "")[:80]


class SearchService:
    def __init__(self, session: AsyncSession, cache: LayeredCache, settings: Settings) -> None:
        self._cache = cache
        self._settings = settings
        self._search = SearchRepository(session)

    async def search(
        self, query: str, kind: str, limit: int, genre_id: UUID | None = None
    ) -> SearchResponse:
        normalized = normalize_query(query)
        if len(normalized) < 2:
            raise ValidationAppError("Query is too short")
        limit = clamp_limit(limit)
        key = search_key(normalized.lower(), kind, None, limit, str(genre_id) if genre_id else None)
        cached = await self._cache.get(key)
        if cached is not None:
            return SearchResponse.model_validate(cached)
        tracks = artists = albums = []
        if kind in {"all", "track"}:
            rows = await self._search.search_tracks(normalized, limit, genre_id)
            tracks = [track_item_from_row(row) for row in rows]
        if kind in {"all", "artist"}:
            artists = [artist_item_from_row(row) for row in await self._search.search_artists(normalized, limit)]
        if kind in {"all", "album"}:
            albums = [album_item_from_row(row) for row in await self._search.search_albums(normalized, limit)]
        response = SearchResponse(tracks=tracks, artists=artists, albums=albums)
        await self._cache.set(key, response.model_dump(mode="json"), self._settings.cache_search_ttl)
        return response
