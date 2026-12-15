// Brand icons (PHU): the Custom Brand Icons pack, browsable and assignable. The integration reads the pack (`church_drive/brand_icons`) because the
// website cannot; picking an icon then an entity sets that entity's icon in Home Assistant's entity registry, after the two-step confirm. The apps read entity
// icons live from the registry, so no app update is needed.
import { h } from './dom.js';
import { askChange } from './confirm.js';
import { cardHtml } from './home.js';
import { groupNames, groupKey } from './icon-groups.js';
import { infinite } from './brand-scroll.js';

/** A readable name for a brand icon: `phu:bulb-classic-off` is "Bulb classic off". */
export const readable = (name) => { const w = String(name).replace(/^phu:/, '').replace(/[-_]+/g, ' ').trim(); return w.charAt(0).toUpperCase() + w.slice(1); };
export const svg = (i, size = 28) => { const t = document.createElement('template'); t.innerHTML = `<svg viewBox="${i.box.join(' ')}" width="${size}" height="${size}" fill="currentColor" aria-hidden="true"><path d="${i.path.replace(/"/g, '')}"/></svg>`; return t.content.firstChild; };

/** Entities that match [query] by id or name (at most [max]). [states] is Home Assistant's state list. */
export function findEntities(states, query, max = 8) {
  const q = String(query || '').trim().toLowerCase();
  if (!q) return [];
  return states.filter((s) => s.entity_id.toLowerCase().includes(q) || String(s.attributes?.friendly_name || '').toLowerCase().includes(q)).slice(0, max);
}

/** What to ask Claude to do for an icon change that the Manager cannot apply itself. */
export const iconPrompt = (icon, entityId) => `In the Church Drive house, set the icon of ${entityId} to ${icon} (the Home Assistant entity registry icon). Check the entity exists first and tell me what you changed.`;

/** What to ask Claude to do for a group change the Manager cannot apply itself. */
export const groupPrompt = (name, group) => `In the Church Drive house, ${group ? `move the brand icon ${name} to the group "${group}"` : `put the brand icon ${name} back in the brand its name starts with`}: call the Home Assistant websocket command church_drive/manager/brand_group/set with {"name": "${name}", "group": ${group ? JSON.stringify(group) : 'null'}}. Tell me what you changed.`;

