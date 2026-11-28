// Approvals on the site: which controls need an Admin's approval when a person is away and an Admin is home, and how long a request lasts.
// The same choices as Clive Admin and the phone app; the rules are the integration's (approvals_logic.py, `church_drive/approvals`).
import { chips, h, soft } from './dom.js';

export const APPROVAL_KINDS = [['heating', 'Heating'], ['fans', 'Fans and air purifiers'], ['lights', 'Lights'], ['doors', 'Doors and alarm'], ['other', 'Other devices']];
export const APPROVAL_MINUTES = [10, 30, 60, 120];
export const minutesText = (m) => (m % 60 === 0 ? `${m / 60} h` : `${m} min`);

export async function approvalsSettings(slot, ctx) {
  let msg = '';
  const draw = async () => {
    let data;
    try { data = await ctx.ha.call('church_drive/approvals'); } catch (e) {
      slot.replaceChildren(h('p', { class: 'err', role: 'alert' }, e.code === 'unknown_command' ? 'Church Drive is not running approvals. Update Church Drive in HACS and restart Home Assistant.' : e.message));
      return;
    }
    const kinds = data.settings?.kinds || {};
    const minutes = data.settings?.minutes ?? 30;
    const save = async (change) => { try { await ctx.ha.call('church_drive/approvals/set', change); msg = ''; } catch (e) { msg = e.message; } draw(); };
    slot.replaceChildren(h('article', { class: 'card plain' },
      soft('A person who is away needs Admin approval to change these while an Admin is home.'),
      chips(APPROVAL_KINDS.map(([key, label]) => [label, !!kinds[key], () => save({ kinds: { [key]: !kinds[key] } })])),
      h('p', { class: 'label' }, 'Request expires after'),
      chips(APPROVAL_MINUTES.map((m) => [minutesText(m), minutes === m, () => save({ minutes: m })])),
      soft('A change made outside the app is put back and requested.'),
      msg ? h('p', { class: 'err', role: 'alert' }, msg) : null));
  };
  await draw();
}
