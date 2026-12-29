from typing import Annotated

from fastapi import APIRouter, Depends, Query, Request
from fastapi.responses import Response

from app.core.deps import get_storage
from app.core.errors import ForbiddenError, NotFoundError
from app.storage.local_disk import LocalDiskStorage
from app.storage.protocol import StorageClient

router = APIRouter(tags=["storage"])


def _local(storage: StorageClient) -> LocalDiskStorage:
    if not isinstance(storage, LocalDiskStorage):
        raise NotFoundError("Local storage is disabled")
    return storage


@router.put("/storage/object/{key:path}")
async def put_object(
    key: str,
    request: Request,
    storage: Annotated[StorageClient, Depends(get_storage)],
    exp: int = Query(),
    sig: str = Query(),
    ct: str = Query(default="application/octet-stream"),
) -> dict[str, str]:
    local = _local(storage)
    if not local.verify("PUT", key, exp, ct, sig):
        raise ForbiddenError("Invalid upload signature")
    body = await request.body()
    await local.put_bytes(key, body, ct)
    return {"status": "ok"}


@router.get("/storage/object/{key:path}")
async def get_object(
    key: str,
    storage: Annotated[StorageClient, Depends(get_storage)],
    exp: int = Query(),
    sig: str = Query(),
    ct: str = Query(default=""),
) -> Response:
    local = _local(storage)
    if not local.verify("GET", key, exp, ct, sig):
        raise ForbiddenError("Invalid download signature")
    head = await local.head(key)
    if head is None:
        raise NotFoundError("Object not found")
    data = await local.get_range(key, 0, int(head["size"]) - 1)
    return Response(content=data, media_type=str(head["content_type"]))
