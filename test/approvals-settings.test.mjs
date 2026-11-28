import test from 'node:test';
import assert from 'node:assert/strict';
import { APPROVAL_KINDS, APPROVAL_MINUTES, minutesText } from '../src/approvals-settings-logic.js';

test('the kinds and times offered', () => {
  assert.deepEqual(APPROVAL_KINDS.map(([k]) => k), ['heating', 'fans', 'lights', 'doors', 'other']);
  assert.deepEqual(APPROVAL_MINUTES, [10, 30, 60, 120]);
  assert.equal(minutesText(30), '30 min');
  assert.equal(minutesText(60), '1 h');
  assert.equal(minutesText(120), '2 h');
});
