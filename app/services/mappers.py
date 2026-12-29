from app.schemas.track_list import AlbumListItem, ArtistListItem, TrackListItem


def track_item_from_row(row: tuple) -> TrackListItem:
    return TrackListItem(
        id=row[0],
        title=row[1],
        artist_id=row[2],
        artist_name=row[3],
        album_id=row[4],
        duration_sec=row[5],
        likes_count=row[6],
        plays_count=row[7],
        created_at=row[8],
    )


def artist_item_from_row(row: tuple) -> ArtistListItem:
    return ArtistListItem(id=row[0], name=row[1])


def album_item_from_row(row: tuple) -> AlbumListItem:
    return AlbumListItem(id=row[0], title=row[1], artist_id=row[2], artist_name=row[3])
