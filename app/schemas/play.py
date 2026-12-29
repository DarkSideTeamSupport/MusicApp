from pydantic import Field

from app.schemas.common import StrictModel


class PlayRequest(StrictModel):
    play_id: str = Field(min_length=8, max_length=64)


class PlayResponse(StrictModel):
    counted: bool
    plays_count: int
