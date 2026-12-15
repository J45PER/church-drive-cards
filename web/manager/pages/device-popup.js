// The device pop-up on Device health: everything about one device in one place, and the three things that can be fixed from it: its name, its room and its icon.
// Each change goes through the two-step confirm (Apply now, or Send to Claude), so nothing is altered by accident. The icon is set on the device's main entity in Home Assistant's
// registry, which is where the apps and the dashboards read it from (a Church Drive icon `cd:…` or a brand icon `phu:…`).
import { h, soft } from './dom.js';
import { askChange } from './confirm.js';
import { healthColour, healthScore, iconFor } from './health.js';
import { deviceRows, fillBrandIcons, iconHtml } from './device-health.js';
import { fillIcons, icon, iconLibrary } from '../icons.js';
import { ago } from './logic.js';
import { esc, ic } from '../ui.js';
import { svg as brandSvg } from './phu-icons.js';
import { groupNames } from './icon-groups.js';
import { infinite } from './brand-scroll.js';

const el$ = (html) => { const t = document.createElement('template'); t.innerHTML = html; return t.content.firstChild; };
const DOMAIN_ORDER = ['light', 'switch', 'fan', 'climate', 'cover', 'lock', 'camera', 'vacuum', 'media_player', 'binary_sensor', 'sensor'];

/** The entity that carries the device's icon: the first that is not a diagnostic or setting, by the kind of thing people care about, then by name. */
export function mainEntity(ids, reg) {
  const rank = (id) => { const d = DOMAIN_ORDER.indexOf(id.split('.')[0]); return d === -1 ? DOMAIN_ORDER.length : d; };
  return [...ids].sort((a, b) => Number(!!reg.entities.get(a)?.category) - Number(!!reg.entities.get(b)?.category) || rank(a) - rank(b) || a.localeCompare(b))[0] || null;
}
/** The icon set on any of the device's entities in the registry (the one the apps read), or null. */
export const iconSetOn = (ids, reg) => ids.map((i) => reg.entities.get(i)?.icon).find(Boolean) || null;

export const prompts = {
  name: (d, name) => `In the Church Drive house, rename the Home Assistant device "${d.name}" (device id ${d.id}) to "${name}" (the device name_by_user). Check the device exists first and tell me what you changed.`,
  area: (d, area) => `In the Church Drive house, move the Home Assistant device "${d.name}" (device id ${d.id}) to the room "${area}". Check the device and the room exist first and tell me what you changed.`,
  icon: (d, entity, name) => `In the Church Drive house, set the icon of ${entity} (the main entity of the device "${d.name}") to ${name} in the Home Assistant entity registry. Check the entity exists first and tell me what you changed.`,
};

function drawn(name, px) { return el$(iconHtml(name, px)); }

