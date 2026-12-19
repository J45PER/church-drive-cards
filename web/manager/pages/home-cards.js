// The cards on Home, built from what the house says (pure: states in, a card out). They follow the Clive Admin app's Home cards: a title, a status ring (or a count)
// with a headline and a line under it, then rows. A card is {title, ring: {level, icon, fraction}, stat: {n, label}, line1, line2, rows: [{icon, label, value, level}], link: {label, href}}.
// A level is ok, warn, bad, info or neutral; only rings, figures and icons wear it, the card itself stays neutral.
import { entityGroups, entitySummary } from './rules-logic.js';
import { compareVersions } from './versions.js';
import { BAD, OK } from './logic.js';
import { colourOf, healthScore, iconFor } from './health.js';

const row = (icon, label, value, level = 'neutral', color = null) => ({ icon, label, value, level, ...(color ? { color } : {}) });
const names = (list) => (list.length > 2 ? `${list.slice(0, 2).join(', ')} and ${list.length - 2} more` : list.join(' and '));
const num = (v) => { const n = Number(v); return Number.isFinite(n) ? n : null; };
const DOORS = new Set(['door', 'window', 'opening', 'garage_door']), ALARMS = new Set(['smoke', 'carbon_monoxide', 'heat', 'gas']);
export const ALARM_WORDS = { disarmed: 'Disarmed', armed_home: 'Armed home', armed_away: 'Armed away', armed_night: 'Armed night', arming: 'Arming', pending: 'Waiting to arm', triggered: 'ALARM' };

/** The Entities card (the Device health card's place): the entities the apps look for, and how many answer. */
export function entitiesCard(ids, states) {
  const link = { label: 'View details', href: '#manager/Rules%20and%20entities' };
  if (!ids) return { title: 'Entities', ring: { level: 'neutral', icon: 'device-health', fraction: 1 }, line1: 'Data not available', rows: [], link };
  const groups = entityGroups(ids, states), all = groups.flatMap((g) => g.rows), bad = all.filter((r) => r.status !== 'found');
  // One row for each group the apps look for (Gregg, the charger, the to-do lists...): how many of its entities answer.
  const rows = groups.map((g) => { const off = g.rows.filter((r) => r.status !== 'found'), missing = off.some((r) => r.status === 'missing');
    return row(GROUP_ICON[g.title] || 'device-health', g.title, off.length ? `${off.length} of ${g.rows.length} ${missing ? 'missing' : 'not answering'}` : `${g.rows.length} answering`, off.length ? (missing ? 'bad' : 'warn') : 'neutral'); });
  return { title: 'Entities', ring: { level: bad.some((r) => r.status === 'missing') ? 'bad' : bad.length ? 'warn' : 'ok', icon: 'device-health', fraction: all.length ? (all.length - bad.length) / all.length : 1 },
    line1: bad.length ? `${bad.length} need you` : `All ${all.length} answering`, line2: bad.length ? names(bad.map((r) => r.label)) : `${groups.length} groups the apps use`, rows, link, summary: entitySummary(groups) };
}
const GROUP_ICON = { 'Gregg, the vacuum': 'gregg', 'Car charger (Zappi)': 'car', 'To-do lists': 'checklist', Climate: 'thermostat', 'Overnight heating': 'moon', 'The house': 'home', Other: 'device-health' };

