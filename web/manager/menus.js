// Drop-down lists in the site's own style. The browser's list can't be themed (it came out dark text on a dark list, and looks different on every phone), so every <select> is
// kept (it still holds the value and sends `change`, so no page needed to change) but hidden, and a button in its place opens an acrylic list: rounded rows, the selected row in the
// strong colour, a search box on a long list, arrows / Enter / Escape from the keyboard. `installMenus()` upgrades the selects on the page and any added later.
import { h } from './pages/dom.js';

const SEARCH_FROM = 10; // a list this long gets a search box
const CHEVRON = '<svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true" fill="currentColor"><path d="M7 10l5 5 5-5z"/></svg>';
let openMenu = null;

export const closeMenu = () => { openMenu?.close(); };

function build(sel) {
  const btn = h('button', { type: 'button', class: `${sel.className} msel`.trim(), 'aria-haspopup': 'listbox', 'aria-expanded': 'false', 'aria-label': sel.getAttribute('aria-label') || undefined });
  const text = h('span', {}); const chev = h('span', { class: 'mchev' }); chev.innerHTML = CHEVRON; btn.append(text, chev);
  sel.classList.add('msel-native'); sel.tabIndex = -1; sel.setAttribute('aria-hidden', 'true');
  sel.after(btn);
  const sync = () => { text.textContent = sel.selectedOptions[0]?.textContent || ''; btn.disabled = sel.disabled; btn.hidden = sel.hidden; if (sel.getAttribute('aria-label')) btn.setAttribute('aria-label', sel.getAttribute('aria-label')); };
  sync();
  new MutationObserver(sync).observe(sel, { childList: true, subtree: true, attributes: true, attributeFilter: ['disabled', 'hidden', 'aria-label', 'selected'] });
  sel.addEventListener('change', sync);

  const show = () => {
    closeMenu(); sync();
    const opts = [...sel.options], long = opts.length > SEARCH_FROM;
    const pop = h('div', { class: 'mpop', role: 'listbox', 'aria-label': btn.getAttribute('aria-label') || undefined });
    const list = h('div', { class: 'mlist' }), q = long ? h('input', { class: 'msearch', type: 'search', placeholder: 'Search', 'aria-label': 'Search the list' }) : null;
    let rows = [], active = -1;
    const mark = (i, scroll = true) => { active = i; rows.forEach((r, k) => r.classList.toggle('act', k === i)); if (scroll) rows[i]?.scrollIntoView({ block: 'nearest' }); };
    const pick = (o) => { sel.value = o.value; sel.dispatchEvent(new Event('input', { bubbles: true })); sel.dispatchEvent(new Event('change', { bubbles: true })); sync(); close(); btn.focus(); };
    const draw = () => {
      const term = q ? q.value.trim().toLowerCase() : '';
      rows = opts.filter((o) => !term || o.textContent.toLowerCase().includes(term)).map((o) => h('button', { type: 'button', role: 'option', class: `mrow${o.selected ? ' sel' : ''}`, disabled: o.disabled, 'aria-selected': String(o.selected), onclick: () => pick(o) }, o.textContent));
      list.replaceChildren(...(rows.length ? rows : [h('p', { class: 'mnone' }, 'No match')]));
      mark(Math.max(0, rows.findIndex((r) => r.classList.contains('sel'))), false);
      if (!term) rows.find((r) => r.classList.contains('sel'))?.scrollIntoView({ block: 'center' });
    };
    pop.append(...(q ? [q] : []), list);
    const move = (d) => { if (rows.length) mark((active + d + rows.length) % rows.length); };
    const key = (e) => {
      if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); close(); btn.focus(); }
      else if (e.key === 'ArrowDown') { e.preventDefault(); move(1); }
      else if (e.key === 'ArrowUp') { e.preventDefault(); move(-1); }
      else if (e.key === 'Enter' && rows[active]) { e.preventDefault(); rows[active].click(); }
    };
    const outside = (e) => { if (!pop.contains(e.target) && !btn.contains(e.target)) close(); };
    const away = (e) => { if (!pop.contains(e.target)) close(); };
    function close() { pop.remove(); btn.setAttribute('aria-expanded', 'false'); document.removeEventListener('pointerdown', outside, true); document.removeEventListener('keydown', key, true); window.removeEventListener('resize', close); window.removeEventListener('scroll', away, true); if (openMenu?.pop === pop) openMenu = null; }
    q?.addEventListener('input', draw);
    document.body.append(pop); draw();
    // under the button when there is room, otherwise above it
    const r = btn.getBoundingClientRect(), room = window.innerHeight - r.bottom - 12, above = r.top - 12, down = room >= Math.min(260, above) || room >= above;
    pop.style.minWidth = `${Math.min(Math.max(r.width, 200), window.innerWidth - 24)}px`;
    pop.style.left = `${Math.max(12, Math.min(r.left, window.innerWidth - pop.offsetWidth - 12))}px`;
    pop.style.maxHeight = `${Math.min(420, down ? room : above)}px`;
    pop.style[down ? 'top' : 'bottom'] = down ? `${r.bottom + 6}px` : `${window.innerHeight - r.top + 6}px`;
    btn.setAttribute('aria-expanded', 'true');
    document.addEventListener('pointerdown', outside, true); document.addEventListener('keydown', key, true); window.addEventListener('resize', close); window.addEventListener('scroll', away, true);
    openMenu = { pop, close }; (q || null)?.focus();
  };
  btn.addEventListener('click', show);
  btn.addEventListener('keydown', (e) => { if (e.key === 'ArrowDown' || e.key === 'ArrowUp') { e.preventDefault(); show(); } });
}

/** Upgrade every drop-down on the page, and any added later. A select marked data-native, or a multiple one, is left as it is. */
export function installMenus(root = document.body) {
  const up = (s) => { if (s.dataset.menu || s.multiple || s.hasAttribute('data-native')) return; s.dataset.menu = '1'; build(s); };
  root.querySelectorAll('select').forEach(up);
  new MutationObserver((list) => { for (const m of list) for (const n of m.addedNodes) if (n.nodeType === 1) { if (n.matches('select')) up(n); n.querySelectorAll?.('select').forEach(up); } }).observe(root, { childList: true, subtree: true });
}
