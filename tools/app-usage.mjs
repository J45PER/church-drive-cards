// Which shared Kotlin files (core, link, cd-ui-kit) each Android app really uses, so a change in the shared code only bumps the apps that use the changed file
// (docs/VERSIONING.md). Pure: it takes the files' text, so it can be tested.
//
// How: a shared file is cut into its top-level declarations (classes, objects, functions, properties). An app uses a declaration when its own code, or a declaration it
// already uses, mentions its name; that is followed until nothing new is found. A change in the shared code is then a change in an app only when a declaration that
// changed (compared with the base) is one the app uses. It goes by names, so it can only over-count (an unrelated word that happens to match a name counts as use),
// never miss something an app calls by name. Anything it cannot read (a private helper changing, a file with no readable declaration) counts as the whole file changed.

export const APP_SOURCES = {
  clive: ['companion/android/app/src/main/', 'companion/android/wear/src/main/'],
  tasks: ['companion/android/todo/src/main/'],
  satellites: ['companion/android/satellites/src/main/'],
  admin: ['companion/android/admin/src/main/'],
};
export const SHARED_SOURCES = ['companion/android/core/src/main/', 'companion/android/link/src/main/', 'companion/android/cd-ui-kit/src/main/'];


const DECL_LINE = /^(?:@\w+(?:\([^)]*\))?[ \t]+)*((?:(?:public|internal|private|protected|data|sealed|enum|abstract|open|annotation|inline|value|const|suspend|tailrec|operator|infix|expect|actual|fun|lateinit|override|external)[ \t]+)*)(?:class|object|interface|typealias|fun|val|var)[ \t]+(?:<[^>]*>[ \t]*)?(?:[\w.<>?,* ]+\.)?(\w+)/;
const LEADER = /^(?:\s*$|\/\*|\s\*|\*\/|\/\/|@\w+(?:\([^)]*\))?\s*$)/;
const squash = (t) => t.replace(/\s+/g, ' ').trim();
export const identifiers = (text) => new Set(text.match(/[A-Za-z_][A-Za-z0-9_]*/g) || []);

/** A Kotlin file as its top-level declarations: {blocks: Map(name -> text), hidden: text of the private ones, preamble: anything before the first one besides package and imports}. */
export function parseKotlin(text) {
  const lines = text.split('\n');
  const decls = [];
  lines.forEach((l, i) => { const m = DECL_LINE.exec(l); if (m) decls.push({ i, name: m[2], priv: /\bprivate\b/.test(m[1]) }); });
  const blocks = new Map();
  let hidden = '';
  const starts = decls.map((d, k) => { let a = d.i; const floor = k ? decls[k - 1].i : -1; while (a - 1 > floor && LEADER.test(lines[a - 1])) a--; return a; });
  decls.forEach((d, k) => {
    const chunk = lines.slice(starts[k], k + 1 < decls.length ? starts[k + 1] : lines.length).join('\n');
    if (d.priv) hidden += '\n' + chunk;
    else blocks.set(d.name, (blocks.get(d.name) || '') + '\n' + chunk);
  });
  const pre = lines.slice(0, decls.length ? starts[0] : lines.length).filter((l) => l.trim() && !/^(package|import)\s/.test(l) && !LEADER.test(l)).join('\n');
  return { blocks, hidden: squash(hidden), preamble: squash(pre), declared: decls.length };
}

/** The top-level names a Kotlin file declares (private ones are only used inside the file, so they are left out). */
export const declaredNames = (text) => new Set(parseKotlin(text).blocks.keys());

/**
 * The declarations that changed between two versions of a shared file (undefined = the file did not exist). `whole` is true when the change cannot be pinned to named
 * declarations (a private helper, a file with no declarations, a new or deleted file): then every name the file has counts as changed.
 */
export function changedDeclarations(before, after) {
  const a = before === undefined ? null : parseKotlin(before);
  const b = after === undefined ? null : parseKotlin(after);
  const all = new Set([...(a ? a.blocks.keys() : []), ...(b ? b.blocks.keys() : [])]);
  if (!a || !b || a.declared === 0 || b.declared === 0 || a.hidden !== b.hidden || a.preamble !== b.preamble) {
    if (a && b && squash(before) === squash(after)) return { names: new Set(), whole: false };
    return { names: all, whole: true };
  }
  const names = new Set();
  for (const n of all) if (squash(a.blocks.get(n) || '') !== squash(b.blocks.get(n) || '')) names.add(n);
  return { names, whole: false };
}

/** `files` is {path: text} of every Kotlin file under the app and shared source roots. Returns {app: Set of the shared declaration names that app uses}. */
export function usedNames(files) {
  const paths = Object.keys(files);
  const shared = paths.filter((p) => SHARED_SOURCES.some((s) => p.startsWith(s)));
  const parsed = shared.map((p) => {
    const k = parseKotlin(files[p]);
    return { p, k, tokens: new Map([...k.blocks].map(([n, t]) => [n, identifiers(t)])), hidden: identifiers(k.hidden), all: k.declared === 0 ? identifiers(files[p]) : null };
  });
  const out = {};
  for (const [app, roots] of Object.entries(APP_SOURCES)) {
    const seen = new Set();
    for (const p of paths) if (roots.some((r) => p.startsWith(r))) for (const t of identifiers(files[p])) seen.add(t);
    const used = new Set();
    const hiddenDone = new Set();
    const add = (set) => { for (const t of set) seen.add(t); };
    for (const f of parsed) if (f.all) { add(f.all); } // a file with no readable declaration: all its words count as used by every app
    let grew = true;
    while (grew) {
      grew = false;
      for (const f of parsed) {
        for (const [name, toks] of f.tokens) {
          const key = f.p + '#' + name;
          if (used.has(key) || !seen.has(name)) continue;
          used.add(key);
          add(toks);
          if (!hiddenDone.has(f.p)) { hiddenDone.add(f.p); add(f.hidden); }
          grew = true;
        }
      }
    }
    out[app] = new Set([...used].map((k) => k.slice(k.indexOf('#') + 1)));
  }
  return out;
}
