from typing import Annotated

from fastapi import APIRouter, Depends, Request
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings, get_settings
from app.core.deps import get_current_user, get_db, get_idempotency_key, get_queue, get_storage
from app.middleware.rate_limit import enforce_rate_limit, limit_for
from app.models.user import User
from app.schemas.upload import (
    CoverUploadCompleteRequest,
    CoverUploadInitRequest,
    TrackUploadCompleteRequest,
    TrackUploadInitRequest,
    UploadCompleteResponse,
    UploadInitResponse,
)
from app.services.cover_upload import CoverUploadService
from app.services.idempotency_service import IdempotencyService
from app.services.upload_complete import TrackUploadCompleteService
from app.services.upload_init import TrackUploadInitService
from app.storage.protocol import StorageClient
from app.workers.queue import JobQueue

router = APIRouter(prefix="/uploads", tags=["uploads"])


@router.post("/track/init", response_model=UploadInitResponse)
async def init_track_upload(
    payload: TrackUploadInitRequest,
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    user: Annotated[User, Depends(get_current_user)],
    settings: Annotated[Settings, Depends(get_settings)],
    idem_key: Annotated[str | None, Depends(get_idempotency_key)],
) -> UploadInitResponse:
    await enforce_rate_limit(request, "upload", limit_for(settings, "upload"))
    idem = IdempotencyService(session, settings)
    row_id, cached, _ = await idem.begin(
        user.id, idem_key, "POST /uploads/track/init", payload.model_dump(mode="json")
    )
    if cached is not None:
        return UploadInitResponse.model_validate(cached)
    result = await TrackUploadInitService(session, storage, settings).init(user, payload)
    if row_id is not None:
        await idem.finish(row_id, 200, result.model_dump(mode="json"))
    return result


@router.post("/track/complete", response_model=UploadCompleteResponse)
async def complete_track_upload(
    payload: TrackUploadCompleteRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    queue: Annotated[JobQueue, Depends(get_queue)],
    user: Annotated[User, Depends(get_current_user)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> UploadCompleteResponse:
    return await TrackUploadCompleteService(session, storage, settings, queue).complete(user, payload.track_id)


@router.post("/cover/init", response_model=UploadInitResponse)
async def init_cover_upload(
    payload: CoverUploadInitRequest,
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    user: Annotated[User, Depends(get_current_user)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> UploadInitResponse:
    await enforce_rate_limit(request, "upload", limit_for(settings, "upload"))
    return await CoverUploadService(session, storage, settings).init(user, payload)


@router.post("/cover/complete")
async def complete_cover_upload(
    payload: CoverUploadCompleteRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    storage: Annotated[StorageClient, Depends(get_storage)],
    user: Annotated[User, Depends(get_current_user)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> dict[str, str]:
    return await CoverUploadService(session, storage, settings).complete(user, payload)
