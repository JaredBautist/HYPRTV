package local.hyprtv.preview;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.util.Log;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.io.IOException;
import java.io.InputStream;

/** Screensaver: the user's artwork with its own colors, plus the shared clock block. */
public final class HyprDream extends DreamService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout root;
    private Bitmap art;
    private NowCard card;
    private int step;
    private final Runnable drift = new Runnable() {
        @Override public void run() {
            if (card == null) return;
            // Moves the text a few pixels each minute against panel burn-in.
            step = (step + 1) % 8;
            card.setTranslationX(step * 4); card.setTranslationY((step % 4) * 5);
            card.render(); handler.postDelayed(this, 60000);
        }
    };
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false); setFullscreen(true); setScreenBright(true);
        root = new FrameLayout(this);
        root.setBackgroundColor(0xff0b0f2a);
        try (InputStream stream = getAssets().open("site/assets/art.jpeg")) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            art = BitmapFactory.decodeStream(stream, null, options);
            if (art != null) {
                ImageView image = new ImageView(this) {
                    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
                        if (art == null || art.isRecycled()) return;
                        // Cover the screen anchored at the top, so only the bottom flowers are cropped.
                        float scale = Math.max((float)w / art.getWidth(), (float)h / art.getHeight());
                        Matrix matrix = new Matrix(); matrix.setScale(scale, scale);
                        matrix.postTranslate((w - art.getWidth() * scale) / 2, 0);
                        setImageMatrix(matrix);
                    }
                };
                image.setScaleType(ImageView.ScaleType.MATRIX); image.setImageBitmap(art);
                root.addView(image);
            }
        } catch (IOException error) { Log.e("HyprTvPreview", "DREAM_ART_UNAVAILABLE", error); }
        card = new NowCard(this, 64);
        float density = getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(Math.round(250 * density), FrameLayout.LayoutParams.WRAP_CONTENT);
        place.leftMargin = Math.round(40 * density); place.topMargin = Math.round(32 * density);
        root.addView(card, place);
        setContentView(root);
    }
    @Override public void onDreamingStarted() { super.onDreamingStarted(); handler.postDelayed(drift, 60000); }
    @Override public void onDreamingStopped() { handler.removeCallbacks(drift); super.onDreamingStopped(); }
    @Override public void onDetachedFromWindow() {
        handler.removeCallbacks(drift);
        if (root != null) { root.removeAllViews(); root = null; }
        card = null;
        if (art != null) { art.recycle(); art = null; }
        super.onDetachedFromWindow();
    }
}
