CACHE_VERSION = "v1"


def genres_key() -> str:
    return f"{CACHE_VERSION}:genres"


def track_key(track_id: str) -> str:
    return f"{CACHE_VERSION}:tracks:{track_id}"


def artist_key(artist_id: str) -> str:
    return f"{CACHE_VERSION}:artists:{artist_id}"


def album_key(album_id: str) -> str:
    return f"{CACHE_VERSION}:albums:{album_id}"


def playlist_key(playlist_id: str) -> str:
    return f"{CACHE_VERSION}:playlists:{playlist_id}"


def search_key(
    query: str, kind: str, cursor: str | None, limit: int, genre: str | None = None
) -> str:
    base = f"{CACHE_VERSION}:search:{kind}:{query}:{cursor or '-'}:{limit}"
    return f"{base}:{genre}" if genre else base


def reco_key(user_id: str, limit: int) -> str:
    return f"{CACHE_VERSION}:reco:{user_id}:{limit}"


def presign_key(object_key: str) -> str:
    return f"{CACHE_VERSION}:presign:{object_key}"
