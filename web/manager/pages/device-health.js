// The Device health page (View details on Home): every device with a battery, a filter or a connection to watch, as a neutral card (the same frosted card as the rest of the site).
// Only the icon, the percentage and the bar wear the status colour, which runs smoothly from green through amber to red with the percentage, as in the Clive Admin app.
// Under the bar go the details: when it was last heard, its model, when the battery last went up (changed or charged, from the house's history), the filter's own readings.
import { BAD, OK, WARN, ago, deviceHealthList } from './logic.js';
import { colourOf, healthColour, healthIcon, healthScore, houseRegistry, iconFor, issuesOf, readingsOf, setDeviceRules, statsOf } from './health.js';
export { colourOf, healthColour, healthScore };
import { cardHtml } from './home.js';
import { fillIcons } from '../icons.js';
import { cleanup } from '../kit.js';
import { esc, ic } from '../ui.js';
import { openDevicePopup } from './device-popup.js';
import { svg as brandSvg } from './phu-icons.js';

const GROUPS = [[BAD, 'Needs you'], [WARN, 'Check soon'], [OK, 'All fine']];

/** What a card says is wrong, in a few words (nothing when it is fine). */
export const problemOf = (d) => (d.off ? 'Off' : d.offline ? 'Not responding' : d.staleReason || (d.level !== OK ? (d.filterLevel != null && d.filterLevel !== OK ? 'Filter low' : 'Battery low') : ''));

/** When a battery last went up: the last reading that is [jump] points or more above the one before it (a new battery, or a charge). [points] is [{t, v}] in time order. */
export function batteryChange(points, jump = 15) {
  let at = null;
  for (let i = 1; i < (points || []).length; i++) if (points[i].v - points[i - 1].v >= jump) at = points[i].t;
  return at;
}
/** The readings of one entity out of the house's history answer (compact rows: s is the state, lu the time in seconds). */
export function seriesOf(rows) {
  return (rows || []).map((r) => ({ t: Math.round((r.lu ?? r.last_updated ?? 0) * (r.lu != null ? 1000 : 1)), v: Number(r.s ?? r.state) })).filter((p) => Number.isFinite(p.v) && Number.isFinite(p.t) && p.t > 0).sort((a, b) => a.t - b.t);
}
const dayWord = (ms) => new Date(ms).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: ms < Date.now() - 300 * 86400000 ? 'numeric' : undefined });

/** The small icon left of a reading's name. */
export const readingIcon = (r) => (r.key === 'battery' ? (r.pct >= 75 ? 'battery-100' : r.pct >= 35 ? 'battery-50' : 'battery-low') : r.key === 'filter' ? 'air-filter' : r.key === 'signal' ? (r.pct >= 80 ? 'wifi-4' : r.pct >= 55 ? 'wifi-3' : r.pct >= 30 ? 'wifi-2' : r.pct > 0 ? 'wifi-1' : 'wifi-0') : 'clock');

/** The icon with a wheel round it that fills with the overall score. */
/** An icon by name; a brand icon (`phu:`) is a blank box until `fillBrandIcons` draws it from the house's pack. */
export const iconHtml = (name, px) => (String(name).startsWith('phu:') ? `<span class="dpu" data-phu="${esc(name)}" style="width:${px}px;height:${px}px"></span>` : ic(String(name).replace(/^cd:/, ''), px));
/** Draws the brand icons asked for in [root]: one request to the house for the lot. */
export async function fillBrandIcons(root, ctx) {
  const spans = [...root.querySelectorAll('.dpu[data-phu]:empty')], names = [...new Set(spans.map((s) => s.dataset.phu))]; if (!names.length) return;
  let r; try { r = await ctx.ha.call('church_drive/brand_icons', { only: names, limit: 100 }); } catch { return; }
  const by = Object.fromEntries((r?.icons || []).map((i) => [i.name, i]));
  for (const s of spans) { const i = by[s.dataset.phu]; if (i) s.replaceChildren(brandSvg(i, Number.parseInt(s.style.width, 10) || 20)); }
}
const wheel = (d, col, score) => `<span class="dhw" style="color:${col}"><svg viewBox="0 0 52 52" aria-hidden="true"><circle cx="26" cy="26" r="23" class="dwt"/>${score > 0 ? `<circle cx="26" cy="26" r="23" class="dwf" stroke-dasharray="${(144.5 * score / 100).toFixed(1)} 144.5" transform="rotate(-90 26 26)"/>` : ''}</svg><span class="dhi">${iconHtml(iconFor(d, true), 20)}</span></span>`;

