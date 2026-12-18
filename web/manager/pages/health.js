// The Device health page: every device that has a battery, a filter or a connection to watch, in tiles of one size, with the icon that says which kind of
// trouble it is. Three ways to look at the same list (grid, by room, list) and a switch for just the ones that need attention.
import { BAD, OK, WARN, ago, buildRegistry, deviceHealthList, healthSummary } from './logic.js';
import { fillIcons, icon } from '../icons.js';
import { cleanup } from '../kit.js';
import { circ, esc, ic, palette, pill, readableOn, states as readStates, toneVars } from '../ui.js';

const TONE_OF = { [OK]: 'ok', [WARN]: 'warn', [BAD]: 'bad' };
const LEVEL_WORD = { [OK]: 'Fine', [WARN]: 'Check soon', [BAD]: 'Needs you' };

/** The icon that says what is wrong (or fine) with a device: not responding, a battery, a filter, a stale reading. */
export function healthIcon(d) {
  if (d.offline) return 'cd:wifi-off';
  if (d.staleReason) return 'cd:clock-alert';
  if (d.batteryLevel != null && d.batteryLevel !== OK) return d.battery != null && d.battery <= 20 ? 'cd:battery-0' : 'cd:battery-low';
  if (d.filterLevel != null && d.filterLevel !== OK) return 'cd:air-filter';
  if (d.battery != null) return d.battery >= 75 ? 'cd:battery-100' : d.battery >= 35 ? 'cd:battery-50' : 'cd:battery-low';
  if (d.filter != null) return 'cd:air-filter';
  return 'cd:device-health';
}
// The colour ramp and the device icon rules are the apps' own (design/clive/rules.json, read from the house); these are the same values for a house that cannot be read.
let RAMP = { fine_from_percent: 80, worst_at_percent: 15, saturation: 0.7, lightness: 0.62 };
let RULES = null;
// The score numbers are the apps' own too (rules.json, device_health.score).
let SCORE = { weights: { battery: 4, filter: 3, signal: 2, heard: 1 }, cap_above_lowest: 20, stale_cap: 50, heard_hours: { full: 6, half: 72, zero: 336 }, no_readings: { fine: 100, warn: 60, bad: 20 } };
/** Takes the house's rules (`church_drive/design`, inline.rules): the colour ramp and which icon each kind of device gets. */
export function setDeviceRules(rules) { if (rules?.device_health?.ramp) RAMP = { ...RAMP, ...rules.device_health.ramp }; if (rules?.device_health?.score) SCORE = { ...SCORE, ...rules.device_health.score }; RULES = rules?.device_icons || null; }

/** The status colour for a percentage, as the apps work it out: green from the "fine" mark (80%) down, shading through yellow and orange to red at the "worst" mark (15%). The lightness is the page's `--dl`, so it reads on dark and light. */
export const healthColour = (pct) => {
  const sev = Math.max(0, Math.min(1, (RAMP.fine_from_percent - pct) / (RAMP.fine_from_percent - RAMP.worst_at_percent)));
  return `hsl(${Math.round(120 * (1 - sev))} ${Math.round(RAMP.saturation * 100)}% var(--dl, ${Math.round(RAMP.lightness * 100)}%))`;
};
/** The colour of a device: its overall score on the ramp. */
export const colourOf = (d) => healthColour(healthScore(d));

