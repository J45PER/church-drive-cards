#!/usr/bin/env node
// The Clive Manager website's own mark: the house's shield (cd:shield) with the dashboard panels (cd:view-dashboard) cut out of its middle, in the same family as Clive Admin's
// logo (the shield with Clive's mark cut out). It is only the Manager site's mark on Home; the website's own logo is the Admin app's. Writes MANAGER_LOGO_PATH into web/manager/logo.js between the markers.   node tools/gen-manager-logo.mjs
import { readFileSync, writeFileSync } from 'node:fs';

const icons = JSON.parse(readFileSync('design/clive/house-icons.json', 'utf8')).icons;
const pathOf = (name) => /d='([^']*)'/.exec(icons[name].p)[1];
const pts = (d) => [...d.matchAll(/([MLZ])\s*(?:(-?\d+\.?\d*),(-?\d+\.?\d*))?/g)];
const bounds = (d) => { const xy = [...d.matchAll(/(-?\d+\.?\d*),(-?\d+\.?\d*)/g)].map((m) => [Number(m[1]), Number(m[2])]);
  const xs = xy.map((p) => p[0]), ys = xy.map((p) => p[1]); return { x0: Math.min(...xs), x1: Math.max(...xs), y0: Math.min(...ys), y1: Math.max(...ys) }; };
const shield = pathOf('cd:shield'), sliders = pathOf('cd:view-dashboard');
const sb = bounds(shield), lb = bounds(sliders);
const MIDDLE = [(sb.x0 + sb.x1) / 2, sb.y0 + (sb.y1 - sb.y0) * 0.46];   // the middle of the shield's wide part
const K = ((sb.x1 - sb.x0) * 0.5) / (lb.x1 - lb.x0);                        // the panels are half the shield's width
const move = (d) => d.replace(/(-?\d+\.?\d*),(-?\d+\.?\d*)/g, (_, x, y) => `${(MIDDLE[0] + (Number(x) - (lb.x0 + lb.x1) / 2) * K).toFixed(1)},${(MIDDLE[1] + (Number(y) - (lb.y0 + lb.y1) / 2) * K).toFixed(1)}`);
const d = `${shield} ${move(sliders)}`;
const file = 'web/manager/logo.js';
let text = readFileSync(file, 'utf8');
const block = `// manager-logo:start (written by tools/gen-manager-logo.mjs)\nexport const MANAGER_LOGO_PATH = '${d}';\nexport const MANAGER_LOGO_VIEWBOX = '${Math.floor(sb.x0) - 2} ${Math.floor(sb.y0) - 2} ${Math.ceil(sb.x1 - sb.x0) + 4} ${Math.ceil(sb.y1 - sb.y0) + 4}';\n// manager-logo:end`;
text = /\/\/ manager-logo:start[\s\S]*\/\/ manager-logo:end/.test(text) ? text.replace(/\/\/ manager-logo:start[\s\S]*\/\/ manager-logo:end/, block) : `${text.trimEnd()}\n\n${block}\n`;
writeFileSync(file, text);
console.log(`Manager logo written: ${d.length} characters`);
