// The profile picture on the Manager website (docs/BACKGROUNDS.md, "Personalisation and avatars"): the round button at the top right shows the person's chosen
// avatar in place of their initial, drawn from the same file the apps use (design/clive/avatars.json, published beside the site) in the person's own five colours.

const mixTo = (hex, to, f) => { const n = (i) => parseInt(hex.slice(i, i + 2), 16); return `#${[1, 3, 5].map((i) => Math.round(n(i) + (to - n(i)) * f).toString(16).padStart(2, '0')).join('')}`; };

/** A colour token of the drawing: "@2" is the person's third colour, "~dk0.2" / "~lt0.4" darken or lighten it, "#RRGGBB" is a plain colour. */
export function avatarColour(token, palette) {
  const base = String(token).split('~')[0], tweak = String(token).includes('~') ? String(token).split('~')[1] : '';
  const c = base.startsWith('@') ? (palette[Number(base.slice(1))] || '#888888') : base;
  const amount = parseFloat(tweak.slice(2));
  if (!Number.isFinite(amount) || !/^#[0-9a-fA-F]{6}$/.test(c)) return c;
  return tweak.startsWith('dk') ? mixTo(c, 0, amount) : tweak.startsWith('lt') ? mixTo(c, 255, amount) : c;
}

/** The SVG of one drawing in a person's five colours, clipped to a circle. */
export function avatarSvg(drawing, palette, uid = 'av') {
  const defs = [];
  const body = drawing.shapes.map((s, i) => {
    const [tx, ty, k] = s.t || [0, 0, 1];
    const attrs = `d="${s.d}"${s.f ? ` fill="${avatarColour(s.f, palette)}"` : ' fill="none"'}${s.s ? ` stroke="${avatarColour(s.s, palette)}" stroke-width="${s.w ?? 1}"` : ''}${s.c ? ` stroke-linecap="${s.c}"` : ''}${s.j ? ` stroke-linejoin="${s.j}"` : ''}${s.o != null ? ` opacity="${s.o}"` : ''}`;
    let inner = `<path ${attrs}/>`;
    [...(s.k || [])].reverse().forEach((clip, n) => { const id = `${uid}-${i}-${n}`; defs.push(`<clipPath id="${id}"><path d="${clip}"/></clipPath>`); inner = `<g clip-path="url(#${id})">${inner}</g>`; });
    return `<g transform="translate(${tx} ${ty}) scale(${k})">${inner}</g>`;
  }).join('');
  return `<svg viewBox="0 0 100 100" aria-hidden="true"><defs><clipPath id="${uid}-c"><circle cx="50" cy="50" r="50"/></clipPath>${defs.join('')}</defs><g clip-path="url(#${uid}-c)">${body}</g></svg>`;
}

let drawings = null;
async function loadDrawings() {
  if (drawings) return drawings;
  try { const r = await fetch('clive/avatars.json', { cache: 'no-cache' }); if (r.ok) { drawings = (await r.json()).avatars || []; return drawings; } } catch { /* the initial stays */ }
  return [];
}

/** Puts the person's avatar in their round button, or their initial when they chose none (or the picture cannot be had). [s] is the background setting from the house. */
export async function showAvatar(ctx, s, doc = globalThis.document) {
  const btn = doc.getElementById('who');
  if (!btn || !s) return;
  const initial = (ctx.user?.name || '?').trim().slice(0, 1).toUpperCase();
  const avatar = s.avatar || 'none';
  try {
    if (avatar === 'upload') {
      const r = await ctx.ha.call('church_drive/avatar/get');
      if (r?.image) { btn.innerHTML = `<img alt="" src="data:image/jpeg;base64,${r.image}">`; btn.classList.add('has-avatar'); return; }
    } else if (avatar !== 'none') {
      const drawing = (await loadDrawings()).find((d) => d.id === avatar);
      if (drawing && ctx.style) {
        const slug = String(s.person || '').replace(/^person\./, '');
        btn.innerHTML = avatarSvg(drawing, ctx.style.colours(`person_${slug}`), 'who-av'); btn.classList.add('has-avatar'); return;
      }
    }
  } catch { /* fall back to the initial */ }
  btn.textContent = initial; btn.classList.remove('has-avatar');
}
