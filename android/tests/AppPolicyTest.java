import local.hyprtv.preview.domain.AppPolicy;

public final class AppPolicyTest {
    public static void main(String[] args) {
        require(AppPolicy.allowed("com.netflix.ninja", ".MainActivity"), "Netflix should be available");
        require(AppPolicy.allowed("com.android.mgstv", ".WelcomeActivity"), "Installed TV app should be available");
        for (String name : new String[]{"android", "com.android.tv.settings", "com.gathin.tvhome", "local.hyprtv.preview", "com.cvte.tv.hkcfac", "com.vendor.producttest", "com.android.cts.ctsshim", "com.vendor.factory", "x;am start", "https://example.com"})
            require(!AppPolicy.allowed(name, ".MainActivity"), "Unsafe/unrelated entry allowed: " + name);
        require(!AppPolicy.allowed("com.vendor.tools", ".FactoryMenu"), "Factory activity allowed");
        require(AppPolicy.rank("com.disney.disneyplus") < AppPolicy.rank("com.netflix.ninja"), "Favorite order changed");
        require(AppPolicy.rank("com.google.android.youtube.tv") < AppPolicy.rank("com.android.mgstv"), "Library should follow favorites");
        require(AppPolicy.cleanableBackground("com.netflix.ninja", false), "Netflix should be cleanable");
        require(AppPolicy.cleanableBackground("com.spotify.tv.android", false), "Paused Spotify should be cleanable");
        require(!AppPolicy.cleanableBackground("com.spotify.tv.android", true), "Playing Spotify must not be killed");
        for (String core : new String[]{"android", "local.hyprtv.preview", "com.gathin.tvhome", "com.android.systemui", "com.google.android.gms", "com.droidlogic.tv.settings", "com.google.android.inputmethod.latin", "com.mft.rcupair"})
            require(!AppPolicy.cleanableBackground(core, false), "Protected package marked cleanable: " + core);
        System.out.println("AppPolicy: all package safety, ordering and RAM cleaner cases passed");
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
