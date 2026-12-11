#!/usr/bin/env node
// Versions, one per release track (docs/RELEASE-TRACKS.md, docs/VERSIONING.md):
//
//   ha    Clive for Home Assistant: the integration and its cards bundle (package.json, copied into the manifest and both bundles by
//         build.mjs) and the Clive Manager website (web/manager/version.json). Released as `v<version>`.
//   apps  Clive Android phone apps: the phone app (and the watch app that ships with it), Church Drive To-Do, Church Drive Satellites and
//         Clive Admin, which compile one shared `core`, so they carry one version (the version.properties files). Released as `apps-v<version>`.
//
//   node tools/versions.mjs                  check that each track agrees with itself (CI runs this); exits 1 if not
//   node tools/versions.mjs set ha 1.2.0     set the Home Assistant track, then rebuild the bundles (npm run build) so the manifest and bundles follow
//   node tools/versions.mjs set apps 1.1.0   set the apps track (and tracks.json, which tells the house the newest apps version)
//
// The two tracks have their own numbers and may differ. Build numbers are separate: every CI build has GitHub's run number, which is
// what Android and Play compare (versionCode), so a version does not have to be bumped for a new build.
import { readFileSync, writeFileSync } from 'node:fs';
import { execSync } from 'node:child_process';

const PROPS = [
  ['phone and watch app', 'companion/android/version.properties'],
  ['To-Do app', 'companion/android/todo/version.properties'],
  ['Satellites app', 'companion/android/satellites/version.properties'],
  ['Clive Admin app', 'companion/android/admin/version.properties'],
];
const MANIFEST = 'custom_components/church_drive/manifest.json';
// The newest apps version the house knows about (the "update your app" nudges compare each phone with it). Shipped with the integration.
const TRACKS = 'custom_components/church_drive/tracks.json';
// The Clive Manager website shows its own version on its Home page (it is part of the Home Assistant track).
const SITE = 'web/manager/version.json';
const SEMVER = /^\d+\.\d+\.\d+$/;

const propVersion = (file) => (readFileSync(file, 'utf8').match(/^version=(.*)$/m) || [])[1]?.trim();
const tracksApps = () => {
  try { return JSON.parse(readFileSync(TRACKS, 'utf8')).apps; } catch { return undefined; }
};
const ha = () => [
  ['Home Assistant integration (package.json)', JSON.parse(readFileSync('package.json', 'utf8')).version],
  ['Integration manifest', JSON.parse(readFileSync(MANIFEST, 'utf8')).version],
  ['Clive Manager website (version.json)', JSON.parse(readFileSync(SITE, 'utf8')).version],
];
const apps = () => [
  ...PROPS.map(([name, file]) => [name, propVersion(file)]),
  ['Newest apps version the house knows (tracks.json)', tracksApps()],
];

const [cmd, track, arg] = process.argv.slice(2);
if (cmd === 'set') {
  if (!['ha', 'apps'].includes(track) || !SEMVER.test(arg || '')) {
    console.error('Usage: node tools/versions.mjs set <ha|apps> <x.y.z>');
    process.exit(2);
  }
  if (track === 'ha') {
    const pkg = JSON.parse(readFileSync('package.json', 'utf8'));
    pkg.version = arg;
    writeFileSync('package.json', JSON.stringify(pkg, null, 2) + '\n');
    writeFileSync(SITE, JSON.stringify({ version: arg }) + '\n');
    execSync('npm run build', { stdio: 'inherit' });
    console.log(`\nHome Assistant track set to ${arg}. Add a line to CHANGELOG.md.`);
  } else {
    for (const [, file] of PROPS) writeFileSync(file, readFileSync(file, 'utf8').replace(/^version=.*$/m, `version=${arg}`));
    writeFileSync(TRACKS, JSON.stringify({ apps: arg }) + '\n');
    console.log(`\nApps track set to ${arg}. Add a line to CHANGELOG.md and a "## ${arg}" section to each Android CHANGELOG.md (companion/android, todo, satellites, admin).`);
  }
} else {
  let bad = false;
  for (const [label, rows] of [['Home Assistant', ha()], ['Apps', apps()]]) {
    const versions = new Set(rows.map(([, v]) => v));
    for (const [name, v] of rows) console.log(`${(v || '(missing)').padEnd(10)} ${name}`);
    if (versions.size !== 1 || versions.has(undefined) || ![...versions].every((v) => SEMVER.test(v))) {
      console.error(`\nThe ${label} track's versions do not agree. Run: node tools/versions.mjs set ${label === 'Apps' ? 'apps' : 'ha'} <x.y.z>`);
      bad = true;
    } else {
      console.log(`${label} track: all ${rows.length} agree: ${[...versions][0]}\n`);
    }
  }
  if (bad) process.exit(1);
}
