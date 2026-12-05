import { selectedFavorites } from '../domain/favorites.js';
import { weatherPresentation } from '../domain/weather.js';
import { brandArt } from './brand-art.js';
import { musicPresentation } from '../domain/music.js';
const byId = id => document.getElementById(id);
const make = (tag, className, text) => { const element = document.createElement(tag); element.className = className; if (text !== undefined) element.textContent = text; return element; };

/** Renders real app cards in the approved shelf geometry; artwork comes exclusively from Android. */
export function renderNativeCards(snapshot) {
  const shelf = byId('media-cards'); shelf.replaceChildren();
  const heading = byId('shelf-title'); heading.replaceChildren(document.createTextNode('Tus aplicaciones'), make('span', '', 'Tu entretenimiento, a un toque'));
  if (!byId('customize-shelf')) {
    const actions = make('div', 'shelf-actions');
    const customize = make('button', 'text-button', 'Personalizar'); customize.id = 'customize-shelf'; customize.dataset.action = 'open-favorites';
    actions.append(customize, byId('library-shelf')); document.querySelector('.shelf-heading').append(actions);
  }
  const favorites = selectedFavorites(snapshot);
  if (!favorites.length) { shelf.append(make('p', 'empty', 'Añade tus accesos rápidos desde Personalizar.')); return; }
  for (const app of favorites) {
    const button = make('button', 'media-card live-app'); button.id = `media-${app.id}`;
    button.dataset.action = 'open-app'; button.dataset.appId = app.id; button.setAttribute('aria-label', `Abrir ${app.name}`);
    const art = make('span', 'card-art installed-art');
    const branded = brandArt(app.id);
    const image = make('img', 'installed-banner'); if (!branded) image.src = app.bannerUrl; image.alt = ''; image.width = 480; image.height = 270;
    image.addEventListener('error', () => { image.remove(); art.append(make('span', 'art-title', app.name)); }, { once: true });
    art.append(branded ?? image);
    const copy = make('span', 'card-copy'); copy.append(make('strong', '', app.name), make('span', '', 'Abrir aplicación'));
    button.append(art, copy); shelf.append(button);
  }
}

/** Maps actual connection/RAM/storage to existing widget slots; no playback or temperature is invented. */
export function renderNativeWidgets(snapshot) {
  document.body.classList.toggle('quiet-mode', snapshot.quietMode);
  document.body.classList.add('live-home');
  document.querySelector('.widgets').setAttribute('aria-label', 'Aplicaciones y estado del televisor');
  renderNativeWeather(snapshot.weather);
  renderNativeMusic(snapshot.music);
  document.querySelector('.metrics').setAttribute('aria-label', 'Estado real del sistema');
  const tiles = document.querySelectorAll('.metric');
  tiles[0].querySelector('[data-icon]').dataset.icon = 'grid'; tiles[0].querySelector('span:last-of-type').textContent = 'Apps';
  byId('cpu-value').textContent = snapshot.apps.length; byId('cpu-meter').style.width = '100%';
  tiles[1].querySelector('span:last-of-type').textContent = 'RAM usada'; byId('memory-value').textContent = `${snapshot.metrics.memoryPercent}%`; byId('memory-meter').style.width = `${snapshot.metrics.memoryPercent}%`;
  tiles[2].querySelector('[data-icon]').dataset.icon = 'storage'; tiles[2].querySelector('span:last-of-type').textContent = 'Disco usado';
  byId('temperature-value').textContent = `${snapshot.metrics.storagePercent}%`;
  tiles[2].title = `${snapshot.metrics.freeStorageGb} GB disponibles`;
  const disk = tiles[2].querySelector('.meter'); disk.classList.remove('unavailable'); disk.replaceChildren(); const fill = make('i', ''); fill.style.width = `${snapshot.metrics.storagePercent}%`; disk.append(fill);
  document.querySelector('.demo-label').textContent = `Tu TV · ${snapshot.apps.length} aplicaciones · ${snapshot.metrics.freeStorageGb} GB libres`;
  document.querySelector('.equalizer').setAttribute('aria-label', 'Decoración musical');
}

export function appImage(app) {
  const brand = brandArt(app.id); if (brand) return brand;
  const image = make('img', 'app-native-icon'); image.src = app.iconUrl; image.alt = ''; image.width = 56; image.height = 56;
  image.addEventListener('error', () => image.remove(), { once: true }); return image;
}

/** Updates only music presentation so playback events never replace focused app cards. */
export function renderNativeMusic(music) {
  const state = musicPresentation(music);
  document.querySelector('.music').setAttribute('aria-label', 'Tu música en Spotify');
  byId('track-title').textContent = state.title; byId('track-artist').textContent = state.artist;
  document.querySelector('.track-bottom>span').textContent = state.caption;
  const primary = byId('play-feature'); primary.dataset.action = 'open-spotify';
  primary.disabled = false; delete primary.dataset.appId; delete primary.dataset.mediaId;
  primary.setAttribute('aria-label', 'Abrir Spotify'); primary.lastChild.textContent = 'Abrir Spotify';
  const play = byId('music-play'); play.dataset.action = state.action; play.disabled = false;
  delete play.dataset.appId; delete play.dataset.mediaId; play.setAttribute('aria-label', state.controlLabel);
  play.querySelector('[data-icon]').dataset.icon = state.icon;
  let controls = document.querySelector('.music-controls');
  if (!controls) {
    controls = make('div', 'music-controls'); controls.setAttribute('role', 'group'); controls.setAttribute('aria-label', 'Controles de Spotify');
    const previous = make('button', 'round transport'); previous.id = 'music-previous'; previous.dataset.action = 'previous-spotify'; previous.setAttribute('aria-label', 'Canción anterior');
    const previousIcon = make('span', ''); previousIcon.dataset.icon = 'previous'; previous.append(previousIcon);
    const next = make('button', 'round transport'); next.id = 'music-next'; next.dataset.action = 'next-spotify'; next.setAttribute('aria-label', 'Canción siguiente');
    const nextIcon = make('span', ''); nextIcon.dataset.icon = 'next'; next.append(nextIcon);
    controls.append(previous, play, next); document.querySelector('.track-bottom').append(controls);
  }
  byId('music-previous').disabled = !state.canPrevious; byId('music-next').disabled = !state.canNext;
  if (document.activeElement?.disabled && document.activeElement.closest('.music-controls')) play.focus({preventScroll:true});
  let access = byId('music-access');
  if (!access) {
    access = make('button', 'music-access', 'Conectar controles de Spotify');
    access.id = 'music-access'; access.dataset.action = 'open-media-access';
    document.querySelector('.music').append(access);
  }
  access.hidden = !state.needsAccess;
  document.querySelector('.music').classList.toggle('is-playing', Boolean(music?.playing));
}

/** Restores the prototype's climate slot using current/cached provider data and explicit missing states. */
export function renderNativeWeather(weather) {
  const state = weatherPresentation(weather);
  const card = document.querySelector('.weather'); card.setAttribute('aria-label', `Clima de ${state.city}: ${state.temperature}, ${state.description}`);
  card.querySelector('[data-icon]').dataset.icon = state.icon;
  byId('weather-temp').textContent = state.temperature; byId('weather-label').textContent = state.description;
  card.querySelector('.widget-caption').textContent = `${state.caption} · ${state.city}`;
  card.title = weather?.observedAt ? `Open-Meteo · ${new Date(weather.observedAt * 1000).toLocaleString('es-CO')}` : 'Datos meteorológicos de Open-Meteo';
}
