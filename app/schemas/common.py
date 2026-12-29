from typing import Generic, TypeVar
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field

T = TypeVar("T")


class StrictModel(BaseModel):
    model_config = ConfigDict(extra="forbid")


class OrmModel(BaseModel):
    model_config = ConfigDict(from_attributes=True, extra="forbid")


class CursorPage(StrictModel, Generic[T]):
    items: list[T]
    next_cursor: str | None = None


class IdResponse(StrictModel):
    id: UUID


class LimitQuery(StrictModel):
    cursor: str | None = None
    limit: int = Field(default=20, ge=1, le=50)
