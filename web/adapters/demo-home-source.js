export class HomeDataError extends Error { name = 'HomeDataError'; }
const apps = [
  { id: 'disney', name: 'Disney+', packageName: 'com.disney.disneyplus' },
  { id: 'netflix', name: 'Netflix', packageName: 'com.netflix.ninja' },
  { id: 'prime', name: 'Prime Video', packageName: 'com.amazon.amazonvideo.livingroom' },
  { id: 'youtube', name: 'YouTube', packageName: 'com.google.android.youtube.tv' },
  { id: 'store', name: 'Play Store', packageName: 'com.android.vending' },
  { id: 'downloader', name: 'Downloader', packageName: 'com.esaba.downloader' }
];
const ready = value => ({ state: 'ready', source: 'demo', value });
export const demoSnapshot = {
  mode: 'demo', apps,
  continueWatching: [
    { id: 'blue', title: 'Perfect Blue', subtitle: 'Una noche de anime', appId: 'netflix', progress: 0.42, art: 'blue', detail: 'Película · 48 min restantes' },
    { id: 'lofi', title: 'After hours', subtitle: 'Lofi para desconectar', appId: 'youtube', progress: 0.24, art: 'lofi', detail: 'Playlist · Sin prisa' },
    { id: 'cosmos', title: 'Más allá del azul', subtitle: 'Un viaje entre estrellas', appId: 'prime', progress: 0.66, art: 'cosmos', detail: 'Documental · Episodio 03' },
    { id: 'sakura', title: 'Pequeños mundos', subtitle: 'Historias para quedarse', appId: 'disney', progress: 0.12, art: 'sakura', detail: 'Colección · Para esta noche' }
  ],
  nowPlaying: ready({ id: 'cryin', title: 'Cryin’', subtitle: 'Aerosmith · Get a Grip', appId: 'youtube', progress: 0.38 }),
  weather: ready({ celsius: 29, description: 'Parcialmente nublado' }),
  metrics: ready({ cpuPercent: 12, memoryPercent: 28, temperatureCelsius: null })
};
const finiteRange = (value, min, max) => Number.isFinite(value) && value >= min && value <= max;
const nonempty = value => typeof value === 'string' && value.trim().length > 0;
function requireValue(condition, message) { if (!condition) throw new HomeDataError(message); }

/** Validates adapter input; returns the snapshot or throws HomeDataError with a boundary-specific message. */
export function validateSnapshot(snapshot) {
  requireValue(snapshot?.mode === 'demo', 'Se esperaba una fuente de demostración.');
  requireValue(Array.isArray(snapshot.apps) && Array.isArray(snapshot.continueWatching), 'La biblioteca no es válida.');
  const appIds = new Set();
  for (const app of snapshot.apps) {
    requireValue(nonempty(app.id) && nonempty(app.name) && nonempty(app.packageName) && !appIds.has(app.id), 'Aplicación duplicada o incompleta.');
    appIds.add(app.id);
  }
  const mediaIds = new Set();
  const validateMedia = media => {
    requireValue(media && nonempty(media.id) && nonempty(media.title) && nonempty(media.subtitle) && appIds.has(media.appId), 'Contenido sin aplicación o título válido.');
    requireValue(!mediaIds.has(media.id), 'Contenido duplicado.');
    mediaIds.add(media.id);
    requireValue(media.progress === null || finiteRange(media.progress, 0, 1), 'Progreso fuera de rango.');
  };
  snapshot.continueWatching.forEach(validateMedia);
  for (const key of ['nowPlaying', 'weather', 'metrics']) {
    const sample = snapshot[key];
    requireValue(sample?.state === 'ready' || sample?.state === 'unavailable', 'Estado de datos desconocido.');
    if (sample.state === 'unavailable') { requireValue(nonempty(sample.reason), 'Falta el motivo de indisponibilidad.'); continue; }
    requireValue(sample.source === 'demo' && sample.value, 'Falta el origen de demostración.');
    if (key === 'nowPlaying') validateMedia(sample.value);
    if (key === 'weather') requireValue(finiteRange(sample.value.celsius, -100, 100) && nonempty(sample.value.description), 'Clima inválido.');
    if (key === 'metrics') requireValue(finiteRange(sample.value.cpuPercent, 0, 100) && finiteRange(sample.value.memoryPercent, 0, 100) && (sample.value.temperatureCelsius === null || finiteRange(sample.value.temperatureCelsius, -100, 150)), 'Métricas inválidas.');
  }
  return snapshot;
}

export const demoHomeSource = { async load() { return validateSnapshot(structuredClone(demoSnapshot)); } };
