from fastapi import APIRouter
from fastapi.responses import ORJSONResponse

router = APIRouter()


@router.get("/health")
async def health() -> ORJSONResponse:
    return ORJSONResponse({"status": "ok"})
