// Brand icons (PHU): the Custom Brand Icons pack, browsable and assignable. The integration reads the pack (`church_drive/brand_icons`) because the
// website cannot; picking an icon then an entity sets that entity's icon in Home Assistant's entity registry, after the two-step confirm. The apps read entity
// icons live from the registry, so no app update is needed.
import { h } from './dom.js';
import { askChange } from './confirm.js';

const svg = (i, size = 28) => { const t = document.createElement('template'); t.innerHTML = `<svg viewBox="${i.box.join(' ')}" width="${size}" height="${size}" fill="currentColor" aria-hidden="true"><path d="${i.path.replace(/"/g, '')}"/></svg>`; return t.content.firstChild; };

/** Entities that match [query] by id or name (at most [max]). [states] is Home Assistant's state list. */
export function findEntities(states, query, max = 8) {
  const q = String(query || '').trim().toLowerCase();
  if (!q) return [];
  return states.filter((s) => s.entity_id.toLowerCase().includes(q) || String(s.attributes?.friendly_name || '').toLowerCase().includes(q)).slice(0, max);
}

/** What to ask Claude to do for an icon change that the Manager cannot apply itself. */
export const iconPrompt = (icon, entityId) => `In the Church Drive house, set the icon of ${entityId} to ${icon} (the Home Assistant entity registry icon). Check the entity exists first and tell me what you changed.`;

export async function renderPhuIcons(el, ctx) {
  const state = { q: '', offset: 0, picked: null };
  const grid = h('div', { class: 'phu-grid' }), more = h('div', { class: 'act' }), panel = h('div', { class: 'phu-assign' }), note = h('p', { class: 'note', role: 'status' });
  let total = 0, shown = 0, states = null;
  const load = async (append) => {
    note.textContent = 'Loading…';
    let r; try { r = await ctx.ha.call('church_drive/brand_icons', { query: state.q, offset: state.offset, limit: 60 }); } catch (e) { note.textContent = /unknown/i.test(e.message || '') ? 'This house needs a newer Clive for Home Assistant to list the brand icons.' : `Could not read the brand icons: ${e.message}`; return; }
    if (!r.available) { note.textContent = 'The Custom Brand Icons pack is not installed in Home Assistant (HACS), so there is nothing to list.'; return; }
    if (!append) { grid.replaceChildren(); shown = 0; }
    total = r.total; shown += r.icons.length;
    for (const i of r.icons) grid.append(h('button', { type: 'button', class: `phu-ic${state.picked?.name === i.name ? ' on' : ''}`, title: i.name, 'aria-label': i.name, onclick: () => pick(i) }, svg(i)));
    note.textContent = total ? `${total} icon${total === 1 ? '' : 's'}${state.q ? ` match "${state.q}"` : ''}.` : 'No icon matches.';
    more.replaceChildren(shown < total ? h('button', { type: 'button', class: 'btn', onclick: () => { state.offset = shown; load(true); } }, 'Show more') : null);
  };
  const pick = (i) => {
    state.picked = i; grid.querySelectorAll('.phu-ic').forEach((b) => b.classList.toggle('on', b.title === i.name));
    const out = h('div', { class: 'stack', style: 'gap:8px' }), box = h('input', { class: 'field', type: 'search', placeholder: 'Find an entity or device to give it this icon', 'aria-label': 'Find an entity' });
    box.addEventListener('input', async () => {
      states ||= await ctx.ha.call('get_states').catch(() => []);
      out.replaceChildren(...findEntities(states, box.value).map((s) => h('div', { class: 'nrow' }, h('div', { class: 'w' }, s.attributes?.friendly_name || s.entity_id, h('br'), h('span', { class: 'tag' }, s.entity_id)),
        h('button', { type: 'button', class: 'btn', onclick: () => askChange({ title: `Give ${s.attributes?.friendly_name || s.entity_id} the ${i.name} icon`, what: `${s.entity_id} will use ${i.name}. Dashboards change at once and the apps show it the next time they connect; no app update.`,
          apply: () => ctx.ha.call('config/entity_registry/update', { entity_id: s.entity_id, icon: i.name }), prompt: iconPrompt(i.name, s.entity_id) }) }, 'Use this icon'))));
    });
    panel.replaceChildren(h('div', { class: 'nh' }, h('span', { class: 'phu-big' }, svg(i, 40)), h('h3', {}, i.name)), box, out);
  };
  const search = h('input', { class: 'field', type: 'search', placeholder: 'Search the brand icons', 'aria-label': 'Search the brand icons' });
  let t; search.addEventListener('input', () => { clearTimeout(t); t = setTimeout(() => { state.q = search.value.trim(); state.offset = 0; load(false); }, 250); });
  el.replaceChildren(h('div', { class: 'stack' }, h('p', { class: 'sub' }, 'The Custom Brand Icons (phu:) installed in Home Assistant. Pick one, then the entity that should use it.'), search, note, panel, grid, more));
  load(false);
}
