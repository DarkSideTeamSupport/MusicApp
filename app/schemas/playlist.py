from datetime import datetime
from uuid import UUID

from pydantic import Field

from app.schemas.common import OrmModel, StrictModel
from app.schemas.track_list import TrackListItem


class PlaylistCreateRequest(StrictModel):
    title: str = Field(min_length=1, max_length=120)
    description: str | None = Field(default=None, max_length=2000)
    is_public: bool = False


class PlaylistUpdateRequest(StrictModel):
    title: str | None = Field(default=None, min_length=1, max_length=120)
    description: str | None = Field(default=None, max_length=2000)
    is_public: bool | None = None


class PlaylistTrackAddRequest(StrictModel):
    track_id: UUID


class PlaylistReorderRequest(StrictModel):
    track_ids: list[UUID] = Field(min_length=1, max_length=500)


class PlaylistListItem(OrmModel):
    id: UUID
    title: str
    is_public: bool
    owner_id: UUID
    created_at: datetime


class PlaylistDetail(OrmModel):
    id: UUID
    title: str
    description: str | None = None
    is_public: bool
    owner_id: UUID
    created_at: datetime
    tracks: list[TrackListItem] = []
