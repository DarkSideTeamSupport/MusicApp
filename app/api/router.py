from fastapi import APIRouter

from app.api.admin_catalog_router import router as admin_catalog_router
from app.api.admin_import_router import router as admin_import_router
from app.api.admin_tracks_router import router as admin_tracks_router
from app.api.admin_users_router import router as admin_users_router
from app.api.app_router import router as app_router
from app.api.auth_router import me_router, router as auth_router
from app.api.catalog_router import router as catalog_router
from app.api.external_download_router import router as external_download_router
from app.api.health import router as health_router
from app.api.likes_router import router as likes_router
from app.api.playlist_import_router import router as playlist_import_router
from app.api.playlist_tracks_router import router as playlist_tracks_router
from app.api.playlists_router import router as playlists_router
from app.api.recommendations_router import router as recommendations_router
from app.api.search_router import router as search_router
from app.api.storage_router import router as storage_router
from app.api.stream_router import router as stream_router
from app.api.tracks_router import router as tracks_router
from app.api.uploads_router import router as uploads_router

api_router = APIRouter()
api_router.include_router(health_router)
api_router.include_router(app_router)
api_router.include_router(auth_router)
api_router.include_router(me_router)
api_router.include_router(tracks_router)
api_router.include_router(catalog_router)
api_router.include_router(search_router)
api_router.include_router(external_download_router)
api_router.include_router(likes_router)
api_router.include_router(playlists_router)
api_router.include_router(playlist_tracks_router)
api_router.include_router(playlist_import_router)
api_router.include_router(recommendations_router)
api_router.include_router(uploads_router)
api_router.include_router(stream_router)
api_router.include_router(storage_router)
api_router.include_router(admin_tracks_router)
api_router.include_router(admin_catalog_router)
api_router.include_router(admin_import_router)
api_router.include_router(admin_users_router)
