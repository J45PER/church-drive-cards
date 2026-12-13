import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { colourAt, entityGroups, entitySummary, iconRows, kindWords, scaleColours, severityAt, SECRET_ROLES, ENTITY_GROUPS } from '../web/manager/pages/rules-logic.js';

const rules = JSON.parse(readFileSync('design/clive/rules.json', 'utf8'));
const ents = JSON.parse(readFileSync('design/clive/entities.json', 'utf8')).ids;

test('every kind rule reads as words, and the rows come in the order the apps try them', () => {
  const rows = iconRows(rules.device_icons);
  assert.equal(rows[0].icon, 'phu:go');
  assert.equal(rows[1].icon, 'cd:air-purifier');
  assert.deepEqual(rows.slice(2, -2).map((r) => r.icon), rules.device_icons.kinds.map((k) => k.icon));
  assert.equal(rows.at(-1).icon, 'cd:battery-100');
  for (const r of rows) assert.match(r.words, /^(An? |Anything)/, r.words);
  assert.equal(kindWords({ domain: 'binary_sensor', classes: ['door', 'garage_door', 'opening'] }), 'A door, garage door or opening');
  assert.equal(kindWords({ domain: 'camera' }), 'A camera');
});

test('the colour scale is the apps: green when fine, red at the worst', () => {
  const ramp = rules.device_health.ramp;
  assert.equal(severityAt(ramp, 100), 0);
  assert.equal(severityAt(ramp, 80), 0);
  assert.equal(severityAt(ramp, 15), 1);
  assert.equal(severityAt(ramp, 0), 1);
  const c = scaleColours(ramp);
  assert.equal(c.length, 21);
  assert.equal(c[0], colourAt(ramp, 100));
  assert.match(colourAt(ramp, 100), /^#[0-9a-f]{6}$/);
  assert.ok(parseInt(colourAt(ramp, 100).slice(3, 5), 16) > parseInt(colourAt(ramp, 100).slice(1, 3), 16), 'green is more green than red');
  assert.ok(parseInt(colourAt(ramp, 0).slice(1, 3), 16) > parseInt(colourAt(ramp, 0).slice(3, 5), 16), 'red is more red than green');
});

test('every served role is on the page, and a secret never shows its value', () => {
  const states = Object.fromEntries(Object.values(ents).map((id) => [id, { state: 'on' }]));
  const groups = entityGroups(ents, states);
  const roles = groups.flatMap((g) => g.rows.map((r) => r.role)).sort();
  assert.deepEqual(roles, Object.keys(ents).sort());
  assert.equal(groups.some((g) => g.title === 'Other'), false, 'every role has a place');
  assert.equal(entitySummary(groups), `All ${roles.length} found`);
  for (const r of groups.flatMap((g) => g.rows)) assert.equal(r.value === '', SECRET_ROLES.has(r.role), r.role);
});

test('a missing or silent entity is said, not hidden, and a new role lands under Other', () => {
  const states = { 'vacuum.gregg': { state: 'docked' }, 'sensor.gregg_battery': { state: 'unavailable' } };
  const groups = entityGroups({ ...ents, brand_new_role: 'sensor.brand_new' }, states);
  const rows = groups.flatMap((g) => g.rows), by = (role) => rows.find((r) => r.role === role);
  assert.equal(by('vacuum').status, 'found');
  assert.equal(by('vacuum_battery').status, 'not answering');
  assert.equal(by('zappi_mode').status, 'missing');
  assert.equal(groups.at(-1).title, 'Other');
  assert.match(entitySummary(groups), /1 found, \d+ missing, 1 not answering/);
});

test('the page lists every group the file can hold', () => {
  assert.equal(ENTITY_GROUPS.flatMap(([, rows]) => rows).length, Object.keys(ents).length);
});
