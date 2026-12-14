#!/usr/bin/env node
// Versions, one per release track (docs/RELEASE-TRACKS.md, docs/VERSIONING.md):
//
//   ha    Clive for Home Assistant: the integration and its cards bundle (package.json, copied into the manifest and both bundles by
//         build.mjs). Released as `v<version>`.
//   manager  The Clive Manager website (web/manager/version.json): its OWN version since 2026-12-13, which may be a pre-release such as
//         2.0.0-alpha.1 (shown as "2.0.0 Alpha 1"). It deploys on merge; there is no release, and no rebuild.
//   apps  Clive Android phone apps: the phone app (and the watch app that ships with it), Clive Tasks, Clive Satellites and Clive Admin.
//         Each has its OWN version (decided 2026-12-12), bumped only when that app changed (a change in the shared `core` is a change in all of
//         them), and its own release: `clive-v<version>`, `tasks-v<version>`, `satellites-v<version>`, `admin-v<version>`.
//
//   node tools/versions.mjs                  check that each track agrees with itself (CI runs this); exits 1 if not
//   node tools/versions.mjs --base origin/main   also check a pull request against its base: an app needs a new version when something in the app changed, and only then (tools/release-rules.mjs)
//   node tools/versions.mjs set ha 1.2.0     set the Home Assistant track, then rebuild the bundles (npm run build) so the manifest and bundles follow
//   node tools/versions.mjs set manager 2.0.0-alpha.1.4   set the Manager website's own version (x.y.z, or x.y.z-alpha.a.b: shown as 2.0.0 with an "Alpha a.b" pill); every merged site change bumps b
//   node tools/versions.mjs set brain 0.2.0 beta   set Clive himself (his version and stage: alpha, beta or release) in tracks.json; shown on the Manager's Home page
//   node tools/versions.mjs set tasks 1.14.0 set one app (clive | tasks | satellites | admin), and tracks.json (the newest of each app the house knows)
//   node tools/versions.mjs set apps 1.14.0   set every app to the same version (for a change in the shared `core`)
//
// The tracks, and the apps within the apps track, have their own numbers and may differ. Build numbers are separate: every CI build has GitHub's run number, which is
// what Android and Play compare (versionCode), so a version does not have to be bumped for a new build.
import { readFileSync, writeFileSync } from 'node:fs';
import { execSync } from 'node:child_process';
import { releaseProblems, siteProblems } from './release-rules.mjs';
import { changesBetween } from './changed-apps.mjs';

const PROPS = [
  ['phone and watch app', 'companion/android/version.properties', 'clive'],
  ['Tasks app', 'companion/android/todo/version.properties', 'tasks'],
  ['Satellites app', 'companion/android/satellites/version.properties', 'satellites'],
  ['Clive Admin app', 'companion/android/admin/version.properties', 'admin'],
];
const MANIFEST = 'custom_components/church_drive/manifest.json';
// The newest apps version the house knows about (the "update your app" nudges compare each phone with it). Shipped with the integration.
const TRACKS = 'custom_components/church_drive/tracks.json';
// The Clive Manager website has its own version (its own track), shown on its Home page.
const SITE = 'web/manager/version.json';
// The oldest apps version the integration still talks to (min_apps); each app's version.properties says the oldest integration it works with (min_integration).
const COMPAT = 'custom_components/church_drive/compat.json';
const SEMVER = /^\d+\.\d+\.\d+$/;
const SITE_SEMVER = /^\d+\.\d+\.\d+(-[a-z]+\.\d+(\.\d+)?)?$/;

const propVersion = (file) => (readFileSync(file, 'utf8').match(/^version=(.*)$/m) || [])[1]?.trim();
const readTracks = () => { try { return JSON.parse(readFileSync(TRACKS, 'utf8')); } catch { return {}; } };
const ha = () => [
  ['Home Assistant integration (package.json)', JSON.parse(readFileSync('package.json', 'utf8')).version],
  ['Integration manifest', JSON.parse(readFileSync(MANIFEST, 'utf8')).version],
];
// Each app agrees with what tracks.json says about it (`apps` is the phone app's, kept for the integration's older readers; `by_app` has all four).
const appRows = () => {
  const t = readTracks();
  return PROPS.map(([name, file, key]) => [`${name}`, propVersion(file), t.by_app?.[key], key === 'clive' ? t.apps : undefined]);
};

