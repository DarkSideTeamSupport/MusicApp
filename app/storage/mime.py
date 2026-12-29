from app.core.errors import ValidationAppError

AUDIO_MIME_TO_EXT = {
    "audio/mpeg": "mp3",
    "audio/mp4": "m4a",
    "audio/aac": "aac",
    "audio/flac": "flac",
    "audio/ogg": "ogg",
    "audio/wav": "wav",
    "audio/x-wav": "wav",
}

COVER_MIME_TO_EXT = {
    "image/jpeg": "jpg",
    "image/png": "png",
    "image/webp": "webp",
}

_AUDIO_MAGIC = (
    (b"ID3", "audio/mpeg"),
    (b"\xff\xfb", "audio/mpeg"),
    (b"\xff\xf3", "audio/mpeg"),
    (b"\xff\xf2", "audio/mpeg"),
    (b"fLaC", "audio/flac"),
    (b"OggS", "audio/ogg"),
    (b"RIFF", "audio/wav"),
)

_COVER_MAGIC = (
    (b"\xff\xd8\xff", "image/jpeg"),
    (b"\x89PNG\r\n\x1a\n", "image/png"),
    (b"RIFF", "image/webp"),
)


def audio_ext(mime_type: str) -> str:
    ext = AUDIO_MIME_TO_EXT.get(mime_type)
    if ext is None:
        raise ValidationAppError("Unsupported audio type")
    return ext


def cover_ext(mime_type: str) -> str:
    ext = COVER_MIME_TO_EXT.get(mime_type)
    if ext is None:
        raise ValidationAppError("Unsupported cover type")
    return ext


def detect_audio_mime(header: bytes) -> str | None:
    if len(header) >= 12 and header[4:8] == b"ftyp":
        return "audio/mp4"
    for magic, mime in _AUDIO_MAGIC:
        if header.startswith(magic):
            return mime
    return None


def detect_cover_mime(header: bytes) -> str | None:
    if header.startswith(b"RIFF") and b"WEBP" in header[:16]:
        return "image/webp"
    for magic, mime in _COVER_MAGIC:
        if header.startswith(magic):
            return mime
    return None
