import { selectedFavorites, updateFavoriteSelection, FAVORITE_LIMIT } from '../domain/favorites.js';
import { appImage } from './native-home-view.js';

/** Builds a remote-operable editor. Draft changes stay local until Save succeeds. */
export function renderFavoritesEditor(container, snapshot, onSave) {
  let selected = selectedFavorites(snapshot).map(app => app.id);
  const note = document.createElement('p'); note.className = 'dialog-note favorites-intro';
  note.textContent = `Elige hasta ${FAVORITE_LIMIT} accesos. Los nuevos se añaden al final; usa las flechas para recorrer la fila.`;
  const list = document.createElement('div'); list.className = 'favorites-list';
  const status = document.createElement('p'); status.className = 'favorites-status'; status.setAttribute('role', 'status');
  const save = document.createElement('button'); save.id = 'save-favorites'; save.className = 'primary'; save.textContent = 'Guardar accesos';
  const count = () => { status.textContent = `${selected.length} de ${FAVORITE_LIMIT} seleccionadas`; };
  for (const app of snapshot.apps) {
    const row = document.createElement('label'); row.className = 'favorite-option';
    const name = document.createElement('span'); name.textContent = app.name;
    const checkbox = document.createElement('input'); checkbox.type = 'checkbox'; checkbox.id = `favorite-${app.id}`; checkbox.checked = selected.includes(app.id); row.htmlFor = checkbox.id;
    checkbox.addEventListener('change', () => {
      try { selected = updateFavoriteSelection(selected, app.id, checkbox.checked); count(); }
      catch (error) { checkbox.checked = false; status.textContent = error.message; }
    });
    row.append(appImage(app), name, checkbox); list.append(row);
  }
  save.addEventListener('click', async () => {
    const fields = [...list.querySelectorAll('input')]; fields.forEach(input => { input.disabled = true; }); save.disabled = true;
    try { await onSave([...selected]); }
    catch (error) { status.textContent = error.message; }
    finally { fields.forEach(input => { input.disabled = false; }); save.disabled = false; }
  });
  count(); container.append(note, list, status, save);
}
