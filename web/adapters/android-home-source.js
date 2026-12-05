import { WEATHER_CODES } from '../domain/weather.js';
const PACKAGE = /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$/;
const percentage = value => Number.isFinite(value) && value >= 0 && value <= 100;
const assert = (condition, message) => { if (!condition) throw new Error(message); };

/** Validates the versioned native DTO and artwork origin before presentation. Throws on invalid input. */
export function validateNativeSnapshot(snapshot) {
  if (snapshot?.error) throw new Error(snapshot.error.message || 'No se pudo consultar el TV.');
  assert(snapshot?.protocolVersion === 1 && snapshot.mode === 'native', 'Versión de integración incompatible.');
  assert(Array.isArray(snapshot.apps) && snapshot.apps.length <= 200, 'Catálogo de aplicaciones inválido.');
  const seen = new Set();
  for (const app of snapshot.apps) {
    assert(PACKAGE.test(app.id) && !seen.has(app.id), 'Identificador de aplicación inválido o duplicado.');
    assert(typeof app.name === 'string' && app.name.trim().length > 0 && app.name.length <= 80, 'Nombre de aplicación inválido.');
    assert(app.iconUrl === `https://hyprtv.local/apps/${app.id}/icon.png` && app.bannerUrl === `https://hyprtv.local/apps/${app.id}/banner.png`, 'Imagen de aplicación no autorizada.');
    seen.add(app.id);
  }
  assert(typeof snapshot.connection?.connected === 'boolean' && typeof snapshot.connection.validated === 'boolean' && typeof snapshot.connection.transport === 'string', 'Estado de red inválido.');
  assert(percentage(snapshot.metrics?.memoryPercent) && percentage(snapshot.metrics.storagePercent) && Number.isFinite(snapshot.metrics.freeStorageGb) && snapshot.metrics.freeStorageGb >= 0, 'Métricas inválidas.');
  assert(typeof snapshot.quietMode === 'boolean', 'Preferencias inválidas.');
  if (snapshot.favorites !== undefined) {
    assert(Array.isArray(snapshot.favorites) && snapshot.favorites.length <= 16 && new Set(snapshot.favorites).size === snapshot.favorites.length && snapshot.favorites.every(id => seen.has(id)), 'Accesos rápidos inválidos.');
  }
  if (snapshot.weather !== undefined) {
    const weather = snapshot.weather;
    assert(weather && ['loading','ready','stale','unavailable'].includes(weather.state) && typeof weather.city === 'string' && weather.city.length <= 80 && weather.source === 'Open-Meteo' && typeof weather.isDay === 'boolean', 'Estado del clima inválido.');
    const usable = weather.state === 'ready' || weather.state === 'stale';
    assert(usable ? Number.isFinite(weather.temperatureCelsius) && weather.temperatureCelsius >= -100 && weather.temperatureCelsius <= 60 && WEATHER_CODES.has(weather.code) && Number.isInteger(weather.observedAt) && weather.observedAt > 0 : weather.temperatureCelsius === null && weather.code === null && weather.observedAt === null, 'Datos del clima inválidos.');
  }
  if (snapshot.music !== undefined) {
    const music = snapshot.music;
    assert(music && ['access', 'active', 'playing'].every(key => typeof music[key] === 'boolean'), 'Estado musical inválido.');
    assert(['canPrevious','canNext'].every(key => music[key] === undefined || typeof music[key] === 'boolean'), 'Controles musicales inválidos.');
    assert(['title', 'artist'].every(key => typeof music[key] === 'string' && music[key].length <= 180), 'Metadatos musicales inválidos.');
    assert((!music.active || music.access) && (!music.playing || music.active), 'Sesión musical incoherente.');
  }
  return snapshot;
}

/** Adapter for the trusted local Android bridge; commands reject on error, timeout or disposal. */
export function createAndroidSource(bridge, events = document) {
  let sequence = 0;
  const pending = new Map();
  const onResult = event => {
    const result = event.detail;
    if (!result || typeof result.id !== 'string' || typeof result.ok !== 'boolean') return;
    const entry = pending.get(result.id); if (!entry) return;
    clearTimeout(entry.timer); pending.delete(result.id);
    if (result.ok) entry.resolve(); else entry.reject(new Error(result.error?.message || 'Android no pudo completar la acción.'));
  };
  events.addEventListener('hypr-native-result', onResult);
  return {
    async load() { return validateNativeSnapshot(JSON.parse(bridge.snapshot())); },
    command(action, parameters = {}) {
      if (!['launchApp', 'openSettings', 'openPreviousHome', 'setQuietMode', 'openSpotify', 'toggleSpotify', 'openMediaAccess', 'previousSpotify', 'nextSpotify', 'setFavorites'].includes(action)) return Promise.reject(new Error('Acción no permitida.'));
      const id = `home_${++sequence}`;
      return new Promise((resolve, reject) => {
        const timer = setTimeout(() => { pending.delete(id); reject(new Error('El televisor no respondió. Inténtalo de nuevo.')); }, 8000);
        pending.set(id, { resolve, reject, timer });
        try { bridge.dispatch(JSON.stringify({ ...parameters, id, action })); }
        catch (error) { clearTimeout(timer); pending.delete(id); reject(error); }
      });
    },
    dispose() {
      events.removeEventListener('hypr-native-result', onResult);
      for (const entry of pending.values()) { clearTimeout(entry.timer); entry.reject(new Error('La conexión con Home se cerró.')); }
      pending.clear();
    }
  };
}
