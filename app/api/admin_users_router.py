from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.deps import get_cache, get_db, require_admin
from app.models.user import User
from app.schemas.admin import UserRoleUpdateRequest
from app.schemas.auth_response import UserResponse
from app.schemas.common import CursorPage
from app.services.admin_service import AdminService

router = APIRouter(prefix="/admin", tags=["admin"])


@router.get("/users", response_model=CursorPage[UserResponse], response_model_exclude_none=True)
async def list_users(
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    _: Annotated[User, Depends(require_admin)],
    cursor: str | None = None,
    limit: int = Query(default=20, ge=1, le=50),
) -> CursorPage[UserResponse]:
    return await AdminService(session, cache).list_users(cursor, limit)


@router.patch("/users/{user_id}/role")
async def update_role(
    user_id: UUID,
    payload: UserRoleUpdateRequest,
    session: Annotated[AsyncSession, Depends(get_db)],
    cache: Annotated[LayeredCache, Depends(get_cache)],
    _: Annotated[User, Depends(require_admin)],
) -> dict[str, str]:
    await AdminService(session, cache).set_role(user_id, payload.role)
    return {"role": payload.role}
