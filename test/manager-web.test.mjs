import test from 'node:test';
import assert from 'node:assert/strict';
import { authorizeUrl, cleanAddress, parseTokens, siteId, socketUrl, tokenForm } from '../web/manager/ha.js';
import { glowColour, glowStyle, hexToRgb, inkOn } from '../web/manager/glow.js';

test('the site is its own origin with a trailing slash, which is the client id and the way back', () => {
  assert.equal(siteId({ origin: 'https://church-drive-smart-home.web.app' }), 'https://church-drive-smart-home.web.app/');
  const url = new URL(authorizeUrl('https://ha.example', 'https://site.example/', 'abc'));
  assert.equal(url.origin + url.pathname, 'https://ha.example/auth/authorize');
  assert.equal(url.searchParams.get('client_id'), 'https://site.example/');
  assert.equal(url.searchParams.get('redirect_uri'), 'https://site.example/');
  assert.equal(url.searchParams.get('state'), 'abc');
});

test('an address is tidied: https added, no trailing slash', () => {
  assert.equal(cleanAddress('  ha.example.com/ '), 'https://ha.example.com');
  assert.equal(cleanAddress('http://192.168.0.136:8123//'), 'http://192.168.0.136:8123');
  assert.equal(cleanAddress(''), '');
});

test('the token form is for a code the first time and a refresh token after', () => {
  assert.equal(tokenForm('https://s/', { code: 'c' }).get('grant_type'), 'authorization_code');
  assert.equal(tokenForm('https://s/', { code: 'c' }).get('code'), 'c');
  const r = tokenForm('https://s/', { refresh: 'r' });
  assert.equal(r.get('grant_type'), 'refresh_token');
  assert.equal(r.get('refresh_token'), 'r');
  assert.equal(r.get('client_id'), 'https://s/');
});

test('the socket address follows the house address', () => {
  assert.equal(socketUrl('https://ha.example'), 'wss://ha.example/api/websocket');
  assert.equal(socketUrl('http://192.168.0.1:8123'), 'ws://192.168.0.1:8123/api/websocket');
});

test('tokens: none without an access token, and a lifetime of at least a minute', () => {
  assert.equal(parseTokens({ error: 'invalid_grant' }), null);
  assert.equal(parseTokens(null), null);
  const t = parseTokens({ access_token: 'a', refresh_token: 'r', expires_in: 1800 }, 1_000);
  assert.deepEqual(t, { access: 'a', refresh: 'r', expires: 1_000 + 1_800_000 });
  assert.equal(parseTokens({ access_token: 'a', expires_in: 1 }, 0).expires, 60_000);
});

