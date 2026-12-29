from app.schemas.common import StrictModel
from app.schemas.track_list import AlbumListItem, ArtistListItem, TrackListItem


class SearchResponse(StrictModel):
    tracks: list[TrackListItem] = []
    artists: list[ArtistListItem] = []
    albums: list[AlbumListItem] = []
    next_cursor: str | None = None