/** Updates and backups: internet, remote access, the last backup and what updates wait (the Admin app's System card). */
export function systemCard(states, now = Date.now()) {
  const all = Object.values(states), rows = [];
  const internet = all.find((s) => s.entity_id.startsWith('binary_sensor.') && s.attributes?.device_class === 'connectivity' && /wan|internet/.test(s.entity_id));
  if (internet) rows.push(internet.state === 'unavailable' ? row('device-network', 'Internet', 'Data not available') : internet.state === 'on' ? row('device-network', 'Internet', 'Connected') : row('device-network', 'Internet', 'Down', 'bad'));
  const remote = states['binary_sensor.remote_ui']; if (remote) rows.push(row('cloud', 'Remote access', remote.state === 'on' ? 'On' : 'Down', remote.state === 'on' ? 'neutral' : 'bad'));
  const last = all.find((s) => s.entity_id.startsWith('sensor.backup_last_successful')), lastMs = last ? Date.parse(last.state) : NaN;
  if (last) { const old = Number.isFinite(lastMs) && now - lastMs > 2 * 86400000; rows.push(row('save', 'Last backup', Number.isFinite(lastMs) ? new Date(lastMs).toLocaleString('en-GB', { weekday: 'short', hour: '2-digit', minute: '2-digit' }) : 'No backup yet', old ? 'warn' : 'neutral')); }
  const updates = all.filter((s) => s.entity_id.startsWith('update.') && s.state === 'on');
  rows.push(updates.length ? row('update', 'Updates', updates.slice(0, 3).map((u) => u.attributes?.title || u.attributes?.friendly_name || u.entity_id).join(', '), 'warn') : row('update', 'Updates', 'Up to date'));
  const bad = rows.find((r) => r.level === 'bad');
  return { title: 'Updates and backups', ring: { level: bad ? 'bad' : updates.length ? 'warn' : 'ok', icon: 'save', fraction: 1 },
    line1: bad ? `${bad.label} ${String(bad.value).toLowerCase()}` : updates.length ? `${updates.length} update${updates.length === 1 ? '' : 's'} waiting` : 'All fine', line2: rows.find((r) => r.label === 'Last backup')?.value || '', rows };
}

/** Clive's chats: how many wait for a look, and the latest requests with how each was marked. [chats] is the `church_drive/chats` answer. */
export function chatsCard(chats) {
  if (!chats || chats.available === false) return { title: 'Clive chats', stat: null, line1: 'Not recording', rows: [], link: { label: 'Open chats', href: '#clive/chats' } };
  const marks = { good: ['Good', 'ok'], bad: ['Bad', 'bad'] };
  return { title: 'Clive chats', stat: { n: chats.counts?.unmarked ?? 0, label: 'to review' }, line1: 'Recent requests',
    rows: (chats.entries || []).slice(0, 5).map((c) => row('mic-message', String(c.asked || '').slice(0, 60), (marks[c.rating] || ['Unmarked'])[0], (marks[c.rating] || [null, 'neutral'])[1])), link: { label: 'Open chats', href: '#clive/chats' } };
}

const hhmm = (ms) => new Date(ms).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
/** A moment as the apps say it: the time today, "Yesterday", or the date. */
export function dayWord(ms, now = Date.now()) {
  const d = new Date(ms), n = new Date(now), start = (x) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime();
  const days = Math.round((start(n) - start(d)) / 86400000);
  return days <= 0 ? hhmm(ms) : days === 1 ? 'Yesterday' : d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });
}

