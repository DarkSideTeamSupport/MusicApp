import hashlib
import json
from typing import Any
from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.errors import ConflictError, ValidationAppError
from app.repositories.idempotency_repo import IdempotencyRepository


def hash_payload(payload: Any) -> str:
    raw = json.dumps(payload, sort_keys=True, default=str).encode("utf-8")
    return hashlib.sha256(raw).hexdigest()


class IdempotencyService:
    def __init__(self, session: AsyncSession, settings: Settings) -> None:
        self._session = session
        self._settings = settings
        self._repo = IdempotencyRepository(session)

    async def begin(
        self, user_id: UUID, key: str | None, endpoint: str, payload: Any
    ) -> tuple[UUID | None, dict | None, int | None]:
        if not key:
            raise ValidationAppError("Idempotency-Key is required")
        if len(key) > 128:
            raise ValidationAppError("Idempotency-Key is too long")
        request_hash = hash_payload(payload)
        existing = await self._repo.get(user_id, key, endpoint)
        if existing is not None:
            if existing.request_hash != request_hash:
                raise ConflictError("Idempotency-Key reuse with different payload")
            if existing.response_body is not None and existing.response_status is not None:
                return None, existing.response_body, existing.response_status
            raise ConflictError("Request with this Idempotency-Key is in progress")
        reserved = await self._repo.reserve(
            user_id, key, endpoint, request_hash, self._settings.idempotency_ttl_seconds
        )
        if reserved is None:
            existing = await self._repo.get(user_id, key, endpoint)
            if existing and existing.response_body is not None and existing.response_status is not None:
                return None, existing.response_body, existing.response_status
            raise ConflictError("Request with this Idempotency-Key is in progress")
        await self._session.commit()
        return reserved.id, None, None

    async def finish(self, row_id: UUID, status: int, body: dict) -> None:
        await self._repo.save_response(row_id, status, body)
        await self._session.commit()
