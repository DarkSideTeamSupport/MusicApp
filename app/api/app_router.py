from typing import Annotated

from fastapi import APIRouter, Depends
from fastapi.responses import ORJSONResponse

from app.core.config import Settings, get_settings

router = APIRouter(tags=["app"])


@router.get("/app/android")
async def android_app(settings: Annotated[Settings, Depends(get_settings)]) -> ORJSONResponse:
    return ORJSONResponse(
        {
            "version_code": settings.android_version_code,
            "version_name": settings.android_version_name,
            "apk_url": settings.android_apk_url,
            "message": settings.android_update_message,
        }
    )