const cmp = (a, b) => { const x = a.split('.').map(Number), y = b.split('.').map(Number); for (let i = 0; i < 3; i++) if (x[i] !== y[i]) return x[i] < y[i] ? -1 : 1; return 0; };
/** Compatibility (rule 2): every minimum is a real version, and none is above the version it constrains (a minimum above the newest would lock everyone out). */
function compatProblems() {
  const out = [], haVersion = JSON.parse(readFileSync('package.json', 'utf8')).version, appsVersion = propVersion(PROPS[0][1]);
  const ownVersion = (key) => propVersion(PROPS.find((p) => p[2] === key)?.[1] || PROPS[0][1]);
  let minApps; try { minApps = JSON.parse(readFileSync(COMPAT, 'utf8')).min_apps; } catch { /* reported below */ }
  let byApp; try { byApp = JSON.parse(readFileSync(COMPAT, 'utf8')).min_by_app || {}; } catch { byApp = {}; }
  for (const [k, v] of Object.entries(byApp)) if (!SEMVER.test(v || '')) out.push(`${COMPAT}: min_by_app.${k} is not x.y.z`); else if (SEMVER.test(ownVersion(k) || '') && cmp(v, ownVersion(k)) > 0) out.push(`min_by_app.${k} ${v} is above that app's version ${ownVersion(k)}`);
  if (!SEMVER.test(minApps || '')) out.push(`${COMPAT}: min_apps is missing or not x.y.z`); else if (SEMVER.test(appsVersion || '') && cmp(minApps, appsVersion) > 0) out.push(`min_apps ${minApps} is above the phone app's version ${appsVersion}`);
  // min_panels and min_devices are optional (the panel app and the devices are released elsewhere, so there is nothing here to compare them with), but when set they must be real versions.
  let compat = {}; try { compat = JSON.parse(readFileSync(COMPAT, 'utf8')); } catch { /* reported above */ }
  for (const key of ['min_panels', 'min_devices']) if (compat[key] != null && !SEMVER.test(String(compat[key]))) out.push(`${COMPAT}: ${key} is not x.y.z`);
  for (const [name, file] of PROPS) {
    const min = (readFileSync(file, 'utf8').match(/^min_integration=(.*)$/m) || [])[1]?.trim();
    if (!SEMVER.test(min || '')) out.push(`${name} (${file}): min_integration is missing or not x.y.z`); else if (cmp(min, haVersion) > 0) out.push(`${name}: min_integration ${min} is above the Home Assistant version ${haVersion}`);
  }
  return out;
}

