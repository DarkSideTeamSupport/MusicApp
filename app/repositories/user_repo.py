from datetime import datetime
from uuid import UUID

from sqlalchemy import select, update
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.user import User


class UserRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def get_by_id(self, user_id: UUID) -> User | None:
        return await self._session.get(User, user_id)

    async def get_by_email(self, email: str) -> User | None:
        result = await self._session.execute(select(User).where(User.email == email))
        return result.scalar_one_or_none()

    async def add(self, user: User) -> User:
        self._session.add(user)
        await self._session.flush()
        return user

    async def record_login_failure(self, user: User, locked_until: datetime | None) -> None:
        user.failed_login_count += 1
        user.locked_until = locked_until
        await self._session.flush()

    async def reset_login_failures(self, user: User) -> None:
        user.failed_login_count = 0
        user.locked_until = None
        await self._session.flush()

    async def list_users(self, limit: int, cursor_created: datetime | None, cursor_id: UUID | None) -> list[User]:
        stmt = select(User).order_by(User.created_at.desc(), User.id.desc()).limit(limit)
        if cursor_created is not None and cursor_id is not None:
            stmt = stmt.where(
                (User.created_at < cursor_created)
                | ((User.created_at == cursor_created) & (User.id < cursor_id))
            )
        result = await self._session.execute(stmt)
        return list(result.scalars().all())

    async def set_role(self, user_id: UUID, role: str) -> None:
        await self._session.execute(update(User).where(User.id == user_id).values(role=role))
