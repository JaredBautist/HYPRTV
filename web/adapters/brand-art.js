import { BRANDS } from './brands.js';
/** Returns trusted bundled brand artwork, or null so unknown apps retain their installed art. */
export function brandArt(packageName) {
  const brand = BRANDS[packageName];
  if (!brand) return null;
  const frame = document.createElement('span'); frame.className = `brand-mark brand-${brand}`; frame.setAttribute('aria-hidden', 'true');
  const image = document.createElement('img'); image.src = `./assets/brands/${brand}.svg`; image.alt = ''; image.className = 'brand-base';
  frame.append(image);
  if (brand === 'youtube') {
    const color = image.cloneNode(); color.className = 'brand-color'; frame.append(color);
  }
  return frame;
}
