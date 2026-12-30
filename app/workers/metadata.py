import asyncio
import logging
import tempfile
from pathlib import Path
from uuid import UUID

from mutagen import File as MutagenFile

from app.core.config import get_settings
from app.core.database import get_session_factory
from app.repositories.track_repo import TrackRepository
from app.storage.r2_client import R2StorageClient

logger = logging.getLogger(__name__)


async def _ffprobe_duration(path: str, timeout: int) -> tuple[int | None, int | None]:
    proc = await asyncio.create_subprocess_exec(
        "ffprobe",
        "-v",
        "error",
        "-show_entries",
        "format=duration,bit_rate",
        "-of",
        "default=noprint_wrappers=1",
        path,
        stdout=asyncio.subprocess.PIPE,
        stderr=asyncio.subprocess.PIPE,
    )
    try:
        stdout, _ = await asyncio.wait_for(proc.communicate(), timeout=timeout)
    except TimeoutError:
        proc.kill()
        await proc.wait()
        return None, None
    duration = None
    bitrate = None
    for line in stdout.decode("utf-8", errors="ignore").splitlines():
        if line.startswith("duration="):
            duration = int(float(line.split("=", 1)[1]))
        if line.startswith("bit_rate="):
            bitrate = int(line.split("=", 1)[1]) // 1000
    return duration, bitrate


def _mutagen_meta(path: str) -> tuple[int | None, int | None]:
    audio = MutagenFile(path)
    if audio is None or audio.info is None:
        return None, None
    duration = int(getattr(audio.info, "length", 0) or 0) or None
    bitrate = int(getattr(audio.info, "bitrate", 0) or 0) // 1000 or None
    return duration, bitrate


async def extract_track_metadata(ctx: dict, track_id: str) -> None:
    settings = get_settings()
    factory = get_session_factory()
    storage = R2StorageClient(settings)
    async with factory() as session:
        repo = TrackRepository(session)
        track = await repo.get(UUID(track_id))
        if track is None or not track.file_key:
            return
        with tempfile.TemporaryDirectory() as tmp:
            path = str(Path(tmp) / "audio.bin")
            await storage.download_to_path(track.file_key, path)
            duration, bitrate = await asyncio.to_thread(_mutagen_meta, path)
            if duration is None:
                duration, bitrate = await _ffprobe_duration(path, settings.ffprobe_timeout_seconds)
        if duration is None:
            track.status = "rejected"
            track.moderation_reason = "INVALID_MEDIA"
        elif duration > settings.upload_max_duration_sec:
            track.status = "rejected"
            track.moderation_reason = "TOO_LONG"
        else:
            track.duration_sec = duration
            track.bitrate = bitrate
        await session.commit()
        logger.info("metadata_extracted", extra={"track_id": track_id, "duration": duration})
        redis = ctx.get("redis")
        if redis is not None and track.status != "rejected":
            await redis.enqueue_job("analyze_track_features", track_id)

