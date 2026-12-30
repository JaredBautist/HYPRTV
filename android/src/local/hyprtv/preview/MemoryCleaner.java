package local.hyprtv.preview;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Handler;
import android.os.Looper;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import local.hyprtv.preview.domain.AppPolicy;

/** Safely reclaims background/cached app processes without touching core Android services or active music. */
final class MemoryCleaner {
    interface Callback { void onCleaned(int memoryPercent, long freedMb); }
    private static final List<String> EXTRA_TARGETS = Arrays.asList(
            "com.android.vending",
            "com.google.android.youtube.tv",
            "com.google.android.youtube.tv.recommendations",
            "com.spotify.tv.android",
            "com.netflix.ninja",
            "com.disney.disneyplus",
            "com.amazon.amazonvideo.livingroom",
            "com.google.android.tts",
            "com.google.android.partnersetup",
            "com.google.android.apps.tv.dreamx",
            "com.google.android.katniss"
    );
    private static volatile boolean running;

    static void cleanAsync(Context context, List<String> catalogPackages, boolean spotifyPlaying, Callback callback) {
        if (running) return;
        running = true;
        final Context appContext = context.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                ActivityManager am = (ActivityManager) appContext.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo before = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(before);
                Set<String> targets = new LinkedHashSet<>(EXTRA_TARGETS);
                if (catalogPackages != null) targets.addAll(catalogPackages);
                for (ApplicationInfo info : appContext.getPackageManager().getInstalledApplications(0)) {
                    if (info != null && info.packageName != null) targets.add(info.packageName);
                }
                for (String pkg : targets) {
                    if (AppPolicy.cleanableBackground(pkg, spotifyPlaying)) {
                        try { am.killBackgroundProcesses(pkg); }
                        catch (RuntimeException ignored) { }
                    }
                }
                Runtime.getRuntime().gc();
                try { Thread.sleep(280); } catch (InterruptedException ignored) { }
                ActivityManager.MemoryInfo after = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(after);
                long deltaBytes = Math.max(0L, after.availMem - before.availMem);
                long freedMb = Math.round(deltaBytes / (1024.0 * 1024.0));
                int percent = after.totalMem <= 0 ? 0
                        : (int) Math.max(0, Math.min(100, Math.round((after.totalMem - after.availMem) * 100.0 / after.totalMem)));
                main.post(() -> callback.onCleaned(percent, freedMb));
            } finally {
                running = false;
            }
        }, "hypr-ram-clean").start();
    }
}
