// Shopping aisles: the aisles the shopping lists are sorted into (in shop order), and the products the house always puts in one aisle.
// The same list is in the To-Do app's sidebar. "Unsorted" is where an item goes when no aisle fits: always last, never removed.
// Read and written through church_drive/shopping, church_drive/shopping/aisles and church_drive/shopping/forget_aisle.
import { h, soft } from './dom.js';
import { ic, toneVars } from '../ui.js';

export const CATCH_ALL = 'Unsorted';
export const MAX_NAME = 30;
const same = (a, b) => String(a).trim().toLowerCase() === String(b).trim().toLowerCase();

/** A typed aisle name as stored: one line of single spaces, no longer than the house allows. */
export const cleanName = (v) => String(v || '').split(/\s+/).filter(Boolean).join(' ').slice(0, MAX_NAME);
/** Whether [name] can be a new aisle: not empty, not the catch-all (or its old name "Other"), not one that is already there (any case). */
export const canAdd = (aisles, name) => { const n = cleanName(name); return !!n && !same(n, CATCH_ALL) && !same(n, 'Other') && !aisles.some((a) => same(a, n)); };
/** [aisles] with one moved up (-1) or down (+1); the same list when it cannot move. */
export function moveAisle(aisles, i, dir) {
  const j = i + dir;
  if (j < 0 || j >= aisles.length) return aisles;
  const out = aisles.slice(); [out[i], out[j]] = [out[j], out[i]]; return out;
}
export const addAisle = (aisles, name) => (canAdd(aisles, name) ? [...aisles, cleanName(name)] : aisles);
/** [aisles] with one renamed to [name] (not to another aisle's name); the same list when it cannot be. */
export function renameAisle(aisles, i, name) {
  const n = cleanName(name);
  if (!n || same(n, CATCH_ALL) || same(n, 'Other') || aisles.some((a, k) => k !== i && same(a, n))) return aisles;
  return aisles.map((a, k) => (k === i ? n : a));
}
export const removeAisle = (aisles, i) => aisles.filter((_, k) => k !== i);

const problem = (e) => (e?.code === 'unknown_command' ? 'Home Assistant is running an older Church Drive without shopping aisles. Update Church Drive in HACS, then restart Home Assistant.' : e?.message || 'Home Assistant did not answer.');

export async function renderAisles(el, ctx) {
  el.innerHTML = '<p class="note">Reading the shopping aisles from the house…</p>';
  let aisles, remembered, msg = '';
  const apply = (d) => { aisles = d.aisles || []; remembered = d.remembered || []; };
  try { apply(await ctx.ha.call('church_drive/shopping')); } catch (e) { el.replaceChildren(h('p', { class: 'err', role: 'alert' }, `Could not read the aisles: ${problem(e)}`)); return; }
  const save = async (next, renames) => {
    try { apply(await ctx.ha.call('church_drive/shopping/aisles', { aisles: next, renames: renames || {} })); msg = ''; } catch (e) { msg = problem(e); }
    draw();
  };
  const forget = async (key) => {
    try { remembered = (await ctx.ha.call('church_drive/shopping/forget_aisle', { key })).remembered || []; msg = ''; } catch (e) { msg = problem(e); }
    draw();
  };
  const arrow = (label, text, disabled, fn) => h('button', { type: 'button', class: 'chip', 'aria-label': label, disabled, onclick: fn }, text);
  const draw = () => {
    const rows = aisles.map((a, i) => h('div', { class: 'mr' }, h('div', { class: 'mt' }, h('b', {}, a)),
      arrow(`Move ${a} up`, '↑', i === 0, () => save(moveAisle(aisles, i, -1))),
      arrow(`Move ${a} down`, '↓', i + 1 >= aisles.length, () => save(moveAisle(aisles, i, 1))),
      arrow(`Rename ${a}`, 'Rename', false, () => {
        const v = window.prompt('Aisle name', a);
        if (v == null) return;
        const next = renameAisle(aisles, i, v);
        if (next === aisles) { msg = 'That name is empty or already an aisle.'; draw(); } else save(next, { [a]: next[i] });
      }),
      arrow(`Remove ${a}`, 'Remove', false, () => { if (window.confirm(`Remove ${a}? Its items move to ${CATCH_ALL}.`)) save(removeAisle(aisles, i)); })));
    rows.push(h('div', { class: 'mr', style: 'opacity:.6' }, h('div', { class: 'mt' }, h('b', {}, CATCH_ALL), h('small', {}, 'Always last'))));
    const input = h('input', { type: 'text', maxlength: MAX_NAME, placeholder: 'Enter new aisle name', 'aria-label': 'New aisle name' });
    const add = () => { if (canAdd(aisles, input.value)) save(addAisle(aisles, input.value)); else { msg = 'That name is empty or already an aisle.'; draw(); } };
    input.addEventListener('keydown', (e) => { if (e.key === 'Enter') add(); });
    const card = (title, icon, ...body) => {
      const c = h('article', { class: 'tcard glow wc', style: toneVars(ctx, 'shopping') }, h('div', { class: 'wc-h' }, h('span', { class: 'wc-i' }), h('h2', {}, title)), ...body);
      c.querySelector('.wc-i').innerHTML = ic(icon, 26);
      return c;
    };
    const list = card('Shopping aisles', 'cd:cart-outline', ...rows, h('div', { class: 'row' }, input, h('button', { type: 'button', class: 'chip', onclick: add }, 'Add')));
    const kept = card('Remembered aisles', 'cd:check',
      ...(remembered.length ? remembered.map((r) => h('div', { class: 'mr' }, h('div', { class: 'mt' }, h('b', {}, r.text), h('small', {}, r.cat)),
        h('button', { type: 'button', class: 'chip', 'aria-label': `Forget ${r.text}`, onclick: () => forget(r.key) }, 'Forget'))) : [soft('Nothing remembered yet.')]));
    el.replaceChildren(h('div', { class: 'stack' }, msg ? h('p', { class: 'err', role: 'alert' }, msg) : null, h('div', { class: 'hdg devgrid' }, h('div', { class: 'stack' }, list), h('div', { class: 'stack' }, kept))));
  };
  draw();
}
