from uuid import UUID

from httpx import AsyncClient
from sqlalchemy import text

from app.core.database import get_session_factory


async def register_and_login(client: AsyncClient, email: str, password: str = "password1") -> dict[str, str]:
    await client.post(
        "/auth/register",
        json={"email": email, "password": password, "display_name": "User"},
    )
    response = await client.post("/auth/login", json={"email": email, "password": password})
    data = response.json()
    return {"Authorization": f"Bearer {data['access_token']}", "refresh": data["refresh_token"]}


async def approve_track(track_id: str | UUID) -> None:
    factory = get_session_factory()
    async with factory() as session:
        await session.execute(
            text("UPDATE tracks SET status = 'approved' WHERE id = :id"),
            {"id": str(track_id)},
        )
        await session.commit()
