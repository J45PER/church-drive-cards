// The Home page (Manager 2.0.0 Alpha 1): a mark and version for each part, then the Clive Admin app's own Home cards (entities, updates and backups, Clive's chats, security,
// who's home, edits, devices, satellites and panels, key details) and the way into each place. The cards are neutral; only rings, figures and icons wear a status colour. `homeFacts` is the old status-tile text, kept for the Home page slots setting (hidden for now).
import { esc, ic } from '../ui.js';
import { PLACES, hashOf } from './places.js';
import { logo } from '../logos.js';
import { fillIcons } from '../icons.js';
import { describe } from './changes.js';
import { deviceHealthCard, systemCard, chatsCard, securityCard, peopleCard, editsCard, cliveDevicesCard } from './home-cards.js';
import { splitVersion, readVersions, trackVersions } from './versions.js';
import { ago, deviceHealthList } from './logic.js';
import { houseRegistry, setDeviceRules } from './health.js';
import { SLOT_CATALOG } from './home-slots.js';

const LABEL = Object.fromEntries(SLOT_CATALOG.map((c) => [c.id, c.label]));

/** What the status tiles say, from the house's own sensors (a tile with nothing to say reads "Data not available"). */
export function homeFacts(states, versions, extra = {}) {
  const num = (id) => { const n = Number(states[id]?.state); return Number.isFinite(n) ? n : null; };
  const out = {};
  const edits = num('sensor.church_drive_proposals');
  if (edits != null) out.edits = { title: edits ? `${edits} waiting` : 'None waiting', tone: '', badge: edits };
  if (versions) out.versions = { title: versions.rows.length ? `${trackVersions(versions.rows).ha || '–'} · Clive ${trackVersions(versions.rows).apps || '–'}` : '–', tone: versions.tone === 'ok' ? 'ok' : 'warn' };
  if (extra.behind != null) out.behind = { title: extra.behind ? String(extra.behind) : 'None', tone: extra.behind ? 'warn' : 'ok' };
  if (extra.lastAt) out.lastact = { title: ago(extra.lastAt), tone: '' };
  if (extra.devices) { const sats = extra.devices.satellites || [], down = sats.filter((d) => !d.answering), busy = sats.filter((d) => d.answering && d.state !== 'Waiting');
    out.clive = down.length ? { title: `${down.length} not answering`, tone: 'warn' } : busy.length ? { title: `${busy[0].name}: ${busy[0].state}`, tone: '' } : sats.length ? { title: 'Idle everywhere', tone: 'ok' } : null;
    if (!out.clive) delete out.clive; }
  if (extra.chats) out.chats = extra.chats.available === false ? { title: 'Not recording', tone: 'warn' } : { title: extra.chats.counts?.unmarked ? `${extra.chats.counts.unmarked} to review` : 'All reviewed', tone: extra.chats.counts?.unmarked ? '' : 'ok' };
  return out;
}



const vrow = (kind, name, version, tag, tone, sub = '') => `<div class="vrow${kind ? '' : ' plain'}">${kind ? logo(kind) : ''}<span class="vname"><b>${esc(name)}</b>${sub ? `<small>${esc(sub)}</small>` : ''}</span><code>${esc(version || '–')}</code>${tag ? `<span class="vtag t-${tone}">${esc(tag)}</span>` : ''}</div>`;
const vbox = (title, ...rows) => `<article class="hcard flat vbox"><h3>${title}</h3>${rows.join('')}</article>`;

