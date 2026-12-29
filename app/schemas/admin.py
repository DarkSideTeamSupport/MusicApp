from datetime import date
from uuid import UUID

from pydantic import Field

from app.schemas.common import StrictModel


class TrackStatusUpdateRequest(StrictModel):
    status: str = Field(pattern="^(approved|rejected)$")
    moderation_reason: str | None = Field(default=None, max_length=500)


class ArtistWriteRequest(StrictModel):
    name: str = Field(min_length=1, max_length=200)
    bio: str | None = Field(default=None, max_length=4000)


class AlbumWriteRequest(StrictModel):
    title: str = Field(min_length=1, max_length=200)
    artist_id: UUID
    release_date: date | None = None


class GenreWriteRequest(StrictModel):
    name: str = Field(min_length=1, max_length=80)
    slug: str = Field(min_length=1, max_length=80, pattern="^[a-z0-9-]+$")


class UserRoleUpdateRequest(StrictModel):
    role: str = Field(pattern="^(user|admin)$")
