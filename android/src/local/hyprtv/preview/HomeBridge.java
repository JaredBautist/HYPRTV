package local.hyprtv.preview;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.content.ActivityNotFoundException;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.util.Log;
import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;

/** Narrow trusted-content bridge. Only catalog launches, system settings and one local preference. */
final class HomeBridge {
    private final Activity activity;
    private final WebView webView;
    private final AppCatalog catalog;
    private final DeviceSnapshot device;
    private final SpotifySession music;
    private final WeatherSource weather;
    private final FavoriteApps favorites;
    private final SharedPreferences preferences;
    HomeBridge(Activity activity, WebView webView, AppCatalog catalog, SpotifySession music, WeatherSource weather) {
        this.activity = activity; this.webView = webView; this.catalog = catalog; this.music = music; this.weather = weather;
        device = new DeviceSnapshot(activity); preferences = activity.getSharedPreferences("home", Activity.MODE_PRIVATE);
        favorites = new FavoriteApps(preferences);
    }
    private final java.util.concurrent.atomic.AtomicBoolean reportedReady = new java.util.concurrent.atomic.AtomicBoolean();
    /** Reports local first-interactive timing once; stores no usage or device data. */
    @JavascriptInterface public void ready() {
        if (reportedReady.compareAndSet(false, true))
            Log.i("HyprTvPerf", "UI_READY_MS=" + (android.os.SystemClock.elapsedRealtime() - ((PreviewActivity)activity).createdAt));
    }
    @JavascriptInterface public String snapshot() {
        try {
            JSONArray apps = catalog.snapshot();
            return new JSONObject().put("protocolVersion", 1).put("mode", "native").put("apps", apps)
                    .put("favorites", favorites.snapshot(apps)).put("weather", weather.snapshot())
                    .put("connection", device.connection()).put("metrics", device.metrics())
                    .put("quietMode", preferences.getBoolean("quietMode", false)).put("music", music.snapshot()).toString();
        } catch (JSONException | RuntimeException error) {
            Log.e("HyprTvPreview", "SNAPSHOT_UNAVAILABLE: " + error.getClass().getSimpleName());
            return "{\"error\":{\"code\":\"SNAPSHOT_UNAVAILABLE\",\"message\":\"No se pudo leer el estado del TV.\"}}";
        }
    }
    @JavascriptInterface public void dispatch(String encoded) {
        if (encoded == null || encoded.length() > 2048) return;
        final JSONObject command;
        final String id;
        try { command = new JSONObject(encoded); id = command.getString("id"); }
        catch (JSONException error) { Log.w("HyprTvPreview", "Invalid bridge request"); return; }
        if (!id.matches("[A-Za-z0-9_-]{1,64}")) return;
        activity.runOnUiThread(() -> {
            try {
                String action = command.getString("action");
                switch (action) {
                    case "launchApp":
                        Intent launch = catalog.launchIntent(command.getString("packageName"));
                        if (launch == null) { reply(id, "APP_UNAVAILABLE", "Esta aplicación ya no está disponible. Abre la biblioteca para actualizarla."); return; }
                        activity.startActivity(launch); break;
                    case "openSpotify":
                        Intent spotify = catalog.launchIntent(SpotifySession.PACKAGE);
                        if (spotify == null) spotify = new Intent(Intent.ACTION_VIEW,
                                Uri.parse("market://details?id=" + SpotifySession.PACKAGE)).setPackage("com.android.vending");
                        activity.startActivity(spotify); break;
                    case "toggleSpotify":
                        if (!music.toggle()) { reply(id, "NO_SPOTIFY_SESSION", "Abre Spotify y elige una canción para activar sus controles."); return; }
                        break;
                    case "previousSpotify":
                    case "nextSpotify":
                        if (!music.skip(action.equals("nextSpotify"))) { reply(id, "SKIP_UNAVAILABLE", "Spotify no permite cambiar de canción en este momento."); return; }
                        break;
                    case "setFavorites":
                        try { favorites.save(command.getJSONArray("packageNames"), catalog.snapshot()); }
                        catch (IllegalArgumentException invalid) { reply(id, "INVALID_FAVORITES", "Selecciona hasta 16 aplicaciones que sigan instaladas."); return; }
                        break;
                    case "openMediaAccess":
                        activity.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); break;
                    case "openSettings":
                        activity.startActivity(new Intent(Settings.ACTION_SETTINGS)); break;
                    case "openPreviousHome":
                        Intent previous = activity.getPackageManager().getLaunchIntentForPackage("com.gathin.tvhome");
                        if (previous == null) previous = activity.getPackageManager().getLeanbackLaunchIntentForPackage("com.gathin.tvhome");
                        if (previous == null) { reply(id, "APP_UNAVAILABLE", "El inicio anterior no está disponible."); return; }
                        activity.startActivity(previous); break;
                    case "setQuietMode":
                        if (!(command.get("enabled") instanceof Boolean)) throw new JSONException("Boolean required");
                        preferences.edit().putBoolean("quietMode", command.getBoolean("enabled")).apply(); break;
                    default: reply(id, "UNSUPPORTED_ACTION", "Esta acción no está permitida."); return;
                }
                reply(id, null, null);
            } catch (ActivityNotFoundException error) {
                reply(id, "APP_UNAVAILABLE", "No se encontró una pantalla para esta aplicación.");
            } catch (SecurityException error) {
                reply(id, "ACCESS_DENIED", "Android no permitió abrir esta pantalla.");
            } catch (JSONException error) {
                reply(id, "INVALID_REQUEST", "La solicitud no es válida.");
            } catch (RuntimeException error) {
                Log.e("HyprTvPreview", "COMMAND_FAILED: " + error.getClass().getSimpleName());
                reply(id, "COMMAND_FAILED", "No se pudo completar la acción. Inténtalo de nuevo.");
            }
        });
    }
    private void reply(String id, String code, String message) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        try {
            JSONObject result = new JSONObject().put("id", id).put("ok", code == null);
            if (code != null) result.put("error", new JSONObject().put("code", code).put("message", message));
            webView.evaluateJavascript("document.dispatchEvent(new CustomEvent('hypr-native-result',{detail:JSON.parse(" + JSONObject.quote(result.toString()) + ")}))", null);
        } catch (JSONException error) { Log.e("HyprTvPreview", "Could not serialize command response"); }
    }
}
