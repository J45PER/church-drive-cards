// One long scroll instead of a "Show more" button: [more] is called again, and again, whenever the end marker (the [sentinel]) comes near the screen, until it says nothing is left.
// [more] returns true while there is more to load. `restart()` starts a list again from the top (the caller has already emptied it).

export function infinite(sentinel, more, margin = '600px') {
  let busy = false, done = true, gen = 0;
  const io = typeof IntersectionObserver === 'function' ? new IntersectionObserver((es) => { if (es.some((e) => e.isIntersecting)) step(); }, { rootMargin: margin }) : null;
  const step = async () => {
    if (busy || done) return;
    busy = true; const mine = gen;
    let left = false;
    try { left = await more(); } catch { left = false; }
    if (mine !== gen) return; // restarted meanwhile: the newer run owns the state
    busy = false; done = !left;
    // still near the end after loading? the observer does not fire again by itself, so look again
    if (!done && io) { io.unobserve(sentinel); io.observe(sentinel); }
  };
  io?.observe(sentinel);
  return { restart: () => { gen++; busy = false; done = false; return step(); }, stop: () => io?.disconnect() };
}
