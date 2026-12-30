package local.hyprtv.preview;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 100% Native Android TV Home (zero WebView). Exact Hyprland visual layout in ~22 MB PSS with instant wake. */
public final class PreviewActivity extends Activity implements HomeDialogs.Host {
    private static final int ID_LIBRARY_TOP = 1001;
    private static final int ID_SETTINGS_TOP = 1002;
    private static final int ID_PLAY_FEATURE = 1003;
    private static final int ID_EXPLORE_APPS = 1004;
    private static final int ID_MUSIC_PREV = 1005;
    private static final int ID_MUSIC_PLAY = 1006;
    private static final int ID_MUSIC_NEXT = 1007;
    private static final int ID_MUSIC_ACCESS = 1008;
    private static final int ID_RAM_CLEAN = 1009;
    private static final int ID_CUSTOMIZE_SHELF = 1010;
    private static final int ID_LIBRARY_SHELF = 1011;

    private long createdAt;
    private HyprStyle style;
    private AppCatalog catalog;
    private DeviceSnapshot device;
    private SpotifySession music;
    private WeatherSource weather;
    private FavoriteApps favorites;
    private SharedPreferences preferences;
    private HomeDialogs dialogs;

    private ImageView wallpaperView;
    private Bitmap wallpaperBitmap;
    private LinearLayout mainColumn;
    private LinearLayout widgetsColumn;
    private View btnLibraryTop, btnSettingsTop, btnOpenSpotify, btnExploreApps;
    private FrameLayout btnMusicPrev, btnMusicPlay, btnMusicNext, btnRamTile;
    private HyprIcons iconMusicPlay, iconWeather;
    private HyprStyle.EqualizerView equalizerView;
    private TextView txtGreeting, txtClock, txtDate;
    private TextView txtWeatherTemp, txtWeatherDesc, txtWeatherCaption;
    private TextView txtTrackTitle, txtTrackArtist, txtMusicCaption, btnMediaAccess;
    private TextView txtAppsCount, txtRamPercent, txtRamLabel, txtDiskPercent, txtFooterStatus;
    private View barRamFill, barDiskFill;
    private TextView btnCustomizeShelf;
    private View btnLibraryShelf;
    private HorizontalScrollView shelfScroll;
    private LinearLayout shelfRow;

    private List<AppCatalog.AppItem> currentApps = new ArrayList<>();
    private List<String> currentFavorites = new ArrayList<>();
    private String shelfSignature = "";
    private boolean pendingOpenLibrary;
    private boolean reportedReady;
    private long statusHoldUntil;

