package local.hyprtv.preview.domain;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Framework-free policy: only safe launchable app entries, with a stable favorites order and safe RAM cleanup rules. */
public final class AppPolicy {
    private static final Pattern PACKAGE = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+");
    private static final Pattern UNSAFE = Pattern.compile("factory|hkcfac|producttest|oem\\.qa|\\.cts\\.|ctsshim|engineering|calibrat|productiontest");
    private static final List<String> HIDDEN = Arrays.asList("com.gathin.tvhome", "local.hyprtv.preview", "com.android.tv.settings", "com.android.settings", "com.android.camera2");
    private static final List<String> PROTECTED_EXACT = Arrays.asList(
            "android", "com.android.systemui", "com.android.shell", "com.android.phone",
            "com.android.se", "com.android.bluetooth", "com.android.keychain");
    private static final List<String> PROTECTED_PREFIXES = Arrays.asList(
            "com.android.providers.", "com.android.networkstack", "com.google.android.gms",
            "com.google.android.gsf", "com.google.android.ext.", "com.google.android.permissioncontroller",
            "com.google.android.inputmethod", "com.google.android.tv.remote", "com.google.android.tungsten.",
            "com.droidlogic", "com.mft.", "com.nanosic.", "com.dolby.", "android.ext.");
    private static final List<String> FAVORITES = Arrays.asList("com.disney.disneyplus", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "com.google.android.youtube.tv", "com.android.vending", "com.esaba.downloader");
    private AppPolicy() {}
    public static boolean allowed(String packageName, String activityName) {
        return packageName != null && activityName != null && PACKAGE.matcher(packageName).matches()
                && !HIDDEN.contains(packageName)
                && !UNSAFE.matcher((packageName + "/" + activityName).toLowerCase(Locale.ROOT)).find();
    }
    public static int rank(String packageName) { int index = FAVORITES.indexOf(packageName); return index < 0 ? FAVORITES.size() : index; }
    /** True only for non-essential background packages that can be safely trimmed without disrupting OS or active music. */
    public static boolean cleanableBackground(String packageName, boolean spotifyPlaying) {
        if (packageName == null || !PACKAGE.matcher(packageName).matches()) return false;
        if (HIDDEN.contains(packageName) || PROTECTED_EXACT.contains(packageName)) return false;
        if (UNSAFE.matcher(packageName.toLowerCase(Locale.ROOT)).find()) return false;
        if (spotifyPlaying && "com.spotify.tv.android".equals(packageName)) return false;
        for (String prefix : PROTECTED_PREFIXES) {
            if (packageName.startsWith(prefix)) return false;
        }
        return true;
    }
}
