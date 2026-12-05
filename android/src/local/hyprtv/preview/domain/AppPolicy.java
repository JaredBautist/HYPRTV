package local.hyprtv.preview.domain;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Framework-free policy: only safe launchable app entries, with a stable favorites order. */
public final class AppPolicy {
    private static final Pattern PACKAGE = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+");
    private static final Pattern UNSAFE = Pattern.compile("factory|hkcfac|producttest|oem\\.qa|\\.cts\\.|ctsshim|engineering|calibrat|productiontest");
    private static final List<String> HIDDEN = Arrays.asList("com.gathin.tvhome", "local.hyprtv.preview", "com.android.tv.settings", "com.android.settings", "com.android.camera2");
    private static final List<String> FAVORITES = Arrays.asList("com.disney.disneyplus", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "com.google.android.youtube.tv", "com.android.vending", "com.esaba.downloader");
    private AppPolicy() {}
    public static boolean allowed(String packageName, String activityName) {
        return packageName != null && activityName != null && PACKAGE.matcher(packageName).matches()
                && !HIDDEN.contains(packageName)
                && !UNSAFE.matcher((packageName + "/" + activityName).toLowerCase(Locale.ROOT)).find();
    }
    public static int rank(String packageName) { int index = FAVORITES.indexOf(packageName); return index < 0 ? FAVORITES.size() : index; }
}
