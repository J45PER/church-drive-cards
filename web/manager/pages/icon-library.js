// The icon library: the Church Drive icons in a few groups (chosen from a drop-down), each icon a square card with its name and its code below.
// An icon with an identical twin is one card (both codes are on it); the sheet section each icon came from is a tag in its details. Hue and Ring brand icons are in Brand icons.
import { h, soft } from './dom.js';
import { icon, iconLibrary, loadIcons } from '../icons.js';
import { cardHtml } from './home.js';

const family = (code) => code.split(/[ :_]/)[0] || code;
const el$ = (html) => { const t = document.createElement('template'); t.innerHTML = html; return t.content.firstChild; };

export async function renderIconLibrary(el, ctx) {
  el.replaceChildren(h('p', { class: 'note' }, 'Loading the icon set…'));
  await loadIcons(ctx.house);
  const { icons, namespaces = {}, groups = [], aliases = {}, sheet = {}, names = {}, extra = {}, notes = {} } = iconLibrary();
  const codes = Object.keys(icons);
  if (!codes.length) { el.replaceChildren(h('p', { class: 'err', role: 'alert' }, 'The icon set could not be loaded.')); return; }
  // Without the groups (an older house) the icons are grouped by the section name each one carries.
  const gs = groups.length ? groups : [...new Set(codes.map((c) => icons[c].s || family(c)))].map((t) => ({ id: t, title: t, codes: codes.filter((c) => (icons[c].s || family(c)) === t), pending: [] }));
  const nameOf = (c) => icons[c]?.n || extra[c]?.n || names[c] || c;
  const detailOf = (c) => icons[c]?.d || notes[c] || '';
  const twins = (c) => aliases[c] || [];
  const drawnTotal = gs.reduce((n, g) => n + g.codes.length + g.codes.reduce((m, c) => m + twins(c).length, 0), 0), todoTotal = gs.reduce((n, g) => n + (g.pending || []).length, 0);
  const state = { q: '', open: gs[0].id, size: 128, pick: null };
  const sum = h('div', { class: 'hcols' }), panel = h('div'), detail = h('article', { class: 'hcard flat icon-detail', hidden: true });
  const cat = h('select', { class: 'sel2', 'aria-label': 'Group', onchange: (e) => { state.open = e.target.value; drawPanel(); } });
  const search = h('input', { class: 'field', type: 'search', placeholder: 'Search icons by name, code or what they are for', 'aria-label': 'Search icons', oninput: (e) => { state.q = e.target.value.trim().toLowerCase(); cat.disabled = !!state.q; drawPanel(); } });
  const size = h('input', { type: 'range', min: 96, max: 208, step: 8, value: state.size, 'aria-label': 'Card size', oninput: (e) => { state.size = Number(e.target.value); drawPanel(); } });
  const copy = async (code) => { try { await navigator.clipboard.writeText(code); } catch { /* no clipboard here */ } };
  const art = (c, px) => {
    if (icons[c]) return el$(icon(c, px));
    if (extra[c]) return el$(`<svg class="ico" width="${px}" height="${px}" viewBox="${extra[c].vb}" fill="currentColor" aria-hidden="true">${extra[c].svg}</svg>`);
    return h('span', { class: 'ito' }, '?');
  };
  const show = (c) => {
    state.pick = c; detail.hidden = false;
    detail.replaceChildren(h('div', { class: 'row' }, h('span', { class: 'icon-big' }, art(c, 96)),
      h('div', { style: 'flex:1' }, h('h3', {}, nameOf(c)), h('p', { class: 'mono' }, [c, ...twins(c)].join('  ·  ')), detailOf(c) ? soft(detailOf(c)) : '', soft([sheet[c] && `Sheet section: ${sheet[c]}`, namespaces[family(c)]].filter(Boolean).join(' · ')),
        h('div', { class: 'row', style: 'gap:8px;margin-top:8px' }, h('button', { class: 'btn quiet', type: 'button', onclick: () => copy(c) }, 'Copy code'), h('button', { class: 'btn quiet', type: 'button', onclick: () => { detail.hidden = true; } }, 'Close')))));
  };
  const tile = (c, todo) => {
    const sq = h('div', { class: `isq${state.pick === c ? ' on' : ''}${todo ? ' none' : ''}` }, art(c, Math.round(state.size * 0.42)));
    return h('button', { type: 'button', class: 'itile', title: [detailOf(c) || nameOf(c), twins(c).length ? `Same drawing: ${twins(c).join(', ')}` : ''].filter(Boolean).join('. '), onclick: () => { show(c); drawPanel(); } }, sq, h('b', {}, nameOf(c)), h('code', {}, twins(c).length ? `${c} +${twins(c).length}` : c));
  };
  // The size is the whole card (96 to 208 px wide), so the name and code always keep their own row.
  const grid = (tiles) => { const g = h('div', { class: 'igrid' }, ...tiles); g.style.setProperty('--tw', `${state.size}px`); return g; };
  function drawPanel() {
    let box;
    if (state.q) {
      const hit = (c) => `${nameOf(c)} ${c} ${twins(c).join(' ')} ${detailOf(c)}`.toLowerCase().includes(state.q);
      const list = gs.flatMap((g) => [...g.codes.filter(hit).map((c) => [c, false]), ...(g.pending || []).filter(hit).map((c) => [c, true])]);
      box = h('article', { class: 'hcard flat' }, h('h3', {}, `Results (${list.length})`), list.length ? grid(list.map(([c, t]) => tile(c, t))) : soft('No icon matches.'));
    } else {
      const g = gs.find((x) => x.id === state.open) || gs[0];
      box = h('article', { class: 'hcard flat' }, h('h3', {}, g.title), g.id === 'still-to-draw' ? soft('Icons the apps use that are not drawn yet. The Hue and Ring brand icons are in Brand icons.') : '', grid([...g.codes.map((c) => tile(c, false)), ...(g.pending || []).map((c) => tile(c, true))]));
    }
    panel.replaceChildren(box);
  }
  function draw() {
    sum.innerHTML = [cardHtml({ title: 'Drawn', stat: { n: drawnTotal, label: 'icons' }, line1: `${gs.filter((g) => g.codes.length).length} groups`, line2: 'The icons the apps and dashboards use', rows: [] }, true),
      cardHtml({ title: 'Still to draw', ring: { level: todoTotal ? 'warn' : 'ok', icon: todoTotal ? 'exclamation' : 'check', fraction: 1 }, line1: `${todoTotal} ${todoTotal === 1 ? 'icon' : 'icons'}`, line2: 'Brand icons are in Brand icons', rows: [] }, true)].join('');
    cat.replaceChildren(...gs.map((g) => h('option', { value: g.id, selected: g.id === state.open }, `${g.title} (${g.codes.length + (g.pending || []).length})`)));
    drawPanel();
  }
  el.replaceChildren(h('div', { class: 'stack' }, sum, h('div', { class: 'row', style: 'gap:12px;flex-wrap:wrap;align-items:center' }, h('div', { style: 'flex:1;min-width:220px' }, search), cat, h('label', { class: 'row', style: 'gap:8px' }, h('span', { class: 'sub' }, 'Size'), size)), detail, panel));
  draw();
}
