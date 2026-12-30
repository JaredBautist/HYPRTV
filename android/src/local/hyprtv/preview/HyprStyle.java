package local.hyprtv.preview;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.os.Build;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.json.JSONObject;

/** Shared palette, Outfit variable typography, pre-shaded wallpaper, brand wordmarks and TV focus craft. */
final class HyprStyle {
    static final int GROUND = 0xFF14121C;
    static final int PANEL = 0xFF24212F;
    static final int RAISED = 0xFF302B3E;
    static final int GLASS = 0xE6201C2B;
    static final int GLASS_BORDER = 0x33DCC7F2;
    static final int PILL = 0xEB24212F;
    static final int PILL_BORDER = 0x26FFFFFF;
    static final int CARD = 0xF5231E2E;
    static final int CARD_BORDER = 0x22FFFFFF;
    static final int DIALOG_BG = 0xFF211D2C;
    static final int DIALOG_BORDER = 0x2EFFFFFF;
    static final int INK = 0xFFF5F0ED;
    static final int MUTED = 0xFFD0C7D7;
    static final int LAVENDER = 0xFFC7B6EC;
    static final int PEACH = 0xFFF2B49D;
    static final int PEACH_INK = 0xFF211A24;
    static final int TRACK_BG = 0xFF54495E;
    static final int TRANSPORT_BG = 0xFF3E354F;
    static final int TRANSPORT_BORDER = 0x33C7B6EC;

    private static final SparseArray<Typeface> FONTS = new SparseArray<>();
    private static final DecelerateInterpolator EASE = new DecelerateInterpolator(1.8f);
    private static final int[] EQUALIZER_HEIGHTS = {
        15,22,30,20,42,62,45,30,55,85,100,75,62,87,70,48,36,55,
        69,51,30,42,61,78,55,40,28,35,19,26,16,12,22,30,16,8
    };

    final Context context;
    final float scale;
    final int screenW;
    final int screenH;
    private Map<String, String> brandKeys;
    private final Map<String, Bitmap> brandBitmaps = new HashMap<>();

    HyprStyle(Context context) {
        this.context = context;
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        screenW = Math.max(dm.widthPixels, dm.heightPixels);
        screenH = Math.min(dm.widthPixels, dm.heightPixels);
        scale = screenW / 1920f;
    }

    int px(float v) { return Math.round(v * scale); }

    boolean motionEnabled() {
        return Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
    }

