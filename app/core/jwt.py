from datetime import UTC, datetime, timedelta
from typing import Any
from uuid import uuid4

import jwt

from app.core.config import Settings
from app.core.errors import UnauthorizedError


class TokenService:
    def __init__(self, settings: Settings) -> None:
        self._settings = settings

    def create_access_token(self, user_id: str, role: str) -> str:
        now = datetime.now(UTC)
        payload = {
            "sub": user_id,
            "role": role,
            "typ": "access",
            "jti": str(uuid4()),
            "iat": int(now.timestamp()),
            "exp": int((now + timedelta(seconds=self._settings.jwt_access_ttl_seconds)).timestamp()),
        }
        return jwt.encode(payload, self._settings.app_secret_key, algorithm=self._settings.jwt_algorithm)

    def create_refresh_token(self, user_id: str, jti: str) -> str:
        now = datetime.now(UTC)
        payload = {
            "sub": user_id,
            "typ": "refresh",
            "jti": jti,
            "iat": int(now.timestamp()),
            "exp": int((now + timedelta(seconds=self._settings.jwt_refresh_ttl_seconds)).timestamp()),
        }
        return jwt.encode(payload, self._settings.app_secret_key, algorithm=self._settings.jwt_algorithm)

    def decode(self, token: str, expected_type: str) -> dict[str, Any]:
        try:
            payload = jwt.decode(
                token,
                self._settings.app_secret_key,
                algorithms=[self._settings.jwt_algorithm],
            )
        except jwt.PyJWTError as exc:
            raise UnauthorizedError("Invalid token") from exc
        if payload.get("typ") != expected_type:
            raise UnauthorizedError("Invalid token")
        return payload
