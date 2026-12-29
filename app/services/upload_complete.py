from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.errors import ForbiddenError, NotFoundError, ValidationAppError
from app.models.user import User
from app.repositories.track_repo import TrackRepository
from app.schemas.upload import UploadCompleteResponse
from app.storage.mime import detect_audio_mime
from app.storage.protocol import StorageClient
from app.workers.queue import JobQueue


class TrackUploadCompleteService:
    def __init__(
        self,
        session: AsyncSession,
        storage: StorageClient,
        settings: Settings,
        queue: JobQueue,
    ) -> None:
        self._session = session
        self._storage = storage
        self._settings = settings
        self._queue = queue
        self._tracks = TrackRepository(session)

    async def complete(self, user: User, track_id: UUID) -> UploadCompleteResponse:
        track = await self._tracks.get_for_update(track_id)
        if track is None:
            raise NotFoundError("Track not found")
        if track.uploaded_by != user.id and user.role != "admin":
            raise ForbiddenError("Not your upload")
        if track.duration_sec is not None:
            return UploadCompleteResponse(id=track.id, status=track.status)
        if not track.file_key:
            raise ValidationAppError("Upload is not initialized")
        head = await self._storage.head(track.file_key)
        if head is None:
            raise ValidationAppError("Object is missing in storage")
        size = int(head["size"])
        if size <= 0 or size > self._settings.upload_max_track_bytes:
            raise ValidationAppError("Invalid object size")
        header = await self._storage.get_range(track.file_key, 0, 31)
        detected = detect_audio_mime(header)
        if detected is None:
            raise ValidationAppError("Invalid media type")
        track.size_bytes = size
        track.mime_type = detected
        if user.role == "admin":
            track.status = "approved"
        await self._session.commit()
        await self._queue.enqueue("extract_track_metadata", str(track.id))
        return UploadCompleteResponse(id=track.id, status=track.status)
