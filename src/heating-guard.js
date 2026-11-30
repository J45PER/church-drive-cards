// Heating guard for the dashboard's climate card, the same as the phone app (HeatingGuardData.kt, HeatingGuardDialog.kt). When somebody turns a
// thermostat down or off while Clive is looking after it, a pop-up asks first and explains (idle is not off, the walls keep their heat, what a hand
// change costs, when the house goes on Eco by itself). Change it anyway then asks why (Too cold, Too hot, Just checking) so what he learns can tell a slip
// from a wish. People an administrator has switched off in Manager don't see the Off button. The house keeps all that (church_drive/heating_guard).
// The rules and the words are plain functions (tested in test/heating-guard.test.mjs); the pop-up is built on openPopup.

import { openPopup } from './popup.js';
import { iconHtml, hydrateIcons } from './icons.js';
import { OVERNIGHT_MODE_ID, OVERNIGHT_START_ID, OVERNIGHT_END_ID, hm, inWindow, modeOf } from './overnight-logic.js';

export const GUARD_WS = 'church_drive/heating_guard';
export const GUARD_REASON_WS = 'church_drive/heating_guard/reason';

export const REASONS = [
  { key: 'too_cold', label: 'Too cold', icon: 'mdi:snowflake', applies: true },
  { key: 'too_hot', label: 'Too hot', icon: 'mdi:weather-sunny', applies: true },
  { key: 'just_checking', label: 'Just checking', icon: 'cd:eye', applies: false },
];

// What the house said about this person ({ can_turn_off }), or null (no guard) from an older house.
export function parseGuard(result) {
  return result && typeof result === 'object' && 'can_turn_off' in result ? { canTurnOff: result.can_turn_off !== false } : null;
}

// The quick settings this person gets: Off is left out when an administrator has hidden it from them.
export function visibleQuick(list, guard) {
  return guard && guard.canTurnOff === false ? list.filter((q) => q.hvac_mode !== 'off') : list;
}

// Whether a change is asked about first: a thermostat he is looking after right now, that is on, and not paused by a hand change.
export function guardApplies(zone, climateState, nowMs = Date.now()) {
  return !!zone && zone.controlled && !!climateState && !['off', 'unavailable', 'unknown'].includes(climateState) && !(zone.pausedUntil && zone.pausedUntil > nowMs);
}

// What kind of change a quick setting is: 'off', 'mode' (Eco, when it is not on already) or null (it can only warm things up).
export function guardActionFor(q, alreadyEco) {
  if (q.hvac_mode === 'off') return 'off';
  if (q.preset_mode === 'eco' && !alreadyEco) return 'mode';
  return null;
}

// The line about the night, or null when the house leaves the heating to Clive all night (Smart).
export function nightLine(mode, start, end, nowHm) {
  const s = hm(start) || '00:00', e = hm(end) || '06:00';
  const inside = inWindow(s, e, nowHm);
  if (mode === 'Eco') return inside ? `Eco is on now, until ${e}. The heating is already set back for the night.` : `At ${s} tonight the heating goes on Eco by itself until ${e}. There's no need to turn it down.`;
  if (mode === 'Off') return inside ? `The heating is off now, until ${e}, and is turned back on in the morning.` : `At ${s} tonight the heating is turned off by itself until ${e}. There's no need to turn it off.`;
  return null;
}

// { title, why, cost } for the question.
export function guardWords(name, idle, action) {
  const what = action === 'off' ? 'turn it off' : action === 'down' ? 'turn it down' : 'change it';
  return {
    title: `${name} is looking after this`,
    why: idle
      ? "Heating is idle because the room is warm. The radiators and walls keep their heat for hours, so it won't cool down straight away."
      : `Heating is on because the room is below its comfortable range. ${name} will bring it back up on his own, and stop when it's warm.`,
    cost: `To ${what} now only switches off the smart features that help ${name} learn how to manage the climate.`,
  };
}

export const WHY_TITLE = "What's wrong?";
export const whyLead = (name) => `${name} uses your answer to learn. Pick one so he knows what to do next.`;
export const WHY_NOTE = 'Too cold or too hot: Clive pauses for 2 hours and does not change the heating you set. Just checking: nothing changes and he stays in charge.';

export function reasonBody(zone, reason, action, mode, target) {
  const o = { zone, reason: reason.key, action };
  if (mode) o.mode = mode;
  if (target != null) o.target = target;
  return o;
}

const BTN = 'border:none; border-radius:18px; height:48px; display:flex; align-items:center; justify-content:center; gap:8px; font:inherit; font-weight:500; cursor:pointer; flex:1; background:rgba(127,127,127,0.18); color:var(--primary-text-color);';
const BTN_ON = 'background:var(--primary-color); color:#fff;';

// Asks, then explains and asks why. onChoose(reason) is called with the reason (the caller makes the change unless it was Just checking).
export function openHeatingGuard(host, hass, { title, zone, climate, action, name, onChoose }) {
  const root = document.createElement('div');
  root.style.cssText = 'display:flex; flex-direction:column; gap:14px;';
  const idle = !['heating', 'preheating', 'cooling', 'drying', 'fan'].includes(climate && climate.attributes && climate.attributes.hvac_action);
  const now = new Date();
  const nowHm = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
  const st = hass.states;
  const night = nightLine(modeOf(st[OVERNIGHT_MODE_ID] && st[OVERNIGHT_MODE_ID].state), st[OVERNIGHT_START_ID] && st[OVERNIGHT_START_ID].state, st[OVERNIGHT_END_ID] && st[OVERNIGHT_END_ID].state, nowHm);
  const words = guardWords(name, idle, action);
  const dim = 'font-size:0.85rem; color:var(--secondary-text-color);';
  const pop = openPopup(host, { title: words.title, icon: 'mdi:information-outline', content: root });
  const ask = () => {
    root.innerHTML = `<div style="${dim}">${title}</div><div>${words.why}</div><div>${words.cost}</div>
      ${night ? `<div style="display:flex; align-items:center; gap:10px; border-radius:16px; padding:10px 14px; background:rgba(127,127,127,0.14);">${iconHtml('mdi:weather-night', { size: '20px' })}<span>${night}</span></div>` : ''}
      <div style="display:flex; flex-direction:column; gap:8px;">
        <button type="button" data-leave style="${BTN} ${BTN_ON}">${iconHtml('mdi:check-circle-outline', { size: '20px' })}Leave it to ${name}</button>
        <button type="button" data-anyway style="${BTN}">Change it anyway</button></div>`;
    hydrateIcons(root);
    root.querySelector('[data-leave]').addEventListener('click', () => pop.close());
    root.querySelector('[data-anyway]').addEventListener('click', why);
  };
  const why = () => {
    pop.setTitle(WHY_TITLE);
    root.innerHTML = `<div>${whyLead(name)}</div>
      <div style="display:flex; gap:8px;">${REASONS.map((r) => `<button type="button" data-reason="${r.key}" style="${BTN} flex-direction:column; height:72px; gap:6px; font-size:0.8rem;">${iconHtml(r.icon, { size: '24px' })}${r.label}</button>`).join('')}</div>
      <div style="${dim}">${WHY_NOTE.replace('Clive', name)}</div>`;
    hydrateIcons(root);
    root.querySelectorAll('[data-reason]').forEach((b) =>
      b.addEventListener('click', () => {
        const reason = REASONS.find((r) => r.key === b.dataset.reason);
        pop.close();
        onChoose(reason);
      }),
    );
  };
  ask();
  return pop;
}
