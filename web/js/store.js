import { api, getToken } from "./api.js";
import { demo } from "./demo.js";

const state = {
  user: null,
  tracks: demo.tracks,
  artists: demo.artists,
  albums: demo.albums,
  genres: demo.genres,
  likes: new Set(["t3", "t6"]),
  source: "demo",
};

export function getState() {
  return state;
}

export async function bootstrap() {
  try {
    await api.health();
    const [tracks, artists, albums, genres] = await Promise.all([
      api.tracks(),
      api.artists(),
      api.albums(),
      api.genres(),
    ]);
    if (tracks.items?.length) {
      state.tracks = tracks.items;
      state.artists = artists.items || [];
      state.albums = albums.items || [];
      state.genres = genres || [];
      state.source = "api";
    }
    if (getToken()) {
      state.user = await api.me();
      const liked = await api.likes();
      state.likes = new Set((liked.items || []).map((item) => String(item.id)));
    }
  } catch {
    state.source = "demo";
  }
}

export function artistById(id) {
  return state.artists.find((item) => String(item.id) === String(id));
}

export function albumById(id) {
  return state.albums.find((item) => String(item.id) === String(id));
}

export function trackById(id) {
  return state.tracks.find((item) => String(item.id) === String(id));
}

export function tracksByArtist(id) {
  return state.tracks.filter((item) => String(item.artist_id) === String(id));
}

export function tracksByAlbum(id) {
  return state.tracks.filter((item) => String(item.album_id) === String(id));
}

export async function toggleLike(trackId) {
  const id = String(trackId);
  const liked = state.likes.has(id);
  if (state.source === "api" && state.user) {
    if (liked) await api.unlike(id);
    else await api.like(id);
  }
  if (liked) state.likes.delete(id);
  else state.likes.add(id);
  return !liked;
}

export function likedTracks() {
  return state.tracks.filter((item) => state.likes.has(String(item.id)));
}
