from uuid import UUID

from pydantic import Field

from app.schemas.common import StrictModel


class ExternalCandidate(StrictModel):
    provider: str
    remote_id: str
    title: str
    artist: str
    duration_sec: int | None = None
    album: str | None = None


class ProviderError(StrictModel):
    provider: str
    reason: str


class ExternalSearchResponse(StrictModel):
    items: list[ExternalCandidate]
    provider_errors: list[ProviderError] = []


class ExternalDownloadRequest(StrictModel):
    provider: str | None = Field(default=None, max_length=40)
    remote_id: str = Field(min_length=1, max_length=200)
    title: str | None = Field(default=None, max_length=200)
    artist: str | None = Field(default=None, max_length=200)


class ExternalDownloadResult(StrictModel):
    id: UUID
    status: str
    title: str
    artist: str
    deduplicated: bool = False
