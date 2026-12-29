from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.errors import ConflictError
from app.core.passwords import PasswordService
from app.models.user import User
from app.repositories.user_repo import UserRepository
from app.schemas.auth_request import RegisterRequest
from app.schemas.auth_response import UserResponse


class AuthRegisterService:
    def __init__(self, session: AsyncSession, passwords: PasswordService) -> None:
        self._session = session
        self._users = UserRepository(session)
        self._passwords = passwords

    async def register(self, payload: RegisterRequest) -> UserResponse:
        existing = await self._users.get_by_email(payload.email.lower())
        if existing is not None:
            raise ConflictError("Email already registered")
        user = User(
            email=payload.email.lower(),
            password_hash=self._passwords.hash(payload.password),
            display_name=payload.display_name,
            role="user",
        )
        try:
            await self._users.add(user)
            await self._session.commit()
        except IntegrityError as exc:
            await self._session.rollback()
            raise ConflictError("Email already registered") from exc
        await self._session.refresh(user)
        return UserResponse.model_validate(user)
