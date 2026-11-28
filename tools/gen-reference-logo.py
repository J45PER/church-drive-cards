#!/usr/bin/env python3
"""Writes the Reference app's logo (a fan of three cards) into core/.../LogoRings.kt between the `reference:` markers, in the same form as the other
logos: the 160 point shapes the assistant's two squares change into (lined up with the assistant's points so they blend), the third card, and the
camera and glow numbers. Run it after changing the card geometry below; do not edit the generated part by hand."""
import math, re, pathlib, sys
P = pathlib.Path(__file__).resolve().parent.parent / "companion/android/core/src/main/java/com/churchdrive/app/ui/LogoRings.kt"
src = P.read_text()

def ring(name):
    m = re.search(r'private const val %s = "([^"]+)"' % name, src)
    v = [float(x) for x in m.group(1).split(',')]
    return [(v[i], v[i + 1]) for i in range(0, len(v), 2)]

A, B = ring('ASSISTANT_A'), ring('ASSISTANT_B')
area = lambda p: sum(p[i][0] * p[(i + 1) % len(p)][1] - p[(i + 1) % len(p)][0] * p[i][1] for i in range(len(p))) / 2

def cardpoly(x, y, w, h, rot, r, n=160):
    segs = []
    def line(a, b): segs.append(('l', a, b, math.dist(a, b)))
    def arc(c, a0, a1): segs.append(('a', c, a0, a1, r * abs(a1 - a0)))
    x0, y0, x1, y1 = x, y, x + w, y + h
    line((x0 + r, y0), (x1 - r, y0)); arc((x1 - r, y0 + r), -math.pi / 2, 0)
    line((x1, y0 + r), (x1, y1 - r)); arc((x1 - r, y1 - r), 0, math.pi / 2)
    line((x1 - r, y1), (x0 + r, y1)); arc((x0 + r, y1 - r), math.pi / 2, math.pi)
    line((x0, y1 - r), (x0, y0 + r)); arc((x0 + r, y0 + r), math.pi, 1.5 * math.pi)
    total = sum(s[-1] for s in segs)
    out = []
    for k in range(n):
        d = total * k / n
        for s in segs:
            if d <= s[-1] + 1e-9:
                f = d / s[-1] if s[-1] else 0
                if s[0] == 'l': out.append((s[1][0] + (s[2][0] - s[1][0]) * f, s[1][1] + (s[2][1] - s[1][1]) * f))
                else:
                    a = s[2] + (s[3] - s[2]) * f
                    out.append((s[1][0] + r * math.cos(a), s[1][1] + r * math.sin(a)))
                break
            d -= s[-1]
    cx, cy = x + w / 2, y + h / 2
    c, sn = math.cos(math.radians(rot)), math.sin(math.radians(rot))
    return [(cx + (px - cx) * c - (py - cy) * sn, cy + (px - cx) * sn + (py - cy) * c) for px, py in out]

def match(target, start):
    if (area(target) > 0) != (area(start) > 0): target = target[::-1]
    best = None
    for s in range(len(target)):
        t = target[s:] + target[:s]
        d = sum((a[0] - b[0]) ** 2 + (a[1] - b[1]) ** 2 for a, b in zip(start, t))
        if best is None or d < best[0]: best = (d, t)
    return best[1]

# The icon's three cards (108 frame: x, y, w, h, rotation), moved to the 200 frame and centred on (100, 100).
CARDS = [(28, 34, 34, 48, -16), (36, 30, 34, 48, -2), (44, 34, 34, 48, 14)]
K = 1.85
raw = [(x * K, y * K, w * K, h * K, rot) for x, y, w, h, rot in CARDS]
pts = [p for (x, y, w, h, rot) in raw for p in cardpoly(x, y, w, h, rot, 8 * K, 40)]
minx, maxx = min(p[0] for p in pts), max(p[0] for p in pts)
miny, maxy = min(p[1] for p in pts), max(p[1] for p in pts)
dx, dy = 100 - (minx + maxx) / 2, 100 - (miny + maxy) / 2
raw = [(x + dx, y + dy, w, h, rot) for x, y, w, h, rot in raw]
bb = (minx + dx, miny + dy, maxx + dx, maxy + dy)
bw, bh = bb[2] - bb[0], bb[3] - bb[1]
r1 = match(cardpoly(*raw[0], 8 * K), A)
r2 = match(cardpoly(*raw[1], 8 * K), B)
r3 = cardpoly(*raw[2], 8 * K)
fmt = lambda r: ",".join("%.1f,%.1f" % p for p in r)
onfan = lambda cx, cy, r: (bb[0] + (cx - 44) / 112 * bw, bb[1] + (cy - 38) / 130 * bh, r / 112 * bw)
glow = [onfan(144.48, 81.4, 79.2), onfan(62.4, 168.2, 100.8), onfan(26.4, 60.32, 115.2), onfan(91.2, 93.8, 40.32)]
cam = (bb[0] - 14, bb[1] - 14, max(bw, bh) + 28)
c3 = raw[2]
f = lambda *v: ", ".join("%.2ff" % x for x in v)
block = f'''    // reference:start (written by tools/gen-reference-logo.py)
    private const val REF_A = "{fmt(r1)}"
    private const val REF_B = "{fmt(r2)}"
    private const val REF_C = "{fmt(r3)}"
    // reference:end
'''
vals = f'''    // reference:vals-start
    val refA = parse(REF_A)
    val refB = parse(REF_B)
    val refC = parse(REF_C)
    /** The third card's left, top, width, height and turn (degrees) in the 200 unit frame, for its two lines. */
    val refCard = floatArrayOf({f(*c3)})
    /** The camera the splash ends on: left, top and size of the window of the 200 unit frame that holds the whole fan. */
    val refCamera = floatArrayOf({f(*cam)})
    /** The glows on the fan (purple, green, indigo, white): centre x, centre y, radius, placed as the house logo's sit on its shapes. */
    val refGlow = floatArrayOf({", ".join(f(*g) for g in glow)})
    // reference:vals-end
'''
src = re.sub(r"    // reference:start.*?// reference:end\n", "", src, flags=re.S)
src = re.sub(r"    // reference:vals-start.*?// reference:vals-end\n", "", src, flags=re.S)
src = src.replace("    fun parse(s: String)", block + "\n    fun parse(s: String)", 1)
src = src.replace("    // admin:vals-end\n", "    // admin:vals-end\n" + vals, 1)
P.write_text(src)
print("wrote", P)