/** The icon a device shows, the way the apps choose it (design/clive/rules.json, `device_icons`): a filter reading is an air purifier, then what its entities say it is (a door, a motion sensor, a camera...), then a bulb for a plain light, then a battery. A brand icon (phu:) cannot be drawn here yet, so it is skipped. null leaves the icon for what is wrong. */
export function deviceIcon(d, brand = false) {
  const r = RULES;
  // An icon set on one of the device's entities in Home Assistant (in the Manager) comes first: one of Church Drive's own, or a brand icon (which only some places can draw).
  const set = d.entityIcon, prefixes = r?.entity_icon_prefixes || ['phu:', 'cd:'];
  if (set && prefixes.some((p) => set.startsWith(p)) && (brand || !set.startsWith('phu:'))) return set;
  if (!r) return null;
  const drawn = (n) => (n && !String(n).startsWith(r.own_brand_icon_prefix || 'phu:') ? String(n).replace(/^mdi:/, 'cd:') : null);
  const kinds = d.kinds || [], has = (domain, classes) => kinds.some((k) => k.id.startsWith(`${domain}.`) && (!classes?.length || classes.includes(k.dc)));
  if (d.filter != null && r.filter_icon) return drawn(r.filter_icon);
  for (const k of r.kinds || []) {
    if (!has(k.domain, k.classes)) continue;
    if (k.and_has && !has(k.and_has.domain, k.and_has.classes)) continue;
    if (k.unless_entity_id_has && kinds.some((x) => x.id.startsWith(`${k.unless_entity_id_has.domain}.`) && x.id.includes(k.unless_entity_id_has.contains))) continue;
    return drawn(k.icon);
  }
  if (d.battery == null && kinds.some((k) => k.id.startsWith('light.'))) return drawn(r.plain_light_icon);
  if (d.battery != null || d.low) return drawn(r.battery_icon);
  return null;
}
/** The icon for the card: the device's own, or the one for what is wrong when it has none. */
export const iconFor = (d, brand = false) => (d.entityIcon && deviceIcon(d, brand) === d.entityIcon ? d.entityIcon : d.offline ? healthIcon(d) : deviceIcon(d, brand) || healthIcon(d));

/** How recently a device was heard, as a percentage: full for the first hours, easing down to half and then to nothing (the hours are in the rules). */
export const freshnessPct = (heard, now = Date.now()) => {
  if (heard == null) return null; const h = (now - heard) / 3600000, { full, half, zero } = SCORE.heard_hours;
  return h <= full ? 100 : h <= half ? Math.round(100 - ((h - full) / (half - full)) * 50) : h <= zero ? Math.round(50 - ((h - half) / (zero - half)) * 50) : 0;
};
/** The readings a device has, as [{ key, label, pct, weight }] (battery, filter, signal, how recently it was heard). */
export function readingsOf(d, now = Date.now()) {
  const out = [];
  if (d.battery != null) out.push({ key: 'battery', label: 'Battery', pct: d.battery });
  if (d.filter != null) out.push({ key: 'filter', label: 'Filter', pct: d.filter });
  if (d.signal != null) out.push({ key: 'signal', label: 'Signal', pct: d.signal });
  const f = freshnessPct(d.heard, now); if (f != null && !d.offline) out.push({ key: 'heard', label: 'Heard', pct: f });
  return out.map((r) => ({ ...r, weight: SCORE.weights[r.key] }));
}
/**
 * The overall health score, 0 to 100: a weighted average of the readings, held down by the weakest of them so one dead part cannot hide behind good ones, and held to the stale cap
 * when the house says the device stopped responding. A device that is not responding scores 0. A device with no readings scores by its level. The numbers are in the rules.
 */
export function healthScore(d, now = Date.now()) {
  if (d.offline) return 0;
  const r = readingsOf(d, now), n = SCORE.no_readings;
  if (!r.length) return d.level === BAD ? n.bad : d.level === WARN ? n.warn : n.fine;
  const sum = r.reduce((t, x) => t + x.weight, 0);
  let score = r.reduce((t, x) => t + x.pct * x.weight, 0) / sum;
  score = Math.min(score, Math.min(...r.map((x) => x.pct)) + SCORE.cap_above_lowest);
  if (d.staleReason) score = Math.min(score, SCORE.stale_cap);
  return Math.round(Math.max(0, Math.min(100, score)));
}
/** What is wrong with a device, most urgent first: [{ text, level }] (level 2 needs you, 1 check soon). Empty when nothing is. */
export function issuesOf(d, now = Date.now()) {
  const out = [], add = (rank, text, level) => out.push({ rank, text, level });
  if (d.offline) add(0, 'Not responding', BAD);
  if (d.staleReason) add(1, d.staleReason, WARN);
  if (d.batteryLevel === BAD) add(2, d.battery != null ? `Battery nearly flat (${d.battery}%)` : 'Battery low', BAD);
  if (d.filterLevel === BAD) add(3, `Filter needs changing (${d.filter}%)`, BAD);
  if (d.batteryLevel === WARN) add(4, d.battery != null ? `Battery getting low (${d.battery}%)` : 'Battery low', WARN);
  if (d.filterLevel === WARN) add(5, `Filter getting low (${d.filter}%)`, WARN);
  if (d.signal != null && d.signal < 30) add(6, `Weak signal (${d.signal}%)`, WARN);
  const f = freshnessPct(d.heard, now); if (!d.offline && f != null && f < 30) add(7, `Not heard for ${Math.max(1, Math.round((now - d.heard) / 86400000))} days`, WARN);
  return out.sort((a, b) => a.rank - b.rank);
}

