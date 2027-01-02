import test from 'node:test';
import assert from 'node:assert/strict';
import { carItems, carView, carShortName, levelColour, batteryColour } from '../src/car-view.js';

const hybrid = { hasFuel: true, ids: { preconStart: 'button.x', lock: 'button.l', unlock: 'button.u', doors: 'binary_sensor.d', trip: 'sensor.t', v12: 'sensor.v' } };
const electric = { ids: { target: 'number.t', ready: 'select.r' } };

test('each car offers only what it has', () => {
  assert.deepEqual(carItems(hybrid), ['range', 'status', 'fuel', 'precon', 'remote', 'unlock', 'doors', 'trip', 'v12']);
  assert.deepEqual(carItems(electric), ['range', 'status', 'target', 'ready']);
});

test('the usual view, then the kept one', () => {
  assert.deepEqual([...carView(electric).collapsed], ['range', 'status']);
  assert.deepEqual([...carView(electric).expanded], ['range', 'status', 'target', 'ready']);
  const kept = carView(hybrid, { collapsed: ['fuel', 'target'], expanded: [] });
  assert.deepEqual([...kept.collapsed], ['fuel']);
  assert.equal(kept.expanded.size, 0);
});

test('names and level colours', () => {
  assert.equal(carShortName('Volkswagen ID.5 (Electric Vehicle)'), 'VW ID.5');
  assert.equal(carShortName('Astra GSe'), 'Astra GSe');
  assert.equal(levelColour(0), '#E5534B');
  assert.equal(levelColour(100), '#5B8CFF');
  assert.equal(batteryColour(85), '#4CC38A');
});
