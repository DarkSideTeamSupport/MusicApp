from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.errors import ForbiddenError, NotFoundError, ValidationAppError
from app.models.user import User
from app.repositories.album_repo import AlbumRepository
from app.repositories.playlist_repo import PlaylistRepository
from app.repositories.track_repo import TrackRepository
from app.schemas.upload import CoverUploadCompleteRequest, CoverUploadInitRequest, UploadInitResponse
from app.storage.keys import album_cover_key, playlist_cover_key, track_cover_key
from app.storage.mime import cover_ext, detect_cover_mime
from app.storage.protocol import StorageClient


class CoverUploadService:
    def __init__(self, session: AsyncSession, storage: StorageClient, settings: Settings) -> None:
        self._session = session
        self._storage = storage
        self._settings = settings
        self._tracks = TrackRepository(session)
        self._albums = AlbumRepository(session)
        self._playlists = PlaylistRepository(session)

    async def init(self, user: User, payload: CoverUploadInitRequest) -> UploadInitResponse:
        if payload.size_bytes > self._settings.upload_max_cover_bytes:
            raise ValidationAppError("File is too large")
        ext = cover_ext(payload.mime_type)
        key = await self._authorize_and_key(user, payload.target_type, payload.target_id, ext)
        url = await self._storage.presign_put(key, payload.mime_type, self._settings.r2_presign_ttl_seconds)
        return UploadInitResponse(
            upload_id=payload.target_id,
            object_key=key,
            upload_url=url,
            expires_in=self._settings.r2_presign_ttl_seconds,
        )

    async def complete(self, user: User, payload: CoverUploadCompleteRequest) -> dict[str, str]:
        await self._authorize_and_key(user, payload.target_type, payload.target_id, "jpg")
        folder = {"track": "tracks", "album": "albums", "playlist": "playlists"}[payload.target_type]
        expected_prefix = f"covers/{folder}/{payload.target_id}/"
        if not payload.object_key.startswith(expected_prefix):
            raise ValidationAppError("Invalid object key")
        head = await self._storage.head(payload.object_key)
        if head is None:
            raise ValidationAppError("Object is missing in storage")
        header = await self._storage.get_range(payload.object_key, 0, 31)
        if detect_cover_mime(header) is None:
            raise ValidationAppError("Invalid cover type")
        await self._assign_key(payload.target_type, payload.target_id, payload.object_key)
        await self._session.commit()
        return {"status": "ok"}

    async def _authorize_and_key(self, user: User, target_type: str, target_id: UUID, ext: str) -> str:
        if target_type == "track":
            track = await self._tracks.get(target_id)
            if track is None:
                raise NotFoundError("Track not found")
            if track.uploaded_by != user.id and user.role != "admin":
                raise ForbiddenError("Not your track")
            return track_cover_key(target_id, ext)
        if target_type == "album":
            if user.role != "admin":
                raise ForbiddenError("Admin only")
            album = await self._albums.get(target_id)
            if album is None:
                raise NotFoundError("Album not found")
            return album_cover_key(target_id, ext)
        playlist = await self._playlists.get(target_id)
        if playlist is None:
            raise NotFoundError("Playlist not found")
        if playlist.owner_id != user.id and user.role != "admin":
            raise ForbiddenError("Not your playlist")
        return playlist_cover_key(target_id, ext)

    async def _assign_key(self, target_type: str, target_id: UUID, key: str) -> None:
        if target_type == "track":
            track = await self._tracks.get(target_id)
            if track:
                track.cover_key = key
        elif target_type == "album":
            album = await self._albums.get(target_id)
            if album:
                album.cover_key = key
        else:
            playlist = await self._playlists.get(target_id)
            if playlist:
                playlist.cover_key = key