export async function renderPhuIcons(el, ctx) {
  const state = { q: '', open: null, picked: null, offset: 0, size: 128, tk: 0 };
  let states = null, groups = [], total = 0, names = null, assign = {};
  const cat = h('select', { class: 'sel2', 'aria-label': 'Brand', onchange: (e) => { state.open = e.target.value || null; state.offset = 0; if (state.open) load(); else { state.tk++; grid.replaceChildren(); note.textContent = ''; } results.hidden = !state.q && !state.open; } }), sum = h('div', { class: 'hcols' }), grid = h('div', { class: 'igrid' }), more = h('div', { class: 'sentinel', 'aria-hidden': 'true' }), panel = h('div', { class: 'phu-assign' }), note = h('p', { class: 'note', role: 'status' });
  const results = h('article', { class: 'hcard flat' }, h('h3', {}, 'Icons'), note, grid, more);
  // One long scroll: a page of drawings is read whenever the end of the list comes near (brand-scroll.js), not behind a "Show more" button.
  const fetchPage = async () => {
    const tk = state.tk, g = groups.find((x) => x.key === state.open), byGroup = g && !state.q, first = state.offset === 0;
    let r; try { r = await ctx.ha.call('church_drive/brand_icons', byGroup ? { only: g.names.slice(state.offset, state.offset + 60), limit: 60 } : { query: state.q, offset: state.offset, limit: 60 }); } catch (e) { note.textContent = /unknown/i.test(e.message || '') ? 'This house needs a newer Clive for Home Assistant to list the brand icons.' : e.message; return false; }
    if (tk !== state.tk) return false; // the list was changed while this page was coming
    if (!r.available) { note.textContent = 'The Custom Brand Icons pack is not installed in Home Assistant (HACS), so there is nothing to list.'; return false; }
    if (first) grid.replaceChildren();
    for (const i of r.icons) grid.append(h('button', { type: 'button', class: `itile phu-ic${state.picked?.name === i.name ? ' on' : ''}`, title: i.name, 'aria-label': i.name, onclick: () => pick(i) }, h('div', { class: `isq${state.picked?.name === i.name ? ' on' : ''}` }, svg(i, Math.round(state.size * 0.42))), h('b', {}, readable(i.name)), h('code', {}, i.name)));
    total = byGroup ? g.names.length : r.total; state.offset += byGroup ? 60 : r.icons.length; if (byGroup) state.offset = Math.min(state.offset, total);
    note.textContent = total ? `${g && !state.q ? `${g.label}: ` : ''}${total} icon${total === 1 ? '' : 's'}${state.q ? ` match "${state.q}"` : ''}.` : 'No icon matches.';
    return state.offset < total;
  };
  const scroller = infinite(more, fetchPage);
  const load = () => { state.tk++; state.offset = 0; note.textContent = 'Loading…'; return scroller.restart(); };
  // After a move: read the arrangement again, redraw the drop-down, and show the icon's new group (or leave the list alone if its group is gone).
  const refreshGroups = async (i) => {
    try { const r = await ctx.ha.call('church_drive/brand_icons', { names: true }); names = r.names || names; assign = r.assignments || {}; groups = groupNames(names, 3, assign); total = r.total ?? total; } catch { /* keep what is shown */ }
    if (!state.q) { const where = groups.find((g) => g.names.includes(i.name)); state.open = where ? where.key : (groups.some((g) => g.key === state.open) ? state.open : null); }
    drawCards(); if (state.q || state.open) load(); else { state.tk++; grid.replaceChildren(); note.textContent = ''; results.hidden = true; }
    pick(i);
  };
  const pick = (i) => {
    state.picked = i; grid.querySelectorAll('.phu-ic').forEach((b) => b.querySelector('.isq')?.classList.toggle('on', b.title === i.name));
    const out = h('div', { class: 'stack', style: 'gap:8px' }), box = h('input', { class: 'field', type: 'search', placeholder: 'Find an entity or device to give it this icon', 'aria-label': 'Find an entity' });
    box.addEventListener('input', async () => {
      states ||= await ctx.ha.call('get_states').catch(() => []);
      out.replaceChildren(...findEntities(states, box.value).map((s) => h('div', { class: 'nrow' }, h('div', { class: 'w' }, s.attributes?.friendly_name || s.entity_id, h('br'), h('span', { class: 'tag' }, s.entity_id)),
        h('button', { type: 'button', class: 'btn', onclick: () => askChange({ title: `Give ${s.attributes?.friendly_name || s.entity_id} the ${i.name} icon`, what: `${s.entity_id} will use ${i.name}. Dashboards change at once and the apps show it the next time they read the entity.`,
          apply: () => ctx.ha.call('config/entity_registry/update', { entity_id: s.entity_id, icon: i.name }), prompt: iconPrompt(i.name, s.entity_id) }) }, 'Use this icon'))));
    });
    // Which brand or group it sits in: any group in the list, a new one, or back to the brand its name starts with. A group left with no icons is gone.
    const own = groupKey(String(i.name).replace(/^phu:/, '').split(/[-_]/)[0]), now = assign[i.name] ? groupKey(assign[i.name]) : groups.find((g) => g.names.includes(i.name))?.key;
    const sel = h('select', { class: 'sel2', 'aria-label': 'Group' }, ...groups.map((g) => h('option', { value: g.label, selected: g.key === now }, `${g.label} (${g.names.length})`)), h('option', { value: '__own' }, 'Back to its own brand'), h('option', { value: '__new' }, 'New group…'));
    const nameIn = h('input', { class: 'field', placeholder: 'Name the new group', maxlength: 40, 'aria-label': 'New group name', hidden: true });
    sel.addEventListener('change', () => { nameIn.hidden = sel.value !== '__new'; if (!nameIn.hidden) nameIn.focus(); });
    const move = () => {
      const label = sel.value === '__new' ? nameIn.value.trim() : sel.value === '__own' ? null : sel.value;
      if (sel.value === '__new' && !label) { nameIn.focus(); return; }
      if (label && groupKey(label) === now && assign[i.name]) return;
      askChange({ title: `Move ${readable(i.name)}`, what: label ? `${i.name} will sit in "${label}" in Brand icons (a new group is made if there is none).` : `${i.name} goes back to the brand its name starts with (${own}).`,
        apply: () => ctx.ha.call('church_drive/manager/brand_group/set', { name: i.name, group: label }), done: () => refreshGroups(i), prompt: groupPrompt(i.name, label) });
    };
    panel.replaceChildren(h('article', { class: 'hcard flat' }, h('div', { class: 'nh' }, h('span', { class: 'phu-big' }, svg(i, 40)), h('h3', {}, i.name)),
      h('div', { class: 'pgrp' }, h('b', {}, 'Group'), h('div', { class: 'dpf' }, sel, h('button', { type: 'button', class: 'btn', onclick: move }, 'Move…')), nameIn), box, out));
  };
    const drawCards = () => {
    sum.innerHTML = cardHtml({ title: 'Brand icons', stat: { n: names ? total || names.length : '–', label: 'icons' }, line1: names ? `${groups.length} brands` : 'Reading the pack', line2: 'Custom Brand Icons (phu:) from HACS', rows: [] }, true);
    cat.replaceChildren(h('option', { value: '' }, 'Choose a brand'), ...groups.map((g) => h('option', { value: g.key, selected: g.key === state.open }, `${g.label} (${g.names.length})`)));
    cat.disabled = !!state.q; results.hidden = !state.q && !state.open;
  };
  const size = h('input', { type: 'range', min: 96, max: 208, step: 8, value: state.size, 'aria-label': 'Card size', oninput: (e) => { state.size = Number(e.target.value); grid.style.setProperty('--tw', `${state.size}px`); grid.querySelectorAll('.isq svg').forEach((v) => { v.setAttribute('width', Math.round(state.size * 0.42)); v.setAttribute('height', Math.round(state.size * 0.42)); }); } });
  const search = h('input', { class: 'field', type: 'search', placeholder: 'Search the brand icons', 'aria-label': 'Search the brand icons' });
  let t; search.addEventListener('input', () => { clearTimeout(t); t = setTimeout(() => { state.q = search.value.trim(); state.offset = 0; if (state.q) { drawCards(); load(); } else { state.open = null; drawCards(); state.tk++; grid.replaceChildren(); note.textContent = ''; } }, 250); });
  results.hidden = true; grid.style.setProperty('--tw', `${state.size}px`);
  el.replaceChildren(h('div', { class: 'stack' }, sum, h('div', { class: 'row', style: 'gap:12px;flex-wrap:wrap;align-items:center' }, h('div', { style: 'flex:1;min-width:220px' }, search), cat, h('label', { class: 'row', style: 'gap:8px' }, h('span', { class: 'sub' }, 'Size'), size)), panel, results));
  try { const first = sessionStorage.getItem('brandQuery'); if (first) { sessionStorage.removeItem('brandQuery'); search.value = first; state.q = first; } } catch { /* fine */ }
  try {
    const r = await ctx.ha.call('church_drive/brand_icons', { names: true });
    if (!r.available) { note.textContent = 'The Custom Brand Icons pack is not installed in Home Assistant (HACS), so there is nothing to list.'; return; }
    if (r.names) { names = r.names; assign = r.assignments || {}; groups = groupNames(names, 3, assign); total = r.total; }
  } catch (e) { note.textContent = /unknown/i.test(e.message || '') ? 'This house needs a newer Clive for Home Assistant to list the brand icons.' : e.message; return; }
  drawCards();
  if (!state.q && groups.length) { state.open = groups[0].key; drawCards(); }
  if (state.q || state.open || !names) load();
}
