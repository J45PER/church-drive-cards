import test from 'node:test';
import assert from 'node:assert/strict';
import { parseGuard, visibleQuick, guardApplies, guardActionFor, nightLine, guardWords, reasonBody, REASONS } from '../src/heating-guard.js';

const quick = [{ name: 'Off', hvac_mode: 'off' }, { name: 'Heat', hvac_mode: 'heat' }, { name: 'Eco', preset_mode: 'eco' }];

test('Off is hidden only when the house says so', () => {
  assert.equal(visibleQuick(quick, null).length, 3);
  assert.equal(visibleQuick(quick, { canTurnOff: true }).length, 3);
  assert.deepEqual(visibleQuick(quick, { canTurnOff: false }).map((q) => q.name), ['Heat', 'Eco']);
});

test('an older house has no guard', () => {
  assert.equal(parseGuard(null), null);
  assert.equal(parseGuard({}), null);
  assert.deepEqual(parseGuard({ can_turn_off: false }), { canTurnOff: false });
});

test('only a thermostat he is looking after, on, and not paused is asked about', () => {
  const zone = { controlled: true, pausedUntil: null };
  assert.equal(guardApplies(zone, 'heat'), true);
  assert.equal(guardApplies(zone, 'off'), false);
  assert.equal(guardApplies({ controlled: false }, 'heat'), false);
  assert.equal(guardApplies({ controlled: true, pausedUntil: Date.now() + 60000 }, 'heat'), false);
  assert.equal(guardApplies(null, 'heat'), false);
});

test('Off and Eco are asked about, Heat is not', () => {
  assert.equal(guardActionFor(quick[0], false), 'off');
  assert.equal(guardActionFor(quick[2], false), 'mode');
  assert.equal(guardActionFor(quick[2], true), null);
  assert.equal(guardActionFor(quick[1], false), null);
});

test('the night line follows the window and the mode', () => {
  assert.equal(nightLine('Eco', '00:00', '06:00', '21:40'), "At 00:00 tonight the heating goes on Eco by itself until 06:00. There's no need to turn it down.");
  assert.equal(nightLine('Eco', '00:00', '06:00', '02:10'), 'Eco is on now, until 06:00. The heating is already set back for the night.');
  assert.match(nightLine('Off', '00:00', '06:00', '02:10'), /^The heating is off now/);
  assert.equal(nightLine('Smart', '00:00', '06:00', '02:10'), null);
});

test('the words follow idle or heating and what was tried', () => {
  const idle = guardWords('Clive', true, 'down');
  assert.equal(idle.title, 'Clive is looking after this');
  assert.match(idle.why, /^Heating is idle because the room is warm\./);
  assert.match(idle.why, /keep their heat for hours/);
  assert.equal(idle.cost, 'To turn it down now only switches off the smart features that help Clive learn how to manage the climate.');
  assert.match(guardWords('Clive', false, 'off').why, /^Heating is on because/);
});

test('only Just checking changes nothing, and the message carries what the house keeps', () => {
  assert.deepEqual(REASONS.map((r) => r.applies), [true, true, false]);
  assert.deepEqual(reasonBody('downstairs', REASONS[0], 'down', 'heat', null), { zone: 'downstairs', reason: 'too_cold', action: 'down', mode: 'heat' });
});
