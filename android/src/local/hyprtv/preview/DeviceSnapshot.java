package local.hyprtv.preview;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.StatFs;
import org.json.JSONObject;
import org.json.JSONException;

/** Reads current system status without accessing Wi-Fi names, accounts, location or usage history. */
final class DeviceSnapshot {
    private final Context context;
    DeviceSnapshot(Context context) { this.context = context; }
    JSONObject connection() throws JSONException {
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities capabilities = manager.getNetworkCapabilities(manager.getActiveNetwork());
        String transport = "Sin conexión";
        if (capabilities != null) {
            transport = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                    : capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "Ethernet" : "Red";
        }
        return new JSONObject().put("connected", capabilities != null)
                .put("validated", capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)).put("transport", transport);
    }
    JSONObject metrics() throws JSONException {
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        ((ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(memory);
        StatFs disk = new StatFs(context.getFilesDir().getAbsolutePath());
        return new JSONObject().put("memoryPercent", percentage(memory.totalMem - memory.availMem, memory.totalMem))
                .put("storagePercent", percentage(disk.getTotalBytes() - disk.getAvailableBytes(), disk.getTotalBytes()))
                .put("freeStorageGb", Math.round(disk.getAvailableBytes() / (1024.0 * 1024 * 1024) * 10.0) / 10.0);
    }
    private static int percentage(long used, long total) { return total <= 0 ? 0 : (int)Math.max(0, Math.min(100, Math.round(used * 100.0 / total))); }
}