    private final Locale esCo = new Locale("es", "CO");
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateClock();
            handler.postDelayed(this, 15000L);
        }
    };
    private final Runnable coalesceRefresh = this::renderSnapshot;
    private final BroadcastReceiver packageChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            catalog.packagesChanged();
            scheduleRefresh();
        }
    };
    private boolean watchingNetwork;
    private ConnectivityManager connectivity;
    private final ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network network) { scheduleRefresh(); runOnUiThread(() -> weather.networkAvailable()); }
        @Override public void onLost(Network network) { scheduleRefresh(); }
        @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) { scheduleRefresh(); }
    };

    @Override public void onCreate(Bundle state) {
        createdAt = SystemClock.elapsedRealtime();
        super.onCreate(state);
        View decor = getWindow().getDecorView();
        decor.setBackgroundColor(HyprStyle.GROUND);
        decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);

        style = new HyprStyle(this);
        catalog = new AppCatalog(this);
        device = new DeviceSnapshot(this);
        preferences = getSharedPreferences("home", MODE_PRIVATE);
        favorites = new FavoriteApps(preferences);
        connectivity = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        music = new SpotifySession(this, () -> runOnUiThread(this::renderMusic));
        weather = new WeatherSource(this, () -> runOnUiThread(this::renderWeather));
        dialogs = new HomeDialogs(this, style, catalog, this);

        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pkgFilter.addDataScheme("package");
        registerReceiver(packageChanges, pkgFilter);

        setContentView(buildScene());
        captureIntent(getIntent());
        updateClock();
        applyQuietMode(preferences.getBoolean("quietMode", false));
        renderSnapshot();
        btnOpenSpotify.requestFocus();
        playEntryMotion(true);
        decor.post(() -> {
            if (!reportedReady) {
                reportedReady = true;
                Log.i("HyprTvPerf", "UI_READY_MS=" + (SystemClock.elapsedRealtime() - createdAt));
            }
            flushPendingLibrary();
        });
    }

    private View buildScene() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(HyprStyle.GROUND);
        HyprStyle.allowOverflow(root);

        wallpaperView = new ImageView(this);
        wallpaperView.setScaleType(ImageView.ScaleType.FIT_XY);
        root.addView(wallpaperView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);
        HyprStyle.allowOverflow(mainColumn);
        mainColumn.setPadding(style.px(64), style.px(32), style.px(64), style.px(24));
        root.addView(mainColumn, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mainColumn.addView(buildTopbar(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.px(56)));

        FrameLayout middle = new FrameLayout(this);
        HyprStyle.allowOverflow(middle);
        mainColumn.addView(middle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout.LayoutParams clockLp = new FrameLayout.LayoutParams(style.px(640), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        clockLp.topMargin = style.px(30);
        middle.addView(buildClockBlock(), clockLp);

        FrameLayout.LayoutParams featureLp = new FrameLayout.LayoutParams(style.px(590), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        featureLp.bottomMargin = style.px(28);
        middle.addView(buildFeatureBlock(), featureLp);

        widgetsColumn = buildWidgetsColumn();
        FrameLayout.LayoutParams widgetsLp = new FrameLayout.LayoutParams(style.px(442), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL | Gravity.END);
        middle.addView(widgetsColumn, widgetsLp);

        mainColumn.addView(buildShelf(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mainColumn.addView(buildFooter(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private View buildTopbar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        HyprStyle.allowOverflow(bar);

        HyprIcons star = new HyprIcons(this, "star", style.px(28), HyprStyle.LAVENDER);
        bar.addView(star, new LinearLayout.LayoutParams(style.px(28), style.px(28)));

        TextView brandHypr = style.text("hypr", 28, 500, HyprStyle.INK);
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brandLp.leftMargin = style.px(10);
        bar.addView(brandHypr, brandLp);
        bar.addView(style.text("tv", 28, 300, HyprStyle.LAVENDER));

        View divider = new View(this);
        divider.setBackgroundColor(0x30FFFFFF);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(Math.max(1, style.px(1)), style.px(20));
        divLp.leftMargin = style.px(18);
        divLp.rightMargin = style.px(20);
        bar.addView(divider, divLp);

        bar.addView(style.text("Tu espacio", 17, 400, HyprStyle.MUTED));
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        LinearLayout libPill = iconButton("grid", "Aplicaciones", false, HyprStyle.INK, HyprStyle.INK);
        libPill.setId(ID_LIBRARY_TOP);
        libPill.setOnClickListener(v -> dialogs.showLibrary(currentApps, btnLibraryTop));
        btnLibraryTop = libPill;
        LinearLayout.LayoutParams libLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.px(54));
        libLp.rightMargin = style.px(14);
        bar.addView(libPill, libLp);

        FrameLayout gear = new FrameLayout(this);
        gear.setId(ID_SETTINGS_TOP);
        gear.setContentDescription("Ajustes de apariencia");
        style.wireInteractive(gear, HyprStyle.PILL, HyprStyle.PILL_BORDER, style.px(27), false);
        gear.addView(new HyprIcons(this, "settings", style.px(22), HyprStyle.INK),
                new FrameLayout.LayoutParams(style.px(22), style.px(22), Gravity.CENTER));
        gear.setOnClickListener(v -> dialogs.showSettings(btnSettingsTop));
        btnSettingsTop = gear;
        bar.addView(gear, new LinearLayout.LayoutParams(style.px(54), style.px(54)));

        btnLibraryTop.setNextFocusRightId(ID_SETTINGS_TOP);
        btnLibraryTop.setNextFocusDownId(ID_MUSIC_PLAY);
        btnSettingsTop.setNextFocusLeftId(ID_LIBRARY_TOP);
        btnSettingsTop.setNextFocusDownId(ID_MUSIC_PLAY);
        return bar;
    }

    private View buildClockBlock() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        txtGreeting = style.text("Qué bueno estar en casa.", 20, 400, HyprStyle.MUTED);
        col.addView(txtGreeting);

        txtClock = style.text("--:--", 98, 300, HyprStyle.INK);
        txtClock.setLetterSpacing(-0.06f);
        LinearLayout.LayoutParams clockLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clockLp.topMargin = style.px(2);
        col.addView(txtClock, clockLp);

        txtDate = style.text("", 21, 400, HyprStyle.INK);
        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dateLp.topMargin = style.px(6);
        col.addView(txtDate, dateLp);

        LinearLayout cap = new LinearLayout(this);
        cap.setOrientation(LinearLayout.HORIZONTAL);
        cap.setGravity(Gravity.CENTER_VERTICAL);
        View peachLine = new View(this);
        peachLine.setBackgroundColor(HyprStyle.PEACH);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(style.px(26), Math.max(2, style.px(2)));
        lineLp.rightMargin = style.px(12);
        cap.addView(peachLine, lineLp);
        cap.addView(style.text("Un momento para ti", 17, 400, HyprStyle.MUTED));
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        capLp.topMargin = style.px(14);
        col.addView(cap, capLp);
        return col;
    }

    private View buildFeatureBlock() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        HyprStyle.allowOverflow(col);

        LinearLayout label = new LinearLayout(this);
        label.setOrientation(LinearLayout.HORIZONTAL);
        label.setGravity(Gravity.CENTER_VERTICAL);
        HyprIcons hp = new HyprIcons(this, "headphones", style.px(19), HyprStyle.LAVENDER);
        LinearLayout.LayoutParams hpLp = new LinearLayout.LayoutParams(style.px(19), style.px(19));
        hpLp.rightMargin = style.px(10);
        label.addView(hp, hpLp);
        label.addView(style.text("Tu banda sonora", 18, 400, HyprStyle.LAVENDER));
        col.addView(label);

        TextView h1 = style.text("Baja el ritmo.\nSube la música.", 44, 450, HyprStyle.INK);
        h1.setLineSpacing(0f, 1.08f);
        h1.setLetterSpacing(-0.035f);
        LinearLayout.LayoutParams h1Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        h1Lp.topMargin = style.px(14);
        h1Lp.bottomMargin = style.px(12);
        col.addView(h1, h1Lp);

        col.addView(style.text("Un poco de rock. El resto puede esperar.", 21, 400, HyprStyle.MUTED));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        HyprStyle.allowOverflow(actions);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = style.px(26);

        LinearLayout playSpotify = iconButton("play", "Abrir Spotify", true, HyprStyle.PEACH_INK, HyprStyle.PEACH_INK);
        playSpotify.setId(ID_PLAY_FEATURE);
        playSpotify.setNextFocusUpId(ID_LIBRARY_TOP);
        playSpotify.setOnClickListener(v -> openSpotifyApp());
        btnOpenSpotify = playSpotify;
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.px(56));
        spLp.rightMargin = style.px(12);
        actions.addView(playSpotify, spLp);

        LinearLayout explore = trailingIconButton("Explorar apps", "arrow");
        explore.setId(ID_EXPLORE_APPS);
        explore.setNextFocusUpId(ID_LIBRARY_TOP);
        explore.setNextFocusRightId(ID_RAM_CLEAN);
        explore.setOnClickListener(v -> dialogs.showLibrary(currentApps, btnExploreApps));
        btnExploreApps = explore;
        actions.addView(explore, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, style.px(56)));

        col.addView(actions, actLp);
        return col;
    }

    private LinearLayout buildWidgetsColumn() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        HyprStyle.allowOverflow(col);

        // 1. Weather glass card
        FrameLayout weatherCard = glassBox(style.px(22));
        weatherCard.setPadding(style.px(24), style.px(20), style.px(24), style.px(20));
        LinearLayout wRow = new LinearLayout(this);
        wRow.setOrientation(LinearLayout.HORIZONTAL);
        wRow.setGravity(Gravity.CENTER_VERTICAL);
        iconWeather = new HyprIcons(this, "cloud", style.px(48), HyprStyle.PEACH);
        LinearLayout.LayoutParams wiLp = new LinearLayout.LayoutParams(style.px(48), style.px(48));
        wiLp.rightMargin = style.px(16);
        wRow.addView(iconWeather, wiLp);

        LinearLayout wCopy = new LinearLayout(this);
        wCopy.setOrientation(LinearLayout.VERTICAL);
        txtWeatherTemp = style.text("—", 42, 450, HyprStyle.INK);
        txtWeatherDesc = style.text("Cargando clima…", 16, 400, HyprStyle.MUTED);
        LinearLayout.LayoutParams wdLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wdLp.topMargin = style.px(3);
        wCopy.addView(txtWeatherTemp);
        wCopy.addView(txtWeatherDesc, wdLp);
        wRow.addView(wCopy);
        weatherCard.addView(wRow);

        txtWeatherCaption = style.text("Clima", 15, 400, HyprStyle.MUTED);
        weatherCard.addView(txtWeatherCaption, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END));
        LinearLayout.LayoutParams wcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wcLp.bottomMargin = style.px(18);
        col.addView(weatherCard, wcLp);

        // 2. Spotify Music glass card
        LinearLayout musicCard = new LinearLayout(this);
        musicCard.setOrientation(LinearLayout.VERTICAL);
        HyprStyle.allowOverflow(musicCard);
        musicCard.setBackground(glassDrawable(style.px(22)));
        musicCard.setPadding(style.px(24), style.px(22), style.px(24), style.px(22));

        LinearLayout mHead = new LinearLayout(this);
        mHead.setOrientation(LinearLayout.HORIZONTAL);
        mHead.setGravity(Gravity.CENTER_VERTICAL);
        mHead.addView(style.text("En tu órbita", 18, 400, HyprStyle.LAVENDER), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        mHead.addView(new HyprIcons(this, "music", style.px(20), HyprStyle.LAVENDER), new LinearLayout.LayoutParams(style.px(20), style.px(20)));
        musicCard.addView(mHead);

        LinearLayout trackRow = new LinearLayout(this);
        trackRow.setOrientation(LinearLayout.HORIZONTAL);
        trackRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = style.px(18);
        HyprStyle.VinylView vinyl = style.new VinylView();
        LinearLayout.LayoutParams vnLp = new LinearLayout.LayoutParams(style.px(74), style.px(74));
        vnLp.rightMargin = style.px(16);
        trackRow.addView(vinyl, vnLp);

        LinearLayout trackCopy = new LinearLayout(this);
        trackCopy.setOrientation(LinearLayout.VERTICAL);
        txtTrackTitle = style.text("Tu música", 31, 500, HyprStyle.INK);
        txtTrackTitle.setLetterSpacing(-0.025f);
        txtTrackTitle.setSingleLine(true);
        txtTrackTitle.setEllipsize(TextUtils.TruncateAt.END);
        txtTrackArtist = style.text("Tu próxima canción empieza en Spotify", 17, 400, HyprStyle.MUTED);
        txtTrackArtist.setSingleLine(true);
        txtTrackArtist.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams taLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        taLp.topMargin = style.px(4);
        trackCopy.addView(txtTrackTitle);
        trackCopy.addView(txtTrackArtist, taLp);
        trackRow.addView(trackCopy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        musicCard.addView(trackRow, trLp);

        equalizerView = style.new EqualizerView();
        LinearLayout.LayoutParams eqLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, style.px(42));
        eqLp.topMargin = style.px(18);
        eqLp.bottomMargin = style.px(16);
        musicCard.addView(equalizerView, eqLp);

        LinearLayout mBottom = new LinearLayout(this);
        mBottom.setOrientation(LinearLayout.HORIZONTAL);
        mBottom.setGravity(Gravity.CENTER_VERTICAL);
        HyprStyle.allowOverflow(mBottom);
        txtMusicCaption = style.text("Spotify · a tu ritmo", 16, 400, HyprStyle.MUTED);
        txtMusicCaption.setSingleLine(true);
        txtMusicCaption.setEllipsize(TextUtils.TruncateAt.END);
        mBottom.addView(txtMusicCaption, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnMusicPrev = roundTransport(ID_MUSIC_PREV, "previous", false, "Canción anterior", v -> skipSpotify(false));
        iconMusicPlay = new HyprIcons(this, "play", style.px(20), HyprStyle.PEACH_INK);
        btnMusicPlay = roundTransportWithIcon(ID_MUSIC_PLAY, iconMusicPlay, true, "Reproducir o pausar Spotify", v -> toggleOrOpenSpotify());
        btnMusicNext = roundTransport(ID_MUSIC_NEXT, "next", false, "Canción siguiente", v -> skipSpotify(true));

        LinearLayout.LayoutParams tp1 = new LinearLayout.LayoutParams(style.px(38), style.px(38));
        tp1.rightMargin = style.px(9);
        LinearLayout.LayoutParams tp2 = new LinearLayout.LayoutParams(style.px(46), style.px(46));
        tp2.rightMargin = style.px(9);
        mBottom.addView(btnMusicPrev, tp1);
        mBottom.addView(btnMusicPlay, tp2);
        mBottom.addView(btnMusicNext, new LinearLayout.LayoutParams(style.px(38), style.px(38)));
        musicCard.addView(mBottom);

        btnMediaAccess = style.text("Conectar controles de Spotify", 15, 450, HyprStyle.INK);
        btnMediaAccess.setId(ID_MUSIC_ACCESS);
        btnMediaAccess.setPadding(style.px(14), style.px(10), style.px(14), style.px(10));
        style.wireInteractive(btnMediaAccess, HyprStyle.TRANSPORT_BG, HyprStyle.TRANSPORT_BORDER, style.px(10), false);
        btnMediaAccess.setOnClickListener(v -> startSafe(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        btnMediaAccess.setVisibility(View.GONE);
        LinearLayout.LayoutParams maLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        maLp.topMargin = style.px(12);
        musicCard.addView(btnMediaAccess, maLp);

        LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mcLp.bottomMargin = style.px(18);
        col.addView(musicCard, mcLp);

        // 3. Metrics 3-column grid (Apps, interactive RAM cleaner, Disk)
        LinearLayout metricsRow = new LinearLayout(this);
        metricsRow.setOrientation(LinearLayout.HORIZONTAL);
        HyprStyle.allowOverflow(metricsRow);

        txtAppsCount = style.text("—", 30, 450, HyprStyle.INK);
        FrameLayout tileApps = metricTile("grid", txtAppsCount, style.text("Apps", 15, 400, HyprStyle.MUTED), null, false);

        txtRamPercent = style.text("—", 30, 450, HyprStyle.INK);
        txtRamLabel = style.text("RAM · Liberar", 15, 400, HyprStyle.MUTED);
        barRamFill = new View(this);
        barRamFill.setBackgroundColor(HyprStyle.PEACH);
        btnRamTile = metricTile("memory", txtRamPercent, txtRamLabel, barRamFill, true);
        btnRamTile.setId(ID_RAM_CLEAN);
        btnRamTile.setNextFocusLeftId(ID_EXPLORE_APPS);
        btnRamTile.setNextFocusUpId(ID_MUSIC_PLAY);
        btnRamTile.setNextFocusDownId(ID_CUSTOMIZE_SHELF);
        btnRamTile.setContentDescription("Liberar memoria RAM en segundo plano");
        btnRamTile.setOnClickListener(v -> cleanRam(null));

        txtDiskPercent = style.text("—", 30, 450, HyprStyle.INK);
        barDiskFill = new View(this);
        barDiskFill.setBackgroundColor(HyprStyle.PEACH);
        FrameLayout tileDisk = metricTile("storage", txtDiskPercent, style.text("Disco usado", 15, 400, HyprStyle.MUTED), barDiskFill, false);

        LinearLayout.LayoutParams m1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        m1.rightMargin = style.px(10);
        LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        m2.rightMargin = style.px(10);
        metricsRow.addView(tileApps, m1);
        metricsRow.addView(btnRamTile, m2);
        metricsRow.addView(tileDisk, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(metricsRow);
        return col;
    }

    private FrameLayout metricTile(String icon, TextView valueView, TextView captionView, View fillBar, boolean interactive) {
        FrameLayout box = new FrameLayout(this);
        if (interactive) {
            style.wireInteractive(box, HyprStyle.GLASS, HyprStyle.GLASS_BORDER, style.px(17), true);
        } else {
            box.setBackground(glassDrawable(style.px(17)));
        }
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(style.px(16), style.px(16), style.px(16), style.px(16));
        inner.addView(new HyprIcons(this, icon, style.px(20), HyprStyle.LAVENDER), new LinearLayout.LayoutParams(style.px(20), style.px(20)));

        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = style.px(10);
        vLp.bottomMargin = style.px(6);
        inner.addView(valueView, vLp);
        captionView.setSingleLine(true);
        captionView.setEllipsize(TextUtils.TruncateAt.END);
        inner.addView(captionView);

        FrameLayout track = new FrameLayout(this);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(HyprStyle.TRACK_BG);
        trackBg.setCornerRadius(style.px(6));
        track.setBackground(trackBg);
        track.setVisibility(fillBar == null ? View.INVISIBLE : View.VISIBLE);
        if (fillBar != null) {
            track.addView(fillBar, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(3, style.px(3)));
        tLp.topMargin = style.px(8);
        inner.addView(track, tLp);
        box.addView(inner);
        return box;
    }

    private View buildShelf() {
        LinearLayout shelf = new LinearLayout(this);
        shelf.setOrientation(LinearLayout.VERTICAL);
        HyprStyle.allowOverflow(shelf);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        HyprStyle.allowOverflow(head);

        TextView shelfTitle = style.text("Tus aplicaciones", 25, 450, HyprStyle.INK);
        shelfTitle.setLetterSpacing(-0.02f);
        head.addView(shelfTitle);
        TextView sub = style.text("Tu entretenimiento, a un toque", 16, 350, HyprStyle.MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.leftMargin = style.px(22);
        head.addView(sub, subLp);
        head.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        btnCustomizeShelf = style.text("Personalizar", 17, 400, HyprStyle.LAVENDER);
        btnCustomizeShelf.setId(ID_CUSTOMIZE_SHELF);
        btnCustomizeShelf.setPadding(style.px(12), style.px(8), style.px(12), style.px(8));
        style.wireInteractive(btnCustomizeShelf, 0x00000000, 0x00000000, style.px(12), false);
        btnCustomizeShelf.setOnClickListener(v -> dialogs.showFavorites(currentApps, currentFavorites, btnCustomizeShelf));
        LinearLayout.LayoutParams custLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        custLp.rightMargin = style.px(18);
        head.addView(btnCustomizeShelf, custLp);

        LinearLayout allApps = new LinearLayout(this);
        allApps.setId(ID_LIBRARY_SHELF);
        allApps.setOrientation(LinearLayout.HORIZONTAL);
        allApps.setGravity(Gravity.CENTER_VERTICAL);
        allApps.setPadding(style.px(12), style.px(8), style.px(12), style.px(8));
        style.wireInteractive(allApps, 0x00000000, 0x00000000, style.px(12), false);
        allApps.addView(style.text("Todas las apps", 17, 400, HyprStyle.INK));
        HyprIcons arr = new HyprIcons(this, "arrow", style.px(17), HyprStyle.INK);
        LinearLayout.LayoutParams arrLp = new LinearLayout.LayoutParams(style.px(17), style.px(17));
        arrLp.leftMargin = style.px(10);
        allApps.addView(arr, arrLp);
        allApps.setOnClickListener(v -> dialogs.showLibrary(currentApps, btnLibraryShelf));
        btnLibraryShelf = allApps;
        head.addView(allApps);

        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headLp.bottomMargin = style.px(14);
        shelf.addView(head, headLp);

        shelfScroll = new HorizontalScrollView(this);
        shelfScroll.setHorizontalScrollBarEnabled(false);
        shelfScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        HyprStyle.allowOverflow(shelfScroll);
        shelfRow = new LinearLayout(this);
        shelfRow.setOrientation(LinearLayout.HORIZONTAL);
        HyprStyle.allowOverflow(shelfRow);
        shelfRow.setPadding(style.px(10), style.px(10), style.px(10), style.px(10));
        shelfScroll.addView(shelfRow, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.leftMargin = -style.px(10);
        scLp.rightMargin = -style.px(10);
        shelf.addView(shelfScroll, scLp);
        return shelf;
    }

    private View buildFooter() {
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        foot.setPadding(0, style.px(16), 0, 0);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.HORIZONTAL);
        left.setGravity(Gravity.CENTER_VERTICAL);
        HyprIcons arrows = new HyprIcons(this, "arrows", style.px(16), HyprStyle.MUTED);
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(style.px(16), style.px(16));
        arLp.rightMargin = style.px(8);
        left.addView(arrows, arLp);
        left.addView(style.text("Flechas para moverte", 15, 400, HyprStyle.MUTED));

        TextView okKey = style.text("OK", 14, 500, HyprStyle.MUTED);
        okKey.setPadding(style.px(6), style.px(2), style.px(6), style.px(2));
        GradientDrawable keyBg = new GradientDrawable();
        keyBg.setCornerRadius(style.px(4));
        keyBg.setStroke(Math.max(1, style.px(1)), 0xFF81728E);
        okKey.setBackground(keyBg);
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okLp.leftMargin = style.px(8);
        okLp.rightMargin = style.px(8);
        left.addView(okKey, okLp);
        left.addView(style.text("para elegir", 15, 400, HyprStyle.MUTED));
        foot.addView(left);

        txtFooterStatus = style.text("Tu TV", 15, 400, HyprStyle.MUTED);
        txtFooterStatus.setGravity(Gravity.CENTER);
        foot.addView(txtFooterStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.HORIZONTAL);
        right.setGravity(Gravity.CENTER_VERTICAL);
        right.addView(style.text("Hecho para desconectar", 15, 400, HyprStyle.MUTED));
        HyprIcons s = new HyprIcons(this, "star", style.px(16), HyprStyle.PEACH);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(style.px(16), style.px(16));
        sLp.leftMargin = style.px(8);
        right.addView(s, sLp);
        foot.addView(right);
        return foot;
    }

    private LinearLayout iconButton(String icon, String label, boolean primary, int textColor, int iconColor) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(style.px(24), style.px(12), style.px(26), style.px(12));
        style.wireInteractive(b, primary ? HyprStyle.PEACH : HyprStyle.PILL,
                primary ? 0 : HyprStyle.PILL_BORDER, style.px(999), false);
        HyprIcons ic = new HyprIcons(this, icon, style.px(20), iconColor);
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(style.px(20), style.px(20));
        icLp.rightMargin = style.px(12);
        b.addView(ic, icLp);
        b.addView(style.text(label, 19, primary ? 550 : 400, textColor));
        return b;
    }

    private LinearLayout trailingIconButton(String label, String icon) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(style.px(26), style.px(12), style.px(24), style.px(12));
        style.wireInteractive(b, HyprStyle.PILL, HyprStyle.PILL_BORDER, style.px(999), false);
        b.addView(style.text(label, 19, 400, HyprStyle.INK));
        HyprIcons ic = new HyprIcons(this, icon, style.px(20), HyprStyle.INK);
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(style.px(20), style.px(20));
        icLp.leftMargin = style.px(12);
        b.addView(ic, icLp);
        return b;
    }

    private FrameLayout roundTransport(int id, String icon, boolean peach, String desc, View.OnClickListener click) {
        HyprIcons ic = new HyprIcons(this, icon, style.px(18), peach ? HyprStyle.PEACH_INK : HyprStyle.LAVENDER);
        return roundTransportWithIcon(id, ic, peach, desc, click);
    }

    private FrameLayout roundTransportWithIcon(int id, HyprIcons iconView, boolean peach, String desc, View.OnClickListener click) {
        FrameLayout b = new FrameLayout(this);
        b.setId(id);
        b.setContentDescription(desc);
        int size = peach ? style.px(46) : style.px(38);
        style.wireInteractive(b, peach ? HyprStyle.PEACH : HyprStyle.TRANSPORT_BG,
                peach ? 0 : HyprStyle.TRANSPORT_BORDER, size * 0.5f, false);
        int icSize = peach ? style.px(20) : style.px(17);
        b.addView(iconView, new FrameLayout.LayoutParams(icSize, icSize, Gravity.CENTER));
        b.setOnClickListener(click);
        return b;
    }

    private FrameLayout glassBox(float radius) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(glassDrawable(radius));
        return f;
    }

    private GradientDrawable glassDrawable(float radius) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(HyprStyle.GLASS);
        gd.setCornerRadius(radius);
        gd.setStroke(Math.max(1, style.px(1)), HyprStyle.GLASS_BORDER);
        return gd;
    }

    private void updateClock() {
        Date now = new Date();
        txtClock.setText(new SimpleDateFormat("HH:mm", esCo).format(now));
        String rawDate = new SimpleDateFormat("EEEE, d 'de' MMMM", esCo).format(now);
        if (!rawDate.isEmpty()) rawDate = rawDate.substring(0, 1).toUpperCase(esCo) + rawDate.substring(1);
        txtDate.setText(rawDate);
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        txtGreeting.setText(hour >= 18 || hour < 5 ? "Qué bueno estar en casa." : "Hoy también hay tiempo para ti.");
    }

    private void renderSnapshot() {
        currentApps = catalog.items();
        try {
            JSONArray appsJson = catalog.snapshot();
            JSONArray favJson = favorites.snapshot(appsJson);
            List<String> favIds = new ArrayList<>();
            for (int i = 0; i < favJson.length(); i++) favIds.add(favJson.getString(i));
            currentFavorites = favIds;
        } catch (JSONException error) {
            Log.w("HyprTvPreview", "Favorites snapshot fallback", error);
        }
        renderShelfIfChanged();
        renderWeather();
        renderMusic();
        renderMetrics();
    }

    private void renderShelfIfChanged() {
        StringBuilder sig = new StringBuilder();
        for (AppCatalog.AppItem item : currentApps) sig.append(item.id).append('=').append(item.name).append(';');
        sig.append('|');
        for (String fav : currentFavorites) sig.append(fav).append(',');
        if (sig.toString().equals(shelfSignature)) return;
        shelfSignature = sig.toString();

        int focusedIndex = -1;
        for (int i = 0; i < shelfRow.getChildCount(); i++) {
            if (shelfRow.getChildAt(i).hasFocus()) { focusedIndex = i; break; }
        }
        shelfRow.removeAllViews();

        List<AppCatalog.AppItem> favItems = new ArrayList<>();
        for (String id : currentFavorites) {
            for (AppCatalog.AppItem app : currentApps) {
                if (app.id.equals(id)) { favItems.add(app); break; }
            }
        }
        int contentWidth = style.screenW - style.px(128);
        int gap = style.px(20);
        int cardWidth = (contentWidth - gap * 3) / 4;

        if (favItems.isEmpty()) {
            TextView empty = style.text("Añade tus accesos rápidos desde Personalizar.", 18, 400, HyprStyle.MUTED);
            empty.setPadding(style.px(28), style.px(28), style.px(28), style.px(28));
            empty.setBackground(glassDrawable(style.px(16)));
            shelfRow.addView(empty, new LinearLayout.LayoutParams(contentWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }

        for (int i = 0; i < favItems.size(); i++) {
            final AppCatalog.AppItem app = favItems.get(i);
            LinearLayout card = buildAppCard(app, cardWidth);
            if (i < 2) card.setNextFocusUpId(i == 0 ? ID_PLAY_FEATURE : ID_EXPLORE_APPS);
            else card.setNextFocusUpId(ID_CUSTOMIZE_SHELF);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < favItems.size() - 1) lp.rightMargin = gap;
            shelfRow.addView(card, lp);
        }
        if (focusedIndex >= 0 && focusedIndex < shelfRow.getChildCount()) {
            shelfRow.getChildAt(focusedIndex).requestFocus();
        }
    }

    private LinearLayout buildAppCard(final AppCatalog.AppItem app, int cardWidth) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setContentDescription("Abrir " + app.name);
        style.wireInteractive(card, HyprStyle.CARD, HyprStyle.CARD_BORDER, style.px(16), true);

        int artHeight = style.px(154);
        final float topRadius = style.px(15);
        FrameLayout art = new FrameLayout(this);
        art.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight() + Math.round(topRadius), topRadius);
            }
        });
        art.setClipToOutline(true);

        Bitmap branded = style.brandBitmap(app.id);
        if (branded != null) {
            art.setBackground(style.brandedCardBackdrop(topRadius));
            ImageView logo = new ImageView(this);
            logo.setImageBitmap(branded);
            logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            String bKey = style.brandKey(app.id);
            float wRatio = "netflix".equals(bKey) ? 0.59f : "youtube".equals(bKey) ? 0.67f : 0.62f;
            float hRatio = "disney".equals(bKey) ? 0.66f : 0.72f;
            art.addView(logo, new FrameLayout.LayoutParams(
                    Math.round(cardWidth * wRatio), Math.round(artHeight * hRatio), Gravity.CENTER));
        } else {
            art.setBackgroundColor(HyprStyle.PANEL);
            Bitmap banner = catalog.bitmap(app.id, true);
            if (banner != null) {
                ImageView img = new ImageView(this);
                img.setImageBitmap(banner);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                art.addView(img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                TextView fallback = style.text(app.name, 26, 450, HyprStyle.INK);
                FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
                flp.leftMargin = style.px(16);
                flp.bottomMargin = style.px(14);
                art.addView(fallback, flp);
            }
        }
        card.addView(art, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, artHeight));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setGravity(Gravity.CENTER_VERTICAL);
        copy.setPadding(style.px(20), style.px(16), style.px(20), style.px(18));
        copy.setMinimumHeight(style.px(94));
        TextView title = style.text(app.name, 20, 400, HyprStyle.INK);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        TextView subtitle = style.text("Abrir aplicación", 15, 400, HyprStyle.MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = style.px(5);
        copy.addView(title);
        copy.addView(subtitle, subLp);
        card.addView(copy);

        card.setOnClickListener(v -> launchApp(app.id));
        return card;
    }

    private void renderWeather() {
        try {
            JSONObject w = weather.snapshot();
            String city = w.optString("city", "tu ciudad");
            String state = w.optString("state", "loading");
            txtWeatherCaption.setText("Clima · " + city);
            if ("loading".equals(state)) {
                txtWeatherTemp.setText("—");
                txtWeatherDesc.setText("Cargando clima…");
                iconWeather.setIcon("cloud");
            } else if ("unavailable".equals(state) || w.isNull("temperatureCelsius")) {
                txtWeatherTemp.setText("—");
                txtWeatherDesc.setText("Clima no disponible");
                iconWeather.setIcon("cloud");
            } else {
                int code = w.getInt("code");
                boolean day = w.optBoolean("isDay", true);
                txtWeatherTemp.setText(Math.round(w.getDouble("temperatureCelsius")) + "°");
                String[] mapped = mapWeather(code, day);
                txtWeatherDesc.setText("stale".equals(state) ? mapped[0] + " · dato guardado" : mapped[0]);
                iconWeather.setIcon(mapped[1]);
            }
        } catch (JSONException ignored) { }
    }

    private static String[] mapWeather(int code, boolean day) {
        if (code == 0) return new String[]{day ? "Despejado" : "Noche despejada", day ? "sun" : "moon"};
        if (code == 1 || code == 2) return new String[]{"Parcialmente nublado", day ? "cloud" : "moon-cloud"};
        if (code == 3) return new String[]{"Nublado", "overcast"};
        if (code == 45 || code == 48) return new String[]{"Niebla", "overcast"};
        if (code >= 95) return new String[]{"Tormenta", "storm"};
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return new String[]{"Nieve", "overcast"};
        return new String[]{code < 60 ? "Llovizna" : "Lluvia", "rain"};
    }

    private void renderMusic() {
        try {
            JSONObject m = music.snapshot();
            boolean access = m.optBoolean("access", false);
            boolean active = access && m.optBoolean("active", false);
            boolean playing = active && m.optBoolean("playing", false);
            String title = active ? m.optString("title", "") : "";
            String artist = active ? m.optString("artist", "") : "";

            txtTrackTitle.setText(!title.isEmpty() ? title : "Tu música");
            txtTrackArtist.setText(active ? (!artist.isEmpty() ? artist : "Spotify") : "Tu próxima canción empieza en Spotify");
            txtMusicCaption.setText(active ? (playing ? "Sonando en Spotify" : "Spotify · en pausa") : "Spotify · a tu ritmo");
            iconMusicPlay.setIcon(playing ? "pause" : "play");
            btnMusicPlay.setContentDescription(active ? (playing ? "Pausar Spotify" : "Reanudar Spotify") : "Abrir Spotify");

            setTransportEnabled(btnMusicPrev, active && m.optBoolean("canPrevious", false));
            setTransportEnabled(btnMusicNext, active && m.optBoolean("canNext", false));
            btnMediaAccess.setVisibility(access ? View.GONE : View.VISIBLE);
            equalizerView.setPlaying(playing && !isQuietMode());
        } catch (JSONException ignored) { }
    }

    private void setTransportEnabled(FrameLayout btn, boolean enabled) {
        boolean hadFocus = btn.hasFocus();
        btn.setEnabled(enabled);
        btn.setFocusable(enabled);
        btn.setAlpha(enabled ? 1f : 0.48f);
        if (!enabled && hadFocus) btnMusicPlay.requestFocus();
    }

    private void renderMetrics() {
        try {
            JSONObject met = device.metrics();
            int memPct = met.getInt("memoryPercent");
            int diskPct = met.getInt("storagePercent");
            double freeGb = met.getDouble("freeStorageGb");
            txtAppsCount.setText(String.valueOf(currentApps.size()));
            txtRamPercent.setText(memPct + "%");
            txtDiskPercent.setText(diskPct + "%");
            setMeterPercent(barRamFill, memPct);
            setMeterPercent(barDiskFill, diskPct);
            if (SystemClock.elapsedRealtime() >= statusHoldUntil) {
                txtFooterStatus.setText("Tu TV · " + currentApps.size() + " aplicaciones · " + freeGb + " GB libres");
            }
        } catch (JSONException ignored) { }
    }

    private void setMeterPercent(final View fill, final int pct) {
        fill.post(() -> {
            View parent = (View) fill.getParent();
            if (parent == null) return;
            int w = Math.round(parent.getWidth() * (Math.max(0, Math.min(100, pct)) / 100f));
            ViewGroup.LayoutParams lp = fill.getLayoutParams();
            if (lp.width != w) {
                lp.width = w;
                fill.setLayoutParams(lp);
            }
        });
    }

    private void playEntryMotion(boolean initial) {
        if (!style.motionEnabled() || isQuietMode() || dialogs.isOpen()) return;
        mainColumn.animate().cancel();
        mainColumn.setAlpha(initial ? 0.35f : 0.82f);
        mainColumn.setTranslationY(style.px(initial ? 10 : 4));
        mainColumn.animate().alpha(1f).translationY(0f)
                .setDuration(initial ? 260 : 160)
                .setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    private void ensureWallpaper() {
        if (wallpaperBitmap != null && !wallpaperBitmap.isRecycled()) return;
        wallpaperBitmap = style.buildShadedWallpaper();
        wallpaperView.setImageBitmap(wallpaperBitmap);
    }

    private void releaseBackgroundBitmaps() {
        if (wallpaperView != null) wallpaperView.setImageDrawable(null);
        if (wallpaperBitmap != null && !wallpaperBitmap.isRecycled()) {
            wallpaperBitmap.recycle();
        }
        wallpaperBitmap = null;
        style.trimBrands();
        catalog.trim();
        shelfSignature = "";
    }

    private void openSpotifyApp() {
        Intent spotify = catalog.launchIntent(SpotifySession.PACKAGE);
        if (spotify == null) {
            spotify = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + SpotifySession.PACKAGE))
                    .setPackage("com.android.vending");
        }
        startSafe(spotify);
    }

    private void toggleOrOpenSpotify() {
        if (!music.toggle()) openSpotifyApp();
    }

    private void skipSpotify(boolean next) {
        if (!music.skip(next)) {
            showTransientStatus("Spotify no permite cambiar de canción en este momento.");
        }
    }

    private void showTransientStatus(String message) {
        statusHoldUntil = SystemClock.elapsedRealtime() + 4500L;
        txtFooterStatus.setText(message);
    }

    private void startSafe(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException error) {
            dialogs.showMessage("No se pudo abrir", "Esta pantalla no está disponible en el televisor.", getCurrentFocus());
        }
    }

    @Override public void launchApp(String packageName) {
        Intent launch = catalog.launchIntent(packageName);
        if (launch == null) {
            catalog.invalidate();
            renderSnapshot();
            dialogs.showMessage("No disponible", "Esta aplicación ya no está disponible.", btnOpenSpotify);
            return;
        }
        startSafe(launch);
    }

    @Override public void saveFavorites(List<String> packageNames) {
        try {
            JSONArray selected = new JSONArray(packageNames);
            favorites.save(selected, catalog.snapshot());
            renderSnapshot();
            showTransientStatus("Accesos rápidos guardados.");
        } catch (JSONException | IllegalArgumentException error) {
            dialogs.showMessage("Accesos rápidos", "Selecciona hasta 16 aplicaciones que sigan instaladas.", btnCustomizeShelf);
        }
    }

    @Override public boolean isQuietMode() {
        return preferences.getBoolean("quietMode", false);
    }

    @Override public void setQuietMode(boolean enabled) {
        preferences.edit().putBoolean("quietMode", enabled).apply();
        applyQuietMode(enabled);
    }

    private void applyQuietMode(boolean quiet) {
        widgetsColumn.setVisibility(quiet ? View.INVISIBLE : View.VISIBLE);
        if (quiet) equalizerView.stopAnim();
        else renderMusic();
    }

    @Override public void cleanRam(final TextView modalFeedback) {
        txtRamLabel.setText("Optimizando…");
        if (modalFeedback != null) modalFeedback.setText("Cerrando procesos dormidos en segundo plano…");
        List<String> pkgs = new ArrayList<>();
        for (AppCatalog.AppItem item : currentApps) pkgs.add(item.id);
        MemoryCleaner.cleanAsync(this, pkgs, music.isPlaying(), (percent, freedMb) -> {
            txtRamPercent.setText(percent + "%");
            txtRamLabel.setText("RAM · Liberar");
            setMeterPercent(barRamFill, percent);
            String msg = freedMb > 0
                    ? "RAM optimizada · +" + freedMb + " MB libres (" + percent + "% en uso)"
                    : "RAM al día · " + percent + "% en uso";
            showTransientStatus(msg);
            if (modalFeedback != null) modalFeedback.setText(msg);
        });
    }

    @Override public void openSystemSettings() {
        startSafe(new Intent(Settings.ACTION_SETTINGS));
    }

    @Override public void openPreviousHome() {
        Intent prev = getPackageManager().getLaunchIntentForPackage("com.gathin.tvhome");
        if (prev == null) prev = getPackageManager().getLeanbackLaunchIntentForPackage("com.gathin.tvhome");
        if (prev == null) {
            dialogs.showMessage("Inicio anterior", "El inicio anterior no está disponible.", btnSettingsTop);
            return;
        }
        startSafe(prev);
    }

    @Override public void refreshAll() {
        catalog.invalidate();
        renderSnapshot();
        showTransientStatus("Aplicaciones actualizadas.");
    }

    private void scheduleRefresh() {
        runOnUiThread(() -> {
            handler.removeCallbacks(coalesceRefresh);
            handler.postDelayed(coalesceRefresh, 120L);
        });
    }

    private void captureIntent(Intent intent) {
        if (intent != null && intent.getBooleanExtra("openLibrary", false)) {
            pendingOpenLibrary = true;
            intent.removeExtra("openLibrary");
        }
    }

    private void flushPendingLibrary() {
        if (!pendingOpenLibrary) return;
        pendingOpenLibrary = false;
        dialogs.showLibrary(currentApps, btnLibraryTop);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (mainColumn != null) mainColumn.animate().cancel();
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_NOTIFICATION || code == KeyEvent.KEYCODE_SETTINGS || code == KeyEvent.KEYCODE_MENU) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                openSystemSettings();
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0 && dialogs.isOpen()) {
                dialogs.dismiss();
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        captureIntent(intent);
        if (pendingOpenLibrary) flushPendingLibrary();
        else dialogs.dismiss();
    }

    @Override protected void onStart() {
        super.onStart();
        ensureWallpaper();
    }

    @Override protected void onResume() {
        super.onResume();
        ensureWallpaper();
        catalog.invalidate();
        updateClock();
        handler.removeCallbacks(clockTick);
        handler.postDelayed(clockTick, 15000L);
        music.start();
        weather.start();
        renderSnapshot();
        flushPendingLibrary();
        playEntryMotion(false);
        if (!watchingNetwork) {
            connectivity.registerDefaultNetworkCallback(networkCallback);
            watchingNetwork = true;
        }
    }

    @Override protected void onPause() {
        if (watchingNetwork) {
            connectivity.unregisterNetworkCallback(networkCallback);
            watchingNetwork = false;
        }
        handler.removeCallbacks(clockTick);
        equalizerView.stopAnim();
        music.stop();
        weather.stop();
        super.onPause();
    }

    @Override protected void onStop() {
        if (!isChangingConfigurations()) {
            releaseBackgroundBitmaps();
        }
        super.onStop();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            catalog.trim();
        }
    }

    @Override protected void onDestroy() {
        dialogs.dismiss();
        handler.removeCallbacks(clockTick);
        handler.removeCallbacks(coalesceRefresh);
        unregisterReceiver(packageChanges);
        weather.close();
        releaseBackgroundBitmaps();
        super.onDestroy();
    }
}
