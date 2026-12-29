from pydantic import EmailStr, Field

from app.schemas.common import StrictModel


class RegisterRequest(StrictModel):
    email: EmailStr
    password: str = Field(min_length=8, max_length=128)
    display_name: str = Field(min_length=1, max_length=80)


class LoginRequest(StrictModel):
    email: EmailStr
    password: str = Field(min_length=8, max_length=128)


class RefreshRequest(StrictModel):
    refresh_token: str = Field(min_length=20, max_length=2048)
