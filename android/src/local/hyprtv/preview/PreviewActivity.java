package local.hyprtv.preview;

import android.app.Activity;
import android.content.Intent;
import android.provider.Settings;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.util.Log;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;

/** Local Home host. Bundled content only; a narrow bridge exposes validated app actions. */
public final class PreviewActivity extends Activity {
    long createdAt;
    private WebView webView;
    private AppCatalog catalog;
    private SpotifySession music;
    private WeatherSource weather;
    private boolean pageReady;
    private final Handler refreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable notifyHome = () -> {
        if (pageReady && !isFinishing() && !isDestroyed()) webView.evaluateJavascript("document.dispatchEvent(new Event('hypr-native-refresh'))", null);
    };
    private final BroadcastReceiver packageChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { catalog.packagesChanged(); refreshHome(); }
    };
    private boolean watchingNetwork;
    private ConnectivityManager connectivity;
    private final ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network network) { refreshHome(); runOnUiThread(() -> weather.networkAvailable()); }
        @Override public void onLost(Network network) { refreshHome(); }
        @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) { refreshHome(); }
    };
    private static final String ORIGIN = "hyprtv.local";

    @Override public void onCreate(Bundle state) {
        createdAt = android.os.SystemClock.elapsedRealtime();
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        catalog = new AppCatalog(this);
        // Overlap PackageManager discovery with WebView initialization; snapshot uses the same cache.
        new Thread(() -> {
            try { catalog.snapshot(); }
            catch (org.json.JSONException | RuntimeException error) { Log.w("HyprTvPreview", "Catalog warmup failed; snapshot will retry", error); }
        }, "hypr-catalog-warmup").start();
        webView = new WebView(this);
        IntentFilter packageFilter = new IntentFilter();
        packageFilter.addAction(Intent.ACTION_PACKAGE_ADDED); packageFilter.addAction(Intent.ACTION_PACKAGE_REMOVED); packageFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packageFilter.addDataScheme("package"); registerReceiver(packageChanges, packageFilter);
        connectivity = (ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        music = new SpotifySession(this, this::refreshMusic);
        weather = new WeatherSource(this, this::refreshWeather);
        webView.addJavascriptInterface(new HomeBridge(this, webView, catalog, music, weather), "HyprTV");
        webView.setBackgroundColor(0xff14121c);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(false);
        webView.getSettings().setDomStorageEnabled(false);
        webView.getSettings().setUseWideViewPort(true);
        webView.getSettings().setLoadWithOverviewMode(true);
        webView.getSettings().setTextZoom(100);
        WebView.setWebContentsDebuggingEnabled(false);
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage message) {
                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    Log.e("HyprTvPreview", message.message() + " at " + message.lineNumber());
                }
                return true;
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String path = request.getUrl().getPath();
                if (!"https".equals(request.getUrl().getScheme()) || !ORIGIN.equals(request.getUrl().getHost())
                        || path == null || path.contains("..") || !"GET".equals(request.getMethod())) return denied();
                if (path.equals("/")) path = "/index.html";
                try {
                    if (path.startsWith("/apps/")) {
                        String[] segments = path.split("/");
                        if (segments.length != 4 || !(segments[3].equals("icon.png") || segments[3].equals("banner.png"))) return denied();
                        byte[] png = catalog.image(segments[2], segments[3].equals("banner.png"));
                        if (png == null) return denied();
                        return new WebResourceResponse("image/png", null, new ByteArrayInputStream(png));
                    }
                    WebResourceResponse response = new WebResourceResponse(mime(path), "UTF-8", getAssets().open("site" + path));
                    response.setResponseHeaders(Collections.singletonMap("Content-Security-Policy",
                            "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'none'; object-src 'none'; frame-src 'none'; base-uri 'none'; form-action 'none'"));
                    return response;
                } catch (IOException | RuntimeException error) {
                    Log.w("HyprTvPreview", "Missing bundled asset: " + path);
                    return denied();
                }
            }
            @Override public void onPageFinished(WebView view, String url) { pageReady = true; refreshHome(); }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) { return true; }
        });
        setContentView(webView);
        webView.loadUrl("https://hyprtv.local/index.html");
    }

    private static WebResourceResponse denied() {
        return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }
    private static String mime(String path) {
        if (path.endsWith(".js")) return "text/javascript";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".jpeg") || path.endsWith(".jpg")) return "image/jpeg";
        if (path.endsWith(".ttf")) return "font/ttf";
        return "text/html";
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        String key;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_NOTIFICATION:
            case KeyEvent.KEYCODE_SETTINGS:
            case KeyEvent.KEYCODE_MENU:
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                    catch (ActivityNotFoundException | SecurityException error) { Log.w("HyprTvPreview", "SETTINGS_UNAVAILABLE", error); }
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: key = "ArrowLeft"; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: key = "ArrowRight"; break;
            case KeyEvent.KEYCODE_DPAD_UP: key = "ArrowUp"; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: key = "ArrowDown"; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0)
                    webView.evaluateJavascript("document.activeElement?.click()", null);
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0)
                    webView.evaluateJavascript("(()=>{if(document.getElementById('panel')?.open){document.getElementById('close-panel').click();return true;}return false;})()",
                            result -> { /* Back on Home deliberately stays on Home. */ });
                return true;
            default: return super.dispatchKeyEvent(event);
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN)
            webView.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('keydown',{key:'" + key + "',bubbles:true,cancelable:true}))", null);
        return true;
    }
    private void refreshWeather() {
        runOnUiThread(() -> { if (pageReady && !isFinishing() && !isDestroyed()) webView.evaluateJavascript("document.dispatchEvent(new Event('hypr-weather-refresh'))", null); });
    }
    private void refreshMusic() {
        runOnUiThread(() -> { if (pageReady && !isFinishing() && !isDestroyed()) webView.evaluateJavascript("document.dispatchEvent(new Event('hypr-music-refresh'))", null); });
    }
    private void refreshHome() {
        runOnUiThread(() -> { refreshHandler.removeCallbacks(notifyHome); refreshHandler.postDelayed(notifyHome, 120); });
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent);
        if (pageReady) webView.evaluateJavascript(intent.getBooleanExtra("openLibrary", false)
                ? "window.hyprReturnHome?.();document.getElementById('library-top')?.click()" : "window.hyprReturnHome?.()", null);
    }
    @Override protected void onPause() {
        if (watchingNetwork) { connectivity.unregisterNetworkCallback(networkCallback); watchingNetwork = false; }
        MediaAccessService.accessChanged = null; music.stop(); weather.stop();
        webView.evaluateJavascript("document.body?.classList.add('app-background');document.dispatchEvent(new Event('hypr-home-pause'))", null);
        webView.onPause(); super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
            webView.evaluateJavascript("document.body?.classList.remove('app-background')", null);
            if (pageReady) webView.evaluateJavascript("document.dispatchEvent(new Event('hypr-home-resume'))", null);
            if (pageReady) catalog.invalidate();
            music.start(); weather.start();
            MediaAccessService.accessChanged = () -> runOnUiThread(() -> { music.start(); refreshMusic(); });
            refreshHome();
            if (!watchingNetwork) { connectivity.registerDefaultNetworkCallback(networkCallback); watchingNetwork = true; }
        }
    }
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // 2 GB sticks: encoded app art is cheap to rebuild once Home is out of sight.
        if (level >= TRIM_MEMORY_UI_HIDDEN) catalog.trim();
    }
    @Override protected void onDestroy() { pageReady = false; refreshHandler.removeCallbacks(notifyHome); unregisterReceiver(packageChanges); weather.close(); webView.removeJavascriptInterface("HyprTV"); webView.destroy(); super.onDestroy(); }
}
