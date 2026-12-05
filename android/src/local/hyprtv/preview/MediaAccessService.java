package local.hyprtv.preview;

import android.service.notification.NotificationListenerService;

/** Android's consent endpoint for media-session access. Never reads or stores notifications. */
public final class MediaAccessService extends NotificationListenerService {
    static Runnable accessChanged;
    @Override public void onListenerConnected() {
        if (accessChanged != null) accessChanged.run();
    }
    @Override public void onListenerDisconnected() {
        if (accessChanged != null) accessChanged.run();
    }
}
