from datetime import datetime
from uuid import UUID

from app.schemas.common import OrmModel, StrictModel


class TokenPairResponse(StrictModel):
    access_token: str
    refresh_token: str
    token_type: str = "bearer"
    expires_in: int


class UserResponse(OrmModel):
    id: UUID
    email: str
    display_name: str
    role: str
    created_at: datetime
