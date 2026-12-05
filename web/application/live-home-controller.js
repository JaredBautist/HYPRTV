/** Live Home actions. The native adapter remains responsible for revalidating installed packages. */
export function createLiveHomeController(initialSnapshot, source) {
  let snapshot = initialSnapshot;
  return {
    update(nextSnapshot) { snapshot = nextSnapshot; },
    async launch(appId) {
      if (!snapshot.apps.some(app => app.id === appId)) throw new Error('Esta aplicación ya no está disponible.');
      await source.command('launchApp', { packageName: appId });
    },
    async setQuietMode(enabled) { await source.command('setQuietMode', { enabled }); },
    async setFavorites(packageNames) {
      if (!Array.isArray(packageNames) || packageNames.length > 16 || new Set(packageNames).size !== packageNames.length || !packageNames.every(id => snapshot.apps.some(app => app.id === id))) throw new Error('Selección de accesos rápidos inválida.');
      await source.command('setFavorites', {packageNames});
    },
    async previousSpotify() { await source.command('previousSpotify'); },
    async nextSpotify() { await source.command('nextSpotify'); },
    async openSpotify() { await source.command('openSpotify'); },
    async toggleSpotify() { await source.command('toggleSpotify'); },
    async openMediaAccess() { await source.command('openMediaAccess'); },
    async openSettings() { await source.command('openSettings'); },
    async openPreviousHome() { await source.command('openPreviousHome'); }
  };
}