/** The rows under a device's name, shared by the card and the pop-up: a bar for each reading (how recently it was heard is a time, not a bar), the most urgent issue, then what the device itself reports. */
export function deviceRows(d, now = Date.now(), all = false) {
  const reads = readingsOf(d, now).filter((r) => r.key !== 'heard');
  const bars = reads.map((r) => `<div class="dhm" title="${r.label}"><span class="dhl">${ic(readingIcon(r), 15)}${r.label}</span><i><u style="width:${Math.max(3, r.pct)}%;background:${healthColour(r.pct)}"></u></i><b style="color:${healthColour(r.pct)}">${r.pct}%</b></div>`).join('');
  const heard = d.heard ? `<div class="dhm dhx"><span class="dhl">${ic('clock', 15)}Heard</span><b>${ago(d.heard)}</b></div>` : '';
  const iss = issuesOf(d, now), top = iss[0];
  const issue = `<div class="dhm dhx"><span class="dhl">${ic(top ? 'alert-circle' : 'check-circle', 15)}Issues</span><b style="color:${healthColour(top ? (top.level === BAD ? 0 : 40) : 100)}">${top ? esc(top.text) : 'None'}${iss.length > 1 ? `<small> +${iss.length - 1} more</small>` : ''}</b></div>`;
  const stats = statsOf(d, now).slice(0, all ? 12 : 3).map((x) => `<div class="dhm dhx"><span class="dhl">${ic(x.icon, 15)}${esc(x.label)}</span><b>${esc(x.value)}</b></div>`).join('');
  return `<div class="dhms">${bars}${heard}${issue}${stats}</div>`;
}

export function deviceCard(d) {
  const score = healthScore(d), col = healthColour(score), prob = problemOf(d);
  const sub = [d.area, [d.manufacturer, d.model].filter(Boolean).join(' ') || null, d.offline || d.staleReason ? prob : ''].filter(Boolean).join(' · ');
  const detail = [...(d.extras || []).map((x) => `${x.label} ${x.value}`)].filter(Boolean);
  return `<article class="dhc" tabindex="0" role="button" data-id="${esc(d.id)}" data-q="${esc(`${d.name} ${d.area || ''} ${d.model || ''}`.toLowerCase())}"${d.batteryId ? ` data-bat="${esc(d.batteryId)}"` : ''}>
    <div class="dhr">${wheel(d, col, score)}<div class="dht"><b>${esc(d.name)}</b>${sub ? `<small>${esc(sub)}</small>` : ''}</div>
      <span class="dhs2" style="color:${col}" title="Overall health"><b>${score}</b><small>health</small></span></div>
    ${deviceRows(d)}
    ${detail.length ? `<div class="dhd">${detail.map((x) => `<span>${esc(x)}</span>`).join('')}</div>` : ''}<div class="dhd dhc2"></div></article>`;
}

