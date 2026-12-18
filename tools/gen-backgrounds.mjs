#!/usr/bin/env node
// Makes design/clive/backgrounds.json: the eleven page designs of the Background setting (docs/BACKGROUNDS.md), each drawn twice, once for a
// phone (200 x 412) and once wide (640 x 360, for the Home Assistant dashboard and the Manager website), so nothing is stretched.
// A design is a list of shapes [path data, opacity]: drawn in the page's ink at that opacity over the background colour, so each design
// takes whatever colour sits behind it. Everything is deterministic (a fixed seed), so CI can check the file with --check.
//
//   node tools/gen-backgrounds.mjs           writes design/clive/backgrounds.json
//   node tools/gen-backgrounds.mjs --check   fails when the file is out of date

import { readFileSync, writeFileSync, existsSync } from 'node:fs';

const OUT = 'design/clive/backgrounds.json';
const SIZES = { phone: [200, 412], wide: [640, 360] };
const f = (n) => Math.round(n * 10) / 10;

function rng(seed) {
  let s = seed;
  return () => { s = (s * 9301 + 49297) % 233280; return s / 233280; };
}

const P = (pts) => 'M' + pts.map((p) => `${f(p[0])} ${f(p[1])}`).join('L') + 'Z';
const rot = (x, y, cx, cy, deg) => {
  const a = (deg * Math.PI) / 180, c = Math.cos(a), s = Math.sin(a);
  return [cx + (x - cx) * c - (y - cy) * s, cy + (x - cx) * s + (y - cy) * c];
};

/** Scales the points of a hand-drawn absolute path written for 200 x 412 to W x H (soft shapes bend gracefully, so this is fine for the flows). */
function scalePath(d, W, H) {
  const sx = W / 200, sy = H / 412;
  const out = [];
  const re = /([MLCQVHZ])([^MLCQVHZ]*)/g;
  let m;
  while ((m = re.exec(d))) {
    const cmd = m[1];
    const nums = m[2].trim() ? m[2].trim().split(/[\s,]+/).map(Number) : [];
    if (cmd === 'H') out.push('H' + f(nums[0] * sx));
    else if (cmd === 'V') out.push('V' + f(nums[0] * sy));
    else if (cmd === 'Z') out.push('Z');
    else {
      const sc = nums.map((n, i) => f(n * (i % 2 === 0 ? sx : sy)));
      out.push(cmd + sc.join(' '));
    }
  }
  return out.join('');
}

// ---- the flows: soft wave layers, hand drawn once (200 x 412) and bent to fit ---------------------------------------------------------
const FLOWS = {
  drift: [
    ['M0 60C60 30 120 90 200 40V0H0Z', 0.18], ['M200 90C140 130 100 190 140 260C170 320 120 370 200 412V90Z', 0.5],
    ['M0 150C50 180 70 250 40 310C20 350 50 390 0 412Z', 0.3], ['M60 412C70 340 140 310 130 230C124 180 170 150 200 140V412Z', 0.2],
  ],
  tide: [
    ['M0 0H200V118C152 86 104 150 60 120C32 101 12 110 0 128Z', 0.2], ['M0 168C62 136 112 206 200 152V300C142 334 90 272 40 302C20 314 8 332 0 344Z', 0.42],
    ['M0 330C42 308 72 362 122 350C162 340 186 372 200 382V412H0Z', 0.3], ['M120 0C150 40 190 40 200 70V0Z', 0.35],
  ],
  dune: [
    ['M200 0V230C158 210 116 168 124 112C132 62 168 22 200 0Z', 0.32], ['M0 120C44 140 70 196 52 252C38 296 8 316 0 322Z', 0.22],
    ['M0 412V300C48 290 92 330 120 372C130 388 142 402 150 412Z', 0.46], ['M200 412V330C176 334 160 356 158 380C157 394 160 404 164 412Z', 0.28],
    ['M70 0C60 40 84 70 120 70C84 80 60 110 66 150C50 110 20 90 0 90V0Z', 0.16],
  ],
};