const ago0 = (ms, now) => { const m = Math.max(0, Math.round((now - ms) / 60000)); return m < 1 ? 'just now' : m < 90 ? `${m} min ago` : m < 2880 ? `${Math.round(m / 60)} h ago` : `${Math.round(m / 1440)} days ago`; };
/** Other things worth knowing about a device, from its entities, by what kind of thing it is: [{ icon, label, value }]. A motion sensor says when it last saw motion, a door whether it is open, and so on. */
export function statsOf(d, now = Date.now()) {
  const out = [], ents = d.ents || [], on = (e) => e.state === 'on', known = (e) => e.state !== 'unavailable' && e.state !== 'unknown';
  for (const e of ents) {
    if (!known(e)) continue;
    const dom = e.id.split('.')[0];
    if (dom === 'binary_sensor' && ['motion', 'occupancy', 'presence'].includes(e.dc)) out.push({ icon: 'motion-sensor', label: e.dc === 'motion' ? 'Last motion' : 'Last seen', value: on(e) ? 'Now' : e.changed ? ago0(e.changed, now) : 'Clear' });
    else if (dom === 'binary_sensor' && ['door', 'window', 'opening', 'garage_door'].includes(e.dc)) out.push({ icon: e.dc === 'window' ? 'window' : 'door', label: on(e) ? 'Open' : 'Closed', value: e.changed ? `since ${ago0(e.changed, now).replace(' ago', '')}` : '' });
    else if (dom === 'binary_sensor' && ['smoke', 'carbon_monoxide', 'heat', 'gas'].includes(e.dc)) out.push({ icon: 'alert-circle', label: 'Alarm', value: on(e) ? 'Alarm!' : 'Clear' });
    else if (dom === 'binary_sensor' && e.dc === 'moisture') out.push({ icon: 'water-medium', label: 'Moisture', value: on(e) ? 'Wet' : 'Dry' });
    else if (dom === 'sensor' && e.dc === 'illuminance') out.push({ icon: 'sun', label: 'Brightness', value: `${Math.round(Number(e.state))} ${e.unit || 'lx'}` });
    else if (dom === 'sensor' && e.dc === 'temperature') out.push({ icon: 'thermometer', label: 'Temperature', value: `${Number(e.state).toFixed(1)} ${e.unit || '°C'}` });
    else if (dom === 'sensor' && e.dc === 'humidity') out.push({ icon: 'humidity', label: 'Humidity', value: `${Math.round(Number(e.state))} ${e.unit || '%'}` });
    else if (dom === 'sensor' && e.dc === 'power') out.push({ icon: 'power', label: 'Power', value: `${Math.round(Number(e.state))} ${e.unit || 'W'}` });
    else if (dom === 'lock') out.push({ icon: 'lock', label: 'Lock', value: e.state });
    else if (dom === 'camera') out.push({ icon: 'cctv', label: 'Camera', value: e.state });
  }
  return out.filter((x, i, a) => a.findIndex((y) => y.label === x.label) === i);
}
/** The meter along the bottom of a tile: the battery or filter percentage, the lower of the two. */
export const meterOf = (d) => { const v = [d.battery, d.filter].filter((x) => x != null); return v.length ? Math.min(...v) : null; };
/** Devices grouped by room (those with none under "No room"), rooms by name. */
export function byRoom(items) {
  const m = new Map(); for (const d of items) { const k = d.area || 'No room'; if (!m.has(k)) m.set(k, []); m.get(k).push(d); }
  return [...m].sort(([a], [b]) => (a === 'No room') - (b === 'No room') || a.localeCompare(b));
}

export async function houseRegistry(ha) {
  const [entityReg, deviceReg, areaReg] = await Promise.all([ha.call('config/entity_registry/list_for_display'), ha.call('config/device_registry/list'), ha.call('config/area_registry/list')]);
  return buildRegistry(entityReg, deviceReg, areaReg);
}


// ---- The page, as signed off on the example site: three header pills, a Critical / Attention / Everything filter, and the devices by room as tone cards
// (green fine, amber check soon, red needs you) with a bar for each battery or filter; the level word shows only when it is not fine ----
let filter = 'all';

