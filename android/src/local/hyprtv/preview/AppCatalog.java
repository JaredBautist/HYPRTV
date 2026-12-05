package local.hyprtv.preview;

import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import local.hyprtv.preview.domain.AppPolicy;

/** PackageManager adapter. Never constructs an intent from unvalidated web content. */
final class AppCatalog {
    private final Context context;
    private final PackageManager packages;
    private final LruCache<String, byte[]> artwork = new LruCache<>(24);
    AppCatalog(Context context) { this.context = context; this.packages = context.getPackageManager(); }

    private List<ResolveInfo> cachedEntries;
    private List<ResolveInfo> entries() {
        if (cachedEntries == null) cachedEntries = queryEntries();
        return cachedEntries;
    }
    private List<ResolveInfo> queryEntries() {
        Map<String, ResolveInfo> byPackage = new LinkedHashMap<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo entry : packages.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                if (entry.activityInfo == null || !entry.activityInfo.enabled || !entry.activityInfo.exported || !entry.activityInfo.applicationInfo.enabled) continue;
                String name = entry.activityInfo.packageName;
                if (!AppPolicy.allowed(name, entry.activityInfo.name)) continue;
                // A TV Home should not expose internal mobile-only system tools.
                if (category.equals(Intent.CATEGORY_LAUNCHER) && (entry.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && !byPackage.containsKey(name)) continue;
                if (!byPackage.containsKey(name)) byPackage.put(name, entry);
            }
        }
        List<ResolveInfo> result = new ArrayList<>(byPackage.values());
        Collections.sort(result, (a, b) -> {
            int rank = Integer.compare(AppPolicy.rank(a.activityInfo.packageName), AppPolicy.rank(b.activityInfo.packageName));
            return rank != 0 ? rank : a.loadLabel(packages).toString().compareToIgnoreCase(b.loadLabel(packages).toString());
        });
        return result;
    }
    synchronized JSONArray snapshot() throws JSONException {
        JSONArray result = new JSONArray();
        for (ResolveInfo entry : entries()) {
            String name = entry.activityInfo.packageName;
            String label = entry.loadLabel(packages).toString().replaceAll("[\\p{Cntrl}]", "");
            if (label.length() > 80) label = label.substring(0, 80);
            result.put(new JSONObject().put("id", name).put("name", label)
                    .put("iconUrl", "https://hyprtv.local/apps/" + name + "/icon.png")
                    .put("bannerUrl", "https://hyprtv.local/apps/" + name + "/banner.png"));
        }
        return result;
    }
    private ResolveInfo find(String name) {
        for (ResolveInfo entry : entries()) if (entry.activityInfo.packageName.equals(name)) return entry;
        return null;
    }
    synchronized Intent launchIntent(String name) {
        ResolveInfo entry = null;
        for (ResolveInfo candidate : queryEntries()) if (candidate.activityInfo.packageName.equals(name)) { entry = candidate; break; }
        if (entry == null) return null;
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(name, entry.activityInfo.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }
    void trim() { artwork.evictAll(); }
    synchronized void invalidate() { cachedEntries = null; }
    synchronized void packagesChanged() { cachedEntries = null; artwork.evictAll(); }

    /** Returns a bounded PNG for a current catalog entry; null for missing apps or unsupported art. */
    synchronized byte[] image(String name, boolean banner) {
        ResolveInfo entry = find(name);
        if (entry == null) return null;
        String key = name + (banner ? "/banner" : "/icon");
        byte[] cached = artwork.get(key); if (cached != null) return cached;
        Drawable drawable = banner ? entry.activityInfo.loadBanner(packages) : entry.loadIcon(packages);
        if (drawable == null) drawable = entry.loadIcon(packages);
        if (drawable == null) return null;
        int width = banner ? 480 : 96, height = banner ? 270 : 96;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap); canvas.drawColor(Color.rgb(36, 33, 47));
        float ratio = Math.min((float) width / Math.max(1, drawable.getIntrinsicWidth()), (float) height / Math.max(1, drawable.getIntrinsicHeight()));
        int imageWidth = Math.max(1, Math.round(Math.max(1, drawable.getIntrinsicWidth()) * ratio));
        int imageHeight = Math.max(1, Math.round(Math.max(1, drawable.getIntrinsicHeight()) * ratio));
        drawable.setBounds((width-imageWidth)/2, (height-imageHeight)/2, (width+imageWidth)/2, (height+imageHeight)/2);
        drawable.draw(canvas);
        ByteArrayOutputStream output = new ByteArrayOutputStream(); bitmap.compress(Bitmap.CompressFormat.PNG, 100, output); bitmap.recycle();
        byte[] encoded = output.toByteArray(); artwork.put(key, encoded); return encoded;
    }
}
