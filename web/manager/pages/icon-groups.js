// Grouping for the icon pages: the brand pack by the brand each icon starts with, and the "still to draw" icons matched to the brand pack.
// Pure, so it can be tested without a page.

/** The brand an icon name starts with: `phu:hue-classic-bulb` is "hue", `phu:sonos_play1` is "sonos". */
export const brandOf = (name) => String(name || '').replace(/^phu:/, '').split(/[-_]/)[0].toLowerCase() || 'other';

const words = (s) => String(s).split(/[-_ ]+/).filter(Boolean);

/** The brand names grouped, biggest first; a brand with fewer than [min] icons joins "Other". Gives [{ key, label, names }]. */
export function groupNames(names, min = 3) {
  const by = new Map();
  for (const n of names || []) { const k = brandOf(n); if (!by.has(k)) by.set(k, []); by.get(k).push(n); }
  const out = [], other = [];
  for (const [key, list] of by) (list.length >= min ? out.push({ key, label: key.charAt(0).toUpperCase() + key.slice(1), names: list }) : other.push(...list));
  out.sort((a, b) => a.key.localeCompare(b.key));
  if (other.length) out.push({ key: 'other', label: 'Other', names: other.sort() });
  return out;
}

const NOISE = new Set(['off', 'alt', 'v2', 'v3', 'group', 'hung']);
/** The brand icon that matches a "still to draw" code such as `hue:classic_bulb`, or null: a name with all the same words, in any order, with the fewest extra words (the "off", "alt" and "group" variants come last). The page shows the drawing next to it so a wrong match is easy to see. */
export function brandMatch(code, names) {
  const [ns, tail] = String(code).split(':');
  if (!tail) return null;
  const want = words(tail);
  let best = null, bestScore = Infinity;
  for (const n of names || []) {
    const w = words(n.replace(/^phu:/, ''));
    if (!want.every((x) => w.includes(x))) continue;
    const extra = w.filter((x) => !want.includes(x)), score = extra.length + extra.filter((x) => NOISE.has(x)).length * 2 - (w[0] === ns ? 2 : 0);
    if (extra.filter((x) => !NOISE.has(x)).length > 2) continue;
    if (score < bestScore || (score === bestScore && n < best)) { best = n; bestScore = score; }
  }
  return best;
}

/** How many of [pending] codes have a brand icon. */
export const matchCount = (pending, names) => (pending || []).filter((c) => brandMatch(c, names)).length;
