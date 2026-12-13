// The Home page (Manager 2.0.0 Alpha 1): what needs you today (entities missing or not answering, chats marked bad, edits waiting), with a calm card when there is
// nothing, then quick links. `homeFacts` is the old status-tile text, kept for the Home page slots setting (hidden for now).
import { esc, ic } from '../ui.js';
import { entityGroups } from './rules-logic.js';
import { trackVersions } from './versions.js';
import { ago } from './logic.js';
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


/** What needs you: the entity rows that are missing or not answering, the chats marked bad, and the edits waiting. Each is null when there is nothing. */
export function needsYou({ entities = null, chats = null, edits = 0 } = {}) {
  const rows = entities ? entities.flatMap((g) => g.rows).filter((r) => r.status !== 'found') : [];
  const total = entities ? entities.flatMap((g) => g.rows).length : 0;
  const bad = (chats?.entries || []).filter((c) => c.rating === 'bad' && !c.sent);
  return { entities: rows.length ? rows : null, entityTotal: total, chats: bad.length ? bad : null, edits: edits > 0 ? edits : null,
    count: (rows.length ? 1 : 0) + (bad.length ? 1 : 0) + (edits > 0 ? 1 : 0) };
}

const QUICK = [['look', 'design/look', 'Colours', 'palette'], ['house', 'manager/Rules%20and%20entities', 'Rules and entities', 'sliders'], ['clive', 'clive/chats', 'Chats', 'mic-message'], ['review', 'changes', 'Edits and history', 'checklist']];
const PLACE_LABEL = { look: 'Look', house: 'House', clive: 'Clive', review: 'Review' };
const pill = (cls, t) => `<span class="pill ${cls}">${esc(t)}</span>`;

export function renderHome(el, ctx) {
  const hour = new Date().getHours(), first = (ctx.user?.name || '').split(' ')[0] || 'there';
  const hello = `${hour < 12 ? 'Good morning' : hour < 18 ? 'Good afternoon' : 'Good evening'}, ${esc(first)}`;
  let need = null;
  const calm = (icon, title, sub) => `<article class="card calm"><span class="ico big">${ic(icon, 26)}</span><div><h3>${esc(title)}</h3><span class="sub">${esc(sub)}</span></div></article>`;
  const cards = () => {
    if (!need) return `<p class="note">Checking the house…</p>`;
    const n = need, out = [];
    out.push(n.entities ? `<article class="card need"><div class="nh">${pill('warn', 'Needs you')}<h3>${n.entities.length} ${n.entities.length === 1 ? 'entity is' : 'entities are'} not answering</h3></div><p class="sub">Screens that use ${n.entities.length === 1 ? 'it' : 'them'} show "Data not available" until ${n.entities.length === 1 ? 'it is' : 'they are'} back.</p>
      ${n.entities.slice(0, 6).map((r) => `<div class="nrow"><div class="w">${esc(r.label)}<br><span class="tag">${esc(r.id)}</span></div>${pill(r.status === 'missing' ? 'bad' : 'warn', r.status === 'missing' ? 'Missing' : 'Not answering')}</div>`).join('')}
      <div class="act"><a class="btn" href="#manager/Rules%20and%20entities">See all entities</a></div></article>`
      : n.entityTotal ? calm('check', `All ${n.entityTotal} entities are answering`, 'The ones the apps look for. Checked just now.') : '');
    out.push(n.chats ? `<article class="card need"><div class="nh">${pill('warn', 'Needs you')}<h3>${n.chats.length} ${n.chats.length === 1 ? 'chat' : 'chats'} marked bad</h3></div>
      ${n.chats.slice(0, 2).map((c) => `<div class="chat"><p><b>Asked:</b> ${esc(c.asked)}</p><p><b>Clive:</b> ${esc(c.answer || 'No answer recorded')}</p></div>`).join('')}
      <div class="act"><a class="btn" href="#clive/chats">Review the chats</a></div></article>` : calm('mic-message', 'No chats are marked bad', 'Anything someone marks as bad will wait here for you.'));
    if (n.edits) out.push(`<article class="card need"><div class="nh">${pill('warn', 'Needs you')}<h3>${n.edits} ${n.edits === 1 ? 'edit is' : 'edits are'} waiting</h3></div><p class="sub">A change waits for Clive to check it before it goes live.</p><div class="act"><a class="btn" href="#changes">Open Edits</a></div></article>`);
    return out.join('');
  };
  const draw = () => {
    el.innerHTML = `<div class="stack"><p class="hm-hello">${hello}</p><p class="lead">${need ? (need.count ? `${need.count === 1 ? 'One thing needs' : `${need.count} things need`} you.` : 'Nothing needs you right now.') : ''}</p>
      <div class="needgrid">${cards()}</div><h3 class="sec">Jump back in</h3><div class="quick">${QUICK.map(([pl, hash, label, icon]) => `<a class="card quicklink" href="#${hash}"><span class="ico">${ic(icon, 24)}</span><span><b>${esc(label)}</b><br><span class="sub">${PLACE_LABEL[pl]}</span></span></a>`).join('')}</div></div>`;
    import('../icons.js').then((m) => m.fillIcons(el));
  };
  draw();
  (async () => {
    const [design, st, chats] = await Promise.all([ctx.ha.call('church_drive/design').catch(() => null), ctx.ha.call('get_states').catch(() => null), ctx.ha.call('church_drive/chats', { mark: 'bad', limit: 5 }).catch(() => null)]);
    const states = st ? Object.fromEntries(st.map((e) => [e.entity_id, e])) : null, ids = design?.inline?.entities?.ids;
    const edits = Number(states?.['sensor.church_drive_proposals']?.state) || 0;
    need = needsYou({ entities: ids && states ? entityGroups(ids, states) : null, chats, edits });
    if (el.isConnected) draw();
  })();
}
