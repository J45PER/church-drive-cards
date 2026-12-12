// Clive's animations, view only: his mark in every pose as the apps draw it (AssistantMark.kt, docs/CLIVE-STYLE.md), on a phone button, a watch face and a satellite,
// and the mark turning into a card's symbol. The motion numbers are the apps' own; this page only plays them.
import { ic, circ, palette, toneVars } from '../ui.js';

const rr = (x, y, w, h, r) => { r = Math.max(0, Math.min(r, w / 2, h / 2)); return `M${x + r} ${y}H${x + w - r}A${r} ${r} 0 0 1 ${x + w} ${y + r}V${y + h - r}A${r} ${r} 0 0 1 ${x + w - r} ${y + h}H${x + r}A${r} ${r} 0 0 1 ${x} ${y + h - r}V${y + r}A${r} ${r} 0 0 1 ${x + r} ${y}Z`; };
/** A rounded square scaled about its own centre, then moved by (dx, dy). */
const sq = (x, y, w, h, r, k = 1, dx = 0, dy = 0) => { const cx = x + w / 2 + dx, cy = y + h / 2 + dy, w2 = w * k, h2 = h * k; return rr(cx - w2 / 2, cy - h2 / 2, w2, h2, r * k); };
const wave = (p) => 0.5 - 0.5 * Math.cos(p * 2 * Math.PI);
const SHIFT = 11.3;

/** The mark's outline at time [t] (ms) in a pose, in a 200 unit box. Idle and Thinking are two squircles with the overlap cut out (fill-rule evenodd). */
export function markPath(pose, t) {
  if (pose === 'idle') { const g = 1 - 0.55 * (1 - wave((t % 4000) / 4000)); return sq(62, 62, 76, 76, 30, 1, -SHIFT * g, SHIFT * g) + sq(62, 62, 76, 76, 30, 1, SHIFT * g, -SHIFT * g); }
  if (pose === 'thinking') { const tr = Math.sin(((t % 1200) / 1200) * 2 * Math.PI); return sq(62, 62, 76, 76, 30, 1.025 + 0.175 * tr, -SHIFT, SHIFT) + sq(62, 62, 76, 76, 30, 1.025 - 0.175 * tr, SHIFT, -SHIFT); }
  if (pose === 'ready') { const b = 1 + 0.05 * (1 - wave((t % 3000) / 3000)); return sq(80, 40, 40, 72, 20, b) + sq(66, 130, 68, 16, 8, b); }
  if (pose === 'listening') return sq(70, 70, 60, 60, 18, 1 + 0.07 * wave((t % 1400) / 1400));
  const tr = Math.sin(((t % 700) / 700) * 2 * Math.PI);   // speaking: two equaliser bars trading height
  return rr(64, 100 - 48 * (1 + 0.25 * tr), 30, 96 * (1 + 0.25 * tr), 15) + rr(106, 100 - 48 * (1 - 0.25 * tr), 30, 96 * (1 - 0.25 * tr), 15);
}
/** The answer card's change: the mark fades and shrinks to 35% turning 25 degrees while the symbol grows in (450 ms), shown, then back. 0 is the mark, 1 the symbol. */
export function morphAt(t) { const ph = t % 3600, a = Math.min(1, Math.max(0, (ph - 1200) / 450)), b = ph > 2700 ? Math.min(1, Math.max(0, (ph - 2700) / 450)) : 0; return a * (1 - b); }

