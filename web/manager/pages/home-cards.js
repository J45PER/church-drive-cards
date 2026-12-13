// The cards on Home, built from what the house says (pure: states in, a card out). They follow the Clive Admin app's Home cards: a title, a status ring (or a count)
// with a headline and a line under it, then rows. A card is {title, ring: {level, icon, fraction}, stat: {n, label}, line1, line2, rows: [{icon, label, value, level}], link: {label, href}}.
// A level is ok, warn, bad, info or neutral; only rings, figures and icons wear it, the card itself stays neutral.
import { entityGroups, entitySummary } from './rules-logic.js';

const row = (icon, label, value, level = 'neutral') => ({ icon, label, value, level });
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

/** The alarm, the doors, the smoke and CO alarms and any tamper. */
export function securityCard(states) {
  const alarm = states['alarm_control_panel.church_drive_alarm'], state = alarm?.state || 'unavailable', all = Object.values(states).filter((s) => s.entity_id.startsWith('binary_sensor.') && s.state !== 'unavailable');
  const doors = all.filter((s) => DOORS.has(s.attributes?.device_class)), open = doors.filter((s) => s.state === 'on');
  const alarms = all.filter((s) => ALARMS.has(s.attributes?.device_class)), sounding = alarms.filter((s) => s.state === 'on'), tamper = all.filter((s) => s.attributes?.device_class === 'tamper' && s.state === 'on');
  const level = state === 'triggered' || sounding.length ? 'bad' : state === 'unavailable' ? 'neutral' : 'info';
  const rows = [];
  if (doors.length) rows.push(open.length ? open.map((d) => row('door-open', d.attributes?.friendly_name || d.entity_id, 'Open', 'warn')) : row('door', names(doors.map((d) => d.attributes?.friendly_name || d.entity_id)), 'Closed'));
  if (alarms.length) rows.push(sounding.length ? row('smoke-detector-alert', 'Smoke and CO alarms', `${sounding.length} sounding`, 'bad') : row('smoke-detector', 'Smoke and CO alarms', `${alarms.length} clear`));
  if (tamper.length) rows.push(row('alert-circle', 'Tamper', `${tamper.length} open`, 'bad'));
  return { title: 'Security', ring: { level, icon: state === 'disarmed' ? 'shield-off' : state === 'armed_away' ? 'shield-lock' : state === 'triggered' ? 'shield-alert' : 'shield-home', fraction: 1 },
    line1: ALARM_WORDS[state] || 'Alarm not available', line2: sounding.length ? `${names(sounding.map((s) => s.attributes?.friendly_name))} sounding` : open.length ? `${names(open.map((d) => d.attributes?.friendly_name || d.entity_id))} open` : doors.length ? 'Doors closed' : '', rows: rows.flat() };
}

/** Who is home: each person and where they are. */
export function peopleCard(states) {
  const people = Object.values(states).filter((s) => s.entity_id.startsWith('person.')).map((s) => ({ name: s.attributes?.friendly_name || s.entity_id.slice(7), state: s.state }));
  const home = people.filter((p) => p.state === 'home');
  return { title: "Who's home", ring: { level: 'people', icon: 'group', fraction: people.length ? home.length / people.length : 0 }, line1: `${home.length} of ${people.length} home`, line2: home.length ? names(home.map((p) => p.name.split(' ')[0])) : 'Nobody home',
    rows: people.map((p) => row('group', p.name.split(' ')[0], p.state === 'home' ? 'Home' : p.state === 'not_home' ? 'Away' : p.state)) };
}

/** The latest edits (proposals from the site) and how many wait. [items] is `church_drive/manager/proposals` newest first. */
export function editsCard(items, describe = (i) => i.kind) {
  const list = (items || []).slice().sort((a, b) => b.at - a.at), waiting = list.filter((i) => i.status === 'pending').length;
  const word = { pending: ['Waiting', 'warn'], applied: ['Applied', 'ok'], declined: ['Declined', 'bad'] };
  return { title: 'Edits', stat: { n: waiting, label: 'waiting' }, line1: 'Latest', rows: list.slice(0, 4).map((i) => row('checklist', describe(i), (word[i.status] || [i.status, 'neutral'])[0], (word[i.status] || [0, 'neutral'])[1])), link: { label: 'Open edits', href: '#changes' } };
}

/** A group of Clive's devices (phones and watches, or satellites and panels): how many answer, and each one. [rows] are {title, answering, detail}. */
export function devicesCard(title, line1, rows) {
  const off = rows.filter((r) => !r.answering).length;
  return { title, stat: { n: rows.length - off, label: 'answering' }, line1, rows: rows.slice(0, 7).map((r) => row(r.icon || 'device-phone', r.title, r.detail || (r.answering ? 'Answering' : 'Not answering'), r.answering ? 'ok' : 'warn')), link: { label: 'View details', href: '#clive/devices' } };
}

/** Key details: versions, last restart and the house. [facts] has ha, restart (ms), uptime, manager, clive and house. */
export function keyCard(f, now = Date.now()) {
  const span = (ms) => { const m = Math.max(0, Math.round(ms / 60000)); return m >= 1440 ? `${Math.floor(m / 1440)} d ${Math.floor((m % 1440) / 60)} h` : m >= 60 ? `${Math.floor(m / 60)} h ${m % 60} min` : `${m} min`; };
  const rows = [row('update', 'Home Assistant', f.ha || '–')];
  if (Number.isFinite(f.restart)) rows.push(row('clock', 'Last restart', new Date(f.restart).toLocaleString('en-GB', { weekday: 'short', hour: '2-digit', minute: '2-digit' })), row('clock', 'Up for', span(now - f.restart)));
  rows.push(row('update', 'Manager site', f.manager || '–'), row('mic', 'Clive', f.clive || '–'));
  if (f.house) rows.push(row('locations', 'House', f.house));
  return { title: 'Key details', rows };
}
