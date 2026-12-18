import test from 'node:test';
import assert from 'node:assert/strict';
import { isOff, washColours, backgroundCss } from '../web/manager/background.js';

test('off means no design and no colour', () => {
  assert.equal(isOff({ design: 'none', source: 'none' }), true);
  assert.equal(isOff({ design: 'none', source: 'page' }), false);
  assert.equal(isOff(null), true);
});

test('the wash follows the source', () => {
  assert.deepEqual(washColours({ source: 'none' }), []);
  assert.deepEqual(washColours({ source: 'user' }, '#123456'), ['#123456']);
  assert.deepEqual(washColours({ source: 'sample', sample: 'red' }), ['#ef4444']);
  assert.equal(washColours({ source: 'page' }).length, 3);
});

test('css has gradients and a mask for a design', () => {
  const d = { wide: { w: 640, h: 360, shapes: [['M0 0H10V10Z', 0.2]] } };
  const on = backgroundCss({ source: 'sample', sample: 'teal', colour: 25, strength: 16 }, d, null, true);
  assert.match(on.wash, /radial-gradient/);
  assert.ok(on.mask.startsWith('url('));
  assert.equal(backgroundCss({ source: 'none' }, null, null).mask, '');
});