// ---- The scene card, the lights and the padlock (the apps' SceneCard.kt): drawn piece by piece from scene-morph.json, which tools/bake-scene-morph.mjs writes. ----
const cl = (x) => Math.min(1, Math.max(0, x));
/** Smooth start and finish. */
export const inOut = (x) => { x = cl(x); return x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2; };
/** A move that overshoots a little and settles. */
export const back = (x) => { x = cl(x); const c = 1.9, c3 = c + 1, t = x - 1; return 1 + c3 * t * t * t + c * t * t; };
/** The same quicker ease and pop as the alarm card's badge. */
const easeQ = (b) => (b < 0.5 ? 2 * b * b : 1 - Math.pow(-2 * b + 2, 2) / 2);
const popA = (x) => { x = cl(x); const c1 = 1.7, c3 = c1 + 1, t = x - 1; return 1 + c3 * t * t * t + c1 * t * t; };
export const lightOn = (u) => ({ shape: inOut((u - 0.2) / 0.45), hole: 1 - inOut(u / 0.3), rays: back((u - 0.62) / 0.38) });
export const lightOff = (u) => ({ shape: 1 - inOut((u - 0.2) / 0.5), hole: back((u - 0.55) / 0.45), rays: 1 - inOut(u / 0.35) });
/** How far the padlock's shackle is lifted above the locked position (29 open, 0 shut). */
export const lockLift = (u) => 29 * (1 - back((cl(u) - 0.2) / 0.6));
/** The scene card, in ms: the logo turns into the bulb, the bulb shrinks to its lit shape, then the rays and the badge pop in together. */
export const SCENE = { morph: 1100, shrinkAt: 300, shrinkMs: 450, settleMs: 350, popAt: 750, popMs: 380, total: 2230 };
/** Every motion: its title, what it does, how long it runs (ms). */
export const RICH = [
  ['scene', 'Scene card', 'Morph + pops', "His logo changes into a bulb, which shrinks to its lit shape; then the rays and the scene's badge pop in together and the name fades in (2.2 seconds).", SCENE.total],
  ['lighton', 'Light on', 'Morph', 'The ring fills in and shrinks to the lit bulb, then the rays pop out (1.1 seconds).', 1100],
  ['lightoff', 'Light off', 'Morph', 'The rays go, the glass grows a little and its centre knocks out (0.9 seconds).', 900],
  ['lock', 'Lock', 'Pop', 'The shackle pops down onto the fixed padlock base (1.1 seconds).', 1100],
  ['unlock', 'Unlock', 'Lift', 'The shackle lifts off the base (1.1 seconds).', 1100],
];

const nums = (d) => (d.match(/-?\d+(?:\.\d+)?/g) || []).map(Number);
/** The box round a path made of M, L and Z (the baked pieces). */
export function bbox(d) {
  const n = nums(d); let x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
  for (let i = 0; i + 1 < n.length; i += 2) { x0 = Math.min(x0, n[i]); x1 = Math.max(x1, n[i]); y0 = Math.min(y0, n[i + 1]); y1 = Math.max(y1, n[i + 1]); }
  return { x0, y0, x1, y1, cx: (x0 + x1) / 2, cy: (y0 + y1) / 2, w: x1 - x0, h: y1 - y0 };
}
/** Moves and stretches a piece in box [f] so it fills box [t] ([e] 0 to 1). */
export function boxTf(f, t, e) {
  const w = f.w + (t.w - f.w) * e, h = f.h + (t.h - f.h) * e, cx = f.cx + (t.cx - f.cx) * e, cy = f.cy + (t.cy - f.cy) * e, sx = w / f.w, sy = h / f.h;
  return `translate(${cx - sx * f.cx} ${cy - sy * f.cy}) scale(${sx} ${sy})`;
}
const P = (d, x = '') => `<path fill="currentColor" fill-rule="evenodd" ${x} d="${d}"/>`;
const scaleAbout = (c, k) => `translate(${c.cx} ${c.cy}) scale(${k}) translate(${-c.cx} ${-c.cy})`;
/** Prepares the baked file: the boxes of its pieces. */
export function prep(data) { return { ...data, bx: { globe: bbox(data.globe), litBase: bbox(data.litBase), body: bbox(data.body), base: bbox(data.base), ringOuter: bbox(data.ringOuter), ringInner: bbox(data.ringInner), ringBase: bbox(data.ringBase), rays: data.rays.map(bbox) } }; }

