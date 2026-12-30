import hmac
from collections.abc import AsyncIterator
from typing import Annotated
from uuid import UUID

from fastapi import Depends, Header, Query, Request
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from redis.asyncio import Redis
from sqlalchemy.ext.asyncio import AsyncSession

from app.cache.layered import LayeredCache
from app.core.config import Settings, get_settings
from app.core.database import get_session_factory
from app.core.errors import ForbiddenError, UnauthorizedError
from app.core.jwt import TokenService
from app.core.passwords import PasswordService
from app.models.user import User
from app.repositories.user_repo import UserRepository
from app.storage.protocol import StorageClient
from app.workers.queue import JobQueue

bearer = HTTPBearer(auto_error=False)


async def get_db() -> AsyncIterator[AsyncSession]:
    factory = get_session_factory()
    async with factory() as session:
        yield session


def get_cache(request: Request) -> LayeredCache:
    return request.app.state.cache


def get_storage(request: Request) -> StorageClient:
    return request.app.state.storage


def get_queue(request: Request) -> JobQueue:
    return request.app.state.queue


def get_redis(request: Request) -> Redis:
    return request.app.state.redis


def get_tokens(settings: Annotated[Settings, Depends(get_settings)]) -> TokenService:
    return TokenService(settings)


def get_passwords() -> PasswordService:
    return PasswordService()


async def get_current_user(
    creds: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer)],
    session: Annotated[AsyncSession, Depends(get_db)],
    tokens: Annotated[TokenService, Depends(get_tokens)],
) -> User:
    if creds is None:
        raise UnauthorizedError()
    payload = tokens.decode(creds.credentials, "access")
    user = await UserRepository(session).get_by_id(UUID(payload["sub"]))
    if user is None:
        raise UnauthorizedError()
    return user


async def get_optional_user(
    creds: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer)],
    session: Annotated[AsyncSession, Depends(get_db)],
    tokens: Annotated[TokenService, Depends(get_tokens)],
) -> User | None:
    if creds is None:
        return None
    try:
        payload = tokens.decode(creds.credentials, "access")
    except UnauthorizedError:
        return None
    return await UserRepository(session).get_by_id(UUID(payload["sub"]))


async def require_admin(user: Annotated[User, Depends(get_current_user)]) -> User:
    if user.role != "admin":
        raise ForbiddenError("Admin only")
    return user


def get_idempotency_key(
    idempotency_key: Annotated[str | None, Header(alias="Idempotency-Key")] = None,
) -> str | None:
    return idempotency_key


async def require_stream_access(
    request: Request,
    settings: Annotated[Settings, Depends(get_settings)],
    key: Annotated[str | None, Query(max_length=200)] = None,
) -> None:
    if not settings.app_private_mode:
        return
    provided = request.headers.get("X-Access-Key") or key
    if provided and any(
        hmac.compare_digest(provided, allowed) for allowed in settings.stream_key_list
    ):
        return
    raise ForbiddenError("Stream access key required")
