import test from 'node:test';
import assert from 'node:assert/strict';
import { washColour, backgroundCss } from '../src/clive-background.js';

test('wash colour follows the source', () => {
  assert.equal(washColour({ source: 'none' }), null);
  assert.equal(washColour({ source: 'sample', sample: 'red' }), '#ef4444');
  assert.match(washColour({ source: 'page' }), /^#[0-9a-f]{6}$/i);
});

test('css has a wash and a mask for a design, none without', () => {
  const d = { wide: { w: 640, h: 360, shapes: [['M0 0H10V10Z', 0.2]] } };
  const on = backgroundCss({ source: 'sample', sample: 'teal', colour: 25, strength: 16 }, d);
  assert.equal(on.wash.length, 2);
  assert.ok(on.mask.startsWith('url('));
  assert.equal(backgroundCss({ source: 'none' }, null).mask, '');
});
