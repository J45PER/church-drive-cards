// A round "back to the top" button at the bottom right, shown once the page has been scrolled a good way (long lists such as the icons and the device cards).
const SHOW_AFTER = 700;

export function installTopButton(doc = document) {
  const btn = doc.createElement('button');
  btn.type = 'button'; btn.className = 'totop'; btn.hidden = true; btn.setAttribute('aria-label', 'Back to the top');
  btn.innerHTML = '<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true" fill="currentColor"><path d="M12 7l-7 7 1.4 1.4L12 9.8l5.6 5.6L19 14z"/></svg>';
  btn.addEventListener('click', () => window.scrollTo({ top: 0, behavior: window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' }));
  let on = false;
  const check = () => { const want = window.scrollY > SHOW_AFTER; if (want !== on) { on = want; btn.hidden = !want; } };
  window.addEventListener('scroll', check, { passive: true });
  doc.body.append(btn); check();
  return btn;
}