function cove(W, H) {
  const out = [], lv = [0.5, 0.28, 0.14];
  for (let k = 0; k < 4; k++) {
    const top = [], bot = [];
    for (let x = -10; x <= W + 10; x += W / 40) {
      const base = (60 + k * 84) * (H / 412);
      top.push([x, base + (34 * H / 412) * Math.sin((x / W) * Math.PI * 1.2 + k * 0.8) - (x / W) * 200 * 0.28 * (H / 412)]);
      bot.push([x, base + 44 * (H / 412) + (34 * H / 412) * Math.sin((x / W) * Math.PI * 1.2 + k * 0.8 + 0.4) - (x / W) * 200 * 0.28 * (H / 412) + 18 * (H / 412)]);
    }
    out.push([P([...top, ...bot.reverse()]), lv[k % 3]]);
  }
  return out;
}

function band(W, yc, amp, fq, ph, th, tilt = 0) {
  const top = [], bot = [];
  for (let x = -W * 0.6; x <= W * 1.6; x += W / 40) {
    const y = yc + amp * Math.sin((x / W) * Math.PI * fq + ph) + tilt * (x - W / 2);
    top.push([x, y - th / 2]); bot.push([x, y + th / 2]);
  }
  return P([...top, ...bot.reverse()]);
}

function groove(W, H) {
  const out = [], lv = [0.46, 0.2, 0], n = Math.round(H / 34), step = (H + 60) / n, cur = [];
  for (let k = 0; k <= n; k++) {
    const c = [];
    for (let x = -10; x <= W + 10; x += W / 50) {
      c.push([x, k * step - 30 + 26 * Math.sin((x / W) * Math.PI * 2.6 + k * 0.5) + 11 * Math.sin((x / W) * Math.PI * 5.2 + k * 0.9) + (x / W) * 24]);
    }
    cur.push(c);
  }
  for (let k = 0; k < n; k++) {
    const o = lv[k % 3];
    if (!o) continue;
    out.push([P([...cur[k], ...cur[k + 1].slice().reverse()]), o]);
  }
  return out;
}

function ripple(W, H) {
  const out = [], n = Math.round(H / 52);
  for (let k = 0; k <= n; k++) out.push([band(W, k * (H + 60) / n - 10, 30, 2.1, k * 0.7, 92), 0.2]);
  return out;
}

function facet(W, H) {
  const r = rng(11), cols = Math.max(5, Math.round(W / 28)), rows = Math.max(7, Math.round(H / 29)), sx = W / (cols - 1), sy = H / (rows - 1), pts = [];
  const lv = [0, 0.1, 0.2, 0.34, 0.5, 0.68], out = [];
  for (let i = 0; i < rows; i++) {
    pts.push([]);
    for (let j = 0; j < cols; j++) {
      const edge = j === 0 || j === cols - 1 || i === 0 || i === rows - 1;
      pts[i].push([j * sx + (edge ? 0 : (r() - 0.5) * sx * 0.7), i * sy + (edge ? 0 : (r() - 0.5) * sy * 0.7)]);
    }
  }
  for (let i = 0; i < rows - 1; i++) {
    for (let j = 0; j < cols - 1; j++) {
      const a = pts[i][j], b = pts[i][j + 1], c = pts[i + 1][j + 1], d = pts[i + 1][j];
      const tris = r() < 0.5 ? [[a, b, c], [a, c, d]] : [[a, b, d], [b, c, d]];
      for (const t of tris) {
        const o = lv[Math.floor(r() * lv.length)];
        if (o) out.push([P(t), o]);
      }
    }
  }
  return out;
}

function ribbon(W, H) {
  const out = [];
  const mk = (p, o, wmax) => {
    const L = [], R = [];
    for (let i = 0; i <= 44; i++) {
      const t = i / 44, m = 1 - t;
      const x = m ** 3 * p[0][0] + 3 * m * m * t * p[1][0] + 3 * m * t * t * p[2][0] + t ** 3 * p[3][0];
      const y = m ** 3 * p[0][1] + 3 * m * m * t * p[1][1] + 3 * m * t * t * p[2][1] + t ** 3 * p[3][1];
      const dx = 3 * m * m * (p[1][0] - p[0][0]) + 6 * m * t * (p[2][0] - p[1][0]) + 3 * t * t * (p[3][0] - p[2][0]);
      const dy = 3 * m * m * (p[1][1] - p[0][1]) + 6 * m * t * (p[2][1] - p[1][1]) + 3 * t * t * (p[3][1] - p[2][1]);
      const l = Math.hypot(dx, dy) || 1, w = (Math.sin(Math.PI * t) * 0.85 + 0.15) * wmax;
      L.push([x - (dy / l) * w, y + (dx / l) * w]); R.push([x + (dy / l) * w, y - (dx / l) * w]);
    }
    out.push([P([...L, ...R.reverse()]), o]);
  };
  const u = (a, b) => [a * W / 200, b * H / 412], k = Math.min(W / 200, H / 412) * (W > H ? 1.25 : 1);
  mk([u(-40, 60), u(90, -60), u(120, 250), u(250, 150)], 0.45, 46 * k);
  mk([u(-40, 330), u(60, 190), u(160, 470), u(260, 300)], 0.5, 52 * k);
  mk([u(60, -40), u(-70, 160), u(210, 230), u(110, 470)], 0.3, 40 * k);
  mk([u(210, 20), u(120, 110), u(260, 220), u(150, 300)], 0.24, 26 * k);
  return out;
}