function lightSvg(D, l, id, atRest) {
  const b = D.bx;
  if (atRest) return P(`${D.ringOuter} ${D.ringInner}`) + P(D.ringBase);
  const mask = `<defs><mask id="${id}" maskUnits="userSpaceOnUse" x="-40" y="-40" width="280" height="280"><rect x="-40" y="-40" width="280" height="280" fill="#fff"/>${l.hole > 0.001 ? `<path fill="#000" transform="${scaleAbout(b.ringInner, l.hole)}" d="${D.ringInner}"/>` : ''}</mask></defs>`;
  return mask + `<g mask="url(#${id})"><g transform="${boxTf(b.globe, { ...b.ringOuter }, 1 - l.shape)}">${P(D.globe)}</g></g><g transform="${boxTf(b.litBase, b.ringBase, 1 - l.shape)}">${P(D.litBase)}</g>`
    + (l.rays > 0.001 ? D.rays.map((r, i) => `<g transform="${scaleAbout(b.rays[i], l.rays)}">${P(r)}</g>`).join('') : '');
}
function lockSvg(D, lift, id) {
  const cy = 73 - lift;
  return `<defs><clipPath id="${id}"><rect x="-40" y="90.4" width="280" height="150"/></clipPath></defs><g clip-path="url(#${id})">${P(D.lock)}</g>`
    + `<g transform="translate(200 0) scale(-1 1)"><path d="M64,100 V${cy} A36 36 0 0 1 136 ${cy} V${cy + 24}" fill="none" stroke="currentColor" stroke-width="24"/><circle cx="136" cy="${cy + 24}" r="12" fill="currentColor"/></g>`;
}
function sceneSvg(D, t) {
  if (t < SCENE.morph) return P(D.frames[Math.round(cl(t / SCENE.morph) * (D.frames.length - 1))].map((f) => f.d).join(' '));
  const a = t - SCENE.morph, b = D.bx, sh = easeQ(cl((a - SCENE.shrinkAt) / SCENE.shrinkMs)), st = easeQ(cl((a - SCENE.shrinkAt) / SCENE.settleMs)), pop = cl((a - SCENE.popAt) / SCENE.popMs), k = Math.max(0, popA(pop));
  const sc = 1 - (1 - 0.813) * st, tx = 100 + (86 - 100) * st;
  return `<g transform="translate(${tx} ${tx}) scale(${sc}) translate(-100 -100)"><g transform="${boxTf(b.body, b.globe, sh)}">${P(D.body)}</g><g transform="${boxTf(b.base, b.litBase, sh)}">${P(D.base)}</g>`
    + (pop > 0 ? D.rays.map((r, i) => `<g transform="${scaleAbout(b.rays[i], k)}">${P(r)}</g>`).join('') : '') + '</g>';
}
/** One frame of a motion at [t] ms into it, as SVG markup in the 200 unit box (the scene card's badge and name are laid over it by the page). [id] keeps masks apart. */
export function richFrame(D, kind, t, id) {
  if (kind === 'scene') return sceneSvg(D, t);
  const dur = (RICH.find((r) => r[0] === kind) || [])[4] || 1000, u = cl(t / dur);
  if (kind === 'lighton') return lightSvg(D, lightOn(u), id, u <= 0);
  if (kind === 'lightoff') return lightSvg(D, lightOff(u), id, u >= 1);
  const v = kind === 'lock' ? u : 1 - u;
  return v >= 1 && kind === 'lock' ? P(D.lock) : lockSvg(D, lockLift(v), id);
}
/** How big the scene card's badge is at [t] ms (0 until it pops in). */
export const badgeAt = (t) => Math.max(0, popA(cl((t - SCENE.morph - SCENE.popAt) / SCENE.popMs)));

export const POSES = [
  ['idle', 'Idle', 'Two squircles', 'Waiting. The two squircles slide together and apart along the diagonal, 4 seconds a cycle, up to 55% closer.'],
  ['ready', 'Ready', 'Microphone', 'On the phone, waiting for the mic. A microphone that breathes 5%, 3 seconds a cycle.'],
  ['listening', 'Listening', 'Stop button', 'A stop button: one rounded square that pulses 7% every 1.4 seconds and swells with the voice.'],
  ['thinking', 'Thinking', 'Two squircles', 'The two squircles trade size, one growing 17.5% as the other shrinks, 1.2 seconds a cycle.'],
  ['speaking', 'Speaking', 'Equaliser bars', 'Two equaliser bars whose heights trade 25% either way, 0.7 seconds a cycle.'],
];

const frame = (kind, pose) => `<div class="cframe ${kind}"><svg viewBox="0 0 200 200" aria-hidden="true"><path data-pose="${pose}" fill="#fff" fill-rule="evenodd"/></svg></div>`;