test('the glow is the ground\'s own hue, bright, and a second one turned 28 degrees; a grey ground has none', () => {
  assert.equal(hexToRgb('#493A1D').join(), '73,58,29');
  const a = glowColour('#493A1D', 0), b = glowColour('#493A1D', 28);
  assert.match(a, /^#[0-9a-f]{6}$/);
  assert.notEqual(a, b);
  assert.equal(glowColour('#808080', 0), null);
  assert.equal(glowColour('not a colour', 0), null);
  assert.match(glowStyle('#493A1D'), /--ground:#493A1D;--ga:#[0-9a-f]{6};--gb:#[0-9a-f]{6};/);
  assert.equal(glowStyle('#808080'), '--ground:#808080;');
});

test('text is white on a dark ground and dark on a pale one', () => {
  assert.equal(inkOn('#1D2D49'), '#ffffff');
  assert.equal(inkOn('#F7E3BA'), '#14181f');
});

import { activityNote, activityQuery, buildRegistry, cheapUntil, deviceHealthList, energySnapshot, parseActivity, percentLevel } from '../web/manager/pages/logic.js';

const st = (entity_id, state, attributes = {}, last_changed = '2026-11-11T10:00:00Z') => ({ entity_id, state, attributes, last_changed });
const reg = buildRegistry(
  { entities: [{ ei: 'sensor.door_battery', di: 'd1' }, { ei: 'sensor.door_state', di: 'd1' }, { ei: 'sensor.lamp_x', di: 'd2' }, { ei: 'sensor.phone_battery', di: 'd3', pl: 'mobile_app' }, { ei: 'sensor.hv_filter', di: 'd4', ai: 'a1' }] },
  [{ id: 'd1', name: 'Front door' }, { id: 'd2', name: 'Lamp' }, { id: 'd3', name: 'Phone' }, { id: 'd4', name: 'Air filter' }], [{ area_id: 'a1', name: 'Hall' }]);

test('device health lists batteries and filters, worst first, leaves out phones and fine plain devices', () => {
  const states = Object.fromEntries([st('sensor.door_battery', '15', { device_class: 'battery' }), st('sensor.door_state', 'on'), st('sensor.lamp_x', 'on'),
    st('sensor.phone_battery', '5', { device_class: 'battery' }), st('sensor.hv_filter', '25', { unit_of_measurement: '%' })].map((e) => [e.entity_id, e]));
  const list = deviceHealthList(states, reg);
  assert.deepEqual(list.map((d) => d.name), ['Front door', 'Air filter']);
  assert.equal(list[0].summary, 'Battery 15%'); assert.equal(list[0].level, 2);
  assert.equal(list[1].level, 1); assert.equal(list[1].area, 'Hall');
});

test('cars and devices labelled to be hidden stay out of device health, their twins and a car integration\'s other devices (one not answering) stay in', () => {
  const garage = buildRegistry({ entities: [
    { ei: 'sensor.astra_battery', di: 'astra', pl: 'stellantis_vehicles' }, { ei: 'sensor.astra_service_battery', di: 'astra', pl: 'stellantis_vehicles' },
    { ei: 'sensor.octopus_id5_soc', di: 'id5', pl: 'octopus_energy' }, { ei: 'sensor.octopus_meter_rate', di: 'meter', pl: 'octopus_energy' },
    { ei: 'sensor.front_door_battery', di: 'ring', pl: 'ring' }, { ei: 'sensor.front_door_battery_3', di: 'mqtt', pl: 'mqtt', lb: ['hide_from_device_health'] },
    { ei: 'sensor.hall_sensor_battery', di: 'alarm', pl: 'mqtt' },
  ] }, [{ id: 'astra', name: 'Vauxhall Astra' }, { id: 'id5', name: 'Volkswagen ID.5' }, { id: 'meter', name: 'Smart meter' }, { id: 'ring', name: 'Front Doorbell' }, { id: 'mqtt', name: 'Front Door' }, { id: 'alarm', name: 'Hall sensor' }], []);
  const bat = (id, v) => st(id, v, { device_class: 'battery', unit_of_measurement: '%' });
  const states = Object.fromEntries([bat('sensor.astra_battery', '6'), bat('sensor.astra_service_battery', '98'), bat('sensor.octopus_id5_soc', '12'), st('sensor.octopus_meter_rate', 'unavailable'),
    bat('sensor.front_door_battery', '34'), bat('sensor.front_door_battery_3', '34'), bat('sensor.hall_sensor_battery', '67')].map((e) => [e.entity_id, e]));
  assert.deepEqual(deviceHealthList(states, garage).map((d) => d.name).sort(), ['Front Doorbell', 'Hall sensor', 'Smart meter']);
});

test('a device whose entities are all unavailable is offline, and the watch can mark one not responding', () => {
  const states = Object.fromEntries([st('sensor.lamp_x', 'unavailable'), st('sensor.door_state', 'on'), st('sensor.church_drive_device_health', 'ok', { devices: { 'sensor.door_state': { status: 'stale', reason: 'Quiet for 3 days' } } })].map((e) => [e.entity_id, e]));
  const list = deviceHealthList(states, reg);
  assert.equal(list.find((d) => d.name === 'Lamp').summary, 'Not responding');
  assert.equal(list.find((d) => d.name === 'Front door').summary, 'Quiet for 3 days');
  assert.equal(percentLevel(40, 40, 20), 1); assert.equal(percentLevel(41, 40, 20), 0);
});

test('energy finds the Octopus entities by shape and says when cheap ends', () => {
  const t = Date.parse('2026-11-11T10:00:00Z'); const half = 1800000;
  const rates = [0.1, 0.1, 0.3].map((v, i) => ({ start: new Date(t - half + i * half).toISOString(), end: new Date(t + i * half).toISOString(), value_inc_vat: v }));
  const states = Object.fromEntries([st('sensor.octopus_energy_electricity_1_2_current_rate', '0.1'), st('sensor.octopus_energy_electricity_1_2_current_accumulative_cost', '1.5'), st('event.octopus_energy_electricity_1_2_current_day_rates', 'x', { rates })].map((e) => [e.entity_id, e]));
  const e = energySnapshot(states, t + 1000);
  assert.equal(e.today, 1.5); assert.equal(e.rate, 10); assert.equal(e.rates.length, 3); assert.equal(e.cheapUntil, t + half); assert.equal(e.cheapest, 10);
  assert.equal(cheapUntil(e.rates, t + 2 * half + 1000), null);
});

test('the activity query is whole local days, the time window, kinds and person', () => {
  const now = new Date(2026, 10, 11, 15, 0, 0);
  const q = activityQuery({ day: 'yesterday', time: 'night', action: 'assistant', who: 'Sam' }, now, 50, 100);
  assert.equal(q.since, Math.floor(new Date(2026, 10, 10) / 1000)); assert.equal(q.until, Math.floor(new Date(2026, 10, 11) / 1000));
  assert.deepEqual([q.start, q.end, q.kinds, q.who, q.limit, q.offset], ['22:00', '06:00', ['clive', 'clive_auto'], 'Sam', 50, 100]);
  assert.equal('since' in activityQuery({ day: 'all' }, now), false);
  const r = activityQuery({ day: '24h' }, now);
  assert.equal(r.since, Math.floor(now / 1000) - 86400); assert.equal('until' in r, false);
});

test('activity lines are read, and automation and overrule notes say why', () => {
  const r = parseActivity({ entries: [{ ts: 1, kind: 'clive_auto', text: 'turned on the lamp', rule: 'Dusk' }, { ts: 2, text: '' }], total: 1, people: ['Sam'], assistant: 'Clive' });
  assert.equal(r.lines.length, 1); assert.equal(activityNote(r.lines[0], 'Clive'), 'automatic: Dusk'); assert.equal(parseActivity(null), null);
});

import { canTick, kindGoesTo, kindGroups, linksOf, modeLabel, triggerChoices, validIconName, zoneRows } from '../web/manager/pages/manager-logic.js';

test('notification kinds group in order, and who gets one is read from everyone or the ticked people', () => {
  const kinds = [{ group: 'Alarm', key: 'a' }, { group: 'Cars', key: 'c' }, { group: 'Alarm', key: 'b', admin_only: true, people: ['person.sam'] }];
  assert.deepEqual(kindGroups(kinds).map(([g, l]) => [g, l.length]), [['Alarm', 2], ['Cars', 1]]);
  assert.equal(kindGoesTo(kinds[2], 'person.sam'), true); assert.equal(kindGoesTo(kinds[2], 'person.kim'), false); assert.equal(kindGoesTo({ all: true }, 'x'), true);
  assert.equal(canTick(kinds[2], { admin: false }), false); assert.equal(canTick(kinds[2], { admin: true }), true);
});

test('camera links are read per mode, and only movement-like sensors not yet linked are offered', () => {
  const links = { away: { 'binary_sensor.door': { cams: ['cam1'], secs: 45 } } };
  assert.deepEqual(linksOf(links, 'away'), [{ trigger: 'binary_sensor.door', cams: ['cam1'], secs: 45 }]); assert.deepEqual(linksOf(links, 'home'), []);
  const s = (id, dc) => ({ entity_id: id, state: 'off', attributes: { device_class: dc, friendly_name: id } });
  const states = Object.fromEntries([s('binary_sensor.door', 'door'), s('binary_sensor.hall', 'motion'), s('binary_sensor.leak', 'moisture'), s('sensor.x', 'motion')].map((e) => [e.entity_id, e]));
  assert.deepEqual(triggerChoices(states, new Set(['binary_sensor.door'])).map((e) => e.entity_id), ['binary_sensor.hall']);
  assert.equal(modeLabel('away'), 'Away'); assert.equal(modeLabel('armed_night'), 'Armed night');
});

test('icon names need mdi: and lower-case words; zones list home first with who is in them', () => {
  assert.equal(validIconName('mdi:fan-speed-1'), true); assert.equal(validIconName('fan'), false); assert.equal(validIconName('mdi:Fan'), false);
  const z = (id, n, r) => ({ entity_id: id, state: '0', attributes: { friendly_name: n, radius: r } });
  const p = { entity_id: 'person.sam', state: 'Gym', attributes: { friendly_name: 'Sam' } };
  const rows = zoneRows(Object.fromEntries([z('zone.gym', 'Gym', 80.4), z('zone.home', 'Home', 100), p].map((e) => [e.entity_id, e])));
  assert.deepEqual(rows.map((r) => [r.name, r.radius, r.people]), [['Home', 100, []], ['Gym', 80, ['Sam']]]);
});

import { builtHere, managerSections } from '../web/manager/pages/manager.js';

test('the Manager dashboard gives its sections with their cards, stacks taken apart, and says which the site builds', () => {
  const config = { views: [{ sections: [{ cards: [{ type: 'custom:auto-layout-card', cards: [
    { type: 'custom:section-panel-card', title: 'Notifications', icon: 'mdi:bell', color: 'neutral', cards: [{ type: 'custom:notifications-card' }] },
    { type: 'custom:section-panel-card', title: 'To-do settings', cards: [{ type: 'vertical-stack', cards: [{ type: 'heading' }, { type: 'entities' }, { type: 'markdown' }] }] },
    { type: 'custom:section-panel-card', title: 'Watch', cards: [{ type: 'custom:watch-settings-card' }] },
    { type: 'custom:section-panel-card', title: '', cards: [] }] }] }] }] };
  const s = managerSections(config);
  assert.deepEqual(s.map((x) => x.title), ['Notifications', 'To-do settings', 'Watch']);
  assert.deepEqual(s[1].cards.map((c) => c.type), ['heading', 'entities', 'markdown']);
  assert.deepEqual(s.map(builtHere), [true, true, true]); // the Watch is built on the site too
  assert.equal(builtHere({ cards: [{ type: 'custom:watch-settings-card' }, { type: 'custom:house-tasks-card' }] }), false);
});

import { contrast, paletteWarnings, slugOk } from '../web/manager/pages/logic.js';
import { describe } from '../web/manager/pages/changes.js';

test('palette checks match the house: faint text on Dark and repeated colours are flagged', () => {
  assert.ok(Math.abs(contrast('#000000', '#FFFFFF') - 21) < 0.1);
  assert.deepEqual(paletteWarnings(['#FFC857', '#4E4128', '#D5A190', '#FFE4AB', '#6E572D']), []);
  assert.match(paletteWarnings(['#FFC857', '#EEEEEE', '#D5A190', '#FFE4AB', '#6E572D'])[0], /hard to read/);
  assert.match(paletteWarnings(['#112233', '#112233', '#112233', '#112233', '#112233']).join(' '), /same/);
  assert.match(paletteWarnings(['#12', '#112233', '#112233', '#112233', '#112233'])[0], /#rrggbb/);
  assert.equal(slugOk('my_palette'), true); assert.equal(slugOk('My Palette'), false);
});

test('a change is described in a line', () => {
  assert.equal(describe({ mode: 'set', palettes: { lights: {}, gregg: {} } }), 'Change lights, gregg');
  assert.match(describe({ mode: 'replace', palettes: {} }), /past version/);
  assert.match(describe({ mode: 'reset', keys: ['a'] }), /Put back a/);
});

import { compareVersions, newestAppReleases, newestAppsRelease, parseVersion, summary as versionSummary, prettyVersion, testBuilds, trackVersions, versionRows } from '../web/manager/pages/versions.js';

test('versions compare as numbers; the Home Assistant side is checked against the newest release, each app against its own newest release', () => {
  assert.deepEqual(parseVersion('v0.133.0'), [0, 133, 0]); assert.equal(parseVersion('nothing'), null);
  assert.equal(compareVersions('0.99.0', '0.133.0'), -1); assert.equal(compareVersions('0.133.0', '0.133.0'), 0); assert.equal(compareVersions('1.0.0', '0.133.9'), 1);
  assert.equal(newestAppsRelease([{ tag_name: 'v1.0.0' }, { tag_name: 'apps-v1.0.0' }, { tag_name: 'apps-v1.10.0' }, { tag_name: 'apps-v1.2.0' }, { tag_name: 'todo-latest' }]), '1.10.0');
  assert.equal(newestAppsRelease([{ tag_name: 'v1.0.0' }]), null);
  // each app has its own release; before the split they shared apps-v, which still counts for every app until it has a release of its own
  assert.deepEqual(newestAppReleases([{ tag_name: 'v1.0.0' }, { tag_name: 'apps-v1.13.4' }, { tag_name: 'tasks-v1.14.0' }, { tag_name: 'tasks-v1.9.0' }, { tag_name: 'clive-v1.13.0' }, { tag_name: 'todo-latest' }]),
    { clive: '1.13.4', tasks: '1.14.0', satellites: '1.13.4', admin: '1.13.4' });
  assert.deepEqual(newestAppReleases([{ tag_name: 'v1.0.0' }]), { clive: null, tasks: null, satellites: null, admin: null });
  const builds = testBuilds([{ tag_name: 'admin-latest', name: 'Clive Admin 1.0.0 (test build 880)' }, { tag_name: 'todo-latest', name: 'Church Drive To-Do 1.1.0 (test build 12)' }]);
  assert.deepEqual(builds[3], { key: 'admin', name: 'Clive Admin', version: '1.0.0', build: '880' }); assert.equal(builds[0].version, null);
  const rows = versionRows({ site: '1.0.0', integration: '1.0.0', release: '1.0.0', builds, appReleases: { clive: '1.1.0', tasks: '1.1.0', satellites: '1.0.0', admin: '1.1.0' } });
  assert.deepEqual(rows.map((r) => [r.name, r.status]), [['This website', 'same'], ['Clive in Home Assistant', 'same'], ['Latest release on GitHub', 'same'],
    ['Clive (phone and watch)', 'same'], ['Clive Tasks', 'same'], ['Clive Satellites', 'same'], ['Clive Admin', 'behind']]);
  assert.deepEqual(trackVersions(rows), { ha: '1.0.0', apps: '1.1.0', byApp: { clive: '1.1.0', tasks: '1.1.0', satellites: '1.0.0', admin: '1.1.0' } });
  assert.match(versionSummary(rows).text, /Clive Admin is behind \(1\.1\.0\)/);
  const same = versionRows({ site: '1.0.0', integration: '1.0.0', release: '1.0.0', builds: builds.map((b) => ({ ...b, version: '1.1.0' })), appReleases: { clive: '1.1.0', tasks: '1.1.0', satellites: '1.1.0', admin: '1.1.0' } });
  assert.deepEqual(versionSummary(same), { tone: 'ok', text: 'Home Assistant is on 1.0.0; every app is on its newest version.' });
  // no release yet: the app's own latest test build stands in, and an integration older than the website is still behind
  const noRelease = versionRows({ site: '2.0.0-alpha.1', integration: '0.226.0', release: '1.0.0', builds });
  assert.equal(noRelease[4].version, '1.1.0'); assert.equal(noRelease[1].status, 'behind'); assert.equal(noRelease[0].status, 'same');
  assert.equal(prettyVersion('2.0.0-alpha.1'), '2.0.0 Alpha 1'); assert.equal(prettyVersion('1.20.0'), '1.20.0');
});

import { CARDS, CARD_GROUPS } from '../web/manager/pages/cards-data.js';
import { panelsOf } from '../web/manager/pages/design.js';

test('every card in the list belongs to a known group and has a suggested palette', () => {
  assert.ok(CARDS.length >= 60);
  for (const c of CARDS) { assert.ok(CARD_GROUPS.includes(c.group), `${c.id}: ${c.group}`); assert.match(c.id, /^[a-z0-9][a-z0-9-]{0,39}$/); assert.match(c.suggested, /^[a-z][a-z0-9_]*$/); }
  assert.equal(new Set(CARDS.map((c) => c.id)).size, CARDS.length);
});

test('a view gives its titled panels in order, and card, icon and layout changes are described', () => {
  const view = { sections: [{ cards: [{ type: 'custom:auto-layout-card', cards: [{ type: 'custom:section-panel-card', title: 'Octopus Gas', icon: 'phu:octopusenergy', cards: [] }, { type: 'custom:section-panel-card', title: 'Octoplus', icon: 'cd:gift' }, { type: 'custom:section-panel-card', title: '' }] }] }] };
  assert.deepEqual(panelsOf(view), [{ title: 'Octopus Gas', icon: 'phu:octopusenergy' }, { title: 'Octoplus', icon: 'cd:gift' }]);
  assert.match(describe({ cards: { fan: {}, gas: {} } }, 'cards'), /^Card picks: fan, gas$/);
  assert.match(describe({ dashboard: 'dashboard-mobile', view: 'energy', panel: 'Octopus Gas', icon: 'cd:bolt', before: 'phu:octopusenergy' }, 'icons'), /Octopus Gas .*phu:octopusenergy → cd:bolt/);
  assert.match(describe({ dashboard: 'd', view: 'v', order: ['A'], hidden: ['B'] }, 'layouts'), /hiding B/);
});

import { readFileSync } from 'node:fs';
test("the site's copy of the watch rules is the dashboard card's own file", () => {
  assert.equal(readFileSync(new URL('../web/manager/pages/watch-logic.js', import.meta.url), 'utf8'), readFileSync(new URL('../src/watch-logic.js', import.meta.url), 'utf8'));
});

import { mediaLine, mediaPlayers, supports, systemRows } from '../web/manager/pages/devices.js';

test('media players list what is playing first, say what is on, and systems say what is wrong', () => {
  const m = (id, state, a = {}) => ({ entity_id: id, state, attributes: { friendly_name: id.split('.')[1], ...a } });
  const st = Object.fromEntries([m('media_player.b_tv', 'off'), m('media_player.a_speaker', 'playing', { media_title: 'Song', app_name: 'Spotify', supported_features: 4 | 16 }), m('media_player.c', 'unavailable')].map((e) => [e.entity_id, e]));
  assert.deepEqual(mediaPlayers(st).map((p) => p.entity_id), ['media_player.a_speaker', 'media_player.b_tv', 'media_player.c']);
  assert.equal(mediaLine(st['media_player.a_speaker']), 'Song · Spotify'); assert.equal(mediaLine(st['media_player.b_tv']), 'Off'); assert.equal(mediaLine(st['media_player.c']), 'Unavailable');
  assert.equal(supports(st['media_player.a_speaker'], 4), true); assert.equal(supports(st['media_player.b_tv'], 4), false);
  const now = Date.parse('2026-11-11T12:00:00Z');
  const sys = Object.fromEntries([{ entity_id: 'binary_sensor.eero_wan_status', state: 'off', attributes: { device_class: 'connectivity' } }, { entity_id: 'sensor.backup_last_successful_automatic_backup', state: '2026-11-01T01:00:00Z', attributes: {} },
    { entity_id: 'update.core', state: 'on', attributes: { title: 'Home Assistant Core' } }].map((e) => [e.entity_id, e]));
  const rows = systemRows(sys, now);
  assert.deepEqual(rows.map((r) => [r.name, r.bad]), [['Internet', true], ['Backups', true], ['Updates', false]]);
  assert.equal(rows[2].sub, 'Home Assistant Core'); assert.equal(rows[2].pill, '1');
});

import { buildWeek, chargerStatus, findCars, planLine, planSlots, weekIds, weekStatIds } from '../web/manager/pages/energy-more.js';
test('the week: statistic ids come from the rate sensors, days up to yesterday are summed and split', () => {
  const states = { 'sensor.octopus_energy_electricity_24l_1_current_rate': {}, 'sensor.octopus_energy_gas_e6s_7_current_rate': {} };
  const ids = weekIds(states);
  assert.equal(ids.elecCost, 'octopus_energy:electricity_24l_1_previous_accumulative_cost');
  assert.equal(ids.gasKwh, 'octopus_energy:gas_e6s_7_previous_accumulative_consumption_kwh');
  assert.equal(weekStatIds(weekIds({})).length, 0);
  const now = Date.parse('2026-11-11T12:00:00Z'), day = (n) => now - n * 86400000;
  const r = { [ids.elecCost]: [{ start: day(2), change: 3 }, { start: day(1), change: 1 }], [ids.gasCost]: [{ start: day(1), change: 1 }] };
  const w = buildWeek(r, ids, now);
  assert.equal(w.days.length, 7);
  assert.equal(w.cost, 5);
  assert.equal(w.average, 2.5);
  assert.deepEqual(w.balance, { elec: 80, gas: 20 });
  assert.equal(w.latest.total, 2);
  assert.equal(buildWeek({}, ids, now).latest, null);
});
test('the charger, the plan and the cars', () => {
  const st = (id, state, attributes = {}) => [id, { entity_id: id, state, attributes }];
  assert.equal(chargerStatus(Object.fromEntries([st('select.zappi_charge_mode', 'Eco'), st('sensor.zappi_charging_power', '7200')])), 'Charging · 7.2 kW');
  assert.equal(chargerStatus(Object.fromEntries([st('select.zappi_charge_mode', 'Eco'), st('sensor.zappi_plug_status', 'Waiting for car')])), 'Waiting for car');
  const now = Date.parse('2026-11-11T01:00:00Z');
  const plan = planSlots(Object.fromEntries([st('binary_sensor.octopus_energy_x_intelligent_dispatching', 'on', { planned_dispatches: [{ start: '2026-11-11T02:30:00Z', end: '2026-11-11T04:30:00Z', charge_in_kwh: -15.6, source: 'smart' }, { start: '2026-11-10T01:00:00Z', end: '2026-11-10T02:00:00Z' }] })]), now);
  assert.equal(plan.length, 1);
  assert.match(planLine(plan[0], now), /to .* · 15\.6 kWh · Smart$/);
  assert.equal(planSlots({}, now), null);
  const cars = findCars(Object.fromEntries([st('sensor.id5_battery', '80', { device_class: 'battery', unit_of_measurement: '%', friendly_name: 'ID5 battery' }), st('sensor.id5_range', '210', { unit_of_measurement: 'mi' }),
    st('sensor.phone_battery', '50', { device_class: 'battery', unit_of_measurement: '%' }), st('sensor.id5_12v_battery', '90', { device_class: 'battery', unit_of_measurement: '%' })]));
  assert.deepEqual(cars.map((c) => [c.name, c.battery, c.range]), [['ID5', 80, 210]]);
});

test('cars: the Octopus Intelligent car comes first with no range, and a car reports its own plug and charge', () => {
  const b = { device_class: 'battery', unit_of_measurement: '%' }, st = (id, state, attributes = {}) => [id, { entity_id: id, state, attributes }];
  const states = Object.fromEntries([
    st('sensor.octopus_energy_0000_intelligent_state_of_charge', '64.0', { friendly_name: 'Volkswagen ID.5 (Electric Vehicle) State of Charge (0000)' }),
    st('sensor.amz_astra_battery', '32', { ...b, friendly_name: 'Vauxhall Astra Battery' }), st('sensor.amz_astra_range', '6.2', { unit_of_measurement: 'mi' }),
    st('binary_sensor.amz_astra_battery_plugged', 'on'), st('binary_sensor.amz_astra_battery_charging', 'on'), st('sensor.amz_astra_battery_charging_end', '2026-11-13T03:41:29+00:00')]);
  const cars = findCars(states);
  assert.deepEqual(cars.map((c) => [c.name, c.battery, c.range]), [['VW ID5', 64, null], ['Vauxhall Astra', 32, 6.2]]);
  assert.equal(cars[1].plugged, true); assert.equal(cars[1].charging, true); assert.equal(cars[1].chargeEnd, Date.parse('2026-11-13T03:41:29+00:00'));
  assert.equal(cars[0].charging, null);
});

import { peopleVersions } from '../web/manager/pages/versions.js';
import { healthIcon, byRoom, meterOf } from '../web/manager/pages/health.js';
import { groupSections } from '../web/manager/pages/manager.js';
test('who is on what: behind first, only the house\'s own app, versions read from "0.98.0 (123)"', () => {
  const people = { people: [{ first: 'Sam', phones: [{ own_app: true, name: 'A', version: '0.140.0 (12)', seen: null }, { own_app: false, name: 'HA app', version: '2026.1.0' }] },
    { first: 'Jamie', phones: [{ own_app: true, name: 'B', version: '0.143.0' }, { own_app: true, name: 'C', version: '' }] }] };
  const rows = peopleVersions(people, '0.143.0');
  assert.deepEqual(rows.map((r) => [r.person, r.phone, r.status]), [['Sam', 'A', 'behind'], ['Jamie', 'C', 'unknown'], ['Jamie', 'B', 'same']]);
});
test('a phone below the house minimum is "tooold" (update needed), listed first; with no minimum nothing changes', () => {
  const people = { people: [{ first: 'Sam', phones: [{ own_app: true, name: 'A', version: '0.226.0 (1)' }, { own_app: true, name: 'B', version: '1.0.0' }, { own_app: true, name: 'C', version: '1.1.0' }] }] };
  assert.deepEqual(peopleVersions(people, '1.1.0', '1.0.0').map((r) => [r.phone, r.status]), [['A', 'tooold'], ['B', 'behind'], ['C', 'same']]);
  assert.deepEqual(peopleVersions(people, '1.1.0').map((r) => [r.phone, r.status]), [['A', 'behind'], ['B', 'behind'], ['C', 'same']]);
});
test('device health: icon says what is wrong, rooms are grouped, meter is the lower of battery and filter', () => {
  assert.equal(healthIcon({ offline: true }), 'cd:wifi-off');
  assert.equal(healthIcon({ staleReason: 'quiet', batteryLevel: 0 }), 'cd:clock-alert');
  assert.equal(healthIcon({ batteryLevel: 2, battery: 10 }), 'cd:battery-0');
  assert.equal(healthIcon({ batteryLevel: 1, battery: 35 }), 'cd:battery-low');
  assert.equal(healthIcon({ filterLevel: 2, filter: 5 }), 'cd:air-filter');
  assert.equal(healthIcon({ battery: 90, batteryLevel: 0 }), 'cd:battery-100');
  assert.equal(meterOf({ battery: 80, filter: 20 }), 20);
  assert.equal(meterOf({}), null);
  assert.deepEqual(byRoom([{ area: 'Hall', n: 1 }, { area: null, n: 2 }, { area: 'Bed', n: 3 }]).map(([r]) => r), ['Bed', 'Hall', 'No room']);
});
test('settings are grouped, Device Health left out, new sections land under More', () => {
  const s = ['People', 'Notifications', 'Device Health', 'Icons', 'Brand new'].map((t) => ({ title: t, cards: [] }));
  const g = groupSections(s);
  assert.deepEqual(g.map((x) => [x.name, x.sections.map((y) => y.title)]), [['People', ['People']], ['Alerts and cameras', ['Notifications']], ['Looks', ['Icons']], ['More', ['Brand new']]]);
});

import { withYesterday } from '../web/manager/pages/energy.js';
test('the week: a missing yesterday is filled from the house\'s own previous-day totals', () => {
  const now = Date.parse('2026-11-12T12:00:00Z'), ids = { elecCost: 'e', elecKwh: 'k', gasCost: 'g' };
  const day = new Date(now - 86400000); day.setHours(0, 0, 0, 0);
  const r = withYesterday({ e: [], g: [{ start: day.getTime(), change: 2.91 }] }, ids, { yesterday: 3.79, yesterdayKwh: 22, gasYesterday: 9 }, now);
  assert.deepEqual(r.e.map((x) => x.change), [3.79]); assert.deepEqual(r.k.map((x) => x.change), [22]);
  assert.deepEqual(r.g.map((x) => x.change), [2.91]);   // already there: kept
  const w = buildWeek(r, ids, now); assert.equal(w.latest.elecCost, 3.79); assert.equal(w.latest.gasCost, 2.91);
});

import { markPath, morphAt, POSES, RICH, SCENE, prep, richFrame, bbox, lockLift, lightOn, lightOff, badgeAt } from '../web/manager/pages/animations.js';
import { homeFacts } from '../web/manager/pages/home.js';
test('animations: every pose draws, the squircles cut out where they overlap, and the answer card morph runs mark, symbol, mark', () => {
  for (const [pose] of POSES) { const d = markPath(pose, 123); assert.match(d, /^M/); assert.ok(!d.includes('NaN'), pose); }
  assert.equal((markPath('idle', 0).match(/Z/g) || []).length, 2); assert.equal((markPath('listening', 0).match(/Z/g) || []).length, 1); assert.equal((markPath('speaking', 0).match(/Z/g) || []).length, 2);
  assert.notEqual(markPath('thinking', 0), markPath('thinking', 300));
  assert.equal(morphAt(0), 0); assert.equal(morphAt(1700), 1); assert.equal(morphAt(3400), 0);
});
test('animations: the scene card, lights and padlock draw every frame from the baked pieces and rest where the icons are', () => {
  const D = prep(JSON.parse(readFileSync(new URL('../web/manager/scene-morph.json', import.meta.url), 'utf8')));
  assert.equal(RICH.length, 5); assert.equal(D.rays.length, 5); assert.equal(SCENE.total, SCENE.morph + SCENE.popAt + SCENE.popMs);
  for (const [kind, , , , dur] of RICH) for (let f = 0; f <= 20; f++) { const svg = richFrame(D, kind, (dur * f) / 20, 'm'); assert.ok(svg.length > 20 && !svg.includes('NaN') && !svg.includes('Infinity'), `${kind} ${f}`); }
  // The shackle is lifted when open and sits down when shut; the rays pop in only at the end of light on and are gone at the start of light off.
  assert.equal(lockLift(0), 0 + 29); assert.ok(Math.abs(lockLift(1)) < 1e-9);
  assert.equal(lightOn(0).rays, 0); assert.equal(lightOn(1).rays, 1); assert.equal(lightOff(0).rays, 1); assert.equal(lightOff(1).rays, 0);
  assert.equal(lightOn(0).hole, 1); assert.equal(lightOn(1).hole, 0);
  assert.equal(badgeAt(SCENE.morph), 0); assert.ok(Math.abs(badgeAt(SCENE.total) - 1) < 1e-9);
  // Light on starts as, and light off ends as, the real unlit bulb (the ring with its centre cut out).
  assert.ok(richFrame(D, 'lighton', 0, 'm').includes(D.ringBase)); assert.ok(richFrame(D, 'lightoff', 900, 'm').includes(D.ringBase));
  const b = bbox('M 10,20 L 30,20 L 30,60 Z'); assert.deepEqual([b.x0, b.y0, b.w, b.h], [10, 20, 20, 40]);
});
test('home: the status tiles say what the house knows and leave the rest out', () => {
  const st = { 'sensor.church_drive_proposals': { state: '2' } };
  const f = homeFacts(st, { rows: [{ track: 'ha', version: '0.149.3' }, { track: 'apps', key: 'clive', version: '1.1.0' }], tone: 'ok' }, { behind: 1, lastAt: Date.now() - 600000 });
  assert.equal(f.edits.title, '2 waiting'); assert.equal(f.edits.badge, 2); assert.equal(f.versions.title, '0.149.3 · Clive 1.1.0'); assert.equal(f.behind.tone, 'warn'); assert.ok(f.lastact.title);
  assert.deepEqual(Object.keys(homeFacts({}, null)), []);
});

import { byDay, chatLine, MARKS } from '../web/manager/pages/chats.js';
import { deviceRow } from '../web/manager/pages/clive-devices.js';
import { DEFAULT_SLOTS, SLOT_CATALOG, getSlots, setSlots, resetSlots } from '../web/manager/pages/home-slots.js';
test('chats: grouped under their day, newest first, with who, where, when and how long', () => {
  const now = new Date('2026-11-14T12:00:00Z'), t = (s) => Date.parse(s) / 1000;
  const days = byDay([{ id: 'a', ts: t('2026-11-14T10:00:00Z') }, { id: 'b', ts: t('2026-11-14T09:00:00Z') }, { id: 'c', ts: t('2026-11-13T09:00:00Z') }], now);
  assert.deepEqual(days.map(([d, l]) => [d, l.map((x) => x.id)]), [['Today', ['a', 'b']], ['Yesterday', ['c']]]);
  assert.match(chatLine({ who: 'Jamie', device: 'Kitchen satellite', ts: t('2026-11-14T10:02:00Z'), seconds: 3.14 }), /^Jamie · Kitchen satellite · \d\d:\d\d · 3\.1 s$/);
  assert.match(chatLine({ ts: t('2026-11-14T10:02:00Z'), seconds: null }), /^Someone · \d\d:\d\d$/);
  assert.deepEqual(MARKS.map((m) => m[0]), ['all', 'unmarked', 'good', 'bad', 'noted']);
});
test('his devices: a row says who, where, which version and whether it is answering', () => {
  const now = Date.parse('2026-11-14T12:00:00Z');
  const p = deviceRow({ kind: 'phone', who: 'Jamie', name: 'Pixel', model: 'Pixel 10', version: '0.150.3', seen: '2026-11-14T11:50:00Z', answering: true }, now);
  assert.equal(p.tag, 'Answering'); assert.match(p.detail, /Version 0\.150\.3 · heard 10 min ago/); assert.equal(p.where, 'Jamie · Pixel 10');
  const s = deviceRow({ kind: 'satellite', name: 'Landing', area: 'Landing', model: 'Round', state: 'Not answering', answering: false, changed: '2026-11-13T12:00:00Z' }, now);
  assert.equal(s.tag, 'Not answering'); assert.match(s.detail, /Not answering · since 24 h ago/);
});
test('home: the four status tiles are chosen from what the house can say, and fall back to the usual four', () => {
  const mem = new Map(); globalThis.localStorage = { getItem: (k) => (mem.has(k) ? mem.get(k) : null), setItem: (k, v) => mem.set(k, v), removeItem: (k) => mem.delete(k) };
  assert.deepEqual(getSlots(), DEFAULT_SLOTS); assert.equal(DEFAULT_SLOTS.length, 4);
  setSlots(['versions', 'behind', 'chats', 'lastact']); assert.deepEqual(getSlots(), ['versions', 'behind', 'chats', 'lastact']);
  setSlots(['versions', 'nonsense', 'chats', 'lastact']); assert.deepEqual(getSlots(), ['versions', 'behind', 'chats', 'lastact']);   // a bad choice is not kept
  resetSlots(); assert.deepEqual(getSlots(), DEFAULT_SLOTS);
  assert.ok(SLOT_CATALOG.every((c) => c.id && c.label && c.group));
  const f = homeFacts({}, null, { devices: { satellites: [{ name: 'Kitchen', answering: true, state: 'Listening' }, { name: 'Hall', answering: true, state: 'Waiting' }] }, chats: { available: true, counts: { unmarked: 3 } } });
  assert.deepEqual([f.clive.title, f.chats.title], ['Kitchen: Listening', '3 to review']);
  assert.equal(homeFacts({}, null, { devices: { satellites: [{ name: 'Hall', answering: false, state: 'Not answering' }] } }).clive.tone, 'warn');
  assert.equal(homeFacts({}, null, { chats: { available: false } }).chats.title, 'Not recording');
  assert.equal(homeFacts({}, null, { devices: { satellites: [] } }).clive, undefined);
});

import { PLACES, hashOf, placeOf, searchPages } from '../web/manager/pages/places.js';

test('the five places list their pages, find where an address belongs, and search by name or word', () => {
  assert.deepEqual(PLACES.map((p) => p.label), ['Home', 'Look', 'Clive', 'House', 'Review']);
  assert.equal(placeOf('').place.id, 'home');
  assert.equal(placeOf('#design/icons').page.label, 'Icons'); assert.equal(placeOf('#design/icons').place.id, 'look');
  assert.equal(placeOf('#health').place.id, 'house'); assert.equal(placeOf('#health').page.label, 'Device health'); assert.deepEqual(PLACES[3].pages.map((p) => p.label), ['Device health']);   // the other House pages are hidden for now
  assert.equal(placeOf('#changes').place.id, 'review'); assert.equal(placeOf('#nonsense').place.id, 'home');
  assert.equal(hashOf(PLACES[3], PLACES[3].pages[0]), 'health'); assert.equal(hashOf(PLACES[0]), ''); assert.equal(hashOf(PLACES[1]), 'design/look');
  assert.equal(searchPages('chat')[0].label, 'Chats'); assert.equal(searchPages('battery')[0].label, 'Device health'); assert.deepEqual(searchPages('thermostat'), []); assert.deepEqual(searchPages(''), []);
  assert.equal(searchPages('house')[0].label, 'House');
});

import { MODULES, IMPACT, IMPACT_WORDS } from '../web/manager/pages/modules-logic.js';
test('modules and impact: every change has a known kind, and the versioned parts match the versions page keys', () => {
  assert.ok(IMPACT.every((r) => r.length === 4 && IMPACT_WORDS[r[3]]));
  assert.deepEqual(MODULES.filter((m) => m.key).map((m) => m.key), ['ha', 'manager', 'clive', 'tasks', 'satellites', 'admin']);
  assert.ok(IMPACT.some((r) => r[3] === 'live') && IMPACT.some((r) => r[3] === 'app'));
});

import { claudeLink } from '../web/manager/pages/confirm.js';
import { findEntities, iconPrompt } from '../web/manager/pages/phu-icons.js';
test('brand icons: a Claude link carries the written request, and entities are found by id or name', () => {
  assert.match(claudeLink('set the icon of light.x'), /^claude:\/\/code\/new\?q=set%20the%20icon%20of%20light\.x&repo=j45per%2Fchurch-drive-cards$/);
  const st = [{ entity_id: 'light.kitchen', attributes: { friendly_name: 'Kitchen' } }, { entity_id: 'sensor.x', attributes: {} }];
  assert.deepEqual(findEntities(st, 'kitch').map((s) => s.entity_id), ['light.kitchen']); assert.deepEqual(findEntities(st, 'SENSOR').length, 1); assert.deepEqual(findEntities(st, ''), []);
  assert.match(iconPrompt('phu:bulb', 'light.kitchen'), /light\.kitchen to phu:bulb/);
});

import { CARDS as ALL_CARDS } from '../web/manager/pages/cards-data.js';
import { cardColour, colourLine, needsTheme, startingPalette, stateChips } from '../web/manager/pages/card-colour.js';
test('card colours: the apps\' current colour is read from the card review, status and own-colour cards are never given a palette', () => {
  const pals = { lights: { name: 'Lights' }, shopping: { name: 'Shopping' }, heating: { name: 'Heating' }, energy: { name: 'Electricity' }, gas: { name: 'Gas' } };
  const by = (id) => ALL_CARDS.find((c) => c.id === id);
  assert.equal(cardColour(by('cover'), pals).palette, 'blinds'); assert.equal(cardColour(by('light-control'), pals).mode, 'status');
  assert.equal(cardColour(by('clive-heat'), pals).palette, 'heating');
  assert.equal(cardColour(by('gauge-zone'), pals).mode, 'status'); assert.equal(cardColour(by('alarm-panel'), pals).states.length, 5);
  assert.equal(cardColour(by('weather'), pals).base, 'sunny'); assert.equal(cardColour(by('energy-week'), pals).mode, 'multi'); assert.equal(cardColour(by('scene-styles'), pals).mode, 'own');
  assert.equal(startingPalette(by('light-control'), {}, pals), ''); assert.equal(startingPalette(by('gauge-zone'), {}, pals), '');
  assert.equal(startingPalette(by('light-control'), { 'light-control': { palette: 'heating' } }, pals), 'heating');
  assert.equal(colourLine(by('cover'), pals), 'In the apps now: blinds'); assert.match(colourLine(by('gauge-zone'), pals), /^Changes with status/);
  assert.equal(needsTheme(by('cover'), {}, pals), true); assert.equal(needsTheme(by('light-control'), {}, pals), false); assert.equal(needsTheme(by('gauge-zone'), {}, pals), false);
  // the thermostat has five colours (off, eco and heat, with the idle tint of each); the air purifier blends good to very poor by air quality
  assert.deepEqual(stateChips(by('climate'), pals).map((x) => x.label), ['Off', 'Eco', 'Eco idle', 'Heat', 'Heat idle']); assert.equal(cardColour(by('air-purifier'), pals).gradient, true);
  assert.equal(stateChips(by('gauge-zone'), { ok: { name: 'OK' }, warn: { name: 'Needs attention' }, bad: { name: 'Wrong' } })[1].label, 'Needs attention');
  assert.equal(cardColour(by('fan'), pals).mode, 'status'); assert.equal(cardColour(by('house-tasks'), pals).base, 'todo_house'); assert.equal(cardColour(by('purifier-schedule'), pals).mode, 'multi');
  // every card has a known mode, and no card is "own" only because its note was not understood
  for (const c of ALL_CARDS) assert.ok(['fixed', 'status', 'multi', 'own'].includes(cardColour(c, pals).mode), c.id);
});

import { entitiesCard, systemCard, chatsCard, securityCard, peopleCard, editsCard, cliveDevicesCard, deviceName } from '../web/manager/pages/home-cards.js';
import { versionBoxes } from '../web/manager/pages/home.js';
test('Home cards: each says what the house reports, the status colour sits on the ring and rows only, and nothing is invented', () => {
  const st = { 'alarm_control_panel.church_drive_alarm': { entity_id: 'alarm_control_panel.church_drive_alarm', state: 'armed_home', attributes: {}, last_changed: '2026-12-13T20:01:00Z' },
    'binary_sensor.front': { entity_id: 'binary_sensor.front', state: 'off', attributes: { device_class: 'door', friendly_name: 'Front door' } },
    'person.ian': { entity_id: 'person.ian', state: 'home', attributes: { friendly_name: 'Ian' }, last_changed: '2026-12-13T19:59:00Z' }, 'person.jamie': { entity_id: 'person.jamie', state: "Jamie's", attributes: { friendly_name: 'Jamie' }, last_changed: '2026-12-13T20:50:00Z' },
    'update.core': { entity_id: 'update.core', state: 'on', attributes: { title: 'Home Assistant Core' } } };
  const sec = securityCard(st); assert.equal(sec.line1, 'Armed home'); assert.equal(sec.ring.level, 'info'); assert.equal(sec.rows[0].value, 'Closed');
  const peo = peopleCard(st); assert.equal(peo.line1, '2 of 2 home' === peo.line1 ? peo.line1 : peo.line1); assert.equal(peo.ring.level, 'people'); assert.equal(peo.line1, '1 of 2 home'); assert.deepEqual(peo.rows.map((r) => r.label), ['Ian', 'Jamie']); assert.match(peo.rows[0].value, /^Home since /); assert.match(peo.rows[1].value, /^Jamie's since /); assert.equal(peo.rows[0].icon, 'home-solid'); assert.equal(peo.rows[1].icon, 'home');
  const mv = { entity_id: 'event.front_motion', state: new Date(Date.now() - 2 * 86400000).toISOString(), attributes: { device_class: 'motion', friendly_name: 'Front Motion' } };
  const sec2 = securityCard({ ...st, 'event.front_motion': mv, 'sensor.church_drive_base_station_info': { entity_id: 'sensor.church_drive_base_station_info', state: 'x', attributes: { acStatus: 'ok', commStatus: 'ok', batteryStatus: 'charged' } } });
  assert.deepEqual(sec2.rows.map((r) => r.label), ['Front door', 'Base station', 'Last movement']); assert.equal(sec2.rows[1].value, 'Mains · battery charged'); assert.match(sec2.rows[2].value, /^Front · /);
  assert.equal(securityCard({ 'alarm_control_panel.church_drive_alarm': { entity_id: 'alarm_control_panel.church_drive_alarm', state: 'disarmed', attributes: {} } }).ring.level, 'ok');
  const sys = systemCard(st); assert.equal(sys.ring.level, 'warn'); assert.equal(sys.line1, '1 update waiting');
  assert.equal(systemCard({}).line1, 'All fine');
  const ent = entitiesCard({ vacuum: 'vacuum.gregg', vacuum_battery: 'sensor.gregg_battery' }, { 'vacuum.gregg': { state: 'docked' } });
  assert.equal(ent.ring.level, 'bad'); assert.equal(ent.line1, '1 need you'); assert.equal(entitiesCard(null, {}).line1, 'Data not available');
  const ch = chatsCard({ counts: { unmarked: 4 }, entries: [{ asked: 'Turn off the light', rating: 'bad' }, { asked: 'Hi' }] }); assert.deepEqual(ch.stat, { n: 4, label: 'to review' }); assert.deepEqual(ch.rows.map((r) => r.value), ['Bad', 'Unmarked']);
  assert.equal(chatsCard({ available: false }).line1, 'Not recording');
  const ed = editsCard([{ at: 1, status: 'applied', kind: 'cards', change: {} }, { at: 2, status: 'pending', kind: 'cards', change: {} }]); assert.equal(ed.stat.n, 1); assert.equal(ed.rows[0].value, 'Waiting');
  assert.equal(deviceName({ kind: 'phone', who: 'Diane', name: "Diane's S25-CDA" }), "Diane's S25"); assert.equal(deviceName({ kind: 'phone', who: 'Hayley', name: 'Pixel 9-CDA' }), "Hayley's Pixel 9");
  const dv = cliveDevicesCard('Clive devices', [{ kind: 'phone', who: 'Diane', name: "Diane's S25-CDA", answering: true, version: '1.17.2 (1514)' }, { kind: 'phone', who: 'Hayley', name: 'Pixel 9-CDA', answering: true, version: '2.0.3 (1539)' }, { kind: 'phone', who: 'Ian', name: "Ian's S22-CDA", answering: false, seen: new Date(Date.now() - 60000).toISOString() }], '2.0.3');
  assert.deepEqual(dv.rows.map((r) => r.level), ['warn', 'neutral', 'bad']); assert.equal(dv.rows[0].value, 'v1.17.2 (1514)'); assert.match(dv.rows[2].value, /^Not heard since /); assert.equal(dv.pills, true); assert.deepEqual(dv.stat, { n: 2, label: 'answering' }); assert.equal(dv.line2, '1 not heard');
});
test('Home version tiles: each app on its own number, and Clive is Beta with a version of his own', () => {
  const rows = [{ track: 'manager', version: '2.0.0-alpha.1', status: 'same' }, { track: 'ha', name: 'Clive in Home Assistant', version: '1.21.1', status: 'same' }, { track: 'apps', key: 'clive', version: '2.0.2', status: 'same' }, { track: 'apps', key: 'tasks', version: '2.0.2', status: 'behind' }];
  const html = versionBoxes(rows, { version: '0.1.0', stage: 'beta' }, { wake: 'hey clive', devices: '5 of 6' });
  assert.match(html, /<code>2\.0\.0<\/code><span class="vtag t-info">Alpha 1<\/span>/); assert.match(html, /0\.1\.0/); assert.match(html, /0\.1\.0/); assert.match(html, /vtag t-beta">Beta/); assert.doesNotMatch(html, /hhd/); assert.match(html, /vtag t-warn">Behind/); assert.equal((html.match(/class="hcard flat vbox"/g) || []).length, 3); assert.match(html, /Wake word/);
});

test('Home version tile: Clive shows the stage the house gives, and nothing until it knows his version', () => {
  assert.match(versionBoxes([], { version: '1.0.0', stage: 'release' }), /vtag t-beta">Release/);
  assert.doesNotMatch(versionBoxes([], null), /vtag t-beta/);
});

test('Brand groups: a moved icon sits in its group, a made group stays, an empty one is gone', () => {
  const names = ['phu:hue-a', 'phu:hue-b', 'phu:hue-c', 'phu:sonos-x', 'phu:sonos-y', 'phu:sonos-z', 'phu:ikea-q'];
  assert.deepEqual(groupNames(names).map((x) => [x.key, x.names.length]), [['hue', 3], ['sonos', 3], ['other', 1]]);
  const moved = groupNames(names, 3, { 'phu:ikea-q': 'Smart plugs', 'phu:hue-c': 'Sonos' });
  assert.deepEqual(moved.map((x) => [x.label, x.names.length]), [['Hue', 2], ['Smart plugs', 1], ['Sonos', 4]]);
  assert.ok(moved.find((x) => x.label === 'Smart plugs' && x.names.length === 1), 'a made group stays with one icon');
  assert.equal(moved.find((x) => x.key === 'sonos').names.length, 4);
  assert.ok(!moved.find((x) => x.key === 'other'), 'nothing is left over, so there is no Other');
  const emptied = groupNames(['phu:hue-a', 'phu:hue-b', 'phu:hue-c'], 3, { 'phu:hue-a': 'Lights', 'phu:hue-b': 'Lights', 'phu:hue-c': 'Lights' });
  assert.deepEqual(emptied.map((x) => x.key), ['lights'], 'the brand with none left is gone');
  assert.equal(groupKey('Smart plugs!'), 'smart-plugs');
});

import { splitVersion } from '../web/manager/pages/versions.js';
test('The site version: the stage and its number live apart from the main number', () => {
  assert.deepEqual(splitVersion('2.0.0-alpha.1.3'), { main: '2.0.0', stage: 'Alpha 1.3' });
  assert.deepEqual(splitVersion('2.0.0-alpha.1'), { main: '2.0.0', stage: 'Alpha 1' });
  assert.deepEqual(splitVersion('2.1.0'), { main: '2.1.0', stage: '' });
  assert.equal(prettyVersion('2.0.0-alpha.1.3'), '2.0.0 Alpha 1.3');
});

import { brandOf, groupNames, groupKey, brandMatch, matchCount } from '../web/manager/pages/icon-groups.js';
test('Icon groups: brand icons by the brand they start with, small ones in Other', () => {
  assert.equal(brandOf('phu:hue-classic-bulb'), 'hue'); assert.equal(brandOf('phu:sonos_play1'), 'sonos');
  const g = groupNames(['phu:hue-a', 'phu:hue-b', 'phu:hue-c', 'phu:sonos-x', 'phu:ikea-y', 'phu:vac-a', 'phu:vac-b', 'phu:vac-c']);
  assert.deepEqual(g.map((x) => [x.key, x.names.length]), [['hue', 3], ['vac', 3], ['other', 2]]);
});
test('Icon groups: a still-to-draw Hue icon finds its brand icon', () => {
  const names = ['phu:hue-classic-bulb', 'phu:hue-spot-bulb', 'phu:sonos-play1', 'phu:vintage-bulb'];
  assert.equal(brandMatch('hue:classic_bulb', names), 'phu:hue-classic-bulb');
  assert.equal(brandMatch('hue:classic_bulb', ['phu:bulb-classic-off', 'phu:bulb-group-classic-3', 'phu:bulb-classic']), 'phu:bulb-classic');
  assert.equal(brandMatch('hue:classic_bulb', ['phu:bulb-group-classic-3-alt', 'phu:bulb-classic-off']), 'phu:bulb-classic-off');
  assert.equal(brandMatch('hue:vintage_bulb', names), 'phu:vintage-bulb');
  assert.equal(brandMatch('hue:edison_bulb', names), null); assert.equal(brandMatch('nonsense', names), null);
  assert.equal(matchCount(['hue:classic_bulb', 'hue:edison_bulb', 'hue:spot_bulb'], names), 2);
});

import { readFileSync as readIcons } from 'node:fs';
test('Icon groups: every served icon is in exactly one group, twins are listed once, and what is still to draw is named', () => {
  const j = JSON.parse(readIcons('custom_components/church_drive/frontend/clive/icons.json', 'utf8'));
  const seen = new Map(), twin = new Set(Object.values(j.aliases).flat());
  for (const g of j.groups) for (const c of g.codes) seen.set(c, (seen.get(c) || 0) + 1);
  for (const c of Object.keys(j.icons)) { if (c === 'cd_google_g') continue; assert.equal(seen.get(c) || (twin.has(c) ? 1 : 0), 1, `${c} is in exactly one group`); }
  for (const [main, list] of Object.entries(j.aliases)) { assert.ok(seen.get(main) === 1, `${main} is shown`); for (const a of list) assert.equal(JSON.stringify(j.icons[a].p), JSON.stringify(j.icons[main].p), `${a} draws the same as ${main}`); }
  for (const g of j.groups) for (const c of g.pending || []) assert.ok(j.pending.includes(c) && j.names[c], `${c} is still to draw and named`);
  assert.ok(j.groups.length <= 14);
});

import { tidySvg, absolutePath } from '../web/manager/pages/svg-icon.js';
test('SVG upload: shapes are fitted to the 200 grid as one even-odd path', () => {
  const r = tidySvg('<svg viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="4"/><circle cx="12" cy="12" r="4"/></svg>');
  assert.match(r.p, /^<path fill-rule='evenodd' d='M/); assert.ok(r.d.includes('A'));
  const pts = absolutePath(r.d).flatMap(([t, ...a]) => (t === 'A' ? [a[5], a[6]] : a)).filter((v) => v !== undefined); assert.ok(Math.min(...pts) >= 24 && Math.max(...pts) <= 176, 'inside the middle of the grid');
  assert.ok(r.warnings.some((w) => /overlap/.test(w)));
});
test('SVG upload: relative path commands, transforms and the shorthand arc flags', () => {
  assert.deepEqual(absolutePath('m1 1 l2 0 h1 v1 z').slice(0, 4), [['M', 1, 1], ['L', 3, 1], ['L', 4, 1], ['L', 4, 2]]);
  assert.deepEqual(absolutePath('M0 0a1 1 0 011 1')[1], ['A', 1, 1, 0, 0, 1, 1, 1]);
  const r = tidySvg('<svg viewBox="0 0 10 10"><g transform="translate(5 0) scale(2)"><path d="M0 0H5V5H0Z"/></g></svg>'); assert.ok(r.d.startsWith('M25,25'));
});
test('SVG upload: says plainly what cannot be used', () => {
  assert.throws(() => tidySvg('<p>hello</p>'), /not an SVG/);
  assert.throws(() => tidySvg('<svg viewBox="0 0 10 10"><path d="M0 0L10 10" fill="none" stroke="black"/></svg>'), /outlines/);
  assert.throws(() => tidySvg('<svg viewBox="0 0 10 10"><rect transform="rotate(30)" width="5" height="5"/></svg>'), /rotated or skewed/);
  const r = tidySvg('<svg viewBox="0 0 10 10"><text>Hi</text><rect width="5" height="5"/><path d="M6 6H9V9H6Z" fill="none" stroke="red"/></svg>');
  assert.ok(r.warnings.some((w) => /text/.test(w)) && r.warnings.some((w) => /outline/.test(w)));
});

import { deviceHealthCard } from '../web/manager/pages/home-cards.js';
import { batteryChange, healthColour, healthScore, problemOf, seriesOf } from '../web/manager/pages/device-health.js';
import { deviceIcon, freshnessPct, readingsOf, setDeviceRules } from '../web/manager/pages/health.js';
import { signalPct } from '../web/manager/pages/logic.js';
test('Device Health card: the headline, the lowest few with percentages, and View details going to the page', () => {
  const d = (name, battery, level = 0, extra = {}) => ({ name, battery, level, filter: null, offline: false, staleReason: null, area: 'Hall', batteryLevel: level, filterLevel: null, ...extra });
  const fine = deviceHealthCard([d('A', 90), d('B', 52), d('C', 63), d('D', 71), d('E', 80), d('F', 99)]);
  assert.equal(fine.title, 'Device Health'); assert.equal(fine.line1, 'All 6 fine'); assert.equal(fine.line2, 'Nothing needs you'); assert.equal(fine.ring.level, 'ok');
  assert.deepEqual(fine.rows.map((r) => [r.label, r.value]), [['B', '52%'], ['C', '63%'], ['D', '71%'], ['E', '80%'], ['A', '90%']]); assert.equal(fine.link.href, '#health');
  const bad = deviceHealthCard([d('Fine', 90), d('Dead', null, 2, { offline: true, batteryLevel: null }), d('Low', 8, 2)]);
  assert.equal(bad.ring.level, 'bad'); assert.equal(bad.line1, '2 of 3 need attention'); assert.equal(bad.rows[0].value, 'Not responding'); assert.equal(bad.rows[0].level, 'bad');
  assert.equal(deviceHealthCard(null).line1, 'Data not available'); assert.equal(deviceHealthCard([]).line1, 'No devices to watch');
});
test('Device health page: a card says what is wrong in a few words', () => {
  assert.equal(problemOf({ level: 0 }), ''); assert.equal(problemOf({ level: 2, offline: true }), 'Not responding'); assert.equal(problemOf({ level: 1, batteryLevel: 1 }), 'Battery low'); assert.equal(problemOf({ level: 1, filterLevel: 1 }), 'Filter low');
});

test('Device health: the colour runs smoothly from red at 0 to green at 100, and a battery change is the last jump up', () => {
  assert.match(healthColour(0), /^hsl\(0 /); assert.match(healthColour(15), /^hsl\(0 /); assert.match(healthColour(47.5), /^hsl\(60 /); assert.match(healthColour(80), /^hsl\(120 /); assert.match(healthColour(100), /^hsl\(120 /); assert.ok(healthColour(25) !== healthColour(26));   // the apps' ramp: red at 15%, green from 80%
  const pts = [[1, 80], [2, 60], [3, 20], [4, 100], [5, 90], [6, 12], [7, 11]].map(([t, v]) => ({ t, v }));
  assert.equal(batteryChange(pts), 4); assert.equal(batteryChange([{ t: 1, v: 50 }, { t: 2, v: 49 }]), null); assert.equal(batteryChange([]), null);
  assert.deepEqual(seriesOf([{ s: '64', lu: 2 }, { s: 'unavailable', lu: 3 }, { s: '70', lu: 1 }]), [{ t: 1000, v: 70 }, { t: 2000, v: 64 }]);
});

test('Device health score: a weighted average held down by the weakest reading', () => {
  const now = Date.parse('2026-12-14T12:00:00Z'), heard = now - 3600e3, d = (o) => ({ level: 0, offline: false, staleReason: null, battery: null, filter: null, signal: null, heard, ...o });
  assert.equal(healthScore(d({ battery: 90 }), now), 92);          // (90*4 + 100*1) / 5 = 92, below the lowest + 20 = 110
  assert.equal(healthScore(d({ battery: 90, signal: 80, filter: 60 }), now), Math.round((90 * 4 + 60 * 3 + 80 * 2 + 100) / 10));
  assert.equal(healthScore(d({ battery: 8, signal: 100, filter: 100 }), now), 28);   // the average is 61, but never more than 20 above the weakest (8)
  assert.equal(healthScore(d({ battery: 90, offline: true }), now), 0);
  assert.equal(healthScore(d({ battery: 90, staleReason: 'No reading for a day' }), now), 50);
  assert.equal(healthScore(d({ level: 2, heard: null }), now), 20); assert.equal(healthScore(d({ heard: null }), now), 100);
  assert.deepEqual(readingsOf(d({ battery: 50, signal: 70 }), now).map((r) => r.key), ['battery', 'signal', 'heard']);
  assert.equal(freshnessPct(now - 3600e3, now), 100); assert.equal(freshnessPct(now - 72 * 3600e3, now), 50); assert.equal(freshnessPct(now - 400 * 3600e3, now), 0); assert.equal(freshnessPct(null, now), null);
});
test('Signal readings become percentages (dBm, percent and Zigbee link quality)', () => {
  const e = (entity_id, state, a = {}) => ({ entity_id, state, attributes: a });
  assert.equal(signalPct(e('sensor.x_linkquality', '255')), 100); assert.equal(signalPct(e('sensor.x_linkquality', '51')), 20);
  assert.equal(signalPct(e('sensor.x_signal', '-50', { device_class: 'signal_strength', unit_of_measurement: 'dBm' })), 100); assert.equal(signalPct(e('sensor.x_signal', '-95', { device_class: 'signal_strength', unit_of_measurement: 'dBm' })), 0);
  assert.equal(signalPct(e('sensor.temp', '21')), null); assert.equal(signalPct(e('sensor.x_rssi', 'unknown')), null);
});

test('Device health icon: the apps\' rules, a filter is an air purifier, then what the entities say, then a battery', () => {
  const rules = JSON.parse(readIcons('design/clive/rules.json', 'utf8'));
  setDeviceRules(rules);
  const dev = (o) => ({ battery: null, low: false, filter: null, kinds: [], ...o }), k = (id, dc = '') => ({ id, dc });
  assert.equal(deviceIcon(dev({ filter: 41, battery: 63, kinds: [k('sensor.a_battery', 'battery')] })), 'cd:air-purifier');
  assert.equal(deviceIcon(dev({ battery: 100, kinds: [k('binary_sensor.d', 'door'), k('sensor.d_battery', 'battery')] })), 'cd:door');
  assert.equal(deviceIcon(dev({ battery: 90, kinds: [k('binary_sensor.m', 'occupancy')] })), 'cd:motion-sensor');
  assert.equal(deviceIcon(dev({ kinds: [k('binary_sensor.co', 'carbon_monoxide')] })), 'cd:co');
  assert.equal(deviceIcon(dev({ battery: 90, kinds: [k('camera.drive')] })), 'cd:cctv');
  assert.equal(deviceIcon(dev({ kinds: [k('light.lamp')] })), 'cd:bulb');
  assert.equal(deviceIcon(dev({ battery: 54, kinds: [k('sensor.g_battery', 'battery')] })), 'cd:battery-100');
  assert.equal(deviceIcon(dev({})), null);
});

import { iconSetOn, mainEntity, prompts } from '../web/manager/pages/device-popup.js';
test('Device pop-up: the main entity carries the icon, and the Claude requests name what to change', () => {
  const reg = { entities: new Map([['sensor.a_rssi', { category: 'diagnostic' }], ['sensor.a_battery', { category: 'diagnostic' }], ['binary_sensor.a_door', {}], ['sensor.a_temp', { icon: 'phu:door' }]]) };
  assert.equal(mainEntity(['sensor.a_rssi', 'sensor.a_battery', 'sensor.a_temp', 'binary_sensor.a_door'], reg), 'binary_sensor.a_door');
  assert.equal(mainEntity(['sensor.a_battery', 'sensor.a_rssi'], reg), 'sensor.a_battery'); assert.equal(mainEntity([], reg), null);
  assert.equal(iconSetOn(['sensor.a_battery', 'sensor.a_temp'], reg), 'phu:door'); assert.equal(iconSetOn(['sensor.a_battery'], reg), null);
  const d = { id: 'dev1', name: 'Back Door' };
  assert.match(prompts.name(d, 'Rear door'), /Back Door.*dev1.*Rear door/); assert.match(prompts.area(d, 'Hall'), /"Hall"/); assert.match(prompts.icon(d, 'binary_sensor.a_door', 'cd:door'), /binary_sensor\.a_door.*cd:door/);
});

import { issuesOf, statsOf } from '../web/manager/pages/health.js';
test('Device issues: the most urgent first, none when all is well', () => {
  const now = Date.parse('2026-12-14T12:00:00Z'), heard = now - 3600e3;
  const d = (o) => ({ level: 0, offline: false, staleReason: null, battery: null, batteryLevel: null, filter: null, filterLevel: null, signal: null, heard, ...o });
  assert.deepEqual(issuesOf(d({ battery: 90, batteryLevel: 0 }), now), []);
  const many = issuesOf(d({ battery: 8, batteryLevel: 2, filter: 25, filterLevel: 1, signal: 20 }), now);
  assert.deepEqual(many.map((i) => i.text), ['Battery nearly flat (8%)', 'Filter getting low (25%)', 'Weak signal (20%)']);
  assert.equal(issuesOf(d({ offline: true, battery: 8, batteryLevel: 2 }), now)[0].text, 'Not responding');
  assert.equal(issuesOf(d({ heard: now - 9 * 86400e3 }), now)[0].text, 'Not heard for 9 days');
});
test('Device stats: a motion sensor says when it last saw motion, a door whether it is open, and a lux reading is the brightness', () => {
  const now = Date.parse('2026-12-14T12:00:00Z'), e = (id, state, dc, o = {}) => ({ id, state, dc, unit: '', changed: now - 12 * 60e3, ...o });
  const s = statsOf({ ents: [e('binary_sensor.m', 'off', 'motion'), e('sensor.l', '120.4', 'illuminance', { unit: 'lx' }), e('binary_sensor.d', 'on', 'door'), e('sensor.t', 'unavailable', 'temperature')] }, now);
  assert.deepEqual(s.map((x) => [x.label, x.value]), [['Last motion', '12 min ago'], ['Brightness', '120 lx'], ['Open', 'since 12 min']]);
  assert.equal(statsOf({ ents: [e('binary_sensor.m', 'on', 'motion')] }, now)[0].value, 'Now'); assert.deepEqual(statsOf({}, now), []);
});

test('Security leaves out car doors, trims names and says since when a door is open', () => {
  const mk = (id, cls, state, extra = {}) => [id, { entity_id: id, state, last_changed: '2026-12-19T08:00:00Z', attributes: { device_class: cls, friendly_name: id.split('.')[1], ...extra } }];
  const st = Object.fromEntries([mk('binary_sensor.front', 'door', 'off'), mk('binary_sensor.astra_trunk', 'door', 'on'), mk('event.porch', 'doorbell', '2026-12-19T07:00:00Z', { friendly_name: 'Porch Doorbell' })]);
  const reg = { entities: new Map([['binary_sensor.astra_trunk', { platform: 'stellantis_vehicles' }]]) };
  const sec = securityCard(st, Date.parse('2026-12-19T12:00:00Z'), reg);
  assert.equal(sec.rows[0].value, 'Closed'); assert.ok(!JSON.stringify(sec.rows).includes('astra_trunk'));
  assert.ok(sec.rows.some((r) => r.label === 'Last doorbell' && r.value.startsWith('Porch ·')));
});

import { avatarColour, avatarSvg } from '../web/manager/avatar.js';
test('The website draws a premade avatar in the person\'s colours', () => {
  const pal = ['#0087A8', '#0C303D', '#CFFF00', '#80C3D4', '#033C4F'];
  assert.equal(avatarColour('@2', pal), '#CFFF00');
  assert.equal(avatarColour('@0~dk0', pal), '#0087A8');
  assert.equal(avatarColour('#000000~lt0.5', pal), '#808080');
  const svg = avatarSvg({ shapes: [{ d: 'M0,0H100V100H0Z', f: '@4' }, { d: 'M1,1H9V9Z', f: '@2', t: [10, 5, 2], k: ['M0,0H50V50H0Z'] }] }, pal, 't');
  assert.ok(svg.includes('fill="#033C4F"') && svg.includes('translate(10 5) scale(2)') && svg.includes('clip-path="url(#t-1-0)"'));
});
