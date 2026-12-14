// The Device health page (View details on Home): the Clive Admin app's list. A summary at the top, then every device with a battery, a filter or a connection to watch as a card:
// its icon, name, room, percentage and a bar. Grouped by how much it needs you (Needs you, Check soon, All fine), the worst first. The card wears its status colour; the rest stays neutral.
import { BAD, OK, WARN, deviceHealthList } from './logic.js';
import { healthIcon, houseRegistry, meterOf } from './health.js';
import { cardHtml } from './home.js';
import { fillIcons } from '../icons.js';
import { cleanup } from '../kit.js';
import { esc, ic, palette, readableOn, toneVars } from '../ui.js';

const TONE = { [OK]: 'ok', [WARN]: 'warn', [BAD]: 'bad' };
const GROUPS = [[BAD, 'Needs you'], [WARN, 'Check soon'], [OK, 'All fine']];

/** What a card says is wrong, in a few words (nothing when it is fine). */
export const problemOf = (d) => (d.offline ? 'Not responding' : d.staleReason || (d.level !== OK ? (d.filterLevel != null && d.filterLevel !== OK ? 'Filter low' : 'Battery low') : ''));

export function deviceCard(ctx, d) {
  const tone = TONE[d.level], p = palette(ctx, tone), ac = readableOn(p[0], p[3], p[1]), mv = meterOf(d), prob = problemOf(d);
  const what = d.filter != null && (d.battery == null || d.filter <= d.battery) ? 'Filter' : 'Battery';
  return `<article class="dhc" style="${toneVars(ctx, tone)}" data-q="${esc(`${d.name} ${d.area || ''}`.toLowerCase())}"><span class="dhi">${ic(healthIcon(d).replace(/^cd:/, ''), 26)}</span>
    <div class="dht"><b>${esc(d.name)}</b>${d.area || prob ? `<small>${esc([d.area, prob].filter(Boolean).join(' · '))}</small>` : ''}</div>
    ${mv != null ? `<div class="dhm"><span title="${what}">${mv}%</span><i><u style="width:${Math.max(3, Math.min(100, mv))}%;background:${ac}"></u></i></div>` : d.offline ? '<div class="dhm"><span>Offline</span></div>' : ''}</article>`;
}

export function deviceHealthHtml(ctx, items) {
  const attn = items.filter((d) => d.level !== OK), crit = items.filter((d) => d.level === BAD), bat = items.filter((d) => d.batteryLevel != null && d.batteryLevel !== OK).length, off = items.filter((d) => d.offline).length;
  const head = [cardHtml({ title: 'Device Health', ring: { level: crit.length ? 'bad' : attn.length ? 'warn' : 'ok', icon: 'device-health', fraction: items.length ? (items.length - attn.length) / items.length : 1 },
    line1: attn.length ? `${attn.length} of ${items.length} need attention` : `All ${items.length} fine`, line2: attn.length ? 'Worst first' : 'Nothing needs you', rows: [] }, true),
    cardHtml({ title: 'Batteries', stat: { n: items.filter((d) => d.battery != null).length, label: 'devices' }, line1: bat ? `${bat} low` : 'All fine', line2: 'Battery powered devices', rows: [] }, true),
    cardHtml({ title: 'Connection', ring: { level: off ? 'bad' : 'ok', icon: off ? 'wifi-off' : 'wifi-4', fraction: items.length ? (items.length - off) / items.length : 1 }, line1: off ? `${off} not responding` : 'All responding', line2: 'Seen recently', rows: [] }, true)].join('');
  const sections = GROUPS.map(([lv, title]) => { const list = items.filter((d) => d.level === lv); return list.length ? `<section class="dhs"><h2 class="hsec">${title}<span class="hn2">${list.length}</span></h2><div class="dhg">${list.map((d) => deviceCard(ctx, d)).join('')}</div></section>` : ''; }).join('');
  return `<div class="stack"><div class="hcols">${head}</div><input class="field" id="dhq" type="search" placeholder="Find a device or room" aria-label="Find a device or room">${sections || '<p class="sub">No devices with a battery, filter or connection to watch.</p>'}</div>`;
}

export async function renderDeviceHealth(el, ctx) {
  cleanup(ctx);
  el.innerHTML = '<p class="note">Reading the devices from the house…</p>';
  let items;
  try {
    const [list, reg] = await Promise.all([ctx.ha.call('get_states'), houseRegistry(ctx.ha)]);
    items = deviceHealthList(Object.fromEntries(list.map((e) => [e.entity_id, e])), reg);
  } catch (e) { el.innerHTML = `<p class="err" role="alert">Could not read the devices: ${esc(e.message)}</p>`; return; }
  el.innerHTML = deviceHealthHtml(ctx, items); fillIcons(el);
  const q = el.querySelector('#dhq');
  q?.addEventListener('input', () => { const t = q.value.trim().toLowerCase(); el.querySelectorAll('.dhc').forEach((c) => { c.hidden = !!t && !c.dataset.q.includes(t); }); el.querySelectorAll('.dhs').forEach((s) => { s.hidden = ![...s.querySelectorAll('.dhc')].some((c) => !c.hidden); }); });
}
