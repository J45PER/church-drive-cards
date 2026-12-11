// Bakes the Clive-logo-to-clock morph into companion/android/app/src/main/assets/clock-morph.json, so the phone plays the real morph engine's frames
// (design/clive/icon-morphs.html, MorphKit) without porting the engine. Needs Playwright (available here as `require('playwright')`).
// Run again whenever the engine or the 'clock' recipe changes:  node tools/bake-clock-morph.mjs
import { readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
const require = createRequire(import.meta.url);
const { chromium } = require('playwright');

const html = readFileSync('design/clive/icon-morphs.html', 'utf8');
const a = html.indexOf('  var MK = (function () {');
let b = html.indexOf('  var MARK = MK.withUO'); b = html.indexOf('\n', b);
const engine = html.slice(a, b);
// ICONS is a JSON object literal: take it by matching braces (outside strings).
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
const out = await page.evaluate(({ clock, FRAMES }) => {
  const tr = MK.track(MARK, MK.shapeSet(clock.map((d) => ({ d, a: 1 }))), MK.recipeFor('clock'));
  const frames = [];
  for (let i = 0; i < FRAMES; i++) {
    const g = MK.run(tr, i / (FRAMES - 1));
    if (g.__clip) throw new Error('the clock morph uses a clip; the app draws plain polygons only');
    frames.push(Object.keys(g).map((k) => ({ a: parseFloat(k.charAt(0) === 'c' ? k.slice(1) : k), d: g[k].join(' ').replace(/(\d+\.\d)\d*/g, '$1') })));
  }
  return frames;
}, { clock: icons.clock, FRAMES });
await browser.close();
writeFileSync('companion/android/app/src/main/assets/clock-morph.json', JSON.stringify({ viewBox: 200, ms: 1100, frames: out }));
console.log('frames', out.length, 'bytes', JSON.stringify(out).length);
