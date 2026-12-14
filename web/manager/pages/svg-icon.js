// Turns an uploaded SVG into a Church Drive icon: one single-colour even-odd path on the 200 unit grid (so it takes the app's colour, scales, and is drawn
// the same way in the apps, Home Assistant and the website). Pure, with no browser needed, so it can be tested.
// Supported: path, rect, circle, ellipse, polygon, polyline, and groups or elements with translate / scale / matrix (no rotation or skew).
// Not supported, and said so: outlines (strokes), text, images, gradients and clip paths. Open shapes are closed (a fill is what is drawn).

const num = (s) => Number.parseFloat(s);
const r1 = (n) => (Math.round(n * 10) / 10).toString();
const MAX = 150, GRID = 200;   // the glyph is fitted into the middle 150 of the 200 grid, as the set's own icons are

function attrsOf(text) {
  const out = {}; const re = /([\w:.-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')/g; let m;
  while ((m = re.exec(text))) out[m[1]] = m[2] ?? m[3];
  if (out.style) for (const part of out.style.split(';')) { const i = part.indexOf(':'); if (i > 0) out[part.slice(0, i).trim()] = part.slice(i + 1).trim(); }
  return out;
}

/** A transform attribute as a scale-and-move matrix {sx, sy, tx, ty}, or null when it rotates or skews. */
function matrixOf(t, base) {
  let m = { ...base };
  const re = /(translate|scale|matrix|rotate|skewX|skewY)\s*\(([^)]*)\)/g; let x;
  while ((x = re.exec(t || ''))) {
    const a = x[2].split(/[\s,]+/).filter(Boolean).map(num);
    if (x[1] === 'translate') m = { ...m, tx: m.tx + m.sx * a[0], ty: m.ty + m.sy * (a[1] ?? 0) };
    else if (x[1] === 'scale') m = { ...m, sx: m.sx * a[0], sy: m.sy * (a[1] ?? a[0]) };
    else if (x[1] === 'matrix') { if (Math.abs(a[1]) > 1e-9 || Math.abs(a[2]) > 1e-9) return null; m = { sx: m.sx * a[0], sy: m.sy * a[3], tx: m.tx + m.sx * a[4], ty: m.ty + m.sy * a[5] }; }
    else if (x[1] === 'rotate' && Math.abs(a[0] % 360) > 1e-9) return null;
    else if (x[1] === 'skewX' || x[1] === 'skewY') return null;
  }
  return m;
}

/** A path's data as absolute commands: [['M', x, y], ['L', x, y], ['C', x1, y1, x2, y2, x, y], ['Q', ...], ['A', rx, ry, rot, large, sweep, x, y], ['Z']]. */
export function absolutePath(d) {
  const toks = String(d).match(/[a-zA-Z]|[-+]?(?:\d*\.\d+|\d+\.?)(?:[eE][-+]?\d+)?/g) || [];
  const out = []; let i = 0, cx = 0, cy = 0, sx = 0, sy = 0, cmd = '', last = null, lcx = 0, lcy = 0;
  const n = () => num(toks[i++]);
  const flag = () => { const t = toks[i]; if (t.length > 1 && /^[01]/.test(t) && !t.includes('.')) { toks[i] = t.slice(1); return Number(t[0]); } i++; return Number(t); };
  while (i < toks.length) {
    if (/[a-zA-Z]/.test(toks[i])) cmd = toks[i++];
    const rel = cmd === cmd.toLowerCase(), C = cmd.toUpperCase();
    if (C === 'Z') { out.push(['Z']); cx = sx; cy = sy; last = 'Z'; continue; }
    const ox = rel ? cx : 0, oy = rel ? cy : 0;
    if (C === 'M') { cx = ox + n(); cy = oy + n(); sx = cx; sy = cy; out.push(['M', cx, cy]); cmd = rel ? 'l' : 'L'; last = 'M'; }
    else if (C === 'L') { cx = ox + n(); cy = oy + n(); out.push(['L', cx, cy]); last = 'L'; }
    else if (C === 'H') { cx = ox + n(); out.push(['L', cx, cy]); last = 'L'; }
    else if (C === 'V') { cy = oy + n(); out.push(['L', cx, cy]); last = 'L'; }
    else if (C === 'C') { const a = ox + n(), b = oy + n(), c = ox + n(), e = oy + n(); cx = ox + n(); cy = oy + n(); out.push(['C', a, b, c, e, cx, cy]); lcx = c; lcy = e; last = 'C'; }
    else if (C === 'S') { const a = last === 'C' ? 2 * cx - lcx : cx, b = last === 'C' ? 2 * cy - lcy : cy, c = ox + n(), e = oy + n(); cx = ox + n(); cy = oy + n(); out.push(['C', a, b, c, e, cx, cy]); lcx = c; lcy = e; last = 'C'; }
    else if (C === 'Q') { const a = ox + n(), b = oy + n(); cx = ox + n(); cy = oy + n(); out.push(['Q', a, b, cx, cy]); lcx = a; lcy = b; last = 'Q'; }
    else if (C === 'T') { const a = last === 'Q' ? 2 * cx - lcx : cx, b = last === 'Q' ? 2 * cy - lcy : cy; cx = ox + n(); cy = oy + n(); out.push(['Q', a, b, cx, cy]); lcx = a; lcy = b; last = 'Q'; }
    else if (C === 'A') { const rx = n(), ry = n(), rot = n(), large = flag(), sweep = flag(); cx = ox + n(); cy = oy + n(); out.push(['A', rx, ry, rot, large, sweep, cx, cy]); last = 'A'; }
    else throw new Error(`The path uses a command (${cmd}) that is not understood.`);
  }
  return out;
}

const scaled = (cmds, m) => cmds.map((c) => {
  const [t, ...a] = c;
  if (t === 'Z') return c;
  if (t === 'A') return ['A', a[0] * Math.abs(m.sx), a[1] * Math.abs(m.sy), a[2], a[3], m.sx * m.sy < 0 ? 1 - a[4] : a[4], m.sx * a[5] + m.tx, m.sy * a[6] + m.ty];
  return [t, ...a.map((v, k) => (k % 2 === 0 ? m.sx * v + m.tx : m.sy * v + m.ty))];
});

const rectPath = (x, y, w, h, rx, ry) => {
  rx = Math.min(rx || 0, w / 2); ry = Math.min(ry ?? rx, h / 2);
  if (!rx || !ry) return [['M', x, y], ['L', x + w, y], ['L', x + w, y + h], ['L', x, y + h], ['Z']];
  return [['M', x + rx, y], ['L', x + w - rx, y], ['A', rx, ry, 0, 0, 1, x + w, y + ry], ['L', x + w, y + h - ry], ['A', rx, ry, 0, 0, 1, x + w - rx, y + h], ['L', x + rx, y + h], ['A', rx, ry, 0, 0, 1, x, y + h - ry], ['L', x, y + ry], ['A', rx, ry, 0, 0, 1, x + rx, y], ['Z']];
};
const ellipsePath = (cx, cy, rx, ry) => [['M', cx - rx, cy], ['A', rx, ry, 0, 1, 0, cx + rx, cy], ['A', rx, ry, 0, 1, 0, cx - rx, cy], ['Z']];
const polyPath = (pts) => { const v = String(pts).split(/[\s,]+/).filter(Boolean).map(num); const out = []; for (let k = 0; k + 1 < v.length; k += 2) out.push([k ? 'L' : 'M', v[k], v[k + 1]]); out.push(['Z']); return out; };

function arcPoints(x0, y0, rx, ry, rotDeg, large, sweep, x1, y1) {
  // endpoint to centre parameterisation (SVG spec F.6.5), sampled so the bounding box covers the bulge
  if (!rx || !ry) return [[x1, y1]];
  const phi = (rotDeg * Math.PI) / 180, c = Math.cos(phi), s = Math.sin(phi);
  const dx = (x0 - x1) / 2, dy = (y0 - y1) / 2, xp = c * dx + s * dy, yp = -s * dx + c * dy;
  rx = Math.abs(rx); ry = Math.abs(ry);
  const lam = (xp * xp) / (rx * rx) + (yp * yp) / (ry * ry); if (lam > 1) { rx *= Math.sqrt(lam); ry *= Math.sqrt(lam); }
  const sign = large === sweep ? -1 : 1, q = Math.max(0, (rx * rx * ry * ry - rx * rx * yp * yp - ry * ry * xp * xp) / (rx * rx * yp * yp + ry * ry * xp * xp));
  const cxp = sign * Math.sqrt(q) * ((rx * yp) / ry), cyp = sign * Math.sqrt(q) * (-(ry * xp) / rx);
  const ccx = c * cxp - s * cyp + (x0 + x1) / 2, ccy = s * cxp + c * cyp + (y0 + y1) / 2;
  const ang = (ux, uy, vx, vy) => Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
  const t1 = ang(1, 0, (xp - cxp) / rx, (yp - cyp) / ry);
  let dt = ang((xp - cxp) / rx, (yp - cyp) / ry, (-xp - cxp) / rx, (-yp - cyp) / ry);
  if (!sweep && dt > 0) dt -= 2 * Math.PI; else if (sweep && dt < 0) dt += 2 * Math.PI;
  const pts = []; for (let k = 0; k <= 24; k++) { const t = t1 + (dt * k) / 24; pts.push([ccx + rx * Math.cos(t) * c - ry * Math.sin(t) * s, ccy + rx * Math.cos(t) * s + ry * Math.sin(t) * c]); }
  return pts;
}

function boundsOf(cmds) {
  let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity, cx = 0, cy = 0;
  const add = (x, y) => { x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y); };
  for (const [t, ...a] of cmds) {
    if (t === 'M' || t === 'L') { cx = a[0]; cy = a[1]; add(cx, cy); }
    else if (t === 'C') { add(a[0], a[1]); add(a[2], a[3]); add(a[4], a[5]); cx = a[4]; cy = a[5]; }
    else if (t === 'Q') { add(a[0], a[1]); add(a[2], a[3]); cx = a[2]; cy = a[3]; }
    else if (t === 'A') { for (const [px, py] of arcPoints(cx, cy, a[0], a[1], a[2], a[3], a[4], a[5], a[6])) add(px, py); cx = a[5]; cy = a[6]; }
  }
  return [x0, y0, x1, y1];
}

