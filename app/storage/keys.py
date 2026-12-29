from uuid import UUID, uuid4


def track_object_key(track_id: UUID, ext: str) -> str:
    return f"tracks/{track_id}/{uuid4()}.{ext}"


def track_cover_key(track_id: UUID, ext: str) -> str:
    return f"covers/tracks/{track_id}/{uuid4()}.{ext}"


def album_cover_key(album_id: UUID, ext: str) -> str:
    return f"covers/albums/{album_id}/{uuid4()}.{ext}"


def playlist_cover_key(playlist_id: UUID, ext: str) -> str:
    return f"covers/playlists/{playlist_id}/{uuid4()}.{ext}"
