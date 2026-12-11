// The Versions card on the site's Home page: this website's version, the Church Drive integration installed in Home Assistant, the newest release,
// and the newest test build of each app, so any difference between them shows at once. (What each phone has installed is not known here: Google Play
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

/** The rolling test builds in GitHub's release list: `Clive Admin 0.133.0 (test build 880)` and the like, by app. */
export function testBuilds(releases) {
  const apps = { 'companion-android-latest': 'Phone and watch app', 'todo-latest': 'To-Do app', 'satellites-latest': 'Satellites app', 'admin-latest': 'Clive Admin app' };
  const out = [];
  for (const [tag, name] of Object.entries(apps)) {
    const r = (releases || []).find((x) => x.tag_name === tag); if (!r) { out.push({ name, version: null, build: null }); continue; }
    const m = /(\d+\.\d+\.\d+).*?build (\d+)/i.exec(r.name || '');
    out.push({ name, version: m ? m[1] : (parseVersion(r.name) || []).join('.') || null, build: m ? m[2] : null });
  }
  return out;
}

/** The newest apps release: the highest `apps-v<x.y.z>` tag in GitHub's release list (the apps have their own version, separate from Home Assistant's), or null. */
export function newestAppsRelease(releases) {
  let best = null;
  for (const r of releases || []) {
    const m = /^apps-v(\d+\.\d+\.\d+)$/.exec(r.tag_name || ''); if (!m) continue;
    if (!best || compareVersions(m[1], best) > 0) best = m[1];
  }
  return best;
}

/** Rows to show. There are two tracks with their own numbers: the Home Assistant track (this website, the integration, the release HACS offers) is
 *  checked against the website's version, and the apps track (every app's newest build, and each phone) against the newest apps release.
 *  If no apps release is found yet, the highest app build stands in. */
export function versionRows({ site, integration, release, builds, appsRelease = null }) {
  const appsRef = appsRelease || builds.map((b) => b.version).filter(parseVersion).sort((x, y) => compareVersions(y, x))[0] || null;
  const rows = [
    { track: 'ha', name: 'This website', version: site, note: 'built from the repository' },
    { track: 'ha', name: 'Church Drive in Home Assistant', version: integration, note: 'installed through HACS' },
    { track: 'ha', name: 'Latest release on GitHub', version: release, note: 'what HACS offers' },
    { track: 'apps', name: 'Newest apps release', version: appsRef, note: appsRelease ? 'apps-v' + appsRelease : 'newest build', ref: true },
    ...builds.map((b) => ({ track: 'apps', name: b.name, version: b.version, note: b.build ? `latest test build ${b.build}` : 'no test build found' })),
  ];
  return rows.map((r) => {
    const c = compareVersions(r.version, r.track === 'apps' ? appsRef : site);
    return { ...r, status: r.version == null ? 'unknown' : c == null ? 'unknown' : c === 0 ? 'same' : c < 0 ? 'behind' : 'ahead' };
  });
}

/** The version each track is measured against. */
export function trackVersions(rows) {
  return { ha: rows.find((r) => r.track === 'ha')?.version || null, apps: rows.find((r) => r.ref)?.version || null };
}

export function summary(rows) {
  const off = rows.filter((r) => r.status === 'behind' || r.status === 'ahead');
  const unknown = rows.filter((r) => r.status === 'unknown');
  const t = trackVersions(rows);
  if (!off.length && !unknown.length) return { tone: 'ok', text: `Home Assistant side is on ${t.ha}, the apps on ${t.apps}.` };
  const parts = [];
  if (off.length) parts.push(`${off.map((r) => `${r.name} is ${r.status === 'behind' ? 'behind' : 'ahead'} (${r.version})`).join('; ')}`);
  if (unknown.length) parts.push(`could not read: ${unknown.map((r) => r.name).join(', ')}`);
  return { tone: 'warn', text: `${parts.join('. ')}.` };
}

async function json(url, init) { const r = await fetch(url, init); if (!r.ok) throw new Error(String(r.status)); return r.json(); }

/** Reads every source (any that fails is simply unknown) and gives the rows. */
export async function readVersions(ctx) {
  const [site, integration, releases, latest] = await Promise.all([
    json('version.json', { cache: 'no-store' }).then((v) => v.version).catch(() => null),
    ctx.ha.call('manifest/get', { integration: 'church_drive' }).then((m) => m.version).catch(() => null),
    json(`https://api.github.com/repos/${REPO}/releases?per_page=30`).catch(() => null),
    json(`https://api.github.com/repos/${REPO}/releases/latest`).then((r) => r.tag_name).catch(() => null),
  ]);
  return versionRows({ site, integration, release: parseVersion(latest) ? parseVersion(latest).join('.') : null, builds: testBuilds(releases), appsRelease: newestAppsRelease(releases) });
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
