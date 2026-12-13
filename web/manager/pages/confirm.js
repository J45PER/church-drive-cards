// The two-step confirm every change from the site goes through, so nothing is done by accident: first a summary with two buttons (Apply now, or Send to Claude),
// then "are you sure?" for the one chosen. Sending to Claude opens the Claude app with the request already written (the person presses send there).
import { h } from './dom.js';

export const REPO = 'j45per/church-drive-cards';
/** The Claude app link that opens a new session with [prompt] filled in (nothing is sent until the person presses send). */
export const claudeLink = (prompt) => `claude://code/new?q=${encodeURIComponent(String(prompt).slice(0, 12000))}&repo=${encodeURIComponent(REPO)}`;

/** Asks about a change. [opts]: title, what (a line saying what will change), apply (async, does it now; leave out if it cannot be applied here), prompt (what to ask Claude to do), done (called after Apply works). */
export function askChange(opts) {
  const back = h('div', { class: 'cfm-back', role: 'dialog', 'aria-modal': 'true', 'aria-label': opts.title });
  const close = () => { back.remove(); document.removeEventListener('keydown', esc); };
  const esc = (e) => { if (e.key === 'Escape') close(); };
  document.addEventListener('keydown', esc);
  back.addEventListener('click', (e) => { if (e.target === back) close(); });
  const box = h('div', { class: 'cfm' }); back.append(box);
  const step1 = () => box.replaceChildren(h('h3', {}, opts.title), h('p', { class: 'sub' }, opts.what),
    h('div', { class: 'act' }, opts.apply ? h('button', { type: 'button', class: 'btn', onclick: () => sure('apply') }, 'Apply now…') : null,
      opts.prompt ? h('button', { type: 'button', class: 'btn', onclick: () => sure('claude') }, 'Send to Claude…') : null,
      h('button', { type: 'button', class: 'btn quiet', onclick: close }, 'Cancel')));
  const sure = (way) => {
    const err = h('p', { class: 'err', role: 'alert', hidden: true });
    const go = h('button', { type: 'button', class: 'btn', onclick: async () => {
      if (way === 'claude') { window.open(claudeLink(opts.prompt), '_blank', 'noopener'); close(); return; }
      go.disabled = true; go.textContent = 'Applying…';
      try { await opts.apply(); close(); opts.done?.(); } catch (e) { err.hidden = false; err.textContent = e.message || 'That did not work.'; go.disabled = false; go.textContent = 'Yes, apply it'; }
    } }, way === 'apply' ? 'Yes, apply it' : 'Yes, open Claude');
    box.replaceChildren(h('h3', {}, way === 'apply' ? 'Apply this to the house now?' : 'Send this to Claude?'),
      h('p', { class: 'sub' }, way === 'apply' ? `${opts.what} It goes live straight away.` : 'The Claude app opens with this request written for you. Nothing is changed until you press send there.'), err,
      h('div', { class: 'act' }, go, h('button', { type: 'button', class: 'btn quiet', onclick: step1 }, 'Back')));
  };
  step1(); document.body.append(back); back.querySelector('button')?.focus();
  return close;
}
