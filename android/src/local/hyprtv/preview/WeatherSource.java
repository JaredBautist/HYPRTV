package local.hyprtv.preview;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import org.json.JSONObject;
import org.json.JSONException;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import local.hyprtv.preview.domain.WeatherReading;

/** Configured-city HTTPS weather adapter. No geolocation; bounded requests only while Home is visible. */
final class WeatherSource {
    private final String city, endpoint;
    private static final long REFRESH_MS = 30 * 60 * 1000L;
    private static final long RETRY_MS = 2 * 60 * 1000L;
    private static final int TIMEOUT_MS = 6000;
    private static final int MAX_BYTES = 65536;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final SharedPreferences preferences;
    private final Runnable changed;
    private volatile WeatherReading reading;
    private volatile boolean failed;
    private volatile boolean inFlight;
    private volatile boolean closed;
    private boolean visible;
    private long lastAttempt = -REFRESH_MS;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!visible || closed) return;
            WeatherReading current = reading;
            long delay = (!failed && current != null) ? current.nextRefreshDelayMs(System.currentTimeMillis() / 1000L, REFRESH_MS) : 0;
            if (delay <= 0) {
                refresh();
                delay = failed ? RETRY_MS : REFRESH_MS;
            }
            handler.postDelayed(this, delay);
        }
    };
    WeatherSource(Context context, Runnable changed) {
        this.changed = changed; city = context.getString(R.string.weather_city);
        endpoint = "https://api.open-meteo.com/v1/forecast?latitude=" + context.getString(R.string.weather_latitude)
                + "&longitude=" + context.getString(R.string.weather_longitude) + "&current=temperature_2m,weather_code,is_day&forecast_days=1&timeformat=unixtime&timezone=auto";
        preferences = context.getSharedPreferences("weather", Context.MODE_PRIVATE);
        String cached = preferences.getString("reading", null);
        if (cached != null) {
            try { reading = decode(new JSONObject(cached)); }
            catch (JSONException | IllegalArgumentException error) { Log.w("HyprTvPreview", "Discarded invalid weather cache"); }
        }
    }
    private static WeatherReading decode(JSONObject current) throws JSONException {
        Object temperature = current.get("temperature_2m"), code = current.get("weather_code"), day = current.get("is_day"), time = current.get("time");
        if (!(temperature instanceof Number) || !(code instanceof Number) || !(day instanceof Number) || !(time instanceof Number)) throw new JSONException("Invalid weather types");
        double codeValue = ((Number)code).doubleValue(), dayValue = ((Number)day).doubleValue(), timeValue = ((Number)time).doubleValue();
        if (codeValue != Math.rint(codeValue) || (dayValue != 0 && dayValue != 1) || !Double.isFinite(timeValue) || timeValue != Math.rint(timeValue)) throw new JSONException("Invalid weather values");
        return new WeatherReading(((Number)temperature).doubleValue(), (int)codeValue, dayValue == 1, (long)timeValue);
    }
    JSONObject snapshot() throws JSONException {
        WeatherReading current = reading;
        String state = current == null ? (failed ? "unavailable" : "loading") : current.ageState(System.currentTimeMillis()/1000);
        if (failed && state.equals("ready")) state = "stale";
        boolean usable = state.equals("ready") || state.equals("stale");
        return new JSONObject().put("state", state).put("city", city).put("source", "Open-Meteo")
            .put("temperatureCelsius", usable ? current.temperature : JSONObject.NULL)
            .put("code", usable ? current.code : JSONObject.NULL).put("isDay", usable && current.isDay)
            .put("observedAt", usable ? current.observedAt : JSONObject.NULL);
    }
    void start() { visible = true; handler.removeCallbacks(tick); tick.run(); }
    void stop() { visible = false; handler.removeCallbacks(tick); }
    void close() { closed = true; stop(); executor.shutdownNow(); }
    void networkAvailable() { if (visible && failed) refresh(); }
    private void refresh() {
        long now = SystemClock.elapsedRealtime();
        long interval = failed ? RETRY_MS : REFRESH_MS;
        if (closed || !visible || inFlight || now - lastAttempt < interval) return;
        lastAttempt = now; inFlight = true;
        executor.execute(() -> {
            HttpsURLConnection connection = null;
            try {
                connection = (HttpsURLConnection)new URL(endpoint).openConnection();
                connection.setConnectTimeout(TIMEOUT_MS); connection.setReadTimeout(TIMEOUT_MS);
                connection.setInstanceFollowRedirects(false); connection.setRequestProperty("Accept", "application/json");
                if (connection.getResponseCode() != 200) throw new IOException("Weather response unavailable");
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (InputStream stream = connection.getInputStream()) {
                    byte[] buffer = new byte[4096]; int count;
                    while ((count = stream.read(buffer)) != -1) {
                        if (bytes.size() + count > MAX_BYTES) throw new IOException("Weather response too large");
                        bytes.write(buffer, 0, count);
                    }
                }
                JSONObject response = new JSONObject(bytes.toString(StandardCharsets.UTF_8.name()));
                JSONObject units = response.getJSONObject("current_units");
                if (!"°C".equals(units.getString("temperature_2m")) || !"unixtime".equals(units.getString("time"))) throw new JSONException("Unexpected weather units");
                JSONObject current = response.getJSONObject("current"); WeatherReading received = decode(current);
                if (received.ageState(System.currentTimeMillis()/1000).equals("unavailable")) throw new JSONException("Weather timestamp unavailable");
                if (!closed) { reading = received; failed = false; preferences.edit().putString("reading", current.toString()).apply(); }
            } catch (IOException | JSONException | IllegalArgumentException error) {
                failed = true; Log.w("HyprTvPreview", "WEATHER_UNAVAILABLE: " + error.getClass().getSimpleName());
            } finally {
                if (connection != null) connection.disconnect();
                inFlight = false;
                handler.post(() -> { if (visible && !closed) changed.run(); });
            }
        });
    }
}