/** The three version boxes: the apps (each on its own number), the website and Home Assistant, and Clive (Beta, with a version of his own). [rows] come from readVersions, [clive] from `church_drive/tracks`, [facts] is what the house says about him. */
export function versionBoxes(rows, clive, facts = {}) {
  const app = (key, kind, name) => { const r = (rows || []).find((x) => x.key === key); return vrow(kind, name, r?.version, r ? (r.status === 'behind' ? 'Behind' : r.status === 'unknown' ? '' : 'Newest') : '', r?.status === 'behind' ? 'warn' : 'ok'); };
  const ha = (rows || []).find((x) => x.track === 'ha' && /Home Assistant/.test(x.name)), site = (rows || []).find((x) => x.track === 'manager');
  const apps = (rows || []).filter((x) => x.track === 'apps'), behind = apps.filter((x) => x.status === 'behind').length;
  const haOk = !ha || ha.status === 'same' || ha.status === 'unknown';
  return [vbox('Apps', app('clive', 'phone', 'Clive phone'), app('tasks', 'tasks', 'Tasks'), app('satellites', 'satellites', 'Satellites'), app('admin', 'admin', 'Admin')),
    vbox('Site and Home Assistant', vrow('manager', 'Manager site', site ? splitVersion(site.version).main : '', site ? splitVersion(site.version).stage : '', 'info'), vrow('ha', 'Home Assistant', ha?.version, ha ? 'Installed' : '', 'ok')),
    vbox('Clive', vrow('clive', 'Clive', clive?.version, clive?.version ? (clive.stage || 'beta').replace(/^./, (c) => c.toUpperCase()) : '', 'beta'), facts.wake ? vrow('', 'Wake word', facts.wake, '', '') : '', facts.devices != null ? vrow('', 'Devices answering', facts.devices, '', '') : '')].join('');
}

const ring = (r) => `<span class="ring lv-${r.level}"><svg viewBox="0 0 64 64" width="64" height="64" aria-hidden="true"><circle cx="32" cy="32" r="29.65" fill="none" stroke-width="4.7" class="rt"/><circle cx="32" cy="32" r="29.65" fill="none" stroke-width="4.7" stroke-linecap="round" class="rf" stroke-dasharray="${(186.3 * Math.max(0, Math.min(1, r.fraction ?? 1))).toFixed(1)} 186.3" transform="rotate(-90 32 32)"/></svg><span class="rc">${ic(r.icon, 28)}</span></span>`;
const stat = (s) => `<span class="stat"><b>${s.n}</b><i>${esc(s.label)}</i></span>`;
const hrow = (r) => `<div class="hr${r.color ? ' lv-tint' : r.level && r.level !== 'neutral' ? ` lv-${r.level}` : ''}"${r.color ? ` style="--rc:${r.color};--dl:62%"` : ''}><span class="hi">${ic(r.icon, 18)}</span><span class="hn">${esc(r.label)}</span><b>${esc(r.value)}</b></div>`;
/** The summary at the top of a card: a ring or a count (or a mark) with a headline and a line under it. */
export function headHtml(c) {
  const lead = c.ring ? ring(c.ring) : c.stat ? stat(c.stat) : c.mark ? `<span class="mark">${logo(c.mark, 40)}</span>` : '';
  return lead || c.line1 ? `<div class="hhd">${lead}<div><b>${esc(c.line1 || '')}</b>${c.line2 ? `<span>${esc(c.line2)}</span>` : ''}</div></div>` : '';
}
/** A card as HTML (text from the house goes through esc). */
export function cardHtml(c, flat = false) {
  const head = headHtml(c);
  return `<article class="hcard${flat ? ' flat' : ''}${c.pills ? ' pills' : ''}${c.ring ? ` lv-${c.ring.level}` : c.tone ? ` lv-${c.tone}` : ''}"><h3>${esc(c.title)}</h3>${head}${(c.rows || []).map(hrow).join('')}${c.link ? `<div class="vd"><a class="vp" href="${c.link.href}">${esc(c.link.label)}</a></div>` : ''}</article>`;
}

const PAGE_ICON = { 'design/look': 'palette', 'design/icons': 'image-text', 'design/brand': 'link', 'design/layout': 'view-dashboard', reference: 'checklist', 'clive/chats': 'chat', 'clive/activity': 'history', 'clive/devices': 'smart-speaker', 'clive/animations': 'animation-play', 'clive/snap': 'cart-check', 'clive/aisles': 'cart',
  'manager/People': 'pin-person', 'manager/Notifications': 'doorbell', 'manager/Approvals': 'shield-check', 'manager/Camera links': 'cctv', 'manager/Alarm lights': 'alarm-light', 'manager/Locations': 'locations', 'manager/Devices': 'television', 'manager/Watch': 'watch', 'manager/To-do settings': 'todo', 'manager/Heating': 'thermostat', 'manager/Rules and entities': 'key',
  changes: 'history', health: 'device-health', modules: 'view-dashboard', versions: 'update' };
