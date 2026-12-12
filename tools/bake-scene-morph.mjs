// Bakes the scene card's icon into companion/android/app/src/main/assets/scene-morph.json: Clive's logo morphing into the unlit bulb (the real morph engine's
// frames, design/clive/icon-morphs.html, recipe 'bulb') plus the pieces the card then animates by hand: the unlit bulb's body and base, the lit bulb's
// globe and base, and its five rays in clockwise order from the top. Everything is in the 200 unit icon grid.
// Also copied to web/manager/scene-morph.json for the Manager's Animations page.
// Run again whenever the engine, the 'bulb' recipe or the bulb icons change:  node tools/bake-scene-morph.mjs
import { readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
const require = createRequire(import.meta.url);
const { chromium } = require('playwright');

const html = readFileSync('design/clive/icon-morphs.html', 'utf8');
const a = html.indexOf('  var MK = (function () {');
let b = html.indexOf('  var MARK = MK.withUO'); b = html.indexOf('\n', b);
const engine = html.slice(a, b);
const start = html.indexOf('var ICONS = ') + 'var ICONS = '.length;
let depth = 0, end = start, inStr = false;
for (let i = start; i < html.length; i++) {
  const c = html[i];
  if (inStr) { if (c === '\\') i++; else if (c === '"') inStr = false; continue; }
  if (c === '"') inStr = true; else if (c === '{') depth++; else if (c === '}' && --depth === 0) { end = i + 1; break; }
}
const icons = JSON.parse(html.slice(start, end));
const FRAMES = 60;

const browser = await chromium.launch();
const page = await browser.newPage();
await page.setContent('<svg id="s" xmlns="http://www.w3.org/2000/svg"></svg><script>' + engine + '</script>');
const out = await page.evaluate(({ bulb, lit, off, FRAMES }) => {
  const rings = (list) => MK.shapeSet(list.map((d) => ({ d, a: 1 })));
  const RB = rings(bulb), RL = rings(lit);
  const tr = MK.track(MARK, RB, MK.recipeFor('bulb'));
  const frames = [];
  for (let i = 0; i < FRAMES; i++) {
    const g = MK.run(tr, i / (FRAMES - 1));
    if (g.__clip) throw new Error('the bulb morph uses a clip; the app draws plain polygons only');
    frames.push(Object.keys(g).map((k) => ({ a: parseFloat(k.charAt(0) === 'c' ? k.slice(1) : k), d: g[k].join(' ').replace(/(\d+\.\d)\d*/g, '$1') })));
  }
  const bb = (r) => { let x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9; r.pts.forEach((q) => { x0 = Math.min(x0, q[0]); x1 = Math.max(x1, q[0]); y0 = Math.min(y0, q[1]); y1 = Math.max(y1, q[1]); }); return { cx: (x0 + x1) / 2, cy: (y0 + y1) / 2, y0 }; };
  const pd = (r) => 'M' + r.pts.map((q) => q[0].toFixed(1) + ',' + q[1].toFixed(1)).join(' L') + ' Z';
  const byA = RB.slice().sort((x, y) => Math.abs(y.area) - Math.abs(x.area));
  const lBy = RL.slice().sort((x, y) => Math.abs(y.area) - Math.abs(x.area));
  const globe = lBy[0], rest = lBy.slice(1), litBase = rest.find((r) => bb(r).y0 > 150);
  const ang = (r) => { const b = bb(r); const t = Math.atan2(b.cx - 100, -(b.cy - 100)); return t < 0 ? t + 2 * Math.PI : t; };
  const rays = rest.filter((r) => r !== litBase).sort((x, y) => ang(x) - ang(y));
  if (byA.length !== 2 || !litBase || rays.length !== 5) throw new Error('the bulb icons changed shape: expected a body and a base, and a globe, a base and five rays');
  const ROFF = rings(off).slice().sort((x, y) => Math.abs(y.area) - Math.abs(x.area));
  const ringBase = ROFF.find((r) => bb(r).y0 > 150), ringParts = ROFF.filter((r) => r !== ringBase);
  if (!ringBase || ringParts.length !== 2) throw new Error('the unlit bulb icon changed shape: expected a ring (outer and inner) and a base');
  return { frames, ringOuter: pd(ringParts[0]), ringInner: pd(ringParts[1]), ringBase: pd(ringBase), body: pd(byA[0]), base: pd(byA[1]), globe: pd(globe), litBase: pd(litBase), rays: rays.map(pd) };
}, { bulb: icons.bulb, lit: icons['bulb-lit'], off: icons['bulb-off'], FRAMES });
await browser.close();
const baked = JSON.stringify({ viewBox: 200, ms: 1100, ...out, lock: icons.lock.join(' ') });
writeFileSync('companion/android/app/src/main/assets/scene-morph.json', baked);
// The Manager's Animations page plays the same pieces.
writeFileSync('web/manager/scene-morph.json', baked);
console.log('frames', out.frames.length, 'rays', out.rays.length);
