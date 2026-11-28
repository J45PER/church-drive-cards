// Approvals Settings Card (Manager): which controls need an Admin's approval when a person is away and an Admin is home, and how long a request lasts.
//
// The rules are the Church Drive integration's (approvals.py, `church_drive/approvals`). Only administrators can change the settings.

import { SUFFIX, LABEL } from './suffix.js';
import { kitShell, kitHead, kitEsc } from './card-kit.js';
import { APPROVAL_KINDS, APPROVAL_MINUTES, minutesText } from './approvals-settings-logic.js';

const WS = 'church_drive/approvals';
const EVENT = 'church_drive_approvals_changed';

const CSS = `
  .ap-chips { display:flex; flex-wrap:wrap; gap:6px; }
  .ap-chip { border:none; border-radius:999px; padding:7px 13px; font:inherit; font-size:0.82rem; font-weight:600; cursor:pointer; background:rgba(127,127,127,0.18); color:var(--primary-text-color); }
  .ap-chip[aria-pressed="true"] { color:#fff; }
  .ap-chip:disabled { cursor:default; opacity:.7; }
  .ap-chip:focus-visible { outline:2px solid var(--primary-color); outline-offset:2px; }
  .ap-sub { font-size:0.8rem; font-weight:700; margin-top:10px; }
  .ap-msg { font-size:0.8rem; color:#f0b13a; }
`;

class ApprovalsSettingsCard extends HTMLElement {
  setConfig(config) {
    this.config = config || {};
    this._sig = null;
    this._render();
  }

  set hass(hass) {
    this._hass = hass;
    if (!this._watching) this._watch();
    this._render();
  }

  connectedCallback() {
    if (this._hass && !this._watching) this._watch();
  }

  disconnectedCallback() {
    if (this._unsub) this._unsub();
    this._unsub = null;
    this._watching = false;
  }

  _watch() {
    this._watching = true;
    this._load();
    this._hass.connection.subscribeEvents(() => this._load(), EVENT).then((u) => { this._unsub = u; }).catch(() => {});
  }

  async _load() {
    try {
      this._data = await this._hass.connection.sendMessagePromise({ type: WS });
      this._error = '';
    } catch (err) {
      this._error = "Church Drive's approvals aren't running. Update Church Drive and restart Home Assistant.";
    }
    this._sig = null;
    this._render();
  }

  _canEdit() {
    return !!(this._hass && this._hass.user && this._hass.user.is_admin);
  }

  async _save(change) {
    this._msg = '';
    try {
      this._data = await this._hass.connection.sendMessagePromise({ type: `${WS}/set`, ...change }).then(() => this._hass.connection.sendMessagePromise({ type: WS }));
    } catch (err) {
      this._msg = (err && err.message) || String(err);
    }
    this._sig = null;
    this._render();
  }

  _build() {
    this.innerHTML = kitShell('<div class="ap-body"></div>', CSS);
    this.addEventListener('click', (ev) => {
      const b = ev.target.closest('[data-act]');
      if (!b || b.disabled || !this._data || !this._canEdit()) return;
      const [act, a] = b.dataset.act.split('|');
      if (act === 'kind') this._save({ kinds: { [a]: b.getAttribute('aria-pressed') !== 'true' } });
      else if (act === 'minutes') this._save({ minutes: Number(a) });
    });
    this._built = true;
  }

  _render() {
    if (!this._hass || !this.config) return;
    if (!this._built) this._build();
    const colour = this.config.color || '#8AB4F8';
    const head = this.querySelector('.ck-headrow');
    if (head) {
      head.style.display = this.config.title ? '' : 'none';
      if (this.config.title) kitHead(this, this.config.title, '', colour);
    }
    const sig = JSON.stringify([this._data, this._error, this._msg, colour, this._canEdit()]);
    if (sig === this._sig) return;
    this._sig = sig;
    const body = this.querySelector('.ap-body');
    if (this._error || !this._data) {
      body.innerHTML = `<div class="ck-sub">${kitEsc(this._error || 'Loading…')}</div>`;
      return;
    }
    const edit = this._canEdit();
    const kinds = (this._data.settings && this._data.settings.kinds) || {};
    const minutes = (this._data.settings && this._data.settings.minutes) || 30;
    const style = (on) => (on ? `style="background:${colour};color:#12161c;"` : '');
    body.innerHTML = `<div class="ck-sub">A person who is away needs Admin approval to change these while an Admin is home.</div>
      <div class="ap-chips" style="margin-top:8px;">${APPROVAL_KINDS.map(([k, label]) => `<button type="button" class="ap-chip" data-act="kind|${k}" aria-pressed="${!!kinds[k]}" ${edit ? '' : 'disabled'} ${style(!!kinds[k])}>${kitEsc(label)}</button>`).join('')}</div>
      <div class="ap-sub">Request expires after</div>
      <div class="ap-chips">${APPROVAL_MINUTES.map((m) => `<button type="button" class="ap-chip" data-act="minutes|${m}" aria-pressed="${minutes === m}" ${edit ? '' : 'disabled'} ${style(minutes === m)}>${minutesText(m)}</button>`).join('')}</div>
      <div class="ck-sub" style="margin-top:8px;">A change made outside the app is put back and requested.</div>
      ${this._msg ? `<div class="ap-msg">${kitEsc(this._msg)}</div>` : ''}`;
  }

  getCardSize() {
    return 5;
  }

  static getStubConfig() {
    return { title: 'Approvals' };
  }
}

export function registerApprovalsSettingsCard() {
  if (!customElements.get(`approvals-settings-card${SUFFIX}`)) customElements.define(`approvals-settings-card${SUFFIX}`, ApprovalsSettingsCard);
  window.customCards = window.customCards || [];
  window.customCards.push({
    type: `approvals-settings-card${SUFFIX}`,
    name: `Approvals Settings Card${LABEL}`,
    description: 'Choose which controls need an Admin\'s approval when a person is away, and how long a request lasts',
    preview: true,
    documentationURL: 'https://github.com/J45PER/church-drive-cards#readme',
  });
}
