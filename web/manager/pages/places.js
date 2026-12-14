// The five places of the Manager (2.0.0 Alpha 1) and the pages in each, as the side menu and the search list them: Home, Look, Clive, House and Review.
// Each page is a hash the site already knows (design/look, clive/chats, manager/People, changes), so a page keeps its address wherever the menu puts it.
// Anything not listed here is hidden from the menu (the old Home tiles, the Home page slots).
export const PLACES = [
  { id: 'home', label: 'Home', icon: 'cd:home', blurb: 'What needs you today', pages: [] },
  { id: 'look', label: 'Look', icon: 'cd:palette', blurb: 'How the apps look', pages: [
    { label: 'Colours', hash: 'design/look', words: 'palette cards tones' }, { label: 'Icons', hash: 'design/icons', words: 'icon library' },
    { label: 'Brand icons', hash: 'design/brand', words: 'phu custom assign entity' },
    { label: 'Layouts', hash: 'design/layout', words: 'order tiles dashboard' }, { label: 'Reference', hash: 'reference', words: 'style guide' }] },
  { id: 'clive', label: 'Clive', icon: 'cd:mic', blurb: 'Your assistant', pages: [
    { label: 'Chats', hash: 'clive/chats', words: 'conversations bad good' }, { label: 'Activity log', hash: 'clive/activity', words: 'history' },
    { label: 'His devices', hash: 'clive/devices', words: 'satellites phones watch' }, { label: 'Animations', hash: 'clive/animations' },
    { label: 'Snap to Shop', hash: 'clive/snap', words: 'shopping' }, { label: 'Shopping aisles', hash: 'clive/aisles' }] },
  { id: 'house', label: 'House', icon: 'cd:locations', blurb: 'People, places and how it behaves', pages: [
    { label: 'People', hash: 'manager/People', words: 'who is home' }, { label: 'Notifications', hash: 'manager/Notifications', words: 'alerts' },
    { label: 'Approvals', hash: 'manager/Approvals', words: 'away admin' }, { label: 'Camera links', hash: 'manager/Camera links', words: 'cameras' },
    { label: 'Alarm lights', hash: 'manager/Alarm lights' }, { label: 'Locations', hash: 'manager/Locations', words: 'places zones' },
    { label: 'Devices', hash: 'manager/Devices', words: 'tv speakers access' }, { label: 'Watch', hash: 'manager/Watch' },
    { label: 'To-dos', hash: 'manager/To-do settings', words: 'tasks automatic' }, { label: 'Heating', hash: 'manager/Heating', words: 'thermostat' },
    { label: 'Device health', hash: 'health', words: 'battery filter offline responding devices' }, { label: 'Rules and entities', hash: 'manager/Rules and entities', words: 'icons device health apps follow' }] },
  { id: 'review', label: 'Review', icon: 'cd:checklist', blurb: 'Check a change before it goes live', pages: [
    { label: 'Edits and history', hash: 'changes', words: 'approve restore' }, { label: 'Modules and impact', hash: 'modules', words: 'parts independent app update' }, { label: 'Versions', hash: 'versions', words: 'releases apps phones' }] },
];

const enc = (hash) => hash.split('/').map((p, i) => (i ? encodeURIComponent(p) : p)).join('/');
/** The address of a page ('' for Home). */
export const hashOf = (place, page) => (page ? enc(page.hash) : place.id === 'home' ? '' : enc(place.pages[0]?.hash || ''));

/** Which place and page the address is on: the exact page when there is one, else the place by the page's first part (design, clive, manager). */
export function placeOf(hash) {
  const h = decodeURIComponent(String(hash || '').replace(/^#/, ''));
  if (!h) return { place: PLACES[0], page: null };
  for (const place of PLACES) for (const page of place.pages) if (page.hash === h) return { place, page };
  const head = h.split('/')[0];
  for (const place of PLACES) { const page = place.pages.find((p) => p.hash.split('/')[0] === head); if (page) return { place, page: head === 'manager' ? null : page }; }
  return { place: PLACES[0], page: null };
}

/** Pages and places matching [query], places first, at most [max]. Matches the name, the place and a few words each page is also known by. */
export function searchPages(query, max = 8) {
  const q = String(query || '').trim().toLowerCase();
  if (!q) return [];
  const all = PLACES.flatMap((pl) => [{ place: pl, page: null, label: pl.label, where: 'Place', words: pl.blurb }, ...pl.pages.map((pg) => ({ place: pl, page: pg, label: pg.label, where: pl.label, words: pg.words || '' }))]);
  const score = (r) => (r.label.toLowerCase().startsWith(q) ? 0 : r.label.toLowerCase().includes(q) ? 1 : r.where.toLowerCase().includes(q) || r.words.toLowerCase().includes(q) ? 2 : 9);
  return all.map((r) => [score(r), r]).filter(([s]) => s < 9).sort((a, b) => a[0] - b[0]).slice(0, max).map(([, r]) => r);
}
