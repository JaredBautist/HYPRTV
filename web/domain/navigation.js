const VECTORS = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] };

/** Returns the closest directional target ID, or current ID at an edge. Rectangles use viewport coordinates. */
export function nextTarget(currentId, direction, targets) {
  const current = targets.find(target => target.id === currentId);
  if (!current) return targets[0]?.id ?? null;
  const vector = VECTORS[direction];
  if (!vector) return currentId;
  const horizontal = vector[0] !== 0;
  const center = rect => [rect.x + rect.width / 2, rect.y + rect.height / 2];
  const origin = center(current);
  const candidates = targets.filter(target => target.id !== currentId).map(target => {
    const point = center(target);
    const dx = point[0] - origin[0], dy = point[1] - origin[1];
    const forward = dx * vector[0] + dy * vector[1];
    const perpendicular = Math.abs(horizontal ? dy : dx);
    const overlap = horizontal
      ? Math.min(current.y + current.height, target.y + target.height) - Math.max(current.y, target.y)
      : Math.min(current.x + current.width, target.x + target.width) - Math.max(current.x, target.x);
    return { id: target.id, forward, score: forward + perpendicular * 3 + (overlap > 0 ? 0 : 10000) };
  }).filter(target => target.forward > 1).sort((a, b) => a.score - b.score || a.id.localeCompare(b.id));
  return candidates[0]?.id ?? currentId;
}
