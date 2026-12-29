import { icons } from "./icons.js";
import { coverStyle } from "./player.js";
import { getState } from "./store.js";

export function trackRow(track) {
  const liked = getState().likes.has(String(track.id));
  return `
    <div class="track" data-play="${track.id}">
      <div class="cover" style="${coverStyle(track.id)}"></div>
      <div class="meta">
        <strong>${escapeHtml(track.title)}</strong>
        <small>${escapeHtml(track.artist_name)}</small>
      </div>
      <button class="icon-btn like" data-like="${track.id}" aria-pressed="${liked}" aria-label="Нравится">${icons.heart}</button>
      <button class="icon-btn" aria-label="Ещё">${icons.more}</button>
    </div>
  `;
}

export function tile(item, href, subtitle) {
  return `
    <a class="tile" href="${href}">
      <div class="cover" style="${coverStyle(item.id)}"></div>
      <strong>${escapeHtml(item.title || item.name)}</strong>
      <p>${escapeHtml(subtitle || "")}</p>
    </a>
  `;
}

export function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

export function bottomNav(route) {
  const item = (href, icon, label) =>
    `<button data-go="${href}" aria-current="${route === href ? "page" : "false"}" aria-label="${label}">${icon}</button>`;
  return `<nav class="nav">${item("#/", icons.wave, "Волна")}${item("#/search", icons.search, "Поиск")}${item("#/collection", icons.library, "Коллекция")}${item("#/likes", icons.heart, "Нравится")}</nav>`;
}