export function deviceHealthHtml(items) {
  const attn = items.filter((d) => d.level !== OK), crit = items.filter((d) => d.level === BAD), bat = items.filter((d) => d.batteryLevel != null && d.batteryLevel !== OK).length, off = items.filter((d) => d.offline).length;
  const head = [cardHtml({ title: 'Device Health', ring: { level: crit.length ? 'bad' : attn.length ? 'warn' : 'ok', icon: 'device-health', fraction: items.length ? (items.length - attn.length) / items.length : 1 },
    line1: attn.length ? `${attn.length} of ${items.length} need attention` : `All ${items.length} fine`, line2: attn.length ? 'Worst first' : 'Nothing needs you', rows: [] }, true),
    cardHtml({ title: 'Batteries', stat: { n: items.filter((d) => d.battery != null).length, label: 'devices' }, line1: bat ? `${bat} low` : 'All fine', line2: 'Battery powered devices', rows: [] }, true),
    cardHtml({ title: 'Connection', ring: { level: off ? 'bad' : 'ok', icon: off ? 'wifi-off' : 'wifi-4', fraction: items.length ? (items.length - off) / items.length : 1 }, line1: off ? `${off} not responding` : 'All responding', line2: 'Seen recently', rows: [] }, true)].join('');
  const sections = GROUPS.map(([lv, title]) => { const list = items.filter((d) => d.level === lv); return list.length ? `<section class="dhs"><h2 class="hsec">${title}<span class="hn2">${list.length}</span></h2><div class="dhg">${list.map(deviceCard).join('')}</div></section>` : ''; }).join('');
  return `<div class="stack"><div class="hcols">${head}</div><input class="field" id="dhq" type="search" placeholder="Find a device, room or model" aria-label="Find a device, room or model">${sections || '<p class="sub">No devices with a battery, filter or connection to watch.</p>'}</div>`;
}

/** Fills "Battery changed …" under each card from the house's history (one request for all the batteries; a house without it just leaves the line out). */
async function fillBatteryChanges(el, ctx) {
  const ids = [...el.querySelectorAll('.dhc[data-bat]')].map((c) => c.dataset.bat); if (!ids.length) return;
  const end = new Date(), start = new Date(end.getTime() - 60 * 86400000);
  let rows; try { rows = await ctx.ha.call('history/history_during_period', { start_time: start.toISOString(), end_time: end.toISOString(), entity_ids: ids, minimal_response: true, no_attributes: true, significant_changes_only: false }); } catch { return; }
  if (!el.isConnected || !rows) return;
  for (const card of el.querySelectorAll('.dhc[data-bat]')) {
    const series = seriesOf(rows[card.dataset.bat]); if (series.length < 2) continue;
    const at = batteryChange(series), slot = card.querySelector('.dhc2');
    if (slot) slot.innerHTML = `<span>${at ? `Battery went up ${dayWord(at)} (changed or charged)` : 'No battery change in the last 60 days'}</span>`;
  }
}

export async function renderDeviceHealth(el, ctx) {
  cleanup(ctx);
  el.innerHTML = '<p class="note">Reading the devices from the house…</p>';
  let items, reg, states;
  try {
    const [list, reg0, design] = await Promise.all([ctx.ha.call('get_states'), houseRegistry(ctx.ha), ctx.ha.call('church_drive/design').catch(() => null)]);
    setDeviceRules(design?.inline?.rules);
    reg = reg0; states = Object.fromEntries(list.map((e) => [e.entity_id, e]));
    items = deviceHealthList(states, reg);
  } catch (e) { el.innerHTML = `<p class="err" role="alert">Could not read the devices: ${esc(e.message)}</p>`; return; }
  el.innerHTML = deviceHealthHtml(items); fillIcons(el); fillBrandIcons(el, ctx);
  const q = el.querySelector('#dhq');
  q?.addEventListener('input', () => { const t = q.value.trim().toLowerCase(); el.querySelectorAll('.dhc').forEach((c) => { c.hidden = !!t && !c.dataset.q.includes(t); }); el.querySelectorAll('.dhs').forEach((s) => { s.hidden = ![...s.querySelectorAll('.dhc')].some((c) => !c.hidden); }); });
  fillBatteryChanges(el, ctx);
  // A device opens its pop-up: its details and the name, room and icon that can be fixed from it.
  const open = (card) => { const d = items.find((x) => x.id === card.dataset.id); if (d) openDevicePopup(ctx, d, reg, states, { onChanged: () => renderDeviceHealth(el, ctx) }); };
  // assigned, not added: this page draws again after every change, and an added listener would stack (one more pop-up to close each time)
  el.onclick = (e) => { const c = e.target.closest('.dhc[data-id]'); if (c) open(c); };
  el.onkeydown = (e) => { if (e.key === 'Enter' || e.key === ' ') { const c = e.target.closest?.('.dhc[data-id]'); if (c) { e.preventDefault(); open(c); } } };
}
