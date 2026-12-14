// The icon library, organised as the Church Drive icons sheet is: its sections in order, each icon in a square card with its name and its code below.
// A section is chosen from a drop-down. The sections still to draw (the Hue and Ring brand icons, the round screen font) are checked against the Custom Brand Icons pack,
// and a match shows its drawing with a way to open it in Brand icons.
import { h, soft } from './dom.js';
import { icon, iconLibrary, loadIcons } from '../icons.js';
import { cardHtml } from './home.js';
import { brandMatch } from './icon-groups.js';
import { svg as brandSvg } from './phu-icons.js';

const family = (code) => code.split(/[ :_]/)[0] || code;
const el$ = (html) => { const t = document.createElement('template'); t.innerHTML = html; return t.content.firstChild; };

export async function renderIconLibrary(el, ctx) {
  el.replaceChildren(h('p', { class: 'note' }, 'Loading the icon set…'));
  await loadIcons(ctx.house);
  const { icons, namespaces = {}, pending = [], sections = [], names = {}, extra = {}, notes = {}, count } = iconLibrary();
  const codes = Object.keys(icons);
  if (!codes.length) { el.replaceChildren(h('p', { class: 'err', role: 'alert' }, 'The icon set could not be loaded.')); return; }
  // Without the sheet's sections (an older house) the icons are grouped by the section name each one carries.
  const secs = sections.length ? sections : [...new Set(codes.map((c) => icons[c].s || family(c)))].map((t) => ({ id: t, title: t, desc: '', codes: codes.filter((c) => (icons[c].s || family(c)) === t), pending: [] }));
  const nameOf = (c) => icons[c]?.n || extra[c]?.n || names[c] || c;
  const detailOf = (c) => icons[c]?.d || notes[c] || '';
  const drawnTotal = secs.reduce((n, s) => n + s.codes.length, 0), todoTotal = secs.reduce((n, s) => n + (s.pending || []).length, 0) || pending.length;
  let brandNames = []; const drawn = {};
  const state = { q: '', open: secs[0].id, size: 128, pick: null };
  const sum = h('div', { class: 'hcols' }), panel = h('div'), detail = h('article', { class: 'hcard flat icon-detail', hidden: true });
  const cat = h('select', { class: 'sel2', 'aria-label': 'Section', onchange: (e) => { state.open = e.target.value; drawPanel(); } });
  const search = h('input', { class: 'field', type: 'search', placeholder: 'Search icons by name, code or what they are for', 'aria-label': 'Search icons', oninput: (e) => { state.q = e.target.value.trim().toLowerCase(); cat.disabled = !!state.q; drawPanel(); } });
  const size = h('input', { type: 'range', min: 96, max: 208, step: 8, value: state.size, 'aria-label': 'Card size', oninput: (e) => { state.size = Number(e.target.value); drawPanel(); } });
  const copy = async (code) => { try { await navigator.clipboard.writeText(code); } catch { /* no clipboard here */ } };
  const art = (c, px) => {
    if (icons[c]) return el$(icon(c, px));
    if (extra[c]) return el$(`<svg class="ico" width="${px}" height="${px}" viewBox="${extra[c].vb}" fill="currentColor" aria-hidden="true">${extra[c].svg}</svg>`);
    const m = brandMatch(c, brandNames); return m && drawn[m] ? brandSvg(drawn[m], px) : h('span', { class: 'ito' }, '?');
  };
  const show = (c) => {
    state.pick = c; detail.hidden = false;
    const m = !icons[c] && !extra[c] ? brandMatch(c, brandNames) : null;
    detail.replaceChildren(h('div', { class: 'row' }, h('span', { class: 'icon-big' }, art(c, 96)),
      h('div', { style: 'flex:1' }, h('h3', {}, nameOf(c)), h('p', { class: 'mono' }, c), detailOf(c) ? soft(detailOf(c)) : '', soft([namespaces[family(c)]].filter(Boolean).join(' · ')),
        h('div', { class: 'row', style: 'gap:8px;margin-top:8px' }, h('button', { class: 'btn quiet', type: 'button', onclick: () => copy(c) }, 'Copy code'),
          m ? h('button', { class: 'btn quiet', type: 'button', onclick: () => { try { sessionStorage.setItem('brandQuery', m.replace(/^phu:/, '')); } catch { /* fine */ } location.hash = '#design/brand'; } }, `Open ${m.replace(/^phu:/, '')} in Brand icons`) : '',
          h('button', { class: 'btn quiet', type: 'button', onclick: () => { detail.hidden = true; } }, 'Close')))));
  };
  const tile = (c, todo) => {
    const sq = h('div', { class: `isq${state.pick === c ? ' on' : ''}${todo && !brandMatch(c, brandNames) ? ' none' : ''}` }, art(c, Math.round(state.size * 0.42)));
    return h('button', { type: 'button', class: 'itile', title: detailOf(c) || nameOf(c), onclick: () => { show(c); drawPanel(); } }, sq, h('b', {}, nameOf(c)), h('code', {}, c));
  };
  // The size is the whole card (96 to 208 px wide), so the name and code always keep their own row.
  const grid = (tiles) => { const g = h('div', { class: 'igrid' }, ...tiles); g.style.setProperty('--tw', `${state.size}px`); return g; };
  function drawPanel() {
    let box;
    if (state.q) {
      const hit = (c) => `${nameOf(c)} ${c} ${detailOf(c)}`.toLowerCase().includes(state.q);
      const list = secs.flatMap((s) => [...s.codes.filter(hit).map((c) => [c, false]), ...(s.pending || []).filter(hit).map((c) => [c, true])]);
      box = h('article', { class: 'hcard flat' }, h('h3', {}, `Results (${list.length})`), list.length ? grid(list.map(([c, t]) => tile(c, t))) : soft('No icon matches.'));
    } else {
      const s = secs.find((x) => x.id === state.open) || secs[0], todo = s.pending || [];
      box = h('article', { class: 'hcard flat' }, h('h3', {}, s.title), s.desc ? h('p', { class: 'idesc' }, s.desc) : '', grid([...s.codes.map((c) => tile(c, false)), ...todo.map((c) => tile(c, true))]));
    }
    panel.replaceChildren(box);
  }
  function draw() {
    const matches = secs.reduce((n, s) => n + (s.pending || []).filter((c) => brandMatch(c, brandNames)).length, 0);
    sum.innerHTML = [cardHtml({ title: 'Drawn', stat: { n: drawnTotal, label: 'icons' }, line1: `${secs.length} sections`, line2: 'In the order of the Church Drive icons sheet', rows: [] }, true),
      cardHtml({ title: 'Still to draw', ring: { level: todoTotal ? 'warn' : 'ok', icon: todoTotal ? 'exclamation' : 'check', fraction: 1 }, line1: `${todoTotal} icons`, line2: brandNames.length ? `${matches} found in the brand set` : 'Brand set not read', rows: [] }, true)].join('');
    cat.replaceChildren(...secs.map((s) => h('option', { value: s.id, selected: s.id === state.open }, `${s.title} (${s.codes.length + (s.pending || []).length})`)));
    drawPanel();
  }
  el.replaceChildren(h('div', { class: 'stack' }, sum, h('div', { class: 'row', style: 'gap:12px;flex-wrap:wrap;align-items:center' }, h('div', { style: 'flex:1;min-width:220px' }, search), cat, h('label', { class: 'row', style: 'gap:8px' }, h('span', { class: 'sub' }, 'Size'), size)), detail, panel));
  draw();
  try {
    const r = await ctx.ha.call('church_drive/brand_icons', { names: true });
    if (r?.names) {
      brandNames = r.names; draw();
      const want = secs.flatMap((s) => s.pending || []).map((c) => brandMatch(c, brandNames)).filter(Boolean);
      for (let i = 0; i < want.length; i += 100) { const d = await ctx.ha.call('church_drive/brand_icons', { only: want.slice(i, i + 100), limit: 100 }).catch(() => null); (d?.icons || []).forEach((x) => { drawn[x.name] = x; }); }
      drawPanel();
    }
  } catch { /* an older Clive for Home Assistant: no match shown */ }
}
