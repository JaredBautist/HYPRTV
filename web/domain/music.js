/** Pure presentation state for Spotify. Missing session metadata never implies active playback. */
export function musicPresentation(music) {
  const active = Boolean(music?.access && music.active);
  return {
    title: active && music.title ? music.title : 'Tu música',
    artist: active ? music.artist || 'Spotify' : 'Tu próxima canción empieza en Spotify',
    action: active ? 'toggle-spotify' : 'open-spotify',
    controlLabel: active ? music.playing ? 'Pausar Spotify' : 'Reanudar Spotify' : 'Abrir Spotify',
    icon: active && music.playing ? 'pause' : 'play',
    caption: active ? music.playing ? 'Sonando en Spotify' : 'Spotify · en pausa' : 'Spotify · a tu ritmo',
    canPrevious: active && music.canPrevious === true,
    canNext: active && music.canNext === true,
    needsAccess: !music?.access,
  };
}
