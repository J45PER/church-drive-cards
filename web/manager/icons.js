// The Clive house icon set (the `cd:` icons the apps and dashboards use), drawn on a 200 unit grid. The site reads the same file Home Assistant serves
// (copied into /clive/ when the site is published); the icons arrive after the first paint, so each icon is a placeholder until then.

let set = null, pending = null;
const metaOf = (j) => ({ namespaces: j.namespaces || {}, pending: j.pending || [], groups: j.groups || [], aliases: j.aliases || {}, sheet: j.sheet || {}, names: j.names || {}, extra: j.extra || {}, notes: j.notes || {}, overrides: j.overrides || {}, count: j.count || Object.keys(j.icons || {}).length });
const waiting = new Set();

/** Loads the icon set once; resolves with true when it is available. */
export function loadIcons(fallbackBase = '') {
  if (set) return Promise.resolve(true);
  pending ||= (async () => {
    for (const url of ['clive/icons.json', fallbackBase && `${fallbackBase}/church_drive/clive/icons.json`].filter(Boolean)) {
      try { const r = await fetch(url, { cache: 'no-cache' }); if (r.ok) { const j = await r.json(); set = j.icons || {}; meta = metaOf(j); break; } } catch { /* try the next place */ }
    }
    const ok = !!set; set ||= {};
    const run = [...waiting]; waiting.clear(); run.forEach((fn) => fn());
    return ok;
  })();
  return pending;
}

/** Takes the icon file as the house serves it (the shipped icons with any replaced in the Manager laid over): [j] is its parsed text. Everything drawn afterwards uses it. */
export function adoptIcons(j) {
  if (!j || !j.icons) return false;
  set = j.icons; meta = metaOf(j);
  return true;
}

/** Reads the house's own copy over the websocket and adopts it (the site's copy is only what was last published); false when the house is older and has no such command. */
export async function refreshFromHouse(ha) {
  try { return adoptIcons(await ha.call('church_drive/clive/icons')); } catch { return false; }
}

/** The icon [name] (like `cd:home`) as an inline SVG that takes the text colour, or an empty box of the same size until the set has loaded. */
export function icon(name, size = 24) {
  const p = set?.[name]?.p;
  return `<svg class="ico" data-icon="${name}" width="${size}" height="${size}" viewBox="0 0 200 200" fill="currentColor" aria-hidden="true">${p || ''}</svg>`;
}

/** Fills in the icons of [root] that were drawn before the set arrived. */
export function fillIcons(root) {
  if (!set) { waiting.add(() => fillIcons(root)); return; }
  root.querySelectorAll('svg.ico').forEach((svg) => { if (!svg.firstChild) svg.innerHTML = set[svg.dataset.icon]?.p || ''; });
}

/** The whole set as the file has it: {icons, namespaces, pending, count} (empty until loaded). */
let meta = {};
export function iconLibrary() { return { icons: set || {}, ...meta }; }

/** Every icon name in the set (once it has loaded), sorted. */
export function iconNames() { return set ? Object.keys(set).filter((k) => k.startsWith('cd:')).sort() : []; }
