// Which Android apps changed between two commits, by the rule in tools/release-rules.mjs, using git to read the files.
//   node tools/changed-apps.mjs <from> [<to>]            prints the apps, one per line (to defaults to HEAD)
//   node tools/changed-apps.mjs --all [--github]         every app (a first build, or the workflow itself changed)
//   node tools/changed-apps.mjs <from> [<to>] --github   also writes main=, todo=, sat=, adm= lines to $GITHUB_OUTPUT (what the release workflow reads)
import { execSync } from 'node:child_process';
import { appendFileSync } from 'node:fs';
import { changedApps, APPS } from './release-rules.mjs';

const git = (cmd) => execSync(cmd, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'], maxBuffer: 256 * 1024 * 1024 });

/** The files that changed from `from` to `to` (both git revisions), and the tree that lets the rule read them: the Kotlin files before and after. */
export function changesBetween(from, to = 'HEAD') {
  const listed = (rev) => git(`git ls-tree -r --name-only ${rev} companion/android`).split('\n').filter((f) => /\.kt$/.test(f));
  const show = (rev) => (path) => { try { return git(`git show ${rev}:${JSON.stringify(path)}`); } catch { return undefined; } };
  const files = git(`git diff --name-only ${from} ${to}`).split('\n').filter(Boolean);
  const after = show(to);
  const kotlin = {};
  for (const f of listed(to)) kotlin[f] = after(f) ?? '';
  return { files, tree: { before: show(from), after, kotlin } };
}

/** The apps changed from `from` to `to`. `from` null means everything counts as changed (a first build). */
export function appsChangedBetween(from, to = 'HEAD') {
  if (!from) return Object.keys(APPS);
  const { files, tree } = changesBetween(from, to);
  return changedApps(files, tree);
}

if (import.meta.url === `file://${process.argv[1]}`) {
  const args = process.argv.slice(2).filter((a) => !a.startsWith('--'));
  const apps = process.argv.includes('--all') ? Object.keys(APPS) : appsChangedBetween(args[0] || null, args[1] || 'HEAD');
  console.log(apps.join('\n'));
  if (process.argv.includes('--github') && process.env.GITHUB_OUTPUT) {
    const flag = { main: 'clive', todo: 'tasks', sat: 'satellites', adm: 'admin' };
    appendFileSync(process.env.GITHUB_OUTPUT, Object.entries(flag).map(([k, app]) => `${k}=${apps.includes(app)}`).join('\n') + '\n');
  }
}
