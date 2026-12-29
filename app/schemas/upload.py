from uuid import UUID

from pydantic import Field

from app.schemas.common import StrictModel


class TrackUploadInitRequest(StrictModel):
    title: str = Field(min_length=1, max_length=200)
    artist_name: str = Field(min_length=1, max_length=200)
    album_title: str | None = Field(default=None, max_length=200)
    genre_ids: list[UUID] = Field(default_factory=list, max_length=8)
    mime_type: str = Field(min_length=3, max_length=80)
    size_bytes: int = Field(gt=0)


class CoverUploadInitRequest(StrictModel):
    target_type: str = Field(pattern="^(track|album|playlist)$")
    target_id: UUID
    mime_type: str = Field(min_length=3, max_length=80)
    size_bytes: int = Field(gt=0)


class UploadInitResponse(StrictModel):
    upload_id: UUID
    object_key: str
    upload_url: str
    expires_in: int


class TrackUploadCompleteRequest(StrictModel):
    track_id: UUID


class CoverUploadCompleteRequest(StrictModel):
    target_type: str = Field(pattern="^(track|album|playlist)$")
    target_id: UUID
    object_key: str = Field(min_length=8, max_length=512)


class UploadCompleteResponse(StrictModel):
    id: UUID
    status: str
