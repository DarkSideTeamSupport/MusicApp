import { api, setToken } from "./api.js";
import { next, onPlayer, playTracks, prev, seek, toggle } from "./player.js";
import {
  albumScreen,
  artistScreen,
  authScreen,
  collectionScreen,
  homeScreen,
  likesScreen,
  miniPlayer,
  playerScreen,
  searchScreen,
} from "./screens.js";
import { bootstrap, getState, likedTracks, toggleLike, tracksByAlbum, tracksByArtist } from "./store.js";
import { bottomNav } from "./ui.js";

const root = document.getElementById("app");
let snap = { track: null, playing: false, current: 0, duration: 0 };
let searchQuery = "";
let searchResults = null;
let authError = "";

function route() {
  return location.hash || "#/";
}

function render() {
  const path = route();
  let html = "";
  if (path === "#/search") html = searchScreen(searchQuery, searchResults);
  else if (path === "#/collection") html = collectionScreen();
  else if (path === "#/likes") html = likesScreen();
  else if (path === "#/player") html = playerScreen(snap);
  else if (path === "#/auth") html = authScreen(authError);
  else if (path.startsWith("#/artist/")) html = artistScreen(path.split("/")[2]);
  else if (path.startsWith("#/album/")) html = albumScreen(path.split("/")[2]);
  else html = homeScreen();
  const chrome = path === "#/auth" ? "" : `${miniPlayer(snap)}${bottomNav(path.split("/").slice(0, 2).join("/") === "#/" ? "#/" : path.startsWith("#/search") ? "#/search" : path.startsWith("#/collection") ? "#/collection" : path.startsWith("#/likes") ? "#/likes : "#/")}`;
  root.innerHTML = html + chrome;
}

async function runSearch(value) {
  searchQuery = value;
  if (value.trim().length < 2) {
    searchResults = null;
    render();
    return;
  }
  if (getState().source === "api") {
    searchResults = await api.search(value.trim());
  } else {
    const q = value.trim().toLowerCase();
    const { tracks, artists, albums } = getState();
    searchResults = {
      tracks: tracks.filter((item) => `${item.title} ${item.artist_name}`.toLowerCase().includes(q)),
      artists: artists.filter((item) => item.name.toLowerCase().includes(q)),
      albums: albums.filter((item) => item.title.toLowerCase().includes(q)),
    };
  }
  render();
}

root.addEventListener("click", async (event) => {
  const like = event.target.closest("[data-like]");
  if (like) {
    event.stopPropagation();
    await toggleLike(like.getAttribute("data-like"));
    render();
    return;
  }
  if (event.target.closest("[data-toggle]")) {
    event.stopPropagation();
    await toggle();
    return;
  }
  const go = event.target.closest("[data-go]");
  if (go) {
    event.preventDefault();
    location.hash = go.getAttribute("data-go");
    return;
  }
  if (event.target.closest("[data-next]")) return next();
  if (event.target.closest("[data-prev]")) return prev();
  if (event.target.closest("[data-play-all]")) {
    await playTracks(getState().tracks, getState().tracks[0]?.id);
    location.hash = "#/player";
    return;
  }
  if (event.target.closest("[data-play-liked]")) {
    const list = likedTracks();
    if (list[0]) await playTracks(list, list[0].id);
    location.hash = "#/player";
    return;
  }
  const artistPlay = event.target.closest("[data-play-artist]");
  if (artistPlay) {
    const list = tracksByArtist(artistPlay.getAttribute("data-play-artist"));
    if (list[0]) await playTracks(list, list[0].id);
    location.hash = "#/player";
    return;
  }
  const albumPlay = event.target.closest("[data-play-album]");
  if (albumPlay) {
    const list = tracksByAlbum(albumPlay.getAttribute("data-play-album"));
    if (list[0]) await playTracks(list, list[0].id);
    location.hash = "#/player";
    return;
  }
  const play = event.target.closest("[data-play]");
  if (play) {
    await playTracks(getState().tracks, play.getAttribute("data-play"));
    location.hash = "#/player";
  }
});

root.addEventListener("input", (event) => {
  if (event.target.id === "search-input") runSearch(event.target.value);
  if (event.target.id === "seek") seek(Number(event.target.value));
});

root.addEventListener("submit", async (event) => {
  if (event.target.id !== "auth-form") return;
  event.preventDefault();
  const form = new FormData(event.target);
  try {
    const tokens = await api.login(form.get("email"), form.get("password"));
    setToken(tokens.access_token);
    await bootstrap();
    location.hash = "#/";
  } catch (error) {
    authError = error.message;
    render();
  }
});

root.addEventListener("click", async (event) => {
  if (event.target.id !== "register-btn") return;
  const form = document.getElementById("auth-form");
  const data = new FormData(form);
  try {
    await api.register(data.get("email"), data.get("password"), data.get("display_name") || "Слушатель");
    const tokens = await api.login(data.get("email"), data.get("password"));
    setToken(tokens.access_token);
    await bootstrap();
    location.hash = "#/";
  } catch (error) {
    authError = error.message;
    render();
  }
});

window.addEventListener("hashchange", render);
onPlayer((value) => {
  snap = value;
  if (route() === "#/player" || snap.track) render();
});

await bootstrap();
if (!location.hash) location.hash = "#/";
render();

