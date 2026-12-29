import base64
import json
from datetime import datetime
from typing import Any
from uuid import UUID

from app.core.errors import ValidationAppError


def encode_cursor(payload: dict[str, Any]) -> str:
    raw = json.dumps(payload, separators=(",", ":"), default=str).encode("utf-8")
    return base64.urlsafe_b64encode(raw).decode("ascii")


def decode_cursor(cursor: str | None) -> dict[str, Any] | None:
    if not cursor:
        return None
    try:
        raw = base64.urlsafe_b64decode(cursor.encode("ascii"))
        data = json.loads(raw.decode("utf-8"))
    except (ValueError, json.JSONDecodeError) as exc:
        raise ValidationAppError("Invalid cursor") from exc
    if not isinstance(data, dict):
        raise ValidationAppError("Invalid cursor")
    return data


def cursor_datetime(data: dict[str, Any], key: str = "t") -> datetime:
    try:
        return datetime.fromisoformat(str(data[key]))
    except (KeyError, ValueError) as exc:
        raise ValidationAppError("Invalid cursor") from exc


def cursor_uuid(data: dict[str, Any], key: str = "id") -> UUID:
    try:
        return UUID(str(data[key]))
    except (KeyError, ValueError) as exc:
        raise ValidationAppError("Invalid cursor") from exc


def clamp_limit(limit: int, default: int = 20, maximum: int = 50) -> int:
    if limit <= 0:
        return default
    return min(limit, maximum)
