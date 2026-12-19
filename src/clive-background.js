// The Background setting on the Home Assistant dashboard (docs/BACKGROUNDS.md): the person's chosen design, drawn wide, over a wash of their
// colour, fixed behind every dashboard. Set in the Clive app; read here through church_drive/background/get. Off (design "none" and no colour) draws nothing.
import { CLIVE } from './clive-colours.js';

const SAMPLE = { indigo: '#6366f1', purple: '#a855f7', green: '#22c55e', blue: '#3b82f6', red: '#ef4444', amber: '#f59e0b', orange: '#f97316', teal: '#14b8a6', lime: '#84cc16', coral: '#fb7185' };
const ID = 'cd-clive-background';
const FILE = '/church_drive/clive/backgrounds.json';

/** The wash colour for a setting: the person's own colour, one sample colour, the house accent for "page", or nothing. */
export function washColour(s) {
  if (!s || s.source === 'none') return null;
  if (s.source === 'sample') return SAMPLE[s.sample] || SAMPLE.teal;
  if (s.source === 'user') {
    const p = CLIVE[`person_${String(s.person).replace(/^person\./, "")}`];
    if (p && p[0]) return p[0];
  }
  return CLIVE.alarm ? CLIVE.alarm[0] : SAMPLE.teal;
}

/** CSS for the layer: the wash, and the design as an inline SVG drawn in the ink colour at its own opacity steps. */
export function backgroundCss(s, design) {
  const parts = [];
  const wash = washColour(s);
  const colour = Math.max(10, Math.min(40, Number(s && s.colour) || 25)) / 100;
  // The design's opacity is a level, 1 to 10: level 10 is 5% and level 1 is 0.5% (older houses only have `strength`, read as before).
  const level = Math.max(1, Math.min(10, Number(s && s.level) || 4));
  if (wash) {
    parts.push(`radial-gradient(ellipse 60% 70% at 15% 10%, ${wash}${hexAlpha(colour)}, transparent 70%)`);
    parts.push(`radial-gradient(ellipse 55% 65% at 90% 95%, ${wash}${hexAlpha(colour * 0.8)}, transparent 70%)`);
  }
  if (design && design.wide) {
    const w = design.wide;
    const top = Math.max(0.01, ...w.shapes.map(([, o]) => o));   // the most opaque shape is level x 0.5%
    const shapes = w.shapes.map(([d, o]) => `<path d='${d}' fill='black' fill-opacity='${Math.min(1, o * (level * 0.005) / top).toFixed(3)}'/>`).join('');
    const svg = `<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 ${w.w} ${w.h}' preserveAspectRatio='xMidYMid slice'>${shapes}</svg>`;
    return { wash: parts, mask: `url("data:image/svg+xml,${encodeURIComponent(svg)}")` };
  }
  return { wash: parts, mask: '' };
}

function hexAlpha(a) {
  return Math.round(Math.max(0, Math.min(1, a)) * 255).toString(16).padStart(2, '0');
}

function paint(s, design) {
  if (typeof document === 'undefined') return;
  let el = document.getElementById(ID);
  const off = !s || (s.design === 'none' && s.source === 'none');
  if (off) {
    if (el) el.remove();
    return;
  }
  if (!el) {
    el = document.createElement('div');
    el.id = ID;
    el.style.cssText = 'position:fixed;inset:0;pointer-events:none;z-index:0';
    document.body.prepend(el);
  }
  const { wash, mask } = backgroundCss(s, design);
  el.style.background = wash.join(',');
  el.innerHTML = '';
  if (mask) {
    const ink = document.createElement('div');
    ink.style.cssText = `position:absolute;inset:0;background:var(--primary-text-color,#888);-webkit-mask:${mask} center/cover no-repeat;mask:${mask} center/cover no-repeat`;
    el.appendChild(ink);
  }
}

export function installCliveBackground() {
  if (typeof document === 'undefined' || document.getElementById(ID + '-on')) return;
  const flag = document.createElement('meta');
  flag.id = ID + '-on';
  document.head.appendChild(flag);
  let designs = null;
  let tries = 0;
  const find = setInterval(() => {
    const ha = document.querySelector('home-assistant');
    const hass = ha && ha.hass;
    if (!hass || !hass.callWS) {
      if (++tries > 90) clearInterval(find);
      return;
    }
    clearInterval(find);
    const load = async () => {
      try {
        const s = await hass.callWS({ type: 'church_drive/background/get' });
        if (s.design !== 'none' && !designs) {
          const r = await fetch(FILE);
          designs = r.ok ? (await r.json()).designs : [];
        }
        paint(s, (designs || []).find((d) => d.id === s.design));
      } catch (err) { /* not ready or no person: no background */ }
    };
    load();
    setInterval(load, 5 * 60 * 1000);
  }, 1000);
}
