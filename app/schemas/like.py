from app.schemas.common import StrictModel


class LikeResponse(StrictModel):
    liked: bool
    likes_count: int
