package local.hyprtv.preview;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import org.json.JSONException;
import org.json.JSONObject;
import local.hyprtv.preview.domain.WeatherReading;

/** Native clock, weather and Spotify block shared by the screensaver and the wheel panel. */
final class NowCard extends LinearLayout {
    static final int INK = 0xfff5f0ed, MUTED = 0xffd0c7d7, LAVENDER = 0xffc7b6ec, PEACH = 0xfff2b49d;
    private static Typeface cachedFont;
    private static synchronized Typeface loadFont(Context context) {
        if (cachedFont == null) cachedFont = Typeface.createFromAsset(context.getAssets(), "site/assets/outfit.ttf");
        return cachedFont;
    }
    final Typeface font;
    final SpotifySession music;
    private final WeatherSource weather;
    private final TextView weatherLine, track;

    NowCard(Context context, float clockSize) {
        super(context);
        setOrientation(VERTICAL);
        font = loadFont(context);
        addView(clock("HH:mm", clockSize, INK));
        addView(clock("EEEE, d 'de' MMMM", 18, MUTED));
        weatherLine = text("", 16, LAVENDER); addView(weatherLine);
        track = text("", 16, PEACH); track.setMaxLines(2); addView(track);
        music = new SpotifySession(context, this::render);
        weather = new WeatherSource(context, this::render);
    }
    private TextClock clock(String format, float size, int color) {
        TextClock view = new TextClock(getContext());
        view.setFormat24Hour(format); view.setFormat12Hour(format);
        style(view, size, color); return view;
    }
    TextView text(String value, float size, int color) {
        TextView view = new TextView(getContext()); view.setText(value); style(view, size, color); return view;
    }
    private void style(TextView view, float size, int color) {
        int weight = size >= 40f ? 300 : 400;
        view.setTypeface(HyprStyle.font(getContext(), weight));
        view.setFontVariationSettings("'wght' " + weight);
        view.setTextSize(size); view.setTextColor(color);
        view.setGravity(Gravity.START); view.setPadding(0, 0, 0, Math.round(4 * getResources().getDisplayMetrics().density));
    }
    void render() {
        try {
            JSONObject now = weather.snapshot();
            weatherLine.setText(now.isNull("temperatureCelsius") ? "" : Math.round(now.getDouble("temperatureCelsius")) + "° · "
                    + WeatherReading.describe(now.getInt("code")) + " · " + now.getString("city"));
            JSONObject song = music.snapshot();
            track.setText(!song.getBoolean("active") || song.getString("title").isEmpty() ? ""
                    : (song.getBoolean("playing") ? "♪ " : "❚❚ ") + song.getString("title") + " — " + song.getString("artist"));
        } catch (JSONException | SecurityException error) { track.setText(""); }
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); music.start(); weather.start(); render(); }
    @Override protected void onDetachedFromWindow() { music.stop(); weather.close(); super.onDetachedFromWindow(); }
}
