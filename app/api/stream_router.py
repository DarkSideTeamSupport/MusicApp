from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Header
from fastapi.responses import RedirectResponse, Response
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.deps import (
    get_cache,
    get_current_user,
    get_db,
    get_optional_user,
    get_storage,
    require_stream_access,
)
from app.models.user import User
from app.schemas.play import PlayRequest, PlayResponse
from app.services.audio_range import parse_range
from app.services.play_service import PlayService
from app.services.stream_service import StreamService
from app.storage.protocol import StorageClient

router = APIRouter(tags=["stream"])


@router.get("/tracks/{track_id}/stream", dependencies=[Depends(require_stream_access)])
async def stream_track(
    track_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    user: Annotated[User | None, Depends(get_optional_user)],
) -> RedirectResponse:
    url = await StreamService(session, storage, cache, settings).resolve_url(track_id, user)
    return RedirectResponse(url=url, status_code=302)


@router.get("/tracks/{track_id}/audio", dependencies=[Depends(require_stream_access)])
async def audio_track(
    track_id: UUID,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    settings: Annotated[Settings, Depends(get_settings)],
    user: Annotated[User | None, Depends(get_optional_user)],
    range_header: Annotated[str | None, Header(alias="Range")] = None,
) -> Response:
    key, head = await StreamService(session, storage, cache, settings).open_object(track_id, user)
    size = int(head["size"])
    start, end, partial = parse_range(range_header, size)
    data = await storage.get_range(key, start, end) if size else b""
    headers = {
        "Accept-Ranges": "bytes",
        "Content-Length": str(len(data)),
        "Content-Range": f"bytes {start}-{end}/{size}",
    }
    return Response(
        content=data,
        status_code=206 if partial else 200,
        headers=headers,
        media_type=str(head.get("content_type") or "audio/mpeg"),
    )


@router.post("/tracks/{track_id}/play", response_model=PlayResponse)
async def play_track(
    track_id: UUID,
    payload: PlayRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    user: Annotated[User, Depends(get_current_user)],
) -> PlayResponse:
    return await PlayService(session).record(user, track_id, payload.play_id)
