from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.errors import ConflictError, ValidationAppError
from app.models.track import Track
from app.models.user import User
from app.repositories.genre_repo import GenreRepository
from app.repositories.track_repo import TrackRepository
from app.schemas.upload import TrackUploadInitRequest, UploadInitResponse
from app.services.catalog_write import CatalogWriteService
from app.services.genre_tagger import assign_genres
from app.storage.keys import track_object_key
from app.storage.mime import audio_ext
from app.storage.protocol import StorageClient


class TrackUploadInitService:
    def __init__(
        self,
        session: AsyncSession,
        storage: StorageClient,
        settings: Settings,
    ) -> None:
        self._session = session
        self._storage = storage
        self._settings = settings
        self._tracks = TrackRepository(session)
        self._genres = GenreRepository(session)
        self._catalog = CatalogWriteService(session)

    async def init(self, user: User, payload: TrackUploadInitRequest) -> UploadInitResponse:
        if payload.size_bytes > self._settings.upload_max_track_bytes:
            raise ValidationAppError("File is too large")
        ext = audio_ext(payload.mime_type)
        genres = await self._genres.get_many(payload.genre_ids)
        if len(genres) != len(set(payload.genre_ids)):
            raise ValidationAppError("Unknown genre")
        duplicate = await self._tracks.find_duplicate(payload.title, payload.artist_name)
        if duplicate is not None:
            raise ConflictError(
                "Track already exists", {"track_id": str(duplicate[0]), "status": duplicate[1]}
            )
        artist = await self._catalog.get_or_create_artist(payload.artist_name)
        album_id = None
        if payload.album_title:
            album = await self._catalog.get_or_create_album(payload.album_title, artist.id)
            album_id = album.id
        source = "admin_upload" if user.role == "admin" else "user_upload"
        status = "approved" if user.role == "admin" else "pending"
        track = Track(
            title=payload.title,
            artist_id=artist.id,
            album_id=album_id,
            mime_type=payload.mime_type,
            size_bytes=payload.size_bytes,
            status="pending",
            uploaded_by=user.id,
            source=source,
        )
        await self._tracks.add(track)
        key = track_object_key(track.id, ext)
        track.file_key = key
        await self._tracks.add_artist_link(track.id, artist.id)
        for genre in genres:
            await self._tracks.add_genre(track.id, genre.id)
        if not genres:
            await assign_genres(self._session, self._tracks, track.id, payload.title, payload.artist_name)
        await self._session.commit()
        url = await self._storage.presign_put(key, payload.mime_type, self._settings.r2_presign_ttl_seconds)
        return UploadInitResponse(
            upload_id=track.id,
            object_key=key,
            upload_url=url,
            expires_in=self._settings.r2_presign_ttl_seconds,
        )

