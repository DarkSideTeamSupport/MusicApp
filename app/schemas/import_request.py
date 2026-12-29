from uuid import UUID

from pydantic import Field

from app.schemas.common import StrictModel


class ImportCandidate(StrictModel):
    provider: str
    remote_id: str
    title: str
    artist: str
    source_url: str
    license_url: str | None = None
    mime_type: str | None = None
    size_bytes: int | None = None
    duration_sec: int | None = None
    importable: bool
    block_reason: str | None = None


class ImportSearchResponse(StrictModel):
    provider: str
    items: list[ImportCandidate]


class ImportProvidersResponse(StrictModel):
    providers: list[str]


class ImportTrackRequest(StrictModel):
    provider: str = Field(min_length=1, max_length=40)
    remote_id: str = Field(min_length=1, max_length=300)
    genre_ids: list[UUID] = Field(default_factory=list, max_length=8)


class ImportResult(StrictModel):
    id: UUID
    status: str
    deduplicated: bool = False