function melt(W, H) {
  const out = [];
  const stem = (x, w, y0, y1, o, down) => {
    const r = Math.min(w / 2, 40), x1 = x + w;
    if (down) {
      const bot = y1 - r;
      out.push([`M${f(x)} ${f(y0 - 40)}H${f(x1)}V${f(bot)}A${f(r)} ${f(r)} 0 0 1 ${f(x)} ${f(bot)}Z`, o]);
    } else {
      const top = y0 + r;
      out.push([`M${f(x)} ${f(y1 + 40)}H${f(x1)}V${f(top)}A${f(r)} ${f(r)} 0 0 0 ${f(x)} ${f(top)}Z`, o]);
    }
  };
  const cap = (x, y, w, h, o) => {
    const r = w / 2;
    out.push([`M${f(x)} ${f(y + r)}A${f(r)} ${f(r)} 0 0 1 ${f(x + w)} ${f(y + r)}V${f(y + h - r)}A${f(r)} ${f(r)} 0 0 1 ${f(x)} ${f(y + h - r)}Z`, o]);
  };
  const r = rng(3), cols = Math.max(5, Math.round(W / 38)), cw = W / cols, ho = H / 412;
  for (let i = 0; i < cols; i++) {
    const wd = cw * (0.45 + r() * 0.45), x = i * cw + (cw - wd) / 2 + (r() - 0.5) * cw * 0.2, top = r() < 0.55, big = r() < 0.5;
    if (top) {
      const len = (60 + r() * 190) * ho;
      stem(x, wd, 0, len, big ? 0.5 : 0.3, true);
      if (r() < 0.7) cap(x + wd / 2 - 6, len + 8 * ho, 12, (14 + r() * 30) * ho, 0.22);
    } else {
      const len = (60 + r() * 150) * ho;
      stem(x, wd, H - len, H, big ? 0.5 : 0.3, false);
      if (r() < 0.7) cap(x + wd / 2 - 6, H - len - 8 * ho - 34 * ho, 12, (14 + r() * 24) * ho, 0.22);
    }
  }
  return out;
}

function prism(W, H) {
  const out = [], cols = Math.max(13, Math.round(W / 15)), sz = W / cols, rows = Math.ceil(H / sz) + 1;
  const ss = (t) => { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); };
  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      const cx = c * sz + sz / 2, cy = r * sz + sz / 2, t = ss((cx / W * 0.55 + cy / H * 0.95 - 0.18) / 0.9);
      if (t < 0.06) continue;
      const s = sz * (0.14 + 0.8 * t), up = (r + c) % 2 === 0, x = cx - s / 2, y = cy - s / 2;
      out.push([up ? P([[x, y + s], [x + s, y + s], [x + s / 2, y]]) : P([[x, y], [x + s, y], [x + s / 2, y + s]]), f(0.34 + 0.5 * t) * 1]);
    }
  }
  return out;
}

