from datetime import UTC, datetime, timedelta
from uuid import UUID

from sqlalchemy import delete, select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.idempotency import IdempotencyKey


class IdempotencyRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def get(self, user_id: UUID, key: str, endpoint: str) -> IdempotencyKey | None:
        stmt = select(IdempotencyKey).where(
            IdempotencyKey.user_id == user_id,
            IdempotencyKey.key == key,
            IdempotencyKey.endpoint == endpoint,
            IdempotencyKey.expires_at > datetime.now(UTC),
        )
        result = await self._session.execute(stmt)
        return result.scalar_one_or_none()

    async def reserve(
        self, user_id: UUID, key: str, endpoint: str, request_hash: str, ttl_seconds: int
    ) -> IdempotencyKey | None:
        stmt = (
            insert(IdempotencyKey)
            .values(
                user_id=user_id,
                key=key,
                endpoint=endpoint,
                request_hash=request_hash,
                expires_at=datetime.now(UTC) + timedelta(seconds=ttl_seconds),
            )
            .on_conflict_do_nothing(constraint="uq_idempotency_user_key_endpoint")
            .returning(IdempotencyKey)
        )
        result = await self._session.execute(stmt)
        return result.scalar_one_or_none()

    async def save_response(
        self, row_id: UUID, status: int, body: dict
    ) -> None:
        row = await self._session.get(IdempotencyKey, row_id)
        if row is None:
            return
        row.response_status = status
        row.response_body = body
        await self._session.flush()

    async def delete_expired(self) -> int:
        result = await self._session.execute(
            delete(IdempotencyKey).where(IdempotencyKey.expires_at <= datetime.now(UTC))
        )
        return result.rowcount or 0
