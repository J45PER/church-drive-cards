// When an app needs a new version (docs/VERSIONING.md, docs/DATA-DRIVEN-APPS.md phase 5), as a pure function so it can be tested.
//
// An app is released for a change in the app: new screens or behaviour. A change that is only data (the design files, the rules, the entities, the integration)
// is a Home Assistant release and the apps need no update, because they read that data from Home Assistant and keep a built-in copy as the fallback.
//
//   - A change in an app's own folder is a change in that app. A change in a shared Kotlin file (core, link, cd-ui-kit) is a change in the apps that use the declarations
//     that changed (tools/app-usage.mjs); a change in the build files, or in a shared file that is not Kotlin (a drawable, an asset), is a change in all four.
//   - Tests, notes, the apps' own version files and the generated built-in copies of the served data (core/src/main/assets/clive-*.json) are not changes in an app.
//   - A changed app must have a new version; an app whose version is new must have a change.
import { changedDeclarations, usedNames, SHARED_SOURCES } from './app-usage.mjs';

export const APPS = {
  clive: ['companion/android/app/', 'companion/android/wear/'],
  tasks: ['companion/android/todo/'],
  satellites: ['companion/android/satellites/'],
  admin: ['companion/android/admin/'],
};
const SHARED = ['companion/android/core/', 'companion/android/link/', 'companion/android/cd-ui-kit/', 'companion/android/gradle/', 'companion/android/build.gradle.kts', 'companion/android/settings.gradle.kts', 'companion/android/gradle.properties', 'companion/android/gradlew', 'companion/android/gradlew.bat'];

const ignored = (f) =>
  /\/src\/(test|androidTest)\//.test(f) || /\.md$/.test(f) || /version\.properties$/.test(f) || /^companion\/android\/core\/src\/main\/assets\/clive-[a-z-]+\.json$/.test(f) ||
  f.startsWith('companion/android/reference/') || f.startsWith('companion/android/branding/');
const under = (f, prefixes) => prefixes.some((p) => f === p || f.startsWith(p));

const isKotlinMain = (f) => /\.kt$/.test(f) && /\/src\/main\//.test(f);
const sharedKotlin = (f) => isKotlinMain(f) && SHARED_SOURCES.some((p) => f.startsWith(p));

/**
 * Which apps have a change in them, from the files a pull request changed. `tree` (optional) lets a shared Kotlin file be looked at: `{ before(path), after(path), kotlin }` where
 * before/after give the file's text on each side (undefined if it did not exist) and `kotlin` is {path: text} of every Kotlin file now. Without it, any shared change is every app's.
 */
export function changedApps(files, tree = null) {
  const real = files.filter((f) => f.startsWith('companion/android/') && !ignored(f));
  const apps = new Set(Object.keys(APPS).filter((app) => real.some((f) => under(f, APPS[app]))));
  const shared = real.filter((f) => under(f, SHARED));
  if (!shared.length) return [...apps];
  const everyApp = () => Object.keys(APPS);
  if (!tree || shared.some((f) => !sharedKotlin(f))) return everyApp();
  let used = null;
  for (const f of shared) {
    const { names, whole } = changedDeclarations(tree.before(f), tree.after(f));
    if (!names.size && !whole) continue;
    used ||= usedNames(tree.kotlin);
    for (const [app, set] of Object.entries(used)) if ([...names].some((n) => set.has(n))) apps.add(app);
    // a changed file that declares nothing anything uses can still matter to nobody: that is the point, so there is no fallback here
  }
  return Object.keys(APPS).filter((a) => apps.has(a));
}

/** The problems with a pull request's versions: `bumped` is the apps whose version differs from the base's. Empty when it is right. */
export function releaseProblems(files, bumped, tree = null) {
  const changed = new Set(changedApps(files, tree));
  const out = [];
  for (const app of Object.keys(APPS)) {
    if (changed.has(app) && !bumped.includes(app)) out.push(`The ${app} app changed but its version did not: run node tools/versions.mjs set ${app} <x.y.z> (or set apps, for the shared code).`);
    if (!changed.has(app) && bumped.includes(app)) out.push(`The ${app} app's version changed but nothing in the app did. A change that is only data (design/clive, the rules, the entities, the integration) is a Home Assistant release and the apps need no update.`);
  }
  return out;
}

/** The Manager website bumps its Alpha number with every change to the site (decided 2026-12-14): a change under web/manager/ (not its version file, not notes) needs a new version.json. */
export function siteProblems(files, bumped) {
  const changed = files.some((f) => f.startsWith('web/manager/') && f !== 'web/manager/version.json' && !/\.md$/.test(f));
  return changed && !bumped ? ['The Manager website changed but its version did not: run node tools/versions.mjs set manager <x.y.z-alpha.a.b> (raise the number after "alpha.1." by one).'] : [];
}