function quilt(W, H) {
  const r = rng(5), sz = Math.max(30, Math.min(W, H) / 6), lv = [0.14, 0.3, 0.52, 0.8], out = [], cx0 = W / 2, cy0 = H / 2;
  const n = Math.ceil(Math.hypot(W, H) / sz / 2) + 1;
  const R = (x, y) => rot(x, y, cx0, cy0, 45);
  for (let i = -n; i <= n; i++) {
    for (let j = -n; j <= n; j++) {
      const x = cx0 + i * sz - sz / 2, y = cy0 + j * sz - sz / 2;
      const k = Math.floor(r() * 4), base = r() < 0.55 ? lv[Math.floor(r() * 2)] : 0, disc = lv[1 + Math.floor(r() * 3)], kind = r();
      const corners = [R(x, y), R(x + sz, y), R(x + sz, y + sz), R(x, y + sz)];
      // keep only cells that touch the page
      const xs = corners.map((c) => c[0]), ys = corners.map((c) => c[1]);
      if (Math.max(...xs) < -2 || Math.min(...xs) > W + 2 || Math.max(...ys) < -2 || Math.min(...ys) > H + 2) continue;
      if (base) out.push([P(corners), base]);
      const rc = k; // which corner the quarter circle grows from
      const cs = [[x, y], [x + sz, y], [x + sz, y + sz], [x, y + sz]];
      if (kind < 0.7) {
        const c0 = cs[rc], c1 = cs[(rc + 1) % 4], c3 = cs[(rc + 3) % 4];
        const a = R(c1[0], c1[1]), b = R(c3[0], c3[1]), c = R(c0[0], c0[1]);
        out.push([`M${f(c[0])} ${f(c[1])}L${f(a[0])} ${f(a[1])}A${f(sz)} ${f(sz)} 0 0 1 ${f(b[0])} ${f(b[1])}Z`, disc]);
      } else if (kind < 0.88) {
        const c0 = cs[rc], c1 = cs[(rc + 1) % 4];
        const mid = [(c0[0] + c1[0]) / 2, (c0[1] + c1[1]) / 2], dirx = ((cs[(rc + 3) % 4][0] - c0[0]) + 0) / 1, diry = (cs[(rc + 3) % 4][1] - c0[1]);
        const a = R(c0[0], c0[1]), b = R(c1[0], c1[1]);
        void mid; void dirx; void diry;
        out.push([`M${f(a[0])} ${f(a[1])}L${f(b[0])} ${f(b[1])}A${f(sz / 2)} ${f(sz / 2)} 0 0 0 ${f(a[0])} ${f(a[1])}Z`, disc]);
      } else {
        const a = R(cs[rc][0], cs[rc][1]), b = R(cs[(rc + 1) % 4][0], cs[(rc + 1) % 4][1]), c = R(cs[(rc + 2) % 4][0], cs[(rc + 2) % 4][1]);
        out.push([P([a, b, c]), lv[2]]);
      }
    }
  }
  return out;
}

const DESIGNS = [
  ['drift', 'Drift', (W, H) => FLOWS.drift.map(([d, o]) => [scalePath(d, W, H), o])],
  ['tide', 'Tide', (W, H) => FLOWS.tide.map(([d, o]) => [scalePath(d, W, H), o])],
  ['dune', 'Dune', (W, H) => FLOWS.dune.map(([d, o]) => [scalePath(d, W, H), o])],
  ['cove', 'Cove', cove],
  ['groove', 'Groove', groove],
  ['ripple', 'Ripple', ripple],
  ['facet', 'Facet', facet],
  ['ribbon', 'Ribbon', ribbon],
  ['melt', 'Melt', melt],
  ['prism', 'Prism', prism],
  ['quilt', 'Quilt', quilt],
];

const out = {
  version: 1,
  note: 'Page designs for the Background setting (docs/BACKGROUNDS.md). Made by tools/gen-backgrounds.mjs. Each design has a phone drawing (200 x 412) and a wide one (640 x 360) as shapes [path, opacity], drawn in the page ink over the background colour.',
  designs: DESIGNS.map(([id, name, make]) => ({
    id, name,
    ...Object.fromEntries(Object.entries(SIZES).map(([key, [W, H]]) => [key, { w: W, h: H, shapes: make(W, H).map(([d, o]) => [d, Math.round(o * 100) / 100]) }])),
  })),
};
const text = JSON.stringify(out) + '\n';

if (process.argv.includes('--check')) {
  if (!existsSync(OUT) || readFileSync(OUT, 'utf8') !== text) {
    console.error(`${OUT} is out of date: run node tools/gen-backgrounds.mjs`);
    process.exit(1);
  }
  console.log(`${OUT} is up to date`);
} else {
  writeFileSync(OUT, text);
  console.log(`${OUT}: ${out.designs.length} designs, ${(text.length / 1024).toFixed(0)} KB`);
}