export function animationsHtml(ctx) {
  const tone = toneVars(ctx, 'tasks');
  const card = ([pose, title, tag, text]) => `<article class="tcard glow" style="${tone}"><div class="wc-h"><h2>${title}</h2><span class="wc-p">${tag}</span></div><p class="sub">${text}</p>
    <div class="cdevs"><figure>${frame('phone', pose)}<figcaption>Phone</figcaption></figure><figure>${frame('watch', pose)}<figcaption>Watch</figcaption></figure><figure>${frame('sat', pose)}<figcaption>Satellite</figcaption></figure></div></article>`;
  const morph = `<article class="tcard glow" style="${tone}"><div class="wc-h"><h2>Answer card</h2><span class="wc-p">Mark to symbol</span></div><p class="sub">When he shows a card the mark fades and shrinks to 35% while turning 25 degrees, and the card's symbol grows in over 450 milliseconds. Shown here with the energy card.</p>
    <div class="cdevs"><figure><div class="cframe phone" data-morph="1"><svg viewBox="0 0 200 200" aria-hidden="true" class="m1"><path data-pose="idle" fill="#fff" fill-rule="evenodd"/></svg><span class="m2">${ic('bolt', 24)}</span></div><figcaption>Phone</figcaption></figure></div></article>`;
  const rich = ([kind, title, tag, text]) => `<article class="tcard glow" style="${tone}"><div class="wc-h"><h2>${title}</h2><span class="wc-p">${tag}</span></div><p class="sub">${text}</p>
    <div class="cdevs"><figure><div class="rich" data-rich="${kind}"><svg viewBox="0 0 200 200" aria-hidden="true"><g class="rg"></g></svg>${kind === 'scene' ? `<span class="rbadge">${ic('palette', 24)}</span><span class="rname"><b>Cyber Fidelity</b>Hayley's Bedroom Ambiance</span>` : ''}</div><figcaption>Phone</figcaption></figure></div></article>`;
  const pill = (icon, text, key) => `<div class="hl"><span class="pi" style="background:${circ(ctx, key)}">${ic(icon, 18)}</span><span>${text}</span></div>`;
  return `<div class="stack"><div class="hls">${pill('animation-play', `<b>${POSES.length + 1 + RICH.length}</b> animations`, 'tasks')}${pill('watch', 'Phone, watch and satellite', 'media')}${pill('eye', 'View only', 'ok')}</div>
    <div class="hdg anigrid">${POSES.map(card).join('')}${morph}${RICH.map(rich).join('')}</div></div>`;
}

/** Draws the page and plays the animations until the page is left (a cleanup is registered), still when the person asks the device for less motion. */
export function renderAnimations(el, ctx) {
  el.innerHTML = animationsHtml(ctx);
  let D = null;
  fetch(new URL('../scene-morph.json', import.meta.url)).then((r) => r.json()).then((d) => { D = prep(d); }).catch(() => { /* the five cards stay empty */ });
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  let live = true, raf = 0;
  const tick = (now) => {
    if (!live) return;
    const t = still ? 0 : now;
    el.querySelectorAll('[data-pose]').forEach((p) => p.setAttribute('d', markPath(p.dataset.pose, t)));
    el.querySelectorAll('[data-morph]').forEach((m) => { const k = morphAt(t), a = m.querySelector('.m1'), b = m.querySelector('.m2'); a.style.opacity = 1 - k; a.style.transform = `scale(${1 - 0.65 * k}) rotate(${25 * k}deg)`; b.style.opacity = k; b.style.transform = `scale(${0.35 + 0.65 * k}) rotate(${-25 * (1 - k)}deg)`; });
    if (D) el.querySelectorAll('[data-rich]').forEach((m, i) => {
      const kind = m.dataset.rich, dur = (RICH.find((r) => r[0] === kind) || [])[4] || 1000, cycle = dur + 2400 + (kind === 'scene' ? 600 : 0);
      // Starts a little after the loop begins, plays, then rests on its last frame; reduced motion shows the last frame.
      const ms = still ? dur : Math.min(dur, Math.max(0, (t % cycle) - 700));
      m.querySelector('.rg').innerHTML = richFrame(D, kind, ms, `rm${i}`);
      const bd = m.querySelector('.rbadge'), nm = m.querySelector('.rname');
      if (bd) { const k = badgeAt(ms); bd.style.transform = `scale(${k})`; bd.style.opacity = k > 0 ? 1 : 0; }
      if (nm) nm.style.opacity = String(cl((ms - SCENE.morph - 350) / 300));
    });
    if (!still) raf = requestAnimationFrame(tick);
  };
  raf = requestAnimationFrame(tick);
  (ctx.cleanups ||= []).push(() => { live = false; cancelAnimationFrame(raf); });
}
