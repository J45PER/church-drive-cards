// The Versions page (Review): this website's own version, the Home Assistant side, each app, and each phone against the newest app version.
import { esc } from '../ui.js';
import { readVersions, summary as versionSummary, readPeopleVersions, trackVersions, splitVersion } from './versions.js';
import { ago } from './logic.js';

const tag = (status) => ({ same: ['Same', 'ok'], behind: ['Behind', 'w'], tooold: ['Update needed', 'w'], ahead: ['Ahead', 'w'], unknown: ['Unknown', ''] }[status] || ['', '']);
const verRow = (name, note, version, status, ref) => { const [t, k] = ref ? ['Newest', 'ok'] : tag(status); return `<div class="hm-ver"><span class="hm-vname">${esc(name)}${note ? ` <span class="sub">${esc(note)}</span>` : ''}</span><code>${esc(version || '–')}</code><span class="tagp ${k}">${t}</span></div>`; };


export async function renderVersionsPage(el, ctx) {
  el.innerHTML = '<div class="stack"><p class="note">Reading the versions…</p></div>';
  let rows;
  try { rows = await readVersions(ctx); } catch (e) { el.innerHTML = `<div class="stack"><p class="err" role="alert">Could not read the versions: ${esc(e.message)}</p></div>`; return; }
  const sum = versionSummary(rows), part = (label, track, fmt = (r) => r.version, ref) => `<p class="label" style="margin-top:12px">${label}</p><div class="hm-vgrid">${rows.filter((r) => r.track === track).map((r) => verRow(r.name, r.track === 'manager' && splitVersion(r.version).stage ? `${splitVersion(r.version).stage} · ${r.note}` : r.note, fmt(r), r.status, ref && r.status === 'same')).join('')}</div>`;
  if (!el.isConnected) return;
  el.innerHTML = `<div class="stack"><p class="sub">${esc(sum.text)}</p><article class="card plain">${part('This website', 'manager', (r) => splitVersion(r.version).main).replace(' style="margin-top:12px"', '')}${part('Home Assistant side', 'ha')}${part('Apps: each has its own version', 'apps', (r) => r.version, true)}<p class="label" style="margin-top:12px">On each phone</p><div class="hm-vgrid" id="who-versions"><p class="sub">Reading the phones…</p></div></article></div>`;
  try {
    const people = await readPeopleVersions(ctx, trackVersions(rows).apps), box = el.querySelector('#who-versions'); if (!box) return;
    box.innerHTML = people.length ? people.map((r) => verRow(r.person, `${r.phone}${r.model && r.model !== r.phone ? `, ${r.model}` : ''} · ${r.seen ? ago(Date.parse(r.seen)) : 'not heard'}`, r.version, r.status)).join('') : '<p class="sub">No phone with a Church Drive app is known to the house yet.</p>';
  } catch { const box = el.querySelector('#who-versions'); if (box) box.innerHTML = '<p class="sub">Could not read the people from the house.</p>'; }
}
