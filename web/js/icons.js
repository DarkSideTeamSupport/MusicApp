const svg = (path) =>
  `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${path}</svg>`;

export const icons = {
  back: svg('<path d="M15 18l-6-6 6-6"/>'),
  search: svg('<circle cx="11" cy="11" r="7"/><path d="M20 20l-3-3"/>'),
  play: svg('<path d="M8 6v12l10-6z" fill="currentColor" stroke="none"/>'),
  pause: svg('<path d="M7 6h3v12H7zm7 0h3v12h-3z" fill="currentColor" stroke="none"/>'),
  next: svg('<path d="M6 6l8 6-8 6V6zm10 0h2v12h-2z" fill="currentColor" stroke="none"/>'),
  prev: svg('<path d="M18 6l-8 6 8 6V6zM6 6h2v12H6z" fill="currentColor" stroke="none"/>'),
  heart: svg('<path d="M12 20s-7-4.4-7-10a4 4 0 0 1 7-2 4 4 0 0 1 7 2c0 5.6-7 10-7 10z"/>'),
  wave: svg('<path d="M4 12c2-6 4-6 6 0s4 6 6 0 4-6 6 0"/>'),
  note: svg('<path d="M9 18V6l10-2v12"/><circle cx="7" cy="18" r="2"/><circle cx="17" cy="16" r="2"/>'),
  library: svg('<path d="M4 5h4v14H4zM10 5h4v14h-4zM16 7l4 1-3 12-4-1z"/>'),
  user: svg('<circle cx="12" cy="8" r="3.2"/><path d="M5 19c1.5-3 4-4.5 7-4.5S17.5 16 19 19"/>'),
  more: svg('<circle cx="12" cy="6" r="1.2" fill="currentColor"/><circle cx="12" cy="12" r="1.2" fill="currentColor"/><circle cx="12" cy="18" r="1.2" fill="currentColor"/>'),
};
