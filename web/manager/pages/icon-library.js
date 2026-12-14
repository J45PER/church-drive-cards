// The icon library: every icon the house draws, grouped into category cards (open one to see its icons), searchable, with the code each goes by.
// "Still to draw" is a card too: each icon there is checked against the Custom Brand Icons pack and, when the pack has it, offered from Brand icons.
import { h, soft } from './dom.js';
import { icon, iconLibrary, loadIcons } from '../icons.js';
import { cardHtml } from './home.js';
import { brandMatch, matchCount } from './icon-groups.js';
import { svg as brandSvg } from './phu-icons.js';

const family = (code) => code.split(/[ :_]/)[0] || code;
const svgOf = (code, size) => { const tpl = document.createElement('template'); tpl.innerHTML = icon(code, size); return tpl.content.firstChild; };
const cap = (s) => (s ? s.charAt(0).toUpperCase() + s.slice(1) : s);

export async function renderIconLibrary(el, ctx) {
  el.replaceChildren(h('p', { class: 'note' }, 'Loading the icon set…'));
  await loadIcons(ctx.house);
  const { icons, namespaces = {}, pending = [], count } = iconLibrary();
  const codes = Object.keys(icons);
  if (!codes.length) { el.replaceChildren(h('p', { class: 'err', role: 'alert' }, 'The icon set could not be loaded.')); return; }
  let brandNames = []; const drawn = {};
  const cats = new Map();
  for (const c of codes) { const k = icons[c].s || cap(namespaces[family(c)] || family(c)); if (!cats.has(k)) cats.set(k, []); cats.get(k).push(c); }
  const keys = [...cats.keys()].sort((a, b) => cats.get(b).length - cats.get(a).length || a.localeCompare(b));
  const state = { q: '', open: keys[0], size: 40, pick: null };
  const cat = h('select', { class: 'sel2', 'aria-label': 'Category', onchange: (e) => { state.open = e.target.value; drawPanel(); } }), sum = h('div', { class: 'hcols' }), panel = h('div'), detail = h('article', { class: 'hcard flat icon-detail', hidden: true });
  const search = h('input', { class: 'field', type: 'search', placeholder: 'Search icons by code or name', 'aria-label': 'Search icons', oninput: (e) => { state.q = e.target.value.trim().toLowerCase(); draw(); } });
  const size = h('input', { type: 'range', min: 24, max: 96, step: 8, value: state.size, 'aria-label': 'Icon size', oninput: (e) => { state.size = Number(e.target.value); drawPanel(); } });
  const copy = async (code) => { try { await navigator.clipboard.writeText(code); } catch { /* no clipboard here */ } };
  const show = (code) => {
    state.pick = code; const i = icons[code] || {};
    detail.hidden = false;
    detail.replaceChildren(h('div', { class: 'row' }, h('span', { class: 'icon-big' }, svgOf(code, 96)),
      h('div', { style: 'flex:1' }, h('h3', {}, i.n || code), h('p', { class: 'mono' }, code), soft([i.s, namespaces[family(code)]].filter(Boolean).join(' · ')),
        h('div', { class: 'row', style: 'gap:8px;margin-top:8px' }, h('button', { class: 'btn quiet', type: 'button', onclick: () => copy(code) }, 'Copy code'), h('button', { class: 'btn quiet', type: 'button', onclick: () => { detail.hidden = true; } }, 'Close')))));
  };
  const tile = (c) => h('div', { role: 'button', tabindex: 0, class: `icon-tile${state.pick === c ? ' on' : ''}`, title: icons[c].n || c, onclick: () => show(c), onkeydown: (e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); show(c); } } },
    h('span', { class: 'icon-sw' }, svgOf(c, state.size)), h('span', { class: 'icon-n' }, icons[c].n || c));
  const gridOf = (list) => { const g = h('div', { class: 'icon-grid' }, ...list.map(tile)); g.style.setProperty('--tile', `${Math.max(86, state.size + 46)}px`); g.style.setProperty('--tile-h', `${state.size + 52}px`); return g; };
  function drawPanel() {
    if (state.q) {
      const list = codes.filter((c) => c.toLowerCase().includes(state.q) || String(icons[c].n || '').toLowerCase().includes(state.q)).sort();
      panel.replaceChildren(h('article', { class: 'hcard flat' }, h('h3', {}, `Results (${list.length})`), list.length ? gridOf(list) : soft('No icon matches.'))); return;
    }
    if (state.open === '__todo') {
      const rows = pending.map((c) => { const m = brandMatch(c, brandNames); return h('div', { class: 'hr' }, h('span', { class: 'hi' }, m && drawn[m] ? brandSvg(drawn[m], 22) : ''), h('span', { class: 'hn' }, h('span', { class: 'mono' }, String(c))),
        m ? h('button', { class: 'btn s q', type: 'button', onclick: () => { try { sessionStorage.setItem('brandQuery', m.replace(/^phu:/, '')); } catch { /* fine */ } location.hash = '#design/brand'; } }, `Brand icon: ${m.replace(/^phu:/, '')}`) : soft('Not in the brand set')); });
      panel.replaceChildren(h('article', { class: 'hcard flat' }, h('h3', {}, `Still to draw (${pending.length})`), ...rows)); return;
    }
    if (state.open && cats.has(state.open)) panel.replaceChildren(h('article', { class: 'hcard flat' }, h('h3', {}, `${state.open} (${cats.get(state.open).length})`), gridOf(cats.get(state.open).slice().sort()))); else panel.replaceChildren();
  }
  function draw() {
    const matches = matchCount(pending, brandNames);
    sum.innerHTML = [cardHtml({ title: 'Drawn', stat: { n: count || codes.length, label: 'icons' }, line1: `${keys.length} categories`, line2: 'The cd: set, Clive, Gregg and the satellites', rows: [] }, true),
      cardHtml({ title: 'Still to draw', ring: { level: pending.length ? 'warn' : 'ok', icon: pending.length ? 'exclamation' : 'check', fraction: 1 }, line1: `${pending.length} icons`, line2: brandNames.length ? `${matches} found in the brand set` : 'Brand set not read', rows: [] }, true)].join('');
    cat.replaceChildren(...[...(pending.length ? [['__todo', `Still to draw (${pending.length})`]] : []), ...keys.map((k) => [k, `${k} (${cats.get(k).length})`])].map(([k, label]) => h('option', { value: k, selected: k === state.open }, label)));
    cat.disabled = !!state.q;
    drawPanel();
  }
  el.replaceChildren(h('div', { class: 'stack' }, sum, h('div', { class: 'row', style: 'gap:12px;flex-wrap:wrap;align-items:center' }, h('div', { style: 'flex:1;min-width:220px' }, search), cat, h('label', { class: 'row', style: 'gap:8px' }, h('span', { class: 'sub' }, 'Size'), size)), panel, detail));
  draw();
  try { const r = await ctx.ha.call('church_drive/brand_icons', { names: true }); if (r?.names) {
      brandNames = r.names; draw();
      const want = pending.map((c) => brandMatch(c, brandNames)).filter(Boolean);
      for (let i = 0; i < want.length; i += 100) { const d = await ctx.ha.call('church_drive/brand_icons', { only: want.slice(i, i + 100), limit: 100 }).catch(() => null); (d?.icons || []).forEach((x) => { drawn[x.name] = x; }); }
      drawPanel();
    } } catch { /* an older Clive for Home Assistant: no match shown */ }
}
