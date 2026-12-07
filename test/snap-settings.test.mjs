import test from 'node:test';
import assert from 'node:assert/strict';
import { sourceRows, moveRow, toggleRow, sourcesOf, surePercent, entityName } from '../web/manager/pages/snap.js';

const settings = { sources: ['off', 'obf'], available_sources: ['off', 'obf', 'opff', 'opf'] };

test('sources that are on come first, in order, then the ones that are off', () => {
  const rows = sourceRows({ sources: ['obf', 'off'], available_sources: ['off', 'obf', 'opff', 'opf'] });
  assert.deepEqual(rows.map((r) => [r.key, r.on]), [['obf', true], ['off', true], ['opff', false], ['opf', false]]);
  assert.deepEqual(sourceRows({ sources: ['gone'], available_sources: ['off'] }).map((r) => r.key), ['off']);
});

test('a row moves only among the rows with the same state', () => {
  const rows = sourceRows(settings);
  assert.deepEqual(sourcesOf(moveRow(rows, 1, -1)), ['obf', 'off']);
  assert.equal(moveRow(rows, 1, 1), rows, 'the last row that is on stays above the rows that are off');
  assert.equal(moveRow(rows, 0, -1), rows);
});

test('turning a source on puts it last among the ones on; off drops it below them', () => {
  const rows = sourceRows(settings);
  assert.deepEqual(sourcesOf(toggleRow(rows, 2)), ['off', 'obf', 'opff']);
  assert.deepEqual(sourcesOf(toggleRow(rows, 0)), ['obf']);
});

test('the sureness shows as a whole percent inside the range, and entity names read as words', () => {
  assert.equal(surePercent(0.7), 70);
  assert.equal(surePercent(0.1), 30);
  assert.equal(surePercent(2), 95);
  assert.equal(surePercent(undefined), 70);
  assert.equal(surePercent(undefined, 60), 60);
  assert.equal(entityName('ai_task.claude_ai_task'), 'Claude AI Task');
});
