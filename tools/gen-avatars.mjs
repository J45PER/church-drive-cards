// Turns the avatar drawings (tools/avatar-art.mjs, SVG strings) into design/clive/avatars.json: a list of shapes per avatar as path data with colour
// tokens, so the Android apps can draw them with no SVG library. `node tools/gen-avatars.mjs --check` fails when the file is out of date (CI), without writing.
import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { AV, PALETTE } from './avatar-art.mjs';

const OUT = 'design/clive/avatars.json';
const num = (v, d = 0) => (v === undefined ? d : Number(v));
const r2 = (n) => Math.round(n * 100) / 100;

const rectPath = (a) => {
  const x = num(a.x), y = num(a.y), w = num(a.width), h = num(a.height), rx = Math.min(num(a.rx), w / 2, h / 2);
  if (!rx) return `M${x},${y}H${r2(x + w)}V${r2(y + h)}H${x}Z`;
  return `M${r2(x + rx)},${y}H${r2(x + w - rx)}A${rx},${rx} 0 0 1 ${r2(x + w)},${r2(y + rx)}V${r2(y + h - rx)}A${rx},${rx} 0 0 1 ${r2(x + w - rx)},${r2(y + h)}H${r2(x + rx)}A${rx},${rx} 0 0 1 ${x},${r2(y + h - rx)}V${r2(y + rx)}A${rx},${rx} 0 0 1 ${r2(x + rx)},${y}Z`;
};
const ellipsePath = (cx, cy, rx, ry) => `M${r2(cx - rx)},${cy}A${rx},${ry} 0 1 0 ${r2(cx + rx)},${cy}A${rx},${ry} 0 1 0 ${r2(cx - rx)},${cy}Z`;
const polyPath = (pts) => 'M' + pts.trim().split(/\s+/).map((p) => p.replace(',', ',')).join('L') + 'Z';

const attrsOf = (text) => { const out = {}; for (const m of text.matchAll(/([\w-]+)="([^"]*)"/g)) out[m[1]] = m[2]; return out; };
const transformOf = (text, base) => {
  let [tx, ty, s] = base;
  for (const m of (text || '').matchAll(/(translate|scale)\(([^)]*)\)/g)) {
    const v = m[2].trim().split(/[\s,]+/).map(Number);
    if (m[1] === 'translate') { tx += s * v[0]; ty += s * (v[1] ?? 0); } else s *= v[0];
  }
  return [r2(tx), r2(ty), r2(s * 1e4) / 1e4];
};

function convert(svg) {
  const clips = {}, shapes = [];
  const stack = [{ t: [0, 0, 1], clip: [], inherit: {} }];
  let inClip = null;
  for (const m of svg.matchAll(/<(\/?)([a-zA-Z]+)([^>]*?)(\/?)>/g)) {
    const [, closing, tag, rest, selfClose] = m;
    const a = attrsOf(rest);
    if (tag === 'defs') continue;
    if (tag === 'clipPath') { if (closing) inClip = null; else { inClip = a.id; clips[inClip] = []; } continue; }
    if (tag === 'g') {
      if (closing) { stack.pop(); continue; }
      const top = stack[stack.length - 1];
      const clip = a['clip-path'] ? [...top.clip, clips[a['clip-path'].match(/#([\w-]+)/)[1]]] : top.clip;
      const inherit = { ...top.inherit };
      for (const k of ['stroke', 'stroke-width', 'stroke-linecap', 'stroke-linejoin', 'opacity']) if (a[k] !== undefined) inherit[k] = a[k];
      stack.push({ t: transformOf(a.transform, top.t), clip, inherit });
      continue;
    }
    if (closing) continue;
    let d;
    if (tag === 'rect') d = rectPath(a);
    else if (tag === 'circle') d = ellipsePath(num(a.cx), num(a.cy), num(a.r), num(a.r));
    else if (tag === 'ellipse') d = ellipsePath(num(a.cx), num(a.cy), num(a.rx), num(a.ry));
    else if (tag === 'polygon') d = polyPath(a.points);
    else if (tag === 'path') d = a.d;
    else continue;
    if (inClip) { clips[inClip].push(d); continue; }
    const top = stack[stack.length - 1];
    const all = { ...top.inherit, ...a };
    const opacity = all.opacity === undefined ? 1 : Number(all.opacity);
    if (opacity === 0) continue;
    const stroke = all.stroke && all.stroke !== 'none' ? all.stroke : null;
    const fill = all.fill === 'none' || (all.fill === undefined && stroke) ? null : (all.fill || '#000000');
    const t = transformOf(a.transform, top.t);
    const shape = { d };
    if (fill) shape.f = fill;
    if (stroke) { shape.s = stroke; shape.w = num(all['stroke-width'], 1); if (all['stroke-linecap']) shape.c = all['stroke-linecap']; if (all['stroke-linejoin']) shape.j = all['stroke-linejoin']; }
    if (opacity !== 1) shape.o = opacity;
    const own = a['clip-path'] ? [...top.clip, clips[a['clip-path'].match(/#([\w-]+)/)[1]]] : top.clip;
    if (own.length) shape.k = own.map((c) => c.join(' '));
    if (t[0] || t[1] || t[2] !== 1) shape.t = t;
    shapes.push(shape);
  }
  return shapes;
}

const avatars = AV.map((a) => ({ id: a.n.toLowerCase().replace(/[^a-z0-9]+/g, '-'), name: a.n, group: a.g, shapes: convert(a.f(PALETTE)) }));
const text = JSON.stringify({ version: 1, size: 100, avatars });
if (process.argv.includes('--check')) {
  if (!existsSync(OUT) || readFileSync(OUT, 'utf8') !== text + '\n') { console.error(`${OUT} is out of date: run node tools/gen-avatars.mjs`); process.exit(1); }
} else {
  writeFileSync(OUT, text + '\n');
  console.log(`${OUT}: ${avatars.length} avatars, ${(text.length / 1024).toFixed(0)} KB`);
}