const launcher = () => PLACES.filter((pl) => pl.pages.length).map((pl) => `<article class="hcard lt"><div class="lh"><span class="lc">${ic(pl.icon, 24)}</span><h3>${pl.label}</h3></div><div class="pg">${pl.pages.map((p) => `<a class="gobtn" href="#${hashOf(pl, p)}"><span class="gi">${ic(`cd:${PAGE_ICON[p.hash] || 'arrow-right'}`, 20)}</span><span class="gl">${p.label}</span><span class="ga">${ic('cd:arrow-right', 18)}</span></a>`).join('')}</div></article>`).join('');

export function renderHome(el, ctx) {
  const hour = new Date().getHours(), first = (ctx.user?.name || '').split(' ')[0] || 'there';
  const hello = `${hour < 12 ? 'Good morning' : hour < 18 ? 'Good afternoon' : 'Good evening'}, ${esc(first)}`;
  const col = (s) => `<div id="h-${s}"></div>`;
  el.innerHTML = `<div class="stack"><p class="hm-hello">${hello}</p><section><h2 class="hsec"><span class="hico">${ic('cd:update', 24)}</span>Versions</h2><div class="hcols" id="hv">${versionBoxes(null, null)}</div></section>
    <section><h2 class="hsec"><span class="hico">${ic('cd:view-dashboard', 24)}</span>Summary</h2><div class="hcols">${['entities', 'system', 'chats'].map(col).join('')}</div></section>
    <section><h2 class="hsec"><span class="hico">${ic('cd:eye', 24)}</span>Right now</h2><div class="hcols">${['security', 'people', 'edits'].map(col).join('')}</div></section>
    <section><h2 class="hsec hclive"><span class="hlogo">${logo('clive', 22)}</span>Clive</h2><div class="hcols wide">${['devices', 'sats'].map(col).join('')}</div></section>
    <section><h2 class="hsec"><span class="hico">${ic('cd:open-in-new', 24)}</span>Go to</h2><div class="hcols">${launcher()}</div></section></div>`;
  fillIcons(el);
  const put = (slot, card) => { const box = el.querySelector(`#h-${slot}`); if (box && el.isConnected) { box.innerHTML = cardHtml(card, ['entities', 'system', 'chats', 'security', 'people', 'edits'].includes(slot)); fillIcons(box); } };
  const guard = (p) => p.catch(() => null);
  (async () => {
    const [design, reg, st, chats, proposals, devices, panels, cfg, tracks] = await Promise.all([guard(ctx.ha.call('church_drive/design')), guard(houseRegistry(ctx.ha)), guard(ctx.ha.call('get_states')), guard(ctx.ha.call('church_drive/chats', { limit: 5 })),
      guard(ctx.ha.call('church_drive/manager/proposals', { status: 'all' })), guard(ctx.ha.call('church_drive/clive/devices')), guard(ctx.ha.call('church_drive/panel/list')), guard(ctx.ha.call('get_config')), guard(ctx.ha.call('church_drive/tracks'))]);
    const states = st ? Object.fromEntries(st.map((e) => [e.entity_id, e])) : {};
    setDeviceRules(design?.inline?.rules);
    const health = st && reg ? deviceHealthList(states, reg) : null;
    put('entities', deviceHealthCard(health)); put('system', systemCard(states)); put('chats', chatsCard(chats)); put('security', securityCard(states, Date.now(), reg)); put('people', peopleCard(states));
    put('edits', editsCard(proposals, (i) => describe(i.change, i.kind)));
    put('devices', cliveDevicesCard("Clive's devices", devices?.phones, devices?.latest, Date.now(), 'Phones and tablets'));
    const wall = (Array.isArray(panels) ? panels : panels?.panels || []).map((p) => ({ kind: 'panel', name: p.name || p.id || 'Panel', answering: p.online !== false, seen: p.seen, state: p.online === false ? 'Offline' : 'Online' }));
    put('sats', cliveDevicesCard('Satellites and panels', [...(devices?.satellites || []), ...wall], devices?.latest, Date.now(), 'Voice and wall'));
    const rowsV = await guard(readVersions(ctx));
    const hv = el.querySelector('#hv'); if (hv && el.isConnected) { hv.innerHTML = versionBoxes(rowsV, tracks?.clive, { wake: devices?.wake_word ? String(devices.wake_word).replace(/_/g, ' ') : '', devices: devices ? `${[...(devices.phones || []), ...(devices.satellites || [])].filter((d) => d.answering).length} of ${[...(devices.phones || []), ...(devices.satellites || [])].length}` : null }); fillIcons(hv); }
  })();
}
