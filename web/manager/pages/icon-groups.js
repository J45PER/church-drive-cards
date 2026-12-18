// Grouping for the icon pages: the brand pack by the brand each icon starts with, and the "still to draw" icons matched to the brand pack.
// Pure, so it can be tested without a page.

/** The brand an icon name starts with: `phu:hue-classic-bulb` is "hue", `phu:sonos_play1` is "sonos". */
export const brandOf = (name) => String(name || '').replace(/^phu:/, '').split(/[-_]/)[0].toLowerCase() || 'other';

const words = (s) => String(s).split(/[-_ ]+/).filter(Boolean);

/** A group's key from its name: "Smart plugs" is "smart-plugs". */
export const groupKey = (label) => String(label || '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '') || 'other';
const cap = (k) => k.charAt(0).toUpperCase() + k.slice(1);

/** The brand names grouped, biggest first; a brand with fewer than [min] icons joins "Other". [assign] is how the Manager has moved icons (`{name: group}`): an icon sits in the group
 *  it was moved to, a group someone made, and a brand that had its own group, stays however few icons are left in it, and a group with none is simply not there. Gives [{ key, label, names }]. */
export function groupNames(names, min = 3, assign = {}) {
  const by = new Map(), labels = new Map(), made = new Set(), natural = new Map();
  for (const n of names || []) natural.set(brandOf(n), (natural.get(brandOf(n)) || 0) + 1); // a brand big enough to have its own group keeps it until the last icon has been moved out
  for (const n of names || []) {
    const a = assign[n], k = a ? groupKey(a) : brandOf(n);
    if (!by.has(k)) by.set(k, []);
    by.get(k).push(n);
    if (a && k !== 'other') { made.add(k); if (!labels.has(k)) labels.set(k, String(a).trim()); }
  }
  const out = [], other = [];
  for (const [key, list] of by) (key !== 'other' && (list.length >= min || made.has(key) || (natural.get(key) || 0) >= min) ? out.push({ key, label: labels.get(key) || cap(key), names: list }) : other.push(...list));
  out.sort((a, b) => a.label.localeCompare(b.label));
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
