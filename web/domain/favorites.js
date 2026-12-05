export const FAVORITE_LIMIT = 16;
/** Resolves persisted ordered IDs against current apps; absent preferences retain four initial defaults. */
export function selectedFavorites(snapshot) {
  const ids = snapshot.favorites ?? snapshot.apps.slice(0, 4).map(app => app.id);
  return ids.map(id => snapshot.apps.find(app => app.id === id)).filter(Boolean);
}
/** Preserves existing order and appends additions. Throws if the shelf limit would be exceeded. */
export function updateFavoriteSelection(current, id, selected) {
  if (!selected) return current.filter(value => value !== id);
  if (current.includes(id)) return [...current];
  if (current.length >= FAVORITE_LIMIT) throw new RangeError(`Puedes elegir hasta ${FAVORITE_LIMIT} accesos rápidos.`);
  return [...current, id];
}
