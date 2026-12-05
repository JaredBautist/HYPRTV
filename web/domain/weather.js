export const WEATHER_CODES = new Set([0,1,2,3,45,48,51,53,55,56,57,61,63,65,66,67,71,73,75,77,80,81,82,85,86,95,96,99]);
function condition(code, day) {
  if (code === 0) return [day ? 'Despejado' : 'Noche despejada', day ? 'sun' : 'moon'];
  if (code === 1 || code === 2) return ['Parcialmente nublado', day ? 'cloud' : 'moon-cloud'];
  if (code === 3) return ['Nublado', 'overcast'];
  if (code === 45 || code === 48) return ['Niebla', 'overcast'];
  if (code >= 95) return ['Tormenta', 'storm'];
  if ((code >= 71 && code <= 77) || code === 85 || code === 86) return ['Nieve', 'overcast'];
  return [code < 60 ? 'Llovizna' : 'Lluvia', 'rain'];
}
/** Maps real weather states to concise Spanish copy, never substitutes a demonstration temperature. */
export function weatherPresentation(weather) {
  const city = weather?.city ?? 'tu ciudad';
  if (!weather || weather.state === 'loading') return {temperature:'—',description:'Cargando clima…',caption:'Clima',icon:'cloud',city};
  if (weather.state === 'unavailable') return {temperature:'—',description:'Clima no disponible',caption:'Clima',icon:'cloud',city};
  const [description, icon] = condition(weather.code, weather.isDay);
  return {temperature:`${Math.round(weather.temperatureCelsius)}°`,description:weather.state === 'stale' ? `${description} · dato guardado` : description,caption:'Clima',icon,city};
}
