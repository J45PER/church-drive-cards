// The Versions card on the site's Home page: this website's version, the Clive integration installed in Home Assistant, the newest release,
// and each app's own newest release (they have separate versions) and test build, so any difference between them shows at once. (What each phone has installed is not known here: Google Play
// and the phones keep that; the test builds and the release are what was published.)

const REPO = 'J45PER/church-drive-cards';
const SEMVER = /(\d+)\.(\d+)\.(\d+)/;

/** [major, minor, patch] from any text holding x.y.z, or null. */
export function parseVersion(text) { const m = SEMVER.exec(String(text || '')); return m ? [Number(m[1]), Number(m[2]), Number(m[3])] : null; }
export function compareVersions(a, b) {
  const x = parseVersion(a), y = parseVersion(b); if (!x || !y) return null;
  for (let i = 0; i < 3; i++) if (x[i] !== y[i]) return x[i] < y[i] ? -1 : 1;
  return 0;
}

/** Each app: its key (the start of its release tag, `<key>-v<version>`) and its name. They each have their own version and release. */
export const APPS = [
  { key: 'clive', name: 'Clive (phone and watch)', build: 'companion-android-latest' },
  { key: 'tasks', name: 'Clive Tasks', build: 'todo-latest' },
  { key: 'satellites', name: 'Clive Satellites', build: 'satellites-latest' },
  { key: 'admin', name: 'Clive Admin', build: 'admin-latest' },
];

/** The rolling test builds in GitHub's release list: `Clive Admin 0.133.0 (test build 880)` and the like, by app. */
export function testBuilds(releases) {
  const out = [];
  for (const { key, name, build } of APPS) {
    const r = (releases || []).find((x) => x.tag_name === build); if (!r) { out.push({ key, name, version: null, build: null }); continue; }
    const m = /(\d+\.\d+\.\d+).*?build (\d+)/i.exec(r.name || '');
    out.push({ key, name, version: m ? m[1] : (parseVersion(r.name) || []).join('.') || null, build: m ? m[2] : null });
  }
  return out;
}

/** The newest release of each app: the highest `<app>-v<x.y.z>` tag (or the old shared `apps-v<x.y.z>` from before the apps had their own), by app key. */
export function newestAppReleases(releases) {
  const best = {}, legacy = {};
  const keep = (into, key, v) => { if (!into[key] || compareVersions(v, into[key]) > 0) into[key] = v; };
  for (const r of releases || []) {
    const m = /^(clive|tasks|satellites|admin|apps)-v(\d+\.\d+\.\d+)$/.exec(r.tag_name || ''); if (!m) continue;
    if (m[1] === 'apps') for (const { key } of APPS) keep(legacy, key, m[2]); else keep(best, m[1], m[2]);
  }
  const out = {};
  for (const { key } of APPS) { const own = best[key] || null, old = legacy[key] || null; out[key] = own && old ? (compareVersions(own, old) >= 0 ? own : old) : own || old; }
  return out;
}

/** The newest release of the apps before they had their own versions: the highest `apps-v<x.y.z>` tag, or null. Kept for the old tag. */
export function newestAppsRelease(releases) {
  let best = null;
  for (const r of releases || []) {
    const m = /^apps-v(\d+\.\d+\.\d+)$/.exec(r.tag_name || ''); if (!m) continue;
    if (!best || compareVersions(m[1], best) > 0) best = m[1];
  }
  return best;
}

/** The site's version in two parts: "2.0.0-alpha.1.3" is the main version "2.0.0" and the stage "Alpha 1.3" (the stage lives in a pill, not after the number). A plain version has no stage. */
export function splitVersion(v) {
  const m = /^(\d+\.\d+\.\d+)-([a-z]+)\.(\d+(?:\.\d+)?)$/i.exec(v || '');
  return m ? { main: m[1], stage: `${m[2][0].toUpperCase()}${m[2].slice(1).toLowerCase()} ${m[3]}` } : { main: v || '', stage: '' };
}
/** The same as one line of text ("2.0.0 Alpha 1.3"), for the places that have no pill. */
export function prettyVersion(v) { const { main, stage } = splitVersion(v); return stage ? `${main} ${stage}` : main; }

/** Rows to show. This website has its own version (its own track, decided 2026-12-13): it is not compared with anything.
 *  The Home Assistant side (the integration and the release HACS offers) is compared with the newest release.
 *  Each app has its own version: its row shows its newest release, and is "behind" when its latest test build is older than that.
 *  If an app has no release found yet, its latest test build stands in. */