export function openDevicePopup(ctx, d, reg, states, { onChanged = () => {} } = {}) {
  const ids = reg.byDevice.get(d.id) || [], main = mainEntity(ids, reg), current = iconSetOn(ids, reg);
  const dev = reg.devices.get(d.id) || {}, areas = [...reg.areas].sort((a, b) => a[1].localeCompare(b[1]));
  const score = healthScore(d), col = healthColour(score), now = Date.now();
  const back = h('div', { class: 'cfm-back dpb', role: 'dialog', 'aria-modal': 'true', 'aria-label': d.name });
  const close = () => { back.remove(); document.removeEventListener('keydown', onKey); };
  const onKey = (e) => { if (e.key === 'Escape') close(); };
  document.addEventListener('keydown', onKey);
  back.addEventListener('click', (e) => { if (e.target === back) close(); });
  const box = h('div', { class: 'dpop' }); back.append(box);
  const done = async () => { close(); await onChanged(); };
  const closeBtn = () => h('button', { class: 'btn quiet dpx', type: 'button', 'aria-label': 'Close', onclick: close }, 'Close');

  const row = (label, value, mono) => h('div', { class: 'dpr' }, h('span', {}, label), h('b', { class: mono ? 'mono' : '' }, value || '–'));
  // ---- the main view ----
  const mainView = () => {
    const nameIn = h('input', { class: 'field', value: dev.own || d.name, 'aria-label': 'Device name' });
    const areaSel = h('select', { class: 'sel2', 'aria-label': 'Room' }, h('option', { value: '' }, 'No room'), areas.map(([id, n]) => h('option', { value: id, selected: id === dev.areaId }, n)));
    const wheel = h('span', { class: 'dphw', style: `color:${col}` });
    wheel.innerHTML = `<svg viewBox="0 0 52 52" aria-hidden="true"><circle cx="26" cy="26" r="23" class="dwt"/>${score > 0 ? `<circle cx="26" cy="26" r="23" class="dwf" stroke-dasharray="${(144.5 * score / 100).toFixed(1)} 144.5" transform="rotate(-90 26 26)"/>` : ''}</svg><span class="dpi">${iconHtml(iconFor(d, true), 30)}</span>`;
    const entityRows = ids.map((id) => { const s = states[id], rg = reg.entities.get(id); return h('div', { class: 'dpe' }, h('span', { class: 'dpen' }, h('b', {}, s?.attributes?.friendly_name || rg?.name || id), h('code', {}, id)), h('span', { class: 'dpev' }, s ? `${s.state}${s.attributes?.unit_of_measurement ? ` ${s.attributes.unit_of_measurement}` : ''}` : '–')); });
    const hdr = h('div', { class: 'dph' }, wheel, h('div', { class: 'dpt' }, h('h3', {}, d.name), soft([d.area, [d.manufacturer, d.model].filter(Boolean).join(' ')].filter(Boolean).join(' · '))), h('span', { class: 'dps', style: `color:${col}` }, h('b', {}, String(score)), h('small', {}, 'health')));
    const bars = h('div'); bars.innerHTML = deviceRows(d, now, true);
    box.replaceChildren(h('div', { class: 'dpbar r' }, closeBtn()), hdr, bars,
      h('section', { class: 'dpsec' }, h('h4', {}, 'Name'), h('div', { class: 'dpf' }, nameIn, h('button', { class: 'btn', type: 'button', onclick: () => {
        const v = nameIn.value.trim(); if (!v || v === (dev.own || d.name)) return;
        askChange({ title: `Rename ${d.name}`, what: `The device will be called "${v}" in Home Assistant, the apps and this website.`, apply: () => ctx.ha.call('config/device_registry/update', { device_id: d.id, name_by_user: v }), done, prompt: prompts.name(d, v) });
      } }, 'Rename…'))),
      h('section', { class: 'dpsec' }, h('h4', {}, 'Room'), h('div', { class: 'dpf' }, areaSel, h('button', { class: 'btn', type: 'button', onclick: () => {
        if ((areaSel.value || null) === (dev.areaId || null)) return; const label = areaSel.selectedOptions[0].textContent;
        askChange({ title: `Move ${d.name}`, what: `The device will be in "${label}".`, apply: () => ctx.ha.call('config/device_registry/update', { device_id: d.id, area_id: areaSel.value || null }), done, prompt: prompts.area(d, label) });
      } }, 'Move…'))),
      h('section', { class: 'dpsec' }, h('h4', {}, 'Icon'), h('div', { class: 'dpf' }, h('span', { class: 'dpcur' }, current ? drawn(current, 28) : el$(icon(iconFor(d), 28)), h('span', {}, current ? h('code', {}, current) : soft('Chosen by the apps from what the device is')), main ? soft(`Set on ${main}`) : ''),
        h('button', { class: 'btn', type: 'button', disabled: !main, onclick: iconView }, 'Set icon…'))),
      h('section', { class: 'dpsec' }, h('h4', {}, 'Details'), row('Device id', d.id, true), row('Manufacturer', d.manufacturer), row('Model', d.model), row('Firmware', dev.firmware), row('Last heard', d.heard ? ago(d.heard) : null)),
      h('section', { class: 'dpsec' }, h('h4', {}, `Entities (${ids.length})`), ...entityRows),
      );
    fillIcons(box); fillBrandIcons(box, ctx);
  };

  // ---- the icon view: Church Drive icons by group, or the brand icons by brand; both have a drop-down and a search ----
  const iconView = () => {
    const lib = iconLibrary(), groups = (lib.groups || []).filter((g) => g.codes.length), tab = { v: 'cd' }, brand = { names: null, assign: {}, groups: [], offset: 0, tk: 0 };
    const grid = h('div', { class: 'igrid dpg' }), note = h('p', { class: 'note', role: 'status' }), more = h('div', { class: 'sentinel', 'aria-hidden': 'true' });
    const sel = h('select', { class: 'sel2', 'aria-label': 'Group' }), q = h('input', { class: 'field', type: 'search', 'aria-label': 'Search the icons' });
    const choose = (name) => askChange({ title: `Icon for ${d.name}`, what: `${main} will use ${name}. Dashboards change at once and the apps show it the next time they read the entity.`,
      apply: () => ctx.ha.call('config/entity_registry/update', { entity_id: main, icon: name }), done, prompt: prompts.icon(d, main, name) });
    const tile = (name, art, label) => h('button', { type: 'button', class: `itile${name === current ? ' cur' : ''}`, title: name, onclick: () => choose(name) }, h('div', { class: 'isq' }, art), h('b', {}, label), h('code', {}, name));
    const drawCd = () => {
      const term = q.value.trim().toLowerCase(), all = sel.value === '', pool = all ? groups.flatMap((g) => g.codes) : (groups.find((x) => x.id === sel.value)?.codes || []);
      const codes = [...new Set(pool)].filter((c) => !term || c.toLowerCase().includes(term) || String(lib.icons[c]?.n || '').toLowerCase().includes(term));
      grid.replaceChildren(...codes.map((c) => tile(c, el$(icon(c, 36)), lib.icons[c]?.n || c))); brand.tk++;
      note.textContent = codes.length ? `${codes.length} icon${codes.length === 1 ? '' : 's'}` : 'No icon matches.'; fillIcons(box);
    };
    // The brand icons are one long scroll: a page of drawings is read whenever the end of the list comes near, not behind a button.
    const fetchBrand = async () => {
      const tk = brand.tk, term = q.value.trim(), g = !term && brand.groups.find((x) => x.key === sel.value), first = brand.offset === 0;
      const r = await ctx.ha.call('church_drive/brand_icons', g ? { only: g.names.slice(brand.offset, brand.offset + 60), limit: 60 } : { query: term, offset: brand.offset, limit: 60 }).catch((e) => { note.textContent = /unknown/i.test(e.message || '') ? 'This house needs a newer Clive for Home Assistant to list the brand icons.' : e.message; return null; });
      if (!r || tk !== brand.tk) return false;
      const total = g ? g.names.length : r.total, tiles = (r.icons || []).map((i) => tile(i.name, brandSvg(i, 36), i.name.replace(/^phu:/, '').replace(/[-_]+/g, ' ')));
      if (first) grid.replaceChildren(...tiles); else grid.append(...tiles);
      brand.offset += 60; note.textContent = total ? `${total} icon${total === 1 ? '' : 's'}` : 'No icon matches.';
      return brand.offset < total;
    };
    const scroller = infinite(more, fetchBrand, '300px');
    const drawBrand = () => {
      brand.tk++; brand.offset = 0;
      if (!q.value.trim() && !sel.value) { grid.replaceChildren(); note.textContent = 'Choose a brand, or type a name such as hue, sonos or doorbell.'; return; }
      note.textContent = 'Reading…'; scroller.restart();
    };
    const fillSel = () => {
      if (tab.v === 'cd') sel.replaceChildren(h('option', { value: '' }, `All groups (${new Set(groups.flatMap((g) => g.codes)).size})`), ...groups.map((g) => h('option', { value: g.id }, `${g.title} (${g.codes.length})`)));
      else sel.replaceChildren(h('option', { value: '' }, 'All brands'), ...brand.groups.map((g) => h('option', { value: g.key }, `${g.label} (${g.names.length})`)));
      q.placeholder = tab.v === 'cd' ? 'Search the Church Drive icons' : 'Search the brand icons';
    };
    const draw = () => (tab.v === 'cd' ? drawCd() : drawBrand());
    const tabs = h('div', { class: 'dptabs' }, ...[['cd', 'Church Drive icons'], ['phu', 'Brand icons']].map(([k, l]) => h('button', { type: 'button', class: `chip${tab.v === k ? ' on' : ''}`, 'aria-pressed': String(tab.v === k), onclick: async (e) => {
      tab.v = k; q.value = ''; tabs.querySelectorAll('button').forEach((b) => { b.classList.toggle('on', b === e.currentTarget); b.setAttribute('aria-pressed', String(b === e.currentTarget)); });
      if (k === 'phu' && !brand.names) { try { const r = await ctx.ha.call('church_drive/brand_icons', { names: true }); brand.names = r.names || []; brand.assign = r.assignments || {}; brand.groups = groupNames(brand.names, 3, brand.assign); } catch { brand.names = []; } }
      fillSel(); draw();
    } }, l)));
    sel.addEventListener('change', () => { q.value = ''; draw(); }); let t; q.addEventListener('input', () => { clearTimeout(t); t = setTimeout(draw, 250); });
    const bar = h('div', { class: 'dpbar' }, h('h3', {}, `Icon for ${d.name}`), h('button', { class: 'btn quiet', type: 'button', onclick: mainView }, 'Back'), closeBtn());
    box.replaceChildren(bar, soft(`Set on ${main}, which is where the apps and the dashboards read it.`), tabs, h('div', { class: 'dpf' }, sel, q), note, h('div', { class: 'dpscroll' }, grid, more));
    fillSel(); drawCd();
  };

  mainView(); document.body.append(back); back.querySelector('input')?.focus();
  return close;
}