/** Security, as in the Admin app: the alarm with its ring, then the doors, the smoke and CO alarms, any tamper, the base station and the last movement and doorbell. */
export function securityCard(states, now = Date.now(), reg = null) {
  const alarm = states['alarm_control_panel.church_drive_alarm'], state = alarm?.state || 'unavailable', all = Object.values(states).filter((s) => s.entity_id.startsWith('binary_sensor.') && s.state !== 'unavailable');
  const name = (s) => s.attributes?.friendly_name || s.entity_id;
  const CARS = ['stellantis_vehicles', 'vag_connect', 'volkswagencarnet', 'volkswagen_we_connect_id'], notCar = (s) => !CARS.includes(reg?.entities?.get(s.entity_id)?.platform);
  const doors = all.filter((s) => DOORS.has(s.attributes?.device_class) && notCar(s)), open = doors.filter((s) => s.state === 'on');
  const alarms = all.filter((s) => ALARMS.has(s.attributes?.device_class)), sounding = alarms.filter((s) => s.state === 'on'), tamper = all.filter((s) => s.attributes?.device_class === 'tamper' && s.state === 'on');
  const base = states['sensor.church_drive_base_station_info']?.attributes || null;
  const level = state === 'triggered' || sounding.length ? 'bad' : state === 'disarmed' ? 'ok' : state === 'armed_away' ? 'away' : state === 'arming' || state === 'pending' ? 'warn' : state === 'unavailable' ? 'neutral' : 'info';
  const since = alarm?.last_changed ? Date.parse(alarm.last_changed) : NaN;
  const rows = [];
  if (doors.length) rows.push(...(open.length ? open.map((d) => row('door-open', name(d), `Open since ${dayWord(Date.parse(d.last_changed), now)}`, 'warn')) : [row('door', doors.map(name).join(', '), 'Closed')]));
  if (alarms.length) rows.push(sounding.length ? row('smoke-detector-alert', 'Smoke and CO alarms', `${sounding.length} sounding`, 'bad') : row('smoke-detector', 'Smoke and CO alarms', `${alarms.length} clear`));
  if (tamper.length) rows.push(row('alert-circle', 'Tamper', `${tamper.length} open`, 'bad'));
  if (base) { const ok = (base.commStatus ?? 'ok') === 'ok', mains = (base.acStatus ?? 'ok') === 'ok';
    rows.push(row('plug', 'Base station', ok ? `${mains ? 'Mains' : 'Battery power'}${base.batteryStatus ? ` · battery ${base.batteryStatus}` : ''}` : 'Not answering', ok && mains ? 'neutral' : 'warn')); }
  const latest = (cls) => Object.values(states).filter((s) => s.entity_id.startsWith('event.') && s.attributes?.device_class === cls).map((s) => ({ s, ms: Date.parse(s.state) })).filter((x) => Number.isFinite(x.ms)).sort((a, b) => b.ms - a.ms)[0];
  const mv = latest('motion'), bell = latest('doorbell');
  if (mv) rows.push(row('cctv', 'Last movement', `${name(mv.s).replace(/ (Motion|Doorbell)$/i, '')} · ${dayWord(mv.ms, now)}`));
  if (bell) rows.push(row('doorbell', 'Last doorbell', `${name(bell.s).replace(/ (Motion|Doorbell)$/i, '')} · ${dayWord(bell.ms, now)}`));
  const line2 = sounding.length ? `${names(sounding.map(name))} sounding` : open.length ? `${names(open.map(name))} open` : tamper.length ? `Tamper: ${names(tamper.map(name))}` : `${Number.isFinite(since) ? `Since ${hhmm(since)} · ` : ''}${doors.length ? 'doors closed' : 'no door sensors'}`;
  return { title: 'Security', ring: { level, icon: level === 'bad' ? 'shield-alert' : state === 'disarmed' ? 'shield-off' : state === 'armed_away' ? 'shield-lock' : state === 'unavailable' ? 'shield-outline' : 'shield-home', fraction: 1 }, line1: ALARM_WORDS[state] || 'Alarm not available', line2, rows };
}

/** Who's home: a ring with how many are home and who, then a row for each person with where they are and since when. */
export function peopleCard(states, now = Date.now()) {
  const people = Object.values(states).filter((s) => s.entity_id.startsWith('person.')).map((s) => ({ name: (s.attributes?.friendly_name || s.entity_id.slice(7)).split(' ')[0], state: s.state, since: Date.parse(s.last_changed) })), home = people.filter((p) => p.state === 'home');
  return { title: "Who's home", ring: { level: 'people', icon: 'group', fraction: people.length ? home.length / people.length : 0 }, line1: `${home.length} of ${people.length} home`, line2: home.length ? names(home.map((p) => p.name)) : 'Nobody home',
    rows: people.map((p) => row(p.state === 'home' ? 'home-solid' : 'home', p.name, `${p.state === 'home' ? 'Home' : p.state === 'not_home' ? 'Away' : p.state}${Number.isFinite(p.since) ? ` since ${dayWord(p.since, now)}` : ''}`)) };
}

/** The latest edits (proposals from the site) and how many wait. [items] is `church_drive/manager/proposals` newest first. */
export function editsCard(items, describe = (i) => i.kind) {
  const list = (items || []).slice().sort((a, b) => b.at - a.at), waiting = list.filter((i) => i.status === 'pending').length;
  const word = { pending: ['Waiting', 'warn'], applied: ['Applied', 'ok'], declined: ['Declined', 'bad'] };
  return { title: 'Edits', stat: { n: waiting, label: 'waiting' }, line1: 'Latest', rows: list.slice(0, 4).map((i) => row('checklist', describe(i), (word[i.status] || [i.status, 'neutral'])[0], (word[i.status] || [0, 'neutral'])[1])), link: { label: 'Open edits', href: '#changes' } };
}

