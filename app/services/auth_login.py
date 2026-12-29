from datetime import UTC, datetime, timedelta

from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.errors import UnauthorizedError
from app.core.passwords import PasswordService
from app.repositories.user_repo import UserRepository
from app.schemas.auth_request import LoginRequest
from app.schemas.auth_response import TokenPairResponse
from app.services.auth_tokens import AuthTokenService

_GENERIC = "Invalid email or password"


class AuthLoginService:
    def __init__(
        self,
        session: AsyncSession,
        settings: Settings,
        passwords: PasswordService,
        tokens: AuthTokenService,
    ) -> None:
        self._session = session
        self._settings = settings
        self._passwords = passwords
        self._tokens = tokens
        self._users = UserRepository(session)

    async def login(self, payload: LoginRequest) -> TokenPairResponse:
        user = await self._users.get_by_email(payload.email.lower())
        dummy_hash = (
            "$argon2id$v=19$m=65536,t=3,p=2$c29tZXNhbHRzb21lc2FsdA$"
            "dGVzdGhhc2h0ZXN0aGFzaHRlc3RoYXNodGVzdGhhc2g"
        )
        if user is None:
            self._passwords.verify(dummy_hash, payload.password)
            raise UnauthorizedError(_GENERIC)
        now = datetime.now(UTC)
        if user.locked_until is not None and user.locked_until > now:
            raise UnauthorizedError(_GENERIC)
        if not self._passwords.verify(user.password_hash, payload.password):
            locked_until = None
            if user.failed_login_count + 1 >= self._settings.login_max_failures:
                locked_until = now + timedelta(seconds=self._settings.login_lock_base_seconds)
            await self._users.record_login_failure(user, locked_until)
            await self._session.commit()
            raise UnauthorizedError(_GENERIC)
        if self._passwords.needs_rehash(user.password_hash):
            user.password_hash = self._passwords.hash(payload.password)
        await self._users.reset_login_failures(user)
        return await self._tokens.issue_pair(user)
