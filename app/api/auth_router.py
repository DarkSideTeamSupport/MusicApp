from typing import Annotated

from fastapi import APIRouter, Depends, Request
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings, get_settings
from app.core.deps import get_current_user, get_db, get_passwords, get_tokens
from app.core.jwt import TokenService
from app.core.passwords import PasswordService
from app.middleware.rate_limit import enforce_rate_limit, limit_for
from app.models.user import User
from app.schemas.auth_request import LoginRequest, RefreshRequest, RegisterRequest
from app.schemas.auth_response import TokenPairResponse, UserResponse
from app.services.auth_login import AuthLoginService
from app.services.auth_register import AuthRegisterService
from app.services.auth_tokens import AuthTokenService

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/register", response_model=UserResponse, status_code=201)
async def register(
    payload: RegisterRequest,
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    passwords: Annotated[PasswordService, Depends(get_passwords)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> UserResponse:
    await enforce_rate_limit(request, "auth", limit_for(settings, "auth"))
    return await AuthRegisterService(session, passwords).register(payload)


@router.post("/login", response_model=TokenPairResponse)
async def login(
    payload: LoginRequest,
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    passwords: Annotated[PasswordService, Depends(get_passwords)],
    tokens: Annotated[TokenService, Depends(get_tokens)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> TokenPairResponse:
    await enforce_rate_limit(request, "auth", limit_for(settings, "auth"))
    token_service = AuthTokenService(session, settings, tokens)
    return await AuthLoginService(session, settings, passwords, token_service).login(payload)


@router.post("/refresh", response_model=TokenPairResponse)
async def refresh(
    payload: RefreshRequest,
    request: Request,
    session: Annotated[AsyncSession, Depends(get_db)],
    tokens: Annotated[TokenService, Depends(get_tokens)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> TokenPairResponse:
    await enforce_rate_limit(request, "auth", limit_for(settings, "auth"))
    return await AuthTokenService(session, settings, tokens).rotate(payload.refresh_token)


me_router = APIRouter(tags=["auth"])


@me_router.get("/me", response_model=UserResponse)
async def me(user: Annotated[User, Depends(get_current_user)]) -> UserResponse:
    return UserResponse.model_validate(user)