const text = (cmds) => cmds.map(([t, ...a]) => (t === 'Z' ? 'Z' : t === 'A' ? `A${r1(a[0])},${r1(a[1])} ${r1(a[2])} ${a[3]} ${a[4]} ${r1(a[5])},${r1(a[6])}` : `${t}${a.reduce((s, v, k) => s + (k ? (k % 2 ? ',' : ' ') : '') + r1(v), '')}`)).join(' ');

/**
 * [source] is the SVG file's text. Gives { p, d, warnings } where p is the icon as the set stores it (`<path fill-rule='evenodd' d='…'/>`); throws an Error with a plain
 * sentence when the file cannot be used.
 */
export function tidySvg(source) {
  const src = String(source || '');
  if (!/<svg[\s>]/i.test(src)) throw new Error('That is not an SVG file.');
  const warnings = []; const all = [];
  const stack = [{ m: { sx: 1, sy: 1, tx: 0, ty: 0 }, fill: 'black', stroke: 'none' }];
  let box = null, skip = 0, droppedStroke = 0;
  const tagRe = /<(\/?)([a-zA-Z][\w:.-]*)((?:[^>"']|"[^"]*"|'[^']*')*?)(\/?)>/g; let t;
  while ((t = tagRe.exec(src))) {
    const [, close, tag, rest, selfClose] = t, name = tag.toLowerCase();
    if (close) { if (skip && ['defs', 'clippath', 'mask', 'style', 'metadata', 'title', 'desc', 'text', 'pattern', 'lineargradient', 'radialgradient', 'filter', 'symbol'].includes(name)) skip--; else if (!skip && stack.length > 1 && name === 'g') stack.pop(); continue; }
    const a = attrsOf(rest), top = stack[stack.length - 1];
    if (name === 'svg') {
      const vb = (a.viewBox || '').split(/[\s,]+/).map(num);
      box = vb.length === 4 && vb.every(Number.isFinite) ? vb : [0, 0, num(a.width) || 24, num(a.height) || 24];
      continue;
    }
    if (['defs', 'clippath', 'mask', 'style', 'metadata', 'title', 'desc', 'pattern', 'lineargradient', 'radialgradient', 'filter', 'symbol'].includes(name)) {
      if (['clippath', 'mask', 'lineargradient', 'radialgradient', 'pattern', 'filter'].includes(name)) warnings.push(`Removed ${name === 'clippath' ? 'a clip path' : name === 'mask' ? 'a mask' : name === 'filter' ? 'a filter' : 'a gradient or pattern'}: only plain shapes can be used.`);
      if (!selfClose) skip++; continue;
    }
    if (skip) continue;
    if (name === 'text' || name === 'image' || name === 'use' || name === 'foreignobject') { warnings.push(`Removed ${name === 'text' ? 'text' : name === 'image' ? 'a picture' : 'a linked shape'}: convert it to shapes first.`); if (name === 'text' && !selfClose) skip++; continue; }
    const m = a.transform ? matrixOf(a.transform, top.m) : top.m;
    if (!m) throw new Error('A rotated or skewed shape was found. Export the SVG with transforms applied (or flattened) and try again.');
    const fill = a.fill ?? top.fill, stroke = a.stroke ?? top.stroke;
    if (name === 'g' || name === 'a') { if (!selfClose) stack.push({ m, fill, stroke }); continue; }
    let cmds = null;
    try {
      if (name === 'path' && a.d) cmds = absolutePath(a.d);
      else if (name === 'rect') cmds = rectPath(num(a.x || 0), num(a.y || 0), num(a.width), num(a.height), a.rx ? num(a.rx) : (a.ry ? num(a.ry) : 0), a.ry ? num(a.ry) : (a.rx ? num(a.rx) : undefined));
      else if (name === 'circle') cmds = ellipsePath(num(a.cx || 0), num(a.cy || 0), num(a.r), num(a.r));
      else if (name === 'ellipse') cmds = ellipsePath(num(a.cx || 0), num(a.cy || 0), num(a.rx), num(a.ry));
      else if (name === 'polygon' || name === 'polyline') cmds = polyPath(a.points);
    } catch (e) { throw new Error(e.message); }
    if (!cmds) continue;
    if (fill === 'none' || a['fill-opacity'] === '0' || a.opacity === '0' || a.display === 'none') { if (stroke && stroke !== 'none') droppedStroke++; continue; }
    all.push(...scaled(cmds, m));
  }
  if (droppedStroke) warnings.push(`${droppedStroke} outline${droppedStroke === 1 ? '' : 's'} (strokes) could not be used: only filled shapes are drawn. Convert outlines to shapes in your drawing app and try again.`);
  if (!all.length) throw new Error(droppedStroke ? 'The only shapes were outlines. Convert them to filled shapes in your drawing app (often "Outline stroke") and try again.' : 'No filled shapes were found in that SVG.');
  const [x0, y0, x1, y1] = boundsOf(all), w = x1 - x0, hgt = y1 - y0;
  if (!(w > 0 && hgt > 0)) throw new Error('The shapes have no size.');
  const k = MAX / Math.max(w, hgt), tx = GRID / 2 - ((x0 + x1) / 2) * k, ty = GRID / 2 - ((y0 + y1) / 2) * k;
  const d = text(scaled(all, { sx: k, sy: k, tx, ty }));
  if (all.filter((c) => c[0] === 'M').length > 1) warnings.push('Where shapes overlap, the overlap is cut out (the set draws every icon this way). Merge overlapping shapes first if that is not wanted.');
  void box;
  return { p: `<path fill-rule='evenodd' d='${d}'/>`, d, warnings };
}
