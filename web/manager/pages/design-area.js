// The Design area: Look (which palette each card uses, then the palettes themselves), Icons (section icons, then the icon library) and Layout (section order).
// Each part is a page that already existed; this puts them together under one icon in the dock.
import { renderPhuIcons } from './phu-icons.js';
import { renderIcons, renderLayouts } from './design.js';
import { renderColours } from './colours.js';
import { renderIconLibrary } from './icon-library.js';
import { subDockHtml, subOf } from './clive.js';

export const DESIGN_SUBS = [['look', 'Look', 'palette'], ['icons', 'Icons', 'bulb-group'], ['layout', 'Layout', 'view-dashboard'], ['brand', 'Brand icons', 'bulb-group']];

export async function renderDesignArea(el, ctx, arg) {
  const sub = subOf(DESIGN_SUBS, arg)[0];
  ctx.setSub?.(subDockHtml('design', 'Design', DESIGN_SUBS, sub));
  const part = (title) => { const box = document.createElement('div'); box.className = 'stack'; if (title) box.innerHTML = `<div class="ph"><h2 class="sh">${title}</h2></div>`; const body = document.createElement('div'); box.append(body); return [box, body]; };
  const top = document.createElement('div');
  el.replaceChildren(top);
  if (sub === 'layout') return renderLayouts(top, ctx);
  if (sub === 'brand') return renderPhuIcons(top, ctx);
  // Look is the palettes only: which colour a card uses is decided in a Claude chat, so a card can't be changed from here by mistake.
  if (sub === 'look') return renderColours(top, ctx);
  const [second, body] = part('Icon library');
  const first = document.createElement('div'); top.replaceWith(first); first.after(second);
  await renderIcons(first, ctx);
  await renderIconLibrary(body, ctx);
}
