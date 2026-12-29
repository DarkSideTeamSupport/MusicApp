from datetime import UTC, datetime, timedelta
from uuid import uuid4

from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.errors import UnauthorizedError
from app.core.jwt import TokenService
from app.models.refresh_token import RefreshToken
from app.models.user import User
from app.repositories.token_repo import TokenRepository
from app.repositories.user_repo import UserRepository
from app.schemas.auth_response import TokenPairResponse


class AuthTokenService:
    def __init__(self, session: AsyncSession, settings: Settings, tokens: TokenService) -> None:
        self._session = session
        self._settings = settings
        self._tokens = tokens
        self._token_repo = TokenRepository(session)
        self._users = UserRepository(session)

    async def issue_pair(self, user: User) -> TokenPairResponse:
        jti = str(uuid4())
        refresh = RefreshToken(
            user_id=user.id,
            jti=jti,
            expires_at=datetime.now(UTC) + timedelta(seconds=self._settings.jwt_refresh_ttl_seconds),
        )
        await self._token_repo.add(refresh)
        await self._session.commit()
        return TokenPairResponse(
            access_token=self._tokens.create_access_token(str(user.id), user.role),
            refresh_token=self._tokens.create_refresh_token(str(user.id), jti),
            expires_in=self._settings.jwt_access_ttl_seconds,
        )

    async def rotate(self, refresh_token: str) -> TokenPairResponse:
        payload = self._tokens.decode(refresh_token, "refresh")
        stored = await self._token_repo.get_active(payload["jti"])
        if stored is None:
            raise UnauthorizedError("Invalid token")
        user = await self._users.get_by_id(stored.user_id)
        if user is None:
            raise UnauthorizedError("Invalid token")
        await self._token_repo.revoke(stored.jti)
        return await self.issue_pair(user)