    static synchronized Typeface font(Context context, int weight) {
        Typeface cached = FONTS.get(weight);
        if (cached != null) return cached;
        Typeface built = null;
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Font f = new Font.Builder(context.getAssets(), "site/assets/outfit.ttf")
                        .setFontVariationSettings("'wght' " + weight).build();
                FontFamily family = new FontFamily.Builder(f).build();
                built = new Typeface.CustomFallbackBuilder(family).setSystemFallback("sans-serif").build();
            } catch (Exception error) {
                Log.w("HyprTvPreview", "Font.Builder fallback for Outfit weight " + weight, error);
            }
        }
        if (built == null) {
            built = Typeface.createFromAsset(context.getAssets(), "site/assets/outfit.ttf");
        }
        FONTS.put(weight, built);
        return built;
    }

    TextView text(CharSequence value, float pxSize, int weight, int color) {
        TextView tv = new TextView(context);
        tv.setText(value);
        tv.setTypeface(font(context, weight));
        tv.setFontVariationSettings("'wght' " + weight);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, pxSize * scale);
        tv.setTextColor(color);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    static void allowOverflow(ViewGroup group) {
        group.setClipChildren(false);
        group.setClipToPadding(false);
    }

    /** Rounded surface that paints the exact #14121c + #c7b6ec double focus halo outside its bounds. */
    final class SurfaceDrawable extends Drawable {
        int fill, border;
        final float radius;
        boolean focused;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        SurfaceDrawable(int fill, int border, float radiusPx) {
            this.fill = fill;
            this.border = border;
            this.radius = radiusPx;
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(Math.max(1f, scale));
            gapPaint.setStyle(Paint.Style.STROKE);
            gapPaint.setColor(GROUND);
            gapPaint.setStrokeWidth(8f * scale);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setColor(LAVENDER);
            ringPaint.setStrokeWidth(3f * scale);
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            if (focused) {
                float gapOut = 4f * scale;
                rect.set(b.left - gapOut, b.top - gapOut, b.right + gapOut, b.bottom + gapOut);
                canvas.drawRoundRect(rect, radius + gapOut, radius + gapOut, gapPaint);
                float ringOut = 6.5f * scale;
                rect.set(b.left - ringOut, b.top - ringOut, b.right + ringOut, b.bottom + ringOut);
                canvas.drawRoundRect(rect, radius + ringOut, radius + ringOut, ringPaint);
            }
            rect.set(b.left, b.top, b.right, b.bottom);
            if ((fill >>> 24) != 0) {
                fillPaint.setColor(fill);
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
            }
            if ((border >>> 24) != 0) {
                borderPaint.setColor(border);
                float inset = borderPaint.getStrokeWidth() * 0.5f;
                rect.inset(inset, inset);
                canvas.drawRoundRect(rect, Math.max(0f, radius - inset), Math.max(0f, radius - inset), borderPaint);
            }
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    SurfaceDrawable wireInteractive(View view, int fill, int border, float radiusPx, boolean liftCard) {
        SurfaceDrawable bg = new SurfaceDrawable(fill, border, radiusPx);
        view.setBackground(bg);
        view.setFocusable(true);
        view.setClickable(true);
        view.setOnFocusChangeListener((v, hasFocus) -> {
            bg.focused = hasFocus;
            bg.invalidateSelf();
            v.animate().cancel();
            float targetScale = hasFocus ? (liftCard ? 1.014f : 1.02f) : 1f;
            float targetY = (hasFocus && liftCard) ? -px(3) : 0f;
            if (motionEnabled()) {
                v.animate().scaleX(targetScale).scaleY(targetScale).translationY(targetY)
                        .setDuration(140).setInterpolator(EASE).start();
            } else {
                v.setScaleX(targetScale);
                v.setScaleY(targetScale);
                v.setTranslationY(targetY);
            }
        });
        view.setOnKeyListener((v, keyCode, event) -> {
            if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) && motionEnabled()) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    v.animate().scaleX(0.982f).scaleY(0.982f).setDuration(70).start();
                } else if (event.getAction() == KeyEvent.ACTION_UP) {
                    float s = v.isFocused() ? (liftCard ? 1.014f : 1.02f) : 1f;
                    v.animate().scaleX(s).scaleY(s).setDuration(110).setInterpolator(EASE).start();
                }
            }
            return false;
        });
        return bg;
    }

    /** Decodes wallpaper.png once and bakes the exact 3 CSS dark-violet gradients into one screen-sized bitmap. */
    Bitmap buildShadedWallpaper() {
        int w = screenW, h = screenH;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(GROUND);
        try (InputStream stream = context.getAssets().open("site/assets/wallpaper.png")) {
            Bitmap raw = BitmapFactory.decodeStream(stream);
            if (raw != null) {
                float s = Math.max((float) w / raw.getWidth(), (float) h / raw.getHeight());
                Matrix m = new Matrix();
                m.setScale(s, s);
                m.postTranslate((w - raw.getWidth() * s) * 0.5f, (h - raw.getHeight() * s) * 0.40f);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                canvas.drawBitmap(raw, m, p);
                raw.recycle();
            }
        } catch (IOException ignored) { }

        Paint shade = new Paint();
        shade.setShader(new LinearGradient(0, 0, w, 0,
                new int[]{0xD60F0C18, 0xA30F0C18, 0x0F0F0C18, 0x1A0F0C18, 0x8C0F0C18},
                new float[]{0f, 0.22f, 0.47f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, shade);

        shade.setShader(new LinearGradient(0, h, 0, h * 0.41f,
                new int[]{0xFF14121C, 0xF714121C, 0xB814121C, 0x0014121C},
                new float[]{0f, 0.24f, 0.49f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, shade);

        shade.setShader(new LinearGradient(0, 0, 0, h * 0.25f,
                0xB314121C, 0x0014121C, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h * 0.25f, shade);
        return out;
    }

    private void ensureBrandIndex() {
        if (brandKeys != null) return;
        brandKeys = new HashMap<>();
        try (InputStream in = context.getAssets().open("site/brands/brands.json")) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[1024];
            int n;
            while ((n = in.read(chunk)) != -1) buf.write(chunk, 0, n);
            JSONObject obj = new JSONObject(new String(buf.toByteArray(), StandardCharsets.UTF_8));
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                brandKeys.put(k, obj.getString(k));
            }
        } catch (Exception ignored) { }
    }

    String brandKey(String packageName) {
        ensureBrandIndex();
        return brandKeys.get(packageName);
    }

    Bitmap brandBitmap(String packageName) {
        String brand = brandKey(packageName);
        if (brand == null) return null;
        Bitmap cached = brandBitmaps.get(brand);
        if (cached != null && !cached.isRecycled()) return cached;
        try (InputStream in = context.getAssets().open("site/brands/" + brand + ".png")) {
            Bitmap decoded = BitmapFactory.decodeStream(in);
            if (decoded != null) brandBitmaps.put(brand, decoded);
            return decoded;
        } catch (IOException ignored) {
            return null;
        }
    }

    void trimBrands() {
        for (Bitmap b : brandBitmaps.values()) {
            if (b != null && !b.isRecycled()) b.recycle();
        }
        brandBitmaps.clear();
    }

    /** Subtle bottom violet radial glow background for branded streaming cards (#30293e + #68558d55). */
    Drawable brandedCardBackdrop(float topRadius) {
        return new Drawable() {
            private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Path clip = new android.graphics.Path();
            private final RectF rf = new RectF();
            @Override public void draw(Canvas c) {
                Rect b = getBounds();
                if (b.isEmpty()) return;
                rf.set(b);
                clip.reset();
                clip.addRoundRect(rf, new float[]{topRadius, topRadius, topRadius, topRadius, 0, 0, 0, 0}, android.graphics.Path.Direction.CW);
                c.save();
                c.clipPath(clip);
                base.setColor(0xFF30293E);
                c.drawRect(rf, base);
                float r = Math.max(1f, b.width() * 0.55f);
                glow.setShader(new RadialGradient(b.exactCenterX(), b.bottom * 1.05f, r,
                        0x5568558D, 0x0030293E, Shader.TileMode.CLAMP));
                c.drawRect(rf, glow);
                c.restore();
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.OPAQUE; }
        };
    }

    /** Decorative vinyl disc matching .record in the Spotify card. */
    final class VinylView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        VinylView() { super(context); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            box.set(0, 0, w, h);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF17151F);
            c.drawRoundRect(box, px(15), px(15), p);
            float cx = w * 0.5f, cy = h * 0.5f, r = Math.min(w, h) * 0.43f;
            p.setColor(0xFF231F2D);
            c.drawCircle(cx, cy, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, scale));
            p.setColor(0xFF383143);
            for (float gr = r * 0.55f; gr < r * 0.96f; gr += 3.5f * scale) {
                c.drawCircle(cx, cy, gr, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(PEACH);
            c.drawCircle(cx, cy, r * 0.36f, p);
            p.setColor(0xFF211C2B);
            c.drawCircle(cx, cy, r * 0.14f, p);
        }
    }

    /** 36-bar decorative equalizer; animates only while Spotify is actively playing on visible Home. */
    final class EqualizerView extends View {
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF barRect = new RectF();
        private ValueAnimator animator;
        private float phase;
        private boolean playing;

        EqualizerView() { super(context); }

        void setPlaying(boolean active) {
            boolean shouldRun = active && motionEnabled() && isShown();
            playing = active;
            if (shouldRun) {
                if (animator == null) {
                    animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
                    animator.setDuration(1600);
                    animator.setRepeatCount(ValueAnimator.INFINITE);
                    animator.addUpdateListener(a -> {
                        phase = (Float) a.getAnimatedValue();
                        invalidate();
                    });
                }
                if (!animator.isStarted()) animator.start();
            } else {
                stopAnim();
                invalidate();
            }
        }

        void stopAnim() {
            if (animator != null && animator.isStarted()) animator.cancel();
            phase = 0f;
        }

        @Override protected void onDetachedFromWindow() {
            stopAnim();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float gap = 4f * scale;
            int n = EQUALIZER_HEIGHTS.length;
            float barW = Math.max(2f, (w - gap * (n - 1)) / n);
            float rad = 2f * scale;
            for (int i = 0; i < n; i++) {
                float factor = EQUALIZER_HEIGHTS[i] / 100f;
                if (playing && animator != null && animator.isRunning()) {
                    float wave = 0.68f + 0.32f * (float) Math.sin(phase + i * 0.45f);
                    factor = Math.max(0.10f, Math.min(1f, factor * wave));
                }
                float bh = Math.max(3f * scale, h * factor);
                float left = i * (barW + gap);
                barRect.set(left, h - bh, left + barW, h);
                barPaint.setColor(((i + 1) % 3 == 0) ? PEACH : LAVENDER);
                barPaint.setAlpha(192);
                c.drawRoundRect(barRect, rad, rad, barPaint);
            }
        }
    }
}