export function versionRows({ site, integration, release, builds, appReleases = {} }) {
  const rows = [
    { track: 'manager', name: 'This website', version: site, note: 'its own version, built from the repository', status: site ? 'same' : 'unknown' },
    ...[
      { track: 'ha', name: 'Clive in Home Assistant', version: integration, note: 'installed through the Marketplace' },
      { track: 'ha', name: 'Latest release on GitHub', version: release, note: 'what the Marketplace offers' },
    ].map((r) => { const c = compareVersions(r.version, release ?? integration); return { ...r, status: r.version == null || c == null ? 'unknown' : c === 0 ? 'same' : c < 0 ? 'behind' : 'ahead' }; }),
  ];
  for (const b of builds) {
    const rel = appReleases[b.key] || null, version = rel || b.version;
    const c = b.version && rel ? compareVersions(b.version, rel) : 0;
    rows.push({ track: 'apps', key: b.key, name: b.name, version, note: `${rel ? `${b.key}-v${rel}` : 'newest build'}${b.build ? `, build ${b.build}` : ''}`,
      status: version == null ? 'unknown' : c == null ? 'unknown' : c === 0 ? 'same' : c < 0 ? 'behind' : 'ahead', ref: true });
  }
  return rows;
}

/** The Home Assistant side's version, and each app's. `apps` is the phone app's (the one people's phones are measured against). */
export function trackVersions(rows) {
  return { ha: rows.find((r) => r.track === 'ha')?.version || null, apps: rows.find((r) => r.key === 'clive')?.version || null,
    byApp: Object.fromEntries(rows.filter((r) => r.key).map((r) => [r.key, r.version])) };
}

export function summary(rows) {
  const off = rows.filter((r) => r.status === 'behind' || r.status === 'ahead');
  const unknown = rows.filter((r) => r.status === 'unknown');
  const t = trackVersions(rows);
  if (!off.length && !unknown.length) return { tone: 'ok', text: `Home Assistant is on ${t.ha}; every app is on its newest version.` };
  const parts = [];
  if (off.length) parts.push(`${off.map((r) => `${r.name} is ${r.status === 'behind' ? 'behind' : 'ahead'} (${r.version})`).join('; ')}`);
  if (unknown.length) parts.push(`could not read: ${unknown.map((r) => r.name).join(', ')}`);
  return { tone: 'warn', text: `${parts.join('. ')}.` };
}

async function json(url, init) { const r = await fetch(url, init); if (!r.ok) throw new Error(String(r.status)); return r.json(); }

/** Reads every source (any that fails is simply unknown) and gives the rows. */
export async function readVersions(ctx) {
  const [site, integration, releases, latest, tracks] = await Promise.all([
    json('version.json', { cache: 'no-store' }).then((v) => v.version).catch(() => null),
    ctx.ha.call('manifest/get', { integration: 'church_drive' }).then((m) => m.version).catch(() => null),
    json(`https://api.github.com/repos/${REPO}/releases?per_page=100`).catch(() => null),
    json(`https://api.github.com/repos/${REPO}/releases/latest`).then((r) => r.tag_name).catch(() => null),
    ctx.ha.call('church_drive/tracks').catch(() => null),
  ]);
  // GitHub lists only the newest releases and the apps release often, so an app that has not shipped lately can fall off its list (Admin and the phone app showed
  // "–"). The house keeps its own newest-of-each (it reads more, and what shipped with it is a floor), so the higher of the two wins.
  const appReleases = newestAppReleases(releases);
  for (const { key } of APPS) {
    const house = tracks?.tracks?.[key]?.latest || null;
    if (house && (!appReleases[key] || compareVersions(house, appReleases[key]) > 0)) appReleases[key] = house;
  }
  return versionRows({ site, integration, release: parseVersion(latest) ? parseVersion(latest).join('.') : null, builds: testBuilds(releases), appReleases });
}

/** Who is on what: each person's Church Drive app installs (from the phones the house knows) against the newest apps version.
 *  [people] is the `church_drive/people` answer; [newest] the apps track's newest version; [min] the oldest the house still talks to
 *  (`apps.min` in the same answer), below which a phone is "tooold" (update needed). Behind first, then by person. */
export function peopleVersions(people, newest, min = null) {
  const rows = [];
  for (const p of people?.people || []) {
    for (const ph of p.phones || []) {
      if (!ph.own_app) continue;
      const c = compareVersions(ph.version, newest);
      rows.push({ person: p.first || p.name, phone: ph.name, model: ph.model || '', version: parseVersion(ph.version) ? parseVersion(ph.version).join('.') : null, seen: ph.seen || null,
        status: !parseVersion(ph.version) ? 'unknown' : min && compareVersions(ph.version, min) < 0 ? 'tooold' : c == null ? 'unknown' : c === 0 ? 'same' : c < 0 ? 'behind' : 'ahead' });
    }
  }
  const order = { tooold: 0, behind: 1, unknown: 2, ahead: 3, same: 4 };
  return rows.sort((a, b) => order[a.status] - order[b.status] || a.person.localeCompare(b.person) || a.phone.localeCompare(b.phone));
}
export async function readPeopleVersions(ctx, newest) { const r = await ctx.ha.call('church_drive/people'); return peopleVersions(r, newest || r?.apps?.newest || null, r?.apps?.min || null); }
