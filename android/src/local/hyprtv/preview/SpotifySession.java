package local.hyprtv.preview;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.List;

/** Local Spotify-only media adapter. Observes sessions while Home is visible; stores no metadata. */
final class SpotifySession {
    static final String PACKAGE = "com.spotify.tv.android";
    private final MediaSessionManager manager;
    private final ComponentName accessComponent;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable changed;
    private MediaController observed;
    private boolean listening;
    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata metadata) { changed.run(); }
        @Override public void onPlaybackStateChanged(PlaybackState state) { changed.run(); }
        @Override public void onSessionDestroyed() { observe(null); changed.run(); }
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener sessionListener;
    SpotifySession(Context context, Runnable changed) {
        manager = (MediaSessionManager)context.getSystemService(Context.MEDIA_SESSION_SERVICE);
        accessComponent = new ComponentName(context, MediaAccessService.class);
        this.changed = changed;
        sessionListener = sessions -> { observe(select(sessions)); changed.run(); };
    }
    private static MediaController select(List<MediaController> sessions) {
        if (sessions != null) for (MediaController session : sessions) {
            if (PACKAGE.equals(session.getPackageName())) return session;
        }
        return null;
    }
    private MediaController current() { return select(manager.getActiveSessions(accessComponent)); }
    private static String bounded(CharSequence value) {
        if (value == null) return "";
        String text = value.toString(); return text.substring(0, Math.min(text.length(), 180));
    }
    private static boolean playing(PlaybackState state) {
        return state != null && state.getState() == PlaybackState.STATE_PLAYING;
    }
    boolean isPlaying() {
        try {
            MediaController session = current();
            return session != null && playing(session.getPlaybackState());
        } catch (SecurityException denied) { return false; }
    }
    /** Returns a bounded DTO; denied media access is an explicit idle state, not an exception. */
    JSONObject snapshot() throws JSONException {
        MediaController session = null; boolean access = true;
        try { session = current(); } catch (SecurityException denied) { access = false; }
        MediaMetadata metadata = session == null ? null : session.getMetadata();
        PlaybackState state = session == null ? null : session.getPlaybackState();
        return new JSONObject().put("access", access).put("active", session != null)
            .put("playing", playing(state))
            .put("canPrevious", supports(state, PlaybackState.ACTION_SKIP_TO_PREVIOUS))
            .put("canNext", supports(state, PlaybackState.ACTION_SKIP_TO_NEXT))
            .put("title", bounded(metadata == null ? null : metadata.getText(MediaMetadata.METADATA_KEY_TITLE)))
            .put("artist", bounded(metadata == null ? null : metadata.getText(MediaMetadata.METADATA_KEY_ARTIST)));
    }
    /** Toggles only Spotify when its session advertises the required transport action. */
    boolean toggle() {
        MediaController session = current();
        if (session == null) return false;
        PlaybackState state = session.getPlaybackState();
        if (state == null) return false;
        boolean pause = playing(state);
        long required = pause ? PlaybackState.ACTION_PAUSE : PlaybackState.ACTION_PLAY;
        if ((state.getActions() & (required | PlaybackState.ACTION_PLAY_PAUSE)) == 0) return false;
        if (pause) session.getTransportControls().pause(); else session.getTransportControls().play();
        return true;
    }
    private static boolean supports(PlaybackState state, long action) {
        return state != null && (state.getActions() & action) != 0;
    }
    /** Skips within Spotify only; returns false if no session or unsupported by the current queue. */
    boolean skip(boolean next) {
        MediaController session = current();
        if (session == null || !supports(session.getPlaybackState(), next ? PlaybackState.ACTION_SKIP_TO_NEXT : PlaybackState.ACTION_SKIP_TO_PREVIOUS)) return false;
        if (next) session.getTransportControls().skipToNext(); else session.getTransportControls().skipToPrevious();
        return true;
    }
    private void observe(MediaController next) {
        if (observed != null) observed.unregisterCallback(callback);
        observed = next;
        if (observed != null) observed.registerCallback(callback, handler);
    }
    void start() {
        stop();
        try {
            observe(current());
            manager.addOnActiveSessionsChangedListener(sessionListener, accessComponent, handler);
            listening = true;
        } catch (SecurityException denied) { observe(null); }
    }
    void stop() {
        if (listening) manager.removeOnActiveSessionsChangedListener(sessionListener);
        listening = false; observe(null);
    }
}
