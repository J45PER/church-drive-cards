// Snap to Shop: how Clive reads the To-Do app's camera snaps (docs/SNAP-TO-SHOP.md). The photo model, the barcode sources and their order,
// how sure a list guess must be, and how long photos are kept. Read and written through church_drive/snap/settings (changing needs an administrator).
import { h, soft } from './dom.js';
import { ic, toneVars } from '../ui.js';

export const SOURCE_INFO = {
  off: ['Open Food Facts', 'Groceries, drinks and snacks'],
  obf: ['Open Beauty Facts', 'Toiletries and cosmetics'],
  opff: ['Open Pet Food Facts', 'Pet food'],
  opf: ['Open Products Facts', 'Everything else'],
};
export const KEEP_CHOICES = [[1, '1 day'], [3, '3 days'], [7, '1 week'], [14, '2 weeks']];
export const SURE_MIN = 30, SURE_MAX = 95;

/** The source rows in the order they are tried: the ones that are on first (in their order), then the ones that are off. */
export function sourceRows(settings) {
  const on = (settings.sources || []).filter((k) => (settings.available_sources || []).includes(k));
  const off = (settings.available_sources || []).filter((k) => !on.includes(k));
  return [...on.map((key) => ({ key, on: true })), ...off.map((key) => ({ key, on: false }))];
}
/** Move a row up (-1) or down (+1); an off row stays below the ones that are on. */
export function moveRow(rows, i, dir) {
  const j = i + dir;
  if (j < 0 || j >= rows.length || rows[i].on !== rows[j].on) return rows;
  const out = rows.slice(); [out[i], out[j]] = [out[j], out[i]]; return out;
}
/** Turn a row on or off: on goes to the end of the ones that are on, off to the top of the ones that are off. */
export function toggleRow(rows, i) {
  const r = { ...rows[i], on: !rows[i].on }, rest = rows.filter((_, k) => k !== i);
  const on = rest.filter((x) => x.on), off = rest.filter((x) => !x.on);
  return [...on, r, ...off];
}
export const sourcesOf = (rows) => rows.filter((r) => r.on).map((r) => r.key);
export const surePercent = (v, fallback = 70) => Math.round(Math.max(SURE_MIN, Math.min(SURE_MAX, Number(v) * 100 || fallback)));
export const entityName = (id) => String(id || '').replace(/^ai_task\./, '').replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase()).replace(/\bAi\b/g, 'AI');

const problem = (e) => (e?.code === 'unknown_command' ? 'Home Assistant is running an older Church Drive without Snap to Shop. Update Church Drive in HACS, then restart Home Assistant.' : e?.code === 'unauthorized' ? 'Only an administrator can change these.' : e?.message || 'Home Assistant did not answer.');

