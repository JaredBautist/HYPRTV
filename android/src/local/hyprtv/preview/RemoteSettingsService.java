package local.hyprtv.preview;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.content.Intent;
import android.provider.Settings;
import android.content.ActivityNotFoundException;
import android.util.Log;

/** Optional, user-enabled key filter: the remote's wheel opens the Hypr TV panel from any screen,
 *  and a second press opens Android Settings. No accessibility events or window content are requested. */
public final class RemoteSettingsService extends AccessibilityService implements WheelPanel.Actions {
    private WheelPanel panel;
    @Override protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_HOME) { close(); return false; }
        if (code != KeyEvent.KEYCODE_NOTIFICATION && code != KeyEvent.KEYCODE_SETTINGS) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            if (panel == null) open(); else settings();
        }
        return true;
    }
    private void open() {
        try {
            WheelPanel next = new WheelPanel(this, this);
            getSystemService(WindowManager.class).addView(next, next.window());
            panel = next;
        } catch (RuntimeException error) {
            // The wheel must never go dead: fall back to Settings if the panel cannot be drawn.
            Log.e("HyprTvPreview", "PANEL_UNAVAILABLE", error); settings();
        }
    }
    @Override public void close() {
        if (panel == null) return;
        WheelPanel closing = panel;
        panel = null;
        try { getSystemService(WindowManager.class).removeViewImmediate(closing); }
        catch (RuntimeException ignored) { }
        closing.release();
    }
    @Override public void home() { close(); performGlobalAction(GLOBAL_ACTION_HOME); }
    @Override public void library() { start(new Intent(this, PreviewActivity.class).putExtra("openLibrary", true)); }
    @Override public void settings() { start(new Intent(Settings.ACTION_SETTINGS)); }
    private void start(Intent intent) {
        close();
        try { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException | SecurityException error) { Log.w("HyprTvPreview", "SCREEN_UNAVAILABLE", error); }
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { /* No event types subscribed. */ }
    @Override public void onInterrupt() { close(); }
    @Override public boolean onUnbind(Intent intent) { close(); return super.onUnbind(intent); }
}
