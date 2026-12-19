// The Background on the Manager website (docs/BACKGROUNDS.md): the signed-in person's own design and wash of colour behind every page, set in the Clive app and read here
// from the house (church_drive/background/get). The designs are the file the house serves (the site keeps a published copy and falls back to the house's own).

import { showAvatar } from './avatar.js';

const SAMPLE = { indigo: '#6366f1', purple: '#a855f7', green: '#22c55e', blue: '#3b82f6', red: '#ef4444', amber: '#f59e0b', orange: '#f97316', teal: '#14b8a6', lime: '#84cc16', coral: '#fb7185' };
const SITE_PAGE = ['indigo', 'purple', 'blue'];   // "App colours" on the website: the Manager's own indigo, purple and blue
const ID = 'cd-background';

// Any CSS colour (hex, rgb(), hsl(), a name) at a given strength: color-mix works with all of them, where adding hex digits to the end only worked for hex.
const fade = (c, a) => `color-mix(in srgb, ${c} ${Math.round(Math.max(0, Math.min(1, a)) * 100)}%, transparent)`;

/** True when nothing is drawn: no design and no colour. */
export const isOff = (s) => !s || (s.design === 'none' && s.source === 'none');

/** The colours of the wash: the person's own (their palette's main colour, from [personColour]), a sample, the site's own three, or none. */
export function washColours(s, personColour) {
  if (!s || s.source === 'none') return [];
  if (s.source === 'sample') return [SAMPLE[s.sample] || SAMPLE.teal];
  if (s.source === 'user') return [personColour || SAMPLE.teal];
  return SITE_PAGE.map((n) => SAMPLE[n]);
}

/** CSS for the layer: the wash as gradients and the design as an SVG mask (its shapes at the design's strength, wide on a wide screen). */
export function backgroundCss(s, design, personColour, wide = true) {
  const colour = Math.max(10, Math.min(40, Number(s?.colour) || 25)) / 100;
  const level = Math.max(1, Math.min(10, Number(s?.level) || 4));   // the design's opacity: level 10 is 5%, level 1 is 0.5%
  const spots = [[15, 10], [85, 55], [50, 95]];
  const wash = washColours(s, personColour).map((c, i, all) => {
    const [x, y] = spots[(all.length === 1 ? i + 1 : i) % 3];
    return `radial-gradient(ellipse 60% 70% at ${x}% ${y}%, ${fade(c, colour)}, transparent 70%)`;
  });
  let mask = '';
  const art = design && (wide ? design.wide : design.phone);
  if (art?.shapes?.length) {
    const top = Math.max(0.01, ...art.shapes.map(([, o]) => o));
    const shapes = art.shapes.map(([d, o]) => `<path d='${d}' fill='black' fill-opacity='${Math.min(1, o * (level * 0.005) / top).toFixed(3)}'/>`).join('');
    mask = `url("data:image/svg+xml,${encodeURIComponent(`<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 ${art.w} ${art.h}' preserveAspectRatio='xMidYMid slice'>${shapes}</svg>`)}")`;
  }
  return { wash: wash.join(','), mask };
}

/** Draws (or clears) the layer. */
export function paintBackground(s, design, personColour, doc = globalThis.document) {
  let el = doc.getElementById(ID);
  if (isOff(s)) { el?.remove(); return; }
  if (!el) {
    el = doc.createElement('div');
    el.id = ID;
    el.setAttribute('aria-hidden', 'true');
    el.style.cssText = 'position:fixed;inset:0;pointer-events:none;z-index:-1';
    doc.body.prepend(el);
  }
  const wide = (doc.defaultView?.innerWidth || 1200) > (doc.defaultView?.innerHeight || 800);
  const { wash, mask } = backgroundCss(s, design, personColour, wide);
  el.style.background = wash;
  el.innerHTML = '';
  if (mask) {
    const ink = doc.createElement('div');
    ink.style.cssText = `position:absolute;inset:0;background:var(--ink);-webkit-mask:${mask} center/cover no-repeat;mask:${mask} center/cover no-repeat`;
    el.appendChild(ink);
  }
}

let designs = null;
async function loadDesigns(house) {
  if (designs) return designs;
  for (const url of ['clive/backgrounds.json', house && `${house}/church_drive/clive/backgrounds.json`].filter(Boolean)) {
    try { const r = await fetch(url, { cache: 'no-cache' }); if (r.ok) { designs = (await r.json()).designs || []; return designs; } } catch { /* try the next place */ }
  }
  return [];
}

/** Reads the person's setting from the house and draws it; an older house (no such command) or a login with no person draws nothing. Run again on a timer to follow a change. */
export async function showBackground(ctx) {
  try {
    const s = await ctx.ha.call('church_drive/background/get');
    const design = s.design !== 'none' ? (await loadDesigns(ctx.house)).find((d) => d.id === s.design) : null;
    paintBackground(s, design, s.person ? ctx.style?.colours(`person_${String(s.person).replace(/^person\./, '')}`)?.[0] : null);
    showAvatar(ctx, s);
  } catch { /* nothing to show */ }
}
