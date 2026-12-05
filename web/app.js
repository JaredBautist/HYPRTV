import { createHomeMotion } from './adapters/home-motion.js';
import { renderFavoritesEditor } from './adapters/favorites-view.js';
import { createAndroidSource } from './adapters/android-home-source.js';
import { createLiveHomeController } from './application/live-home-controller.js';
import { renderNativeCards, renderNativeWidgets, renderNativeMusic, renderNativeWeather, appImage } from './adapters/native-home-view.js';
import { demoHomeSource } from './adapters/demo-home-source.js';
import { nextTarget } from './domain/navigation.js';
import { createHomeController } from './application/home-controller.js';

const ICONS = {
  previous: '<path d="M6 5v14M18 5 8 12l10 7Z" fill="currentColor"/>',
  next: '<path d="M18 5v14M6 5l10 7-10 7Z" fill="currentColor"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 1v2m0 18v2M1 12h2m18 0h2M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2"/>',
  moon: '<path d="M20 15A9 9 0 0 1 9 3a9 9 0 1 0 11 12Z"/>',
  'moon-cloud': '<path d="M12 9A7 7 0 0 1 8 2a7 7 0 0 0-5 11M7 21a4 4 0 0 1 0-8 5 5 0 0 1 9-2 5 5 0 1 1 2 10Z"/>',
  overcast: '<path d="M6 19a4 4 0 0 1-1-8 6 6 0 0 1 11-2 5 5 0 1 1 2 10Z"/>',
  rain: '<path d="M5 15a4 4 0 0 1 0-8 6 6 0 0 1 11-1 5 5 0 0 1 2 9M8 18l-1 3m6-3-1 3m6-3-1 3"/>',
  storm: '<path d="M5 15a4 4 0 0 1 0-8 6 6 0 0 1 11-1 5 5 0 0 1 2 9M12 12l-3 6h5l-3 5"/>',
  pause: '<path d="M8 5v14M16 5v14" stroke-width="4"/>',
  wifi: '<path d="M2 8a17 17 0 0 1 20 0M5 12a12 12 0 0 1 14 0m-11 4a6 6 0 0 1 8 0"/><circle cx="12" cy="20" r="1" fill="currentColor"/>',
  storage: '<rect x="3" y="4" width="18" height="16" rx="3"/><path d="M3 14h18m-5 3h2"/>',
  star: '<path d="M12 1C12 8 8 12 1 12c7 0 11 4 11 11 0-7 4-11 11-11C16 12 12 8 12 1Z" fill="currentColor" stroke="none"/>',
  grid: '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>',
  settings: '<path d="m9 3 6 0 .6 3 2 1 3-.8 2 5-2.5 2v2l2 2-3 4-3-1-2 1-1 3H9l-.6-3-2-1-3 .8-2-5 2.5-2v-2l-2-2 3-4 3 1Z" transform="translate(1 -1) scale(.9)"/><circle cx="12" cy="12" r="3"/>',
  play: '<path d="m8 5 11 7-11 7Z" fill="currentColor" stroke="none"/>',
  arrow: '<path d="M4 12h15m-5-5 5 5-5 5"/>',
  close: '<path d="m6 6 12 12M6 18 18 6"/>',
  headphones: '<path d="M4 14v-3a8 8 0 0 1 16 0v3"/><rect x="3" y="12" width="4" height="8" rx="2"/><rect x="17" y="12" width="4" height="8" rx="2"/>',
  cloud: '<path d="M5 19a4 4 0 0 1-1-8 6 6 0 0 1 11-2 5 5 0 1 1 3 10Z"/><path d="M17 3v2m4 1-1 1M11 3l1 2"/>',
  music: '<path d="M9 18V5l11-2v13M9 9l11-2"/><ellipse cx="6" cy="18" rx="3" ry="2"/><ellipse cx="17" cy="16" rx="3" ry="2"/>',
  cpu: '<rect x="6" y="6" width="12" height="12" rx="2"/><path d="M9 2v4m6-4v4M9 18v4m6-4v4M2 9h4m-4 6h4m12-6h4m-4 6h4M10 10h4v4h-4Z"/>',
  memory: '<rect x="3" y="5" width="18" height="13" rx="2"/><path d="M7 9v5m5-5v5m5-5v5M7 18v3m5-3v3m5-3v3"/>',
  temperature: '<path d="M9 14V5a3 3 0 0 1 6 0v9a5 5 0 1 1-6 0ZM12 9v9"/>',
  arrows: '<path d="M12 3v18M3 12h18m-12-6 3-3 3 3m-6 12 3 3 3-3M6 9l-3 3 3 3m12-6 3 3-3 3"/>'
};
const byId = id => document.getElementById(id);
let activeSnapshot;
let nativeSource;
let liveController;
let panelController;
let launching = false;
function decorateIcons(root = document) {
  root.querySelectorAll('[data-icon]').forEach(element => { if (element.dataset.renderedIcon === element.dataset.icon) return; element.dataset.renderedIcon = element.dataset.icon; element.innerHTML = `<svg viewBox="0 0 24 24" aria-hidden="true">${ICONS[element.dataset.icon] ?? ICONS.grid}</svg>`; });
}
function node(tag, className, text) { const element = document.createElement(tag); if (className) element.className = className; if (text !== undefined) element.textContent = text; return element; }
function updateClock() {
  const now = new Date();
  byId('clock').textContent = new Intl.DateTimeFormat('es-CO', { hour: '2-digit', minute: '2-digit', hour12: false }).format(now);
  byId('clock').dateTime = now.toISOString();
  byId('date').textContent = new Intl.DateTimeFormat('es-CO', { weekday: 'long', day: 'numeric', month: 'long' }).format(now);
  byId('greeting').textContent = now.getHours() >= 18 || now.getHours() < 5 ? 'Qué bueno estar en casa.' : 'Hoy también hay tiempo para ti.';
}
function renderCards(snapshot) {
  const shelf = byId('media-cards');
  if (!snapshot.continueWatching.length) { shelf.append(node('p', 'empty', 'Tu próxima historia empieza en Aplicaciones.')); return; }
  for (const media of snapshot.continueWatching) {
    const button = node('button', 'media-card');
    button.id = `media-${media.id}`; button.dataset.action = 'preview-media'; button.dataset.mediaId = media.id;
    button.setAttribute('aria-label', `${media.title}. ${media.subtitle}. Vista de demostración.`);
    const art = node('span', `card-art ${media.art}`);
    art.append(node('span', 'app-tag', snapshot.apps.find(app => app.id === media.appId).name));
    if (media.art === 'cosmos') { art.append(node('span', 'planet'), node('span', 'orbit')); }
    art.append(node('span', 'art-title', media.title));
    const copy = node('span', 'card-copy'); copy.append(node('strong', '', media.subtitle), node('span', '', media.detail));
    if (media.progress !== null) { const progress = node('span', 'progress'); progress.setAttribute('aria-hidden', 'true'); const fill = node('i'); fill.style.width = `${media.progress * 100}%`; progress.append(fill); copy.append(progress); }
    button.append(art, copy); shelf.append(button);
  }
}
function renderWidgets(snapshot) {
  const weather = snapshot.weather;
  byId('weather-temp').textContent = weather.state === 'ready' ? `${weather.value.celsius}°` : '—';
  byId('weather-label').textContent = weather.state === 'ready' ? weather.value.description : weather.reason;
  const music = snapshot.nowPlaying;
  if (music.state === 'ready') { byId('track-title').textContent = music.value.title; byId('track-artist').textContent = music.value.subtitle; }
  else { byId('track-artist').textContent = music.reason; byId('music-play').disabled = true; byId('play-feature').disabled = true; }
  if (snapshot.metrics.state === 'ready') {
    const { cpuPercent, memoryPercent, temperatureCelsius } = snapshot.metrics.value;
    byId('cpu-value').textContent = `${cpuPercent}%`; byId('memory-value').textContent = `${memoryPercent}%`;
    byId('cpu-meter').style.width = `${cpuPercent}%`; byId('memory-meter').style.width = `${memoryPercent}%`;
    byId('temperature-value').textContent = temperatureCelsius === null ? '—' : `${temperatureCelsius}°`;
  }
  const heights = [15,22,30,20,42,62,45,30,55,85,100,75,62,87,70,48,36,55,69,51,30,42,61,78,55,40,28,35,19,26,16,12,22,30,16,8];
  document.querySelector('.equalizer').replaceChildren(...heights.map(height => { const bar = node('i'); bar.style.height = `${height}%`; return bar; }));
}
const panel = byId('panel');
function renderPanel(state, snapshot = activeSnapshot) {
  if (!state.panel) { panel.close(); if (state.restoreId) byId(state.restoreId)?.focus(); return; }
  byId('panel-title').textContent = state.panel.title;
  const content = byId('panel-content'); content.replaceChildren();
  if (state.panel.kind === 'library') {
    const grid = node('div', 'library-grid');
    for (const app of snapshot.apps) {
      const button = node('button', 'app-button'); button.id = `app-${app.id}`; button.dataset.action = 'open-app'; button.dataset.appId = app.id;
      const symbol = node('span', 'app-symbol'); symbol.dataset.icon = app.id === 'youtube' || app.id === 'prime' ? 'play' : 'grid';
      button.append(snapshot.mode === 'native' ? appImage(app) : symbol, node('span', '', app.name)); grid.append(button);
    }
    content.append(grid, node('p', 'dialog-note', snapshot.mode === 'native' ? 'Aplicaciones instaladas en tu TV. Pulsa OK para abrir y Home para volver.' : 'Vista de demostración. Estos accesos muestran una previsualización; no abren aplicaciones del televisor.'));
  } else if (state.panel.kind === 'favorites') {
    renderFavoritesEditor(content, snapshot, async packageNames => {
      await liveController.setFavorites(packageNames); await refreshNative();
      renderPanel(panelController.dispatch({type:'close-panel'})); byId('status').textContent = 'Accesos rápidos guardados.';
    });
  } else if (state.panel.kind === 'settings') {
    const label = node('label', 'setting'); label.htmlFor = 'quiet-toggle';
    const words = node('span', '', 'Modo tranquilo'); words.append(node('small', '', 'Oculta los widgets y deja respirar el fondo.'));
    const toggle = node('input'); toggle.id = 'quiet-toggle'; toggle.type = 'checkbox'; toggle.checked = document.body.classList.contains('quiet-mode');
    toggle.addEventListener('change', async () => {
      const next = toggle.checked; toggle.disabled = true;
      try { if (liveController) await liveController.setQuietMode(next); document.body.classList.toggle('quiet-mode', next); }
      catch (error) { toggle.checked = !next; showError(error); }
      finally { toggle.disabled = false; }
    }); label.append(words, toggle);
    content.append(label, node('p', 'dialog-note', snapshot.mode === 'native' ? 'Tu preferencia se guarda en el televisor. Los ajustes de red y las aplicaciones se administran desde Android.' : 'La apariencia cambia solo en esta vista. El fondo original permanece intacto y no se modifica la configuración de tu televisor.'));
    if (snapshot.mode === 'native') {
      const actions = node('div', 'native-settings-actions');
      for (const [id, action, title] of [['system-settings','open-system-settings','Ajustes del televisor'],['previous-home','open-previous-home','Abrir inicio anterior'],['refresh-home','refresh-home','Actualizar aplicaciones']]) {
        const button = node('button', 'secondary', title); button.id = id; button.dataset.action = action; actions.append(button);
      }
      content.append(actions, node('p', 'dialog-note', 'Clima: Open-Meteo · open-meteo.com · CC BY 4.0. Se actualiza cada 30 minutos mientras estás en Inicio.'));
    }
  } else content.append(node('p', 'panel-description', state.panel.message), node('p', 'dialog-note', 'Pulsa Escape o Volver para regresar a tu espacio.'));
  decorateIcons(content); if (!panel.open) { panel.showModal(); if (!matchMedia('(prefers-reduced-motion: reduce)').matches) panel.animate([{opacity:0,transform:'translateY(8px) scale(.985)'},{opacity:1,transform:'translateY(0) scale(1)'}],{duration:180,easing:'cubic-bezier(.23,1,.32,1)'}); } byId('close-panel').focus();
}
function focusableElements() {
  return [...(panel.open ? panel : byId('home')).querySelectorAll('button:not(:disabled), input:not(:disabled)')].filter(element => {
    const rect = element.getBoundingClientRect(); return rect.width > 0 && rect.height > 0 && getComputedStyle(element).visibility !== 'hidden';
  });
}
function wireNavigation(controller) {
  document.addEventListener('pointerdown', () => document.body.classList.remove('keyboard-mode'));
  document.addEventListener('click', async event => {
    const button = event.target.closest('button[data-action]'); if (!button) return;
    if (liveController && ['open-app', 'open-system-settings', 'open-previous-home', 'refresh-home', 'open-spotify', 'toggle-spotify', 'open-media-access', 'previous-spotify', 'next-spotify'].includes(button.dataset.action)) {
      if (launching) return; launching = true; button.setAttribute('aria-busy', 'true');
      try {
        if (button.dataset.action === 'open-app') await liveController.launch(button.dataset.appId);
        else if (button.dataset.action === 'open-spotify') await liveController.openSpotify();
        else if (button.dataset.action === 'toggle-spotify') await liveController.toggleSpotify();
        else if (button.dataset.action === 'previous-spotify') await liveController.previousSpotify();
        else if (button.dataset.action === 'next-spotify') await liveController.nextSpotify();
        else if (button.dataset.action === 'open-media-access') await liveController.openMediaAccess();
        else if (button.dataset.action === 'open-system-settings') await liveController.openSettings();
        else if (button.dataset.action === 'open-previous-home') await liveController.openPreviousHome();
        else { await refreshNative(); byId('status').textContent = 'Aplicaciones actualizadas.'; }
      } catch (error) { showError(error); }
      finally { launching = false; button.removeAttribute('aria-busy'); }
      return;
    }
    renderPanel(controller.dispatch({ type: button.dataset.action, appId: button.dataset.appId, mediaId: button.dataset.mediaId }, button.id));
  });
  panel.addEventListener('cancel', event => { event.preventDefault(); renderPanel(controller.dispatch({ type: 'close-panel' })); });
  document.addEventListener('keydown', event => {
    document.body.classList.add('keyboard-mode');
    if (!['ArrowLeft', 'ArrowRight', 'ArrowUp', 'ArrowDown'].includes(event.key)) return;
    event.preventDefault();
    const elements = focusableElements();
    const targets = elements.map(element => { const rect = element.getBoundingClientRect(); return { id: element.id, x: rect.x, y: rect.y, width: rect.width, height: rect.height }; });
    const target = nextTarget(document.activeElement.id, event.key, targets);
    const element = byId(target); element?.focus({ preventScroll: true }); element?.scrollIntoView({ block: 'nearest', inline: 'nearest', behavior: 'instant' });
  });
}
function showError(error) {
  byId('status').textContent = error.message;
  renderPanel({ panel: {kind:'error',title:'No se pudo abrir',message:error.message} });
}
async function refreshNative() {
  if (!nativeSource) return;
  const focused = document.activeElement.id;
  const shelfScroll = byId('media-cards').scrollLeft;
  activeSnapshot = await nativeSource.load(); liveController.update(activeSnapshot);
  const shelfSignature = JSON.stringify([activeSnapshot.apps, activeSnapshot.favorites]);
  const shelfChanged = byId('media-cards').dataset.signature !== shelfSignature;
  if (shelfChanged) {
    renderNativeCards(activeSnapshot);
    byId('media-cards').dataset.signature = shelfSignature;
  }
  renderNativeWidgets(activeSnapshot); decorateIcons();
  byId('media-cards').scrollLeft = shelfScroll;
  if (shelfChanged && panel.open && panelController.getState().panel?.kind === 'library') renderPanel(panelController.getState());
  const previous = byId(focused);
  if (previous && getComputedStyle(previous).visibility !== 'hidden') previous.focus({preventScroll:true});
  else if (!panel.open) byId('play-feature').focus({preventScroll:true});
}
async function start() {
  decorateIcons(); updateClock();
  document.addEventListener('visibilitychange', () => document.body.classList.toggle('document-hidden', document.hidden));
  try {
    if (window.HyprTV) {
      nativeSource = createAndroidSource(window.HyprTV);
      activeSnapshot = await nativeSource.load();
      liveController = createLiveHomeController(activeSnapshot, nativeSource);
      // Decorative playback feedback follows the session state, without capturing audio.
      const equalizer = document.querySelector('.equalizer');
      let barIndex = 0;
      for (const height of [15,22,30,20,42,62,45,30,55,85,100,75,62,87,70,48,36,55,69,51,30,42,61,78,55,40,28,35,19,26,16,12,22,30,16,8]) {
        const bar = node('i'); bar.style.height = `${height}%`; bar.style.animationDelay = `${-barIndex * .13}s`; bar.style.animationDuration = `${1.1 + (barIndex++ % 5) * .17}s`; equalizer.append(bar);
      }
      renderNativeCards(activeSnapshot);
      byId('media-cards').dataset.signature = JSON.stringify([activeSnapshot.apps, activeSnapshot.favorites]);
      renderNativeWidgets(activeSnapshot); decorateIcons();
      document.addEventListener('hypr-music-refresh', async () => {
        try { activeSnapshot = await nativeSource.load(); liveController.update(activeSnapshot); renderNativeMusic(activeSnapshot.music); decorateIcons(document.querySelector('.music')); } catch (error) { showError(error); }
      });
      document.addEventListener('hypr-weather-refresh', async () => {
        try { activeSnapshot = await nativeSource.load(); liveController.update(activeSnapshot); renderNativeWeather(activeSnapshot.weather); decorateIcons(document.querySelector('.weather')); } catch (error) { showError(error); }
      });
      document.addEventListener('hypr-native-refresh', () => refreshNative().catch(showError));
    } else {
      activeSnapshot = await demoHomeSource.load(); renderCards(activeSnapshot); renderWidgets(activeSnapshot);
    }
    panelController = createHomeController(activeSnapshot);
    wireNavigation(panelController);
    window.hyprReturnHome = () => { if (panel.open) renderPanel(panelController.dispatch({type:'close-panel'})); };
    document.documentElement.dataset.mode = activeSnapshot.mode;
    setInterval(updateClock, 15000);
    byId('play-feature').focus({ preventScroll: true });
    document.documentElement.dataset.ready = 'true';
    if (window.HyprTV?.ready) requestAnimationFrame(() => requestAnimationFrame(() => window.HyprTV.ready()));
    createHomeMotion(document).enter(true);
  } catch (error) {
    const message = node('p', 'fatal', `No se pudo abrir la vista: ${error.message}`);
    const retry = node('button', 'primary error-actions', 'Volver a intentar'); retry.addEventListener('click', () => location.reload()); message.append(retry);
    byId('home').replaceChildren(message); byId('status').textContent = error.message;
  }
}
start();