const DEVICE_ICON = { phone: 'device-phone', tablet: 'device-tablet', watch: 'watch', satellite: 'smart-speaker', panel: 'device-screen' };
/** A device's name as the apps show it: the app's "-CDA" left off, and the owner's name in front when the name does not start with it ("Diane's S25"). */
export function deviceName(d) {
  const base = String(d.name || d.entity_id || 'Device').replace(/-CDA$/, '').trim(), who = String(d.who || '').trim();
  return who && !base.toLowerCase().startsWith(`${who.toLowerCase()}'s`) && d.kind === 'phone' ? `${who}'s ${base}` : base;
}
/** Clive's devices as in the Admin app: a pill for each, grey when fine, amber when its app is behind, red when it has not been heard, with its version or when it was last heard.
 *  [devices] are the house's device records ({kind, who, name, answering, seen, version, state}), [latest] the newest app version. */
export function cliveDevicesCard(title, devices, latest = null, now = Date.now(), line1 = '') {
  const rows = (devices || []).map((d) => {
    const seen = Date.parse(d.seen || d.changed || ''), ver = String(d.version || '').trim(), num = /^\d+\.\d+\.\d+/.exec(ver)?.[0];
    if (d.answering === false) return row(DEVICE_ICON[d.kind === 'phone' && d.device === 'tablet' ? 'tablet' : d.kind] || 'device-network', deviceName(d), `Not heard${Number.isFinite(seen) ? ` since ${dayWord(seen, now)}` : ''}`, 'bad');
    const behind = latest && num && compareVersions(num, latest) < 0;
    return row(DEVICE_ICON[d.kind === 'phone' && d.device === 'tablet' ? 'tablet' : d.kind] || 'device-network', deviceName(d), d.kind === 'satellite' ? (d.state || 'Waiting') : ver ? `v${ver}` : 'Answering', behind ? 'warn' : 'neutral');
  });
  const off = rows.filter((r) => r.level === 'bad').length, behind = rows.filter((r) => r.level === 'warn').length;
  return { title, pills: true, rows, link: null, stat: { n: rows.length - off, label: 'answering' }, line1: line1 || title, line2: off ? `${off} not heard` : behind ? `${behind} app${behind === 1 ? '' : 's'} behind` : 'All fine' };
}

const LEVEL_OF = { [OK]: 'ok', 1: 'warn', [BAD]: 'bad' };
/** The Device Health card (the Admin app's System card): how many devices are fine, then the lowest few with their battery or filter percentage. [items] is `deviceHealthList`. */
export function deviceHealthCard(items) {
  const link = { label: 'View details', href: '#health' };
  if (!items) return { title: 'Device Health', ring: { level: 'neutral', icon: 'device-health', fraction: 1 }, line1: 'Data not available', rows: [], link };
  if (!items.length) return { title: 'Device Health', ring: { level: 'neutral', icon: 'device-health', fraction: 1 }, line1: 'No devices to watch', line2: 'Batteries, filters and connections', rows: [], link };
  const attn = items.filter((d) => d.level !== OK), crit = items.filter((d) => d.level === BAD);
  const worst = crit.length ? 'bad' : attn.length ? 'warn' : 'ok';
  // Those that need you come first, then the lowest percentages.
  const order = [...items].sort((a, b) => b.level - a.level || healthScore(a) - healthScore(b) || a.name.localeCompare(b.name));
  const rows = order.slice(0, 5).map((d) => row(iconFor(d).replace(/^cd:/, ''), d.name, d.off ? 'Off' : d.offline ? 'Not responding' : `${healthScore(d)}%`, LEVEL_OF[d.level], colourOf(d)));
  return { title: 'Device Health', ring: { level: worst, icon: 'device-health', fraction: (items.length - attn.length) / items.length },
    line1: attn.length ? `${attn.length} of ${items.length} need attention` : `All ${items.length} fine`, line2: attn.length ? names(attn.map((d) => d.name)) : 'Nothing needs you', rows, link };
}
