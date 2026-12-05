/** Creates local preview state. Actions never launch Android apps or contact external services. */
export function createHomeController(snapshot) {
  let state = { panel: null, triggerId: null };
  return {
    getState: () => ({ ...state }),
    dispatch(action, triggerId) {
      if (action.type === 'close-panel') { const previous = state; state = { panel: null, triggerId: null }; return { ...state, restoreId: previous.triggerId }; }
      let panel;
      if (action.type === 'open-library') panel = { kind: 'library', title: 'Tus aplicaciones' };
      else if (action.type === 'open-favorites') panel = { kind: 'favorites', title: 'Tus accesos rápidos' };
      else if (action.type === 'open-settings') panel = { kind: 'settings', title: 'A tu manera' };
      else if (action.type === 'open-app') {
        const app = snapshot.apps.find(item => item.id === action.appId);
        if (!app) throw new RangeError('Aplicación desconocida.');
        panel = { kind: 'preview', title: app.name, message: `Aquí se abriría ${app.name} en el televisor. Esta vista solo demuestra la navegación.` };
      } else if (action.type === 'preview-media') {
        const media = [...snapshot.continueWatching, ...(snapshot.nowPlaying.state === 'ready' ? [snapshot.nowPlaying.value] : [])].find(item => item.id === action.mediaId);
        if (!media) throw new RangeError('Contenido desconocido.');
        panel = { kind: 'preview', title: media.title, message: `${media.subtitle}. Vista de demostración: no se inicia reproducción ni se modifica tu historial.` };
      } else throw new RangeError('Acción desconocida.');
      state = { panel, triggerId: state.triggerId ?? triggerId };
      return { ...state };
    }
  };
}
