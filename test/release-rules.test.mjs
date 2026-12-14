import test from 'node:test';
import assert from 'node:assert/strict';
import { changedApps, releaseProblems, siteProblems } from '../tools/release-rules.mjs';

const ALL = ['clive', 'tasks', 'satellites', 'admin'];

test('a change in the shared code is a change in every app', () => {
  assert.deepEqual(changedApps(['companion/android/core/src/main/java/x/Cards.kt']), ALL);
  assert.deepEqual(changedApps(['companion/android/link/src/main/java/x/HaClient.kt']), ALL);
  assert.deepEqual(changedApps(['companion/android/build.gradle.kts']), ALL);
});

test('a change in one app\'s folder is a change in that app only (the watch ships with the phone app)', () => {
  assert.deepEqual(changedApps(['companion/android/todo/src/main/java/x/TodoModel.kt']), ['tasks']);
  assert.deepEqual(changedApps(['companion/android/wear/src/main/java/x/Ui.kt']), ['clive']);
  assert.deepEqual(changedApps(['companion/android/admin/src/main/java/x/A.kt', 'companion/android/satellites/src/main/java/x/S.kt']), ['satellites', 'admin']);
});

test('tests, notes, version files and the built-in copies of served data are not changes in an app', () => {
  for (const f of [
    'companion/android/core/src/test/java/x/T.kt', 'companion/android/app/src/test/java/x/T.kt', 'companion/android/CHANGELOG.md', 'companion/android/version.properties',
    'companion/android/core/src/main/assets/clive-rules.json', 'companion/android/core/src/main/assets/clive-assistant.json', 'design/clive/rules.json', 'custom_components/church_drive/x.py',
  ]) assert.deepEqual(changedApps([f]), [], f);
});

test('a data-only change needs no app release, and bumping an app for one is an error', () => {
  const dataOnly = ['design/clive/entities.json', 'custom_components/church_drive/frontend/clive/entities.json', 'companion/android/core/src/main/assets/clive-rules.json'];
  assert.deepEqual(releaseProblems(dataOnly, []), []);
  assert.equal(releaseProblems(dataOnly, ['clive']).length, 1);
});

test('a changed app must be bumped, and only the changed ones', () => {
  const shared = ['companion/android/core/src/main/java/x/Cards.kt'];
  assert.deepEqual(releaseProblems(shared, ALL), []);
  assert.equal(releaseProblems(shared, ['clive']).length, 3);
  const one = ['companion/android/todo/src/main/java/x/TodoModel.kt'];
  assert.deepEqual(releaseProblems(one, ['tasks']), []);
  assert.equal(releaseProblems(one, ['tasks', 'clive']).length, 1);
  assert.equal(releaseProblems(one, []).length, 1);
});

test('The Manager website bumps its Alpha number with every change to the site', () => {
  assert.equal(siteProblems(['web/manager/pages/home.js'], false).length, 1);
  assert.deepEqual(siteProblems(['web/manager/pages/home.js', 'web/manager/version.json'], true), []);
  assert.deepEqual(siteProblems(['custom_components/church_drive/tracks.json', 'web/manager/NOTES.md'], false), []);
});
