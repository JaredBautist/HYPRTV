const ENTRY_DURATION_MS = 280;
const RETURN_DURATION_MS = 180;
const STAGGER_MS = 24;
const MAX_DELAY_MS = 120;
const EASE_OUT = 'cubic-bezier(.23,1,.32,1)';
const GROUPS = ['.topbar', '.clock-block', '.feature', '.weather', '.music', '.metrics', '.shelf-heading', '.media-cards', 'footer'];

/** Owns presentation-only entry motion. Input and lifecycle changes cancel without blocking actions. */
export function createHomeMotion(document) {
  const reducedMotion = document.defaultView.matchMedia('(prefers-reduced-motion: reduce)');
  const animations = new Set();
  const suppressed = () => reducedMotion.matches || document.hidden ||
    document.body.matches('.quiet-mode, .app-background, .document-hidden');

  function cancel() {
    for (const animation of animations) animation.cancel();
    animations.clear();
  }

  /** Reveals existing groups; never changes focus, layout, visibility or interactive state. */
  function enter(initial = false) {
    cancel();
    if (suppressed() || document.querySelector('dialog[open]')) return;
    GROUPS.forEach((selector, index) => {
      const element = document.querySelector(selector);
      if (!element || typeof element.animate !== 'function' || getComputedStyle(element).visibility === 'hidden') return;
      const animation = element.animate([
        {opacity: initial ? .35 : .8, transform: `translateY(${initial ? 10 : 4}px)`},
        {opacity: 1, transform: 'translateY(0)'}
      ], {
        duration: initial ? ENTRY_DURATION_MS : RETURN_DURATION_MS,
        delay: initial ? Math.min(index * STAGGER_MS, MAX_DELAY_MS) : 0,
        easing: EASE_OUT,
        fill: 'backwards'
      });
      animation.id = 'hypr-home-entry';
      animations.add(animation);
      animation.onfinish = animation.oncancel = () => animations.delete(animation);
    });
  }

  for (const event of ['keydown', 'pointerdown', 'click']) document.addEventListener(event, cancel, true);
  document.addEventListener('hypr-home-resume', () => enter(false));
  document.addEventListener('hypr-home-pause', cancel);
  document.addEventListener('visibilitychange', () => { if (document.hidden) cancel(); });
  reducedMotion.addEventListener('change', () => { if (reducedMotion.matches) cancel(); });
  new MutationObserver(() => { if (suppressed()) cancel(); }).observe(document.body, {attributes:true, attributeFilter:['class']});
  return {enter, cancel};
}
