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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import local.hyprtv.preview.domain.AppPolicy;

/** PackageManager adapter for safe launchable TV apps and bounded native bitmaps. */
final class AppCatalog {
    static final class AppItem {
        final String id;
        final String name;
        AppItem(String id, String name) { this.id = id; this.name = name; }
    }
    private final PackageManager packages;
    private final LruCache<String, Bitmap> artwork = new LruCache<>(20);
    private List<ResolveInfo> cachedEntries;
    AppCatalog(Context context) { this.packages = context.getPackageManager(); }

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
    synchronized List<AppItem> items() {
        List<AppItem> list = new ArrayList<>();
        for (ResolveInfo entry : entries()) {
            String name = entry.activityInfo.packageName;
            String label = entry.loadLabel(packages).toString().replaceAll("[\\p{Cntrl}]", "");
            if (label.length() > 80) label = label.substring(0, 80);
            list.add(new AppItem(name, label));
        }
        return list;
    }
    synchronized JSONArray snapshot() throws JSONException {
        JSONArray result = new JSONArray();
        for (AppItem item : items()) {
            result.put(new JSONObject().put("id", item.id).put("name", item.name));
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
                .setComponent(new ComponentName(name, entry.activityInfo.name))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }
    synchronized void trim() { artwork.evictAll(); }
    synchronized void invalidate() { cachedEntries = null; }
    synchronized void packagesChanged() { cachedEntries = null; artwork.evictAll(); }

    /** Renders a bounded bitmap for an installed app banner or icon. */
    synchronized Bitmap bitmap(String name, boolean banner) {
        ResolveInfo entry = find(name);
        if (entry == null) return null;
        String key = name + (banner ? "/banner" : "/icon");
        Bitmap cached = artwork.get(key);
        if (cached != null && !cached.isRecycled()) return cached;
        Drawable drawable = banner ? entry.activityInfo.loadBanner(packages) : entry.loadIcon(packages);
        boolean isBanner = banner && drawable != null;
        if (drawable == null) drawable = entry.loadIcon(packages);
        if (drawable == null) return null;
        int width = banner ? 480 : 112, height = banner ? 270 : 112;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        if (banner) canvas.drawColor(Color.rgb(36, 33, 47));
        int dw = Math.max(1, drawable.getIntrinsicWidth()), dh = Math.max(1, drawable.getIntrinsicHeight());
        float ratio = isBanner ? Math.max((float) width / dw, (float) height / dh)
                : Math.min((float) width / dw, (float) height / dh);
        if (banner && !isBanner) ratio *= 0.62f;
        int iw = Math.max(1, Math.round(dw * ratio)), ih = Math.max(1, Math.round(dh * ratio));
        drawable.setBounds((width - iw) / 2, (height - ih) / 2, (width + iw) / 2, (height + ih) / 2);
        drawable.draw(canvas);
        artwork.put(key, bitmap);
        return bitmap;
    }
}
