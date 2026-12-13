// The side menu (Manager 2.0.0 Alpha 1): a search box, then the five places (Home, Look, Clive, House, Review), the current one opened out into its pages.
// On a phone it is a drawer opened with the menu button. A dot on a place says something in it needs you.
import { esc, ic } from './ui.js';
import { PLACES, hashOf, placeOf, searchPages } from './pages/places.js';

export function navHtml(hash, dots = {}) {
  const here = placeOf(hash);
  return `<aside class="side" id="side" aria-label="Main"><div class="search"><span class="si">${ic('search', 20)}</span><input id="q" type="search" placeholder="Search every page" aria-label="Search every page" autocomplete="off"><div class="results" id="results" hidden></div></div>
    <nav class="grp">${PLACES.map((pl) => {
      const on = here.place.id === pl.id;
      return `<a class="place${on ? ' on' : ''}" href="#${hashOf(pl)}"${on && !here.page ? ' aria-current="page"' : ''}>${ic(pl.icon, 22)}<span>${esc(pl.label)}</span>${dots[pl.id] ? '<i class="dot" aria-label="Needs you"></i>' : ''}</a>
      ${on && pl.pages.length ? `<div class="pages">${pl.pages.map((pg) => `<a href="#${hashOf(pl, pg)}"${here.page === pg ? ' class="on" aria-current="page"' : ''}>${esc(pg.label)}</a>`).join('')}</div>` : ''}`;
    }).join('')}</nav></aside><div class="scrim" id="scrim"></div>`;
}

/** Search box and drawer. [go] takes a hash; [after] runs when a choice closes the menu. */
export function bindNav(root, go) {
  const input = root.querySelector('#q'), box = root.querySelector('#results'), shell = root.querySelector('.shell');
  const close = () => shell.classList.remove('menu-open');
  root.querySelector('#menu-btn')?.addEventListener('click', () => shell.classList.toggle('menu-open'));
  root.querySelector('#scrim')?.addEventListener('click', close);
  root.querySelector('#side')?.addEventListener('click', (e) => { if (e.target.closest('a')) close(); });
  if (!input) return;
  let hits = [];
  const show = () => {
    hits = searchPages(input.value);
    box.hidden = !input.value.trim();
    box.innerHTML = hits.length ? hits.map((r, n) => `<button type="button" data-n="${n}">${ic(r.place.icon, 20)}<span>${esc(r.label)}</span><small>${esc(r.where)}</small></button>`).join('') : '<p class="sub">Nothing matches.</p>';
  };
  const pick = (n) => { const r = hits[n]; if (!r) return; go(hashOf(r.place, r.page)); input.value = ''; box.hidden = true; close(); };
  input.addEventListener('input', show);
  input.addEventListener('keydown', (e) => { if (e.key === 'Enter') pick(0); else if (e.key === 'Escape') { input.value = ''; box.hidden = true; } });
  box.addEventListener('click', (e) => { const b = e.target.closest('[data-n]'); if (b) pick(Number(b.dataset.n)); });
  document.addEventListener('click', (e) => { if (!box.hidden && !e.target.closest('.search')) box.hidden = true; });
}