const baseAt = process.argv.indexOf('--base');
const base = baseAt > -1 ? process.argv[baseAt + 1] : null;
const [cmd, track, arg] = process.argv.slice(2);
if (cmd === 'set') {
  if (!['ha', 'manager', 'brain', 'apps', ...PROPS.map((p) => p[2])].includes(track) || !(track === 'manager' ? SITE_SEMVER : SEMVER).test(arg || '')) {
    console.error('Usage: node tools/versions.mjs set <ha|apps|clive|tasks|satellites|admin> <x.y.z>, or set manager <x.y.z[-alpha.a.b]>, or set brain <x.y.z> [alpha|beta|release]');
    process.exit(2);
  }
  if (track === 'ha') {
    const pkg = JSON.parse(readFileSync('package.json', 'utf8'));
    pkg.version = arg;
    writeFileSync('package.json', JSON.stringify(pkg, null, 2) + '\n');
    execSync('npm run build', { stdio: 'inherit' });
    console.log(`\nHome Assistant track set to ${arg}. Add a line to CHANGELOG.md.`);
  } else if (track === 'brain') {
    const stage = (process.argv[5] || readTracks().clive?.stage || 'beta').toLowerCase();
    if (!['alpha', 'beta', 'release'].includes(stage)) { console.error('The stage must be alpha, beta or release.'); process.exit(1); }
    const tracks = readTracks(); tracks.clive = { version: arg, stage };
    writeFileSync(TRACKS, JSON.stringify(tracks) + '\n');
    console.log(`\nClive set to ${arg} ${stage}. Add a line to CHANGELOG.md.`);
  } else if (track === 'manager') {
    writeFileSync(SITE, JSON.stringify({ version: arg }) + '\n');
    console.log(`\nManager website set to ${arg}. Add a line to CHANGELOG.md.`);
  } else {
    const chosen = track === 'apps' ? PROPS : PROPS.filter((p) => p[2] === track);
    const tracks = readTracks();
    tracks.by_app = { ...(tracks.by_app || {}) };
    for (const [, file, key] of chosen) {
      writeFileSync(file, readFileSync(file, 'utf8').replace(/^version=.*$/m, `version=${arg}`));
      tracks.by_app[key] = arg;
    }
    // `apps` stays the phone app's version: the integration's older readers (and the phone's "update your app" nudge) use it.
    tracks.apps = propVersion(PROPS[0][1]);
    writeFileSync(TRACKS, JSON.stringify(tracks) + '\n');
    const dirs = { clive: 'companion/android', tasks: 'companion/android/todo', satellites: 'companion/android/satellites', admin: 'companion/android/admin' };
    console.log(`\n${track === 'apps' ? 'Every app' : `The ${track} app`} set to ${arg}. Add a line to CHANGELOG.md and a "## ${arg}" section to ${chosen.map((p) => dirs[p[2]] + '/CHANGELOG.md').join(', ')}.`);
  }
} else {
  let bad = false;
  const rows = ha();
  for (const [name, v] of rows) console.log(`${(v || '(missing)').padEnd(10)} ${name}`);
  if (new Set(rows.map(([, v]) => v)).size !== 1 || !SEMVER.test(rows[0][1] || '')) {
    console.error('\nThe Home Assistant track\'s versions do not agree. Run: node tools/versions.mjs set ha <x.y.z>');
    bad = true;
  } else console.log(`Home Assistant track: all ${rows.length} agree: ${rows[0][1]}\n`);
  // The apps: each has its own version; tracks.json must say what each is (it is what the house offers as the newest).
  for (const [name, v, tracked, legacy] of appRows()) {
    const key = PROPS.find((p) => p[0] === name)[2];
    console.log(`${(v || '(missing)').padEnd(10)} ${name}`);
    if (!SEMVER.test(v || '')) { console.error(`  ${name}: version is missing or not x.y.z`); bad = true; }
    else if (tracked !== v) { console.error(`  tracks.json says ${key} is ${tracked || '(missing)'}, the app is ${v}. Run: node tools/versions.mjs set ${key} ${v}`); bad = true; }
    if (legacy !== undefined && legacy !== v) { console.error(`  tracks.json "apps" (${legacy || 'missing'}) must be the phone app's version ${v}`); bad = true; }
  }
  let site = null; try { site = JSON.parse(readFileSync(SITE, 'utf8')).version; } catch { /* reported below */ }
  console.log(`${(site || '(missing)').padEnd(10)} Clive Manager website (version.json, its own track)`);
  if (!SITE_SEMVER.test(site || '')) { console.error('  Manager website: version is missing or not x.y.z (or x.y.z-alpha.a.b)'); bad = true; }
  const brain = readTracks().clive || {};
  console.log(`${(brain.version || '(missing)').padEnd(10)} Clive himself (tracks.json, ${brain.stage || 'no stage'})`);
  if (!SEMVER.test(brain.version || '') || !['alpha', 'beta', 'release'].includes(brain.stage)) { console.error('  Clive: tracks.json needs "clive": {"version": "x.y.z", "stage": "alpha|beta|release"}. Run: node tools/versions.mjs set brain <x.y.z> <stage>'); bad = true; }
  console.log('');
  const problems = compatProblems();
  if (problems.length) { console.error(`Compatibility:\n  ${problems.join('\n  ')}`); bad = true; } else console.log('Compatibility: min_apps and every min_integration are valid and not above what they constrain.');
  if (base) {
    // The pull request against its base: which files changed, and which apps have a new version.
    const git = (c) => execSync(c, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] });
    try {
      const { files, tree } = changesBetween(git(`git merge-base ${base} HEAD`).trim(), 'HEAD');
      const bumped = PROPS.filter(([, file]) => { let was = null; try { was = (git(`git show ${base}:${file}`).match(/^version=(.*)$/m) || [])[1]?.trim(); } catch { return false; } return was !== propVersion(file); }).map((p) => p[2]);
      let siteWas = null; try { siteWas = JSON.parse(git(`git show ${base}:${SITE}`)).version; } catch { /* no site file on the base */ }
      const problems = [...releaseProblems(files, bumped, tree), ...siteProblems(files, siteWas !== JSON.parse(readFileSync(SITE, 'utf8')).version)];
      if (problems.length) { console.error(`Releases against ${base}:\n  ${problems.join('\n  ')}`); bad = true; } else console.log(`Releases against ${base}: the apps' versions match what changed (${bumped.length ? bumped.join(', ') + ' bumped' : 'no app bumped'}).`);
    } catch { console.log(`Releases: no base ${base} to compare with, skipped.`); }
  }
  if (bad) process.exit(1);
}
