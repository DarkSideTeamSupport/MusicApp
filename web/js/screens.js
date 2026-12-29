import { icons } from "./icons.js";
import { coverStyle, formatTime } from "./player.js";
import { albumById, artistById, getState, likedTracks, tracksByAlbum, tracksByArtist } from "./store.js";
import { escapeHtml, tile, trackRow } from "./ui.js";

export function homeScreen() {
  const { tracks, artists, albums, genres } = getState();
  return `
    <section class="screen">
      <div class="topbar">
        <div class="brand">Misuc <span>Wave</span></div>
        <button class="icon-btn" data-go="#/auth" aria-label="Профиль">${icons.user}</button>
      </div>
      <div class="hero glass">
        <div class="eyebrow">Моя волна</div>
        <h1>Слушать<br/>поток</h1>
        <button class="play-fab" data-play-all aria-label="Слушать">${icons.play}</button>
      </div>
      <div class="chips">${genres.map((g) => `<button class="chip">${escapeHtml(g.name)}</button>`).join("")}</div>
      <div class="section-title"><h2>Подборки</h2></div>
      <div class="shelf">${albums.map((album) => tile(album, `#/album/${album.id}`, album.artist_name)).join("")}</div>
      <div class="section-title"><h2>Артисты</h2></div>
      <div class="shelf">${artists.map((artist) => tile(artist, `#/artist/${artist.id}`, "Артист")).join("")}</div>
      <div class="section-title"><h2>Новые треки</h2></div>
      ${tracks.slice(0, 6).map(trackRow).join("")}
    </section>
  `;
}

export function searchScreen(query = "", results = null) {
  const data = results || { tracks: [], artists: [], albums: [] };
  return `
    <section class="screen">
      <div class="topbar">
        <label class="searchbar glass">${icons.search}<input id="search-input" value="${escapeHtml(query)}" placeholder="Трек, артист, альбом" /></label>
      </div>
      ${query.length < 2 ? `<p class="muted">Начните вводить запрос</p>` : `
        <div class="section-title"><h2>Треки</h2></div>
        ${data.tracks.map(trackRow).join("") || `<p class="muted">Ничего не найдено</p>`}
        <div class="section-title"><h2>Артисты</h2></div>
        <div class="shelf">${data.artists.map((artist) => tile(artist, `#/artist/${artist.id}`, "Артист")).join("")}</div>
      `}
    </section>
  `;
}

export function collectionScreen() {
  const { albums, tracks } = getState();
  return `
    <section class="screen">
      <div class="topbar"><h1>Коллекция</h1><button class="icon-btn" data-go="#/search" aria-label="Поиск">${icons.search}</button></div>
      <button class="wave-banner" data-play-all>Моя волна по коллекции</button>
      <a class="track" href="#/likes">
        <div class="cover" style="${coverStyle("likes")}"></div>
        <div class="meta"><strong>Мне нравится</strong><small>${likedTracks().length} треков</small></div>
      </a>
      ${tracks.slice(0, 5).map(trackRow).join("")}
      <div class="section-title"><h2>Альбомы</h2></div>
      <div class="shelf">${albums.map((album) => tile(album, `#/album/${album.id}`, album.artist_name)).join("")}</div>
    </section>
  `;
}

export function likesScreen() {
  const tracks = likedTracks();
  return `
    <section class="screen">
      <div class="artist-hero">
        <button class="icon-btn" data-go="#/collection" aria-label="Назад">${icons.back}</button>
        <h1>Мне нравится</h1>
        <p class="muted">${tracks.length} треков</p>
        <div class="hero-actions">
          <button class="play-fab" data-play-liked aria-label="Слушать">${icons.play}</button>
        </div>
      </div>
      <div class="chips"><button class="chip" aria-selected="true">Все</button><button class="chip">Бодрое</button><button class="chip">Вечер</button></div>
      ${tracks.map(trackRow).join("") || `<p class="muted">Пока пусто</p>`}
    </section>
  `;
}

export function artistScreen(id) {
  const artist = artistById(id);
  if (!artist) return `<section class="screen"><p>Артист не найден</p></section>`;
  const tracks = tracksByArtist(id);
  return `
    <section class="screen">
      <div class="artist-hero">
        <div class="topbar">
          <button class="icon-btn" data-go="#/" aria-label="Назад">${icons.back}</button>
          <button class="icon-btn" data-go="#/search" aria-label="Поиск">${icons.search}</button>
        </div>
        <h1>${escapeHtml(artist.name)}</h1>
        <p class="muted">${escapeHtml(artist.bio || "Артист Misuc")}</p>
        <div class="hero-actions">
          <div><button class="circle" aria-label="Нравится">${icons.heart}</button><div class="stat">Нравится</div></div>
          <div><button class="play-fab" data-play-artist="${id}" aria-label="Слушать">${icons.play}</button><div class="stat">Слушать</div></div>
        </div>
      </div>
      <div class="section-title"><h2>Популярные треки</h2></div>
      ${tracks.map(trackRow).join("")}
    </section>
  `;
}

export function albumScreen(id) {
  const album = albumById(id);
  if (!album) return `<section class="screen"><p>Альбом не найден</p></section>`;
  const tracks = tracksByAlbum(id);
  return `
    <section class="screen">
      <div class="topbar">
        <button class="icon-btn" data-go="#/" aria-label="Назад">${icons.back}</button>
        <strong>${escapeHtml(album.title)}</strong>
        <span></span>
      </div>
      <button class="play-fab lg" data-play-album="${id}" aria-label="Слушать альбом">${icons.play}</button>
      <div class="section-title"><h2>Все треки</h2></div>
      ${tracks.map(trackRow).join("")}
    </section>
  `;
}

export function playerScreen(snap) {
  const track = snap.track;
  if (!track) return `<section class="screen"><p>Очередь пуста</p></section>`;
  const artist = artistById(track.artist_id);
  return `
    <section class="screen player-screen">
      <div class="topbar">
        <button class="icon-btn" data-go="#/" aria-label="Свернуть">${icons.back}</button>
        <small>Сейчас играет</small>
        <button class="icon-btn" aria-label="Очередь">${icons.more}</button>
      </div>
      <div class="cover player-cover" style="${coverStyle(track.id)}"></div>
      <h2>${escapeHtml(track.title)}</h2>
      <p class="muted">${escapeHtml(track.artist_name)}</p>
      <input class="progress" id="seek" type="range" min="0" max="${snap.duration || 1}" value="${snap.current}" />
      <div class="times"><span>${formatTime(snap.current)}</span><span>${formatTime(snap.duration)}</span></div>
      <div class="controls">
        <button class="icon-btn" data-prev aria-label="Предыдущий">${icons.prev}</button>
        <button class="play-fab" data-toggle aria-label="Пауза">${snap.playing ? icons.pause : icons.play}</button>
        <button class="icon-btn" data-next aria-label="Следующий">${icons.next}</button>
        <button class="icon-btn like" data-like="${track.id}" aria-label="Нравится">${icons.heart}</button>
      </div>
      <div class="sheet glass">
        <h3>Исполнители</h3>
        <a class="track" href="#/artist/${track.artist_id}">
          <div class="cover" style="${coverStyle(track.artist_id)}"></div>
          <div class="meta"><strong>${escapeHtml(artist?.name || track.artist_name)}</strong><small>Артист</small></div>
        </a>
      </div>
    </section>
  `;
}

export function authScreen(error = "") {
  return `
    <section class="auth-wrap">
      <form class="auth-card glass" id="auth-form">
        <h1>Misuc</h1>
        <p class="muted">Войдите, чтобы сохранять лайки в аккаунте</p>
        <input name="email" type="email" placeholder="Email" required />
        <input name="password" type="password" placeholder="Пароль" minlength="8" required />
        <input name="display_name" type="text" placeholder="Имя для регистрации" />
        <div class="error">${escapeHtml(error)}</div>
        <button class="primary" type="submit">Войти</button>
        <button class="ghost" type="button" id="register-btn">Создать аккаунт</button>
        <button class="ghost" type="button" data-go="#/">Продолжить как гость</button>
      </form>
    </section>
  `;
}

export function miniPlayer(snap) {
  if (!snap.track) return "";
  return `
    <div class="mini glass" data-go="#/player">
      <div class="cover" style="${coverStyle(snap.track.id)}"></div>
      <div class="meta"><strong>${escapeHtml(snap.track.title)}</strong><small>${escapeHtml(snap.track.artist_name)}</small></div>
      <button class="icon-btn like" data-like="${snap.track.id}" aria-label="Нравится">${icons.heart}</button>
      <button class="icon-btn" data-toggle aria-label="Пауза">${snap.playing ? icons.pause : icons.play}</button>
    </div>
  `;
}
