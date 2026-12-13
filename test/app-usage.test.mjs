import test from 'node:test';
import assert from 'node:assert/strict';
import { parseKotlin, changedDeclarations, usedNames } from '../tools/app-usage.mjs';
import { changedApps } from '../tools/release-rules.mjs';

const CORE = 'companion/android/core/src/main/java/x/';
const kt = (...lines) => lines.join('\n') + '\n';

test('a file is cut into its top-level declarations, and private ones are kept apart', () => {
  const k = parseKotlin(kt('package x', 'import a.b', '', '/** Doc. */', '@Composable', 'fun Card(a: Int) {', '    inner()', '}', '', 'private fun helper() = 1', 'object Tones { val a = 1 }', 'val limit = 3'));
  assert.deepEqual([...k.blocks.keys()], ['Card', 'Tones', 'limit']);
  assert.match(k.hidden, /helper/);
});

test('only a declaration whose text changed is changed; a comment-free reformat and an import change are not', () => {
  const was = kt('package x', 'import a.B', 'fun one() = 1', 'fun two() = 2');
  assert.deepEqual([...changedDeclarations(was, kt('package x', 'import a.B', 'import a.C', 'fun one() = 1', 'fun two() = 2')).names], []);
  const d = changedDeclarations(was, kt('package x', 'import a.B', 'fun one() = 1', 'fun two() = 3'));
  assert.deepEqual([...d.names], ['two']);
  assert.equal(d.whole, false);
});

test('a changed private helper, a new file or a deleted file counts as the whole file changed', () => {
  const was = kt('private fun h() = 1', 'fun a() = h()', 'fun b() = 2');
  const d = changedDeclarations(was, kt('private fun h() = 2', 'fun a() = h()', 'fun b() = 2'));
  assert.equal(d.whole, true);
  assert.deepEqual([...d.names].sort(), ['a', 'b']);
  assert.equal(changedDeclarations(undefined, kt('fun z() = 1')).whole, true);
  assert.equal(changedDeclarations(kt('fun z() = 1'), undefined).whole, true);
});

const files = {
  [CORE + 'Cards.kt']: kt('fun drawCard() { tone() }', 'fun adminOnly() = 1'),
  [CORE + 'Tone.kt']: kt('fun tone() = 1'),
  [CORE + 'Wide.kt']: kt('fun everyone() = 1'),
  'companion/android/todo/src/main/java/t/Tasks.kt': kt('fun t() { drawCard(); everyone() }'),
  'companion/android/admin/src/main/java/a/Admin.kt': kt('fun a() { adminOnly(); everyone() }'),
  'companion/android/satellites/src/main/java/s/S.kt': kt('fun s() { everyone() }'),
  'companion/android/app/src/main/java/p/P.kt': kt('fun p() { everyone() }'),
};

test('an app uses a declaration when its code, or a declaration it uses, mentions the name', () => {
  const used = usedNames(files);
  assert.ok(used.tasks.has('drawCard') && used.tasks.has('tone'), 'followed through drawCard to tone');
  assert.ok(!used.satellites.has('drawCard'));
  assert.ok(used.admin.has('adminOnly') && !used.tasks.has('adminOnly'));
});

const treeFor = (path, before, after) => ({ before: (p) => (p === path ? before : files[p]), after: (p) => (p === path ? after : files[p]), kotlin: { ...files, [path]: after } });

test('a change in shared code is a change in the apps that use the changed declaration', () => {
  const path = CORE + 'Cards.kt';
  const tree = treeFor(path, files[path], kt('fun drawCard() { tone() }', 'fun adminOnly() = 2'));
  assert.deepEqual(changedApps([path], tree), ['admin']);
  const tree2 = treeFor(path, files[path], kt('fun drawCard() { tone(); more() }', 'fun adminOnly() = 1'));
  assert.deepEqual(changedApps([path], tree2), ['tasks']);
  const tone = CORE + 'Tone.kt';
  assert.deepEqual(changedApps([tone], treeFor(tone, files[tone], kt('fun tone() = 2'))), ['tasks']);
  const wide = CORE + 'Wide.kt';
  assert.deepEqual(changedApps([wide], treeFor(wide, files[wide], kt('fun everyone() = 2'))), ['clive', 'tasks', 'satellites', 'admin']);
});

test('a change nothing uses, comments and imports in shared code are no app\'s change', () => {
  const path = CORE + 'Cards.kt';
  assert.deepEqual(changedApps([path], treeFor(path, files[path], kt('fun drawCard() { tone() }', 'fun adminOnly() = 1', 'fun nobody() = 9'))), []);
});

test('shared files that are not Kotlin, the build files, and no tree at all mean every app', () => {
  const all = ['clive', 'tasks', 'satellites', 'admin'];
  const tree = treeFor(CORE + 'Cards.kt', files[CORE + 'Cards.kt'], files[CORE + 'Cards.kt']);
  assert.deepEqual(changedApps(['companion/android/core/src/main/res/drawable/a.xml'], tree), all);
  assert.deepEqual(changedApps(['companion/android/build.gradle.kts'], tree), all);
  assert.deepEqual(changedApps([CORE + 'Cards.kt']), all);
});

test('an app\'s own folder still counts, alongside the shared code it uses', () => {
  const path = CORE + 'Cards.kt';
  const tree = treeFor(path, files[path], kt('fun drawCard() { tone() }', 'fun adminOnly() = 2'));
  assert.deepEqual(changedApps([path, 'companion/android/todo/src/main/java/t/Tasks.kt'], tree), ['tasks', 'admin']);
});