export async function renderSnap(el, ctx) {
  el.innerHTML = '<p class="note">Reading Snap to Shop from the house…</p>';
  let data, msg = '';
  const load = async () => { data = await ctx.ha.call('church_drive/snap/settings'); };
  try { await load(); } catch (e) { el.replaceChildren(h('p', { class: 'err', role: 'alert' }, `Could not read Snap to Shop: ${problem(e)}`)); return; }
  const save = async (change) => {
    try { data = await ctx.ha.call('church_drive/snap/settings/set', change); msg = ''; } catch (e) { msg = problem(e); }
    draw();
  };
  const card = (title, icon, sub, ...body) => h('article', { class: 'tcard glow wc', style: toneVars(ctx, 'shopping') },
    h('div', { class: 'wc-h' }, h('span', { class: 'wc-i', html: null }), h('h2', {}, title)), h('p', { class: 'sub' }, sub), ...body);
  const withIcon = (c, icon) => { c.querySelector('.wc-i').innerHTML = ic(icon, 26); return c; };
  const draw = () => {
    const ents = data.ai_entities || [], chosen = data.ai_entity || '';
    const model = withIcon(card('Photo model', 'Reads product, list and receipt photos',
      '', h('div', { class: 'chips' }, [['', `First one found${ents[0] ? ` (${entityName(ents[0])})` : ''}`], ...ents.map((id) => [id, entityName(id)])]
        .map(([id, label]) => h('button', { type: 'button', class: 'chip', 'aria-pressed': String(chosen === id), onclick: () => save({ ai_entity: id }) }, label))),
      ents.length ? null : soft('No AI Task is set up in Home Assistant, so photos cannot be read yet.')), 'image-text');
    const rows = sourceRows(data);
    const srcs = withIcon(card('Barcode sources', 'Tried in this order; the first that knows the barcode wins', '',
      ...rows.map((r, i) => {
        const [name, what] = SOURCE_INFO[r.key] || [r.key, ''];
        return h('div', { class: 'mr', style: r.on ? '' : 'opacity:.6' },
          h('div', { class: 'mt' }, h('b', {}, name), h('small', {}, what)),
          h('button', { type: 'button', class: 'chip', 'aria-label': `Move ${name} up`, disabled: !r.on || i === 0, onclick: () => save({ sources: sourcesOf(moveRow(rows, i, -1)) }) }, '↑'),
          h('button', { type: 'button', class: 'chip', 'aria-label': `Move ${name} down`, disabled: !r.on || i + 1 >= rows.length || !rows[i + 1].on, onclick: () => save({ sources: sourcesOf(moveRow(rows, i, 1)) }) }, '↓'),
          h('button', { type: 'button', class: 'chip', role: 'switch', 'aria-checked': String(r.on), 'aria-pressed': String(r.on), onclick: () => save({ sources: sourcesOf(toggleRow(rows, i)) }) }, r.on ? 'On' : 'Off'));
      })), 'search');
    const pct = surePercent(data.sure);
    const range = h('input', { type: 'range', min: SURE_MIN, max: SURE_MAX, step: 5, value: pct, 'aria-label': 'How sure Clive must be' });
    const out = h('b', {}, `${pct}%`);
    range.addEventListener('input', () => { out.textContent = `${range.value}%`; });
    range.addEventListener('change', () => save({ sure: Number(range.value) / 100 }));
    const sure = withIcon(card('How sure Clive must be', 'Below this he asks "Which list for this?" instead of choosing', '',
      h('label', { class: 'mxv' }, soft('Asks more'), range, soft('Guesses more'), out)), 'sliders');
    const ppct = surePercent(data.pack_sure, 60);
    const prange = h('input', { type: 'range', min: SURE_MIN, max: SURE_MAX, step: 5, value: ppct, 'aria-label': 'How sure Clive must be of a pack size' });
    const pout = h('b', {}, `${ppct}%`);
    prange.addEventListener('input', () => { pout.textContent = `${prange.value}%`; });
    prange.addEventListener('change', () => save({ pack_sure: Number(prange.value) / 100 }));
    const packSure = withIcon(card('How sure Clive must be of a pack size', 'When a photo has no barcode, he only puts a pack size (such as 8 cans) on the item if his guess is at least this sure; otherwise it goes on as a single', '',
      h('label', { class: 'mxv' }, soft('Singles more'), prange, soft('Packs more'), pout)), 'sliders');
    const keep = withIcon(card('Photos kept', 'Product and list photos are deleted after this; the barcode and name are kept for good', '',
      h('div', { class: 'chips' }, KEEP_CHOICES.map(([d, t]) => h('button', { type: 'button', class: 'chip', 'aria-pressed': String((data.keep_days || 7) === d), onclick: () => save({ keep_days: d }) }, t)))), 'restore');
    el.replaceChildren(h('div', { class: 'stack' },
      h('div', { class: 'hls' }, h('div', { class: 'hl' }, h('span', { class: 'pi' }), h('span', {}, `${data.cached ?? 0} barcodes remembered`))),
      msg ? h('p', { class: 'err', role: 'alert' }, msg) : null,
      h('div', { class: 'hdg devgrid' }, h('div', { class: 'stack' }, model, keep), h('div', { class: 'stack' }, srcs, sure, packSure)),
      soft('Changes apply at once. Only an administrator can change them.')));
    el.querySelector('.hl .pi')?.insertAdjacentHTML('afterbegin', ic('qr-code', 18));
  };
  draw();
}
