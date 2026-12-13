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
  out.sort((a, b) => b.names.length - a.names.length || a.key.localeCompare(b.key));
  if (other.length) out.push({ key: 'other', label: 'Other', names: other.sort() });
  return out;
}

/** The brand icon that matches a "still to draw" code such as `hue:classic_bulb`, or null: the same words in the same order, with or without the brand in front. */
export function brandMatch(code, names) {
  const [ns, tail] = String(code).split(':');
  if (!tail) return null;
  const want = words(tail).join('-'), full = words(`${ns} ${tail}`).join('-');
  const list = names || [];
  const bare = (n) => words(n.replace(/^phu:/, '')).join('-');
  return list.find((n) => bare(n) === full) || list.find((n) => bare(n) === want) || list.find((n) => bare(n).endsWith(`-${want}`) && bare(n).startsWith(`${words(ns)[0]}`)) || null;
}

/** How many of [pending] codes have a brand icon. */
export const matchCount = (pending, names) => (pending || []).filter((c) => brandMatch(c, names)).length;