export function healthHtml(ctx, items) {
  const crit = items.filter((d) => d.level === BAD), attn = items.filter((d) => d.level !== OK);
  const F = filter === 'crit' || filter === 'attn' ? filter : 'all', shown = F === 'crit' ? crit : F === 'attn' ? attn : items;
  const worst = crit.length ? 'bad' : attn.length ? 'warn' : 'ok';
  const batBad = items.filter((d) => d.battery != null && d.batteryLevel === BAD).length, batLow = items.filter((d) => d.batteryLevel === WARN).length, bat = batBad + batLow;
  const off = items.filter((d) => d.offline).length;
  const pills = pill(ctx, 'device-health', attn.length ? `<b>${attn.length} of ${items.length}</b> need attention` : `<b>All ${items.length}</b> fine`, circ(ctx, worst))
    + pill(ctx, bat ? 'battery-low' : 'battery-100', bat ? `<b>${bat}</b> ${bat === 1 ? 'battery' : 'batteries'} low` : 'Batteries fine', circ(ctx, batBad ? 'bad' : batLow ? 'warn' : 'ok'))
    + pill(ctx, off ? 'wifi-off' : 'wifi-4', off ? `<b>${off}</b> not responding` : 'All responding', circ(ctx, off ? 'bad' : 'ok'));
  const chips = [['crit', `Critical (${crit.length})`, 'bad'], ['attn', `Attention (${attn.length})`, 'warn'], ['all', 'Everything', 'neutral']]
    .map(([k, l, t]) => `<button class="chip" type="button" data-hf="${k}" aria-pressed="${F === k}" style="${toneVars(ctx, t)}"><i class="fdot"></i>${l}</button>`).join('');
  const tile = (d) => {
    const tone = TONE_OF[d.level], p = palette(ctx, tone), ac = readableOn(p[0], p[3], p[1]), mv = meterOf(d);
    const prob = d.offline ? 'Not responding' : d.staleReason || '';
    const meter = mv != null ? `<div class="hdm"><div class="hdm-l"><span>${d.filter != null && (d.battery == null || d.filter <= d.battery) ? 'Filter' : 'Battery'}</span><b>${mv}%</b></div><div class="hdm-b" style="background:color-mix(in srgb,${ac} 22%,transparent)"><i style="width:${Math.max(2, Math.min(100, mv))}%;background:${ac}"></i></div></div>` : '';
    return `<article class="tcard glow hcd" style="${toneVars(ctx, tone)}"><div class="hd-h"><span class="wc-i">${ic(healthIcon(d).replace(/^cd:/, ''), 26)}</span><div class="hd-n"><b>${esc(d.name)}</b>${prob ? `<small>${esc(prob)}</small>` : ''}</div>${d.level === OK ? '' : `<span class="wc-p">${LEVEL_WORD[d.level]}</span>`}</div>${meter}</article>`;
  };
  const rooms = byRoom(shown);
  const body = rooms.length ? rooms.map(([room, list]) => `<section class="stack" style="gap:8px"><div class="ph"><h2 class="sh">${esc(room)}</h2><span class="sub">${list.length}</span></div><div class="hdg">${list.map(tile).join('')}</div></section>`).join('')
    : `<p class="sub">${F === 'all' ? '<span class="na">No devices with a battery, filter or connection to watch.</span>' : 'Nothing here.'}</p>`;
  return `<div class="stack"><div class="hls">${pills}</div><div class="chips">${chips}</div>${body}</div>`;
}

export async function renderHealth(el, ctx) {
  cleanup(ctx);
  el.innerHTML = '<p class="note">Reading the devices from the house…</p>';
  let items;
  try {
    const [list, reg] = await Promise.all([ctx.ha.call('get_states'), houseRegistry(ctx.ha)]);
    items = deviceHealthList(Object.fromEntries(list.map((e) => [e.entity_id, e])), reg);
  } catch (e) { el.innerHTML = `<p class="err" role="alert">Could not read the devices: ${esc(e.message)}</p>`; return; }
  const draw = () => { el.innerHTML = healthHtml(ctx, items); fillIcons(el); el.querySelectorAll('[data-hf]').forEach((b) => b.addEventListener('click', () => { filter = b.dataset.hf; draw(); })); };
  draw();
}
