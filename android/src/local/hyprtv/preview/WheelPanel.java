package local.hyprtv.preview;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Collections;

/** Side panel drawn over any app as an accessibility overlay. Native views only, built on demand. */
final class WheelPanel extends LinearLayout {
    interface Actions { void home(); void library(); void settings(); void close(); }
    private final NowCard card;
    private final float density;
    private final Actions actions;
    private final TextView hint;

    WheelPanel(Context context, Actions actions) {
        super(context);
        this.actions = actions;
        density = getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL); setPadding(px(24), px(28), px(24), px(24));
        setBackground(shape(0xf214121c, 0));
        card = new NowCard(context, 40); addView(card);
        LinearLayout transport = new LinearLayout(context);
        button(transport, "⏮", "Canción anterior", () -> card.music.skip(false), 1);
        button(transport, "⏯", "Reproducir o pausar", () -> card.music.toggle(), 1);
        button(transport, "⏭", "Canción siguiente", () -> card.music.skip(true), 1);
        addView(transport);
        TextView first = button(this, "Inicio", "Inicio", actions::home, 0);
        button(this, "Aplicaciones", "Aplicaciones", actions::library, 0);
        TextView cleanBtn = button(this, "Liberar RAM", "Liberar memoria en segundo plano", null, 0);
        button(this, "Ajustes", "Ajustes", actions::settings, 0);
        button(this, "Cerrar", "Cerrar panel", actions::close, 0);
        hint = card.text("Rueda otra vez: Ajustes", 12, NowCard.MUTED);
        addView(hint);
        cleanBtn.setOnClickListener(v -> {
            hint.setText("Optimizando RAM…");
            MemoryCleaner.cleanAsync(context, Collections.emptyList(), card.music.isPlaying(), (percent, freedMb) ->
                    hint.setText(freedMb > 0 ? "RAM: " + percent + "% (+" + freedMb + " MB libres)" : "RAM al día · " + percent + "%"));
        });
        first.post(first::requestFocus);
    }
    private TextView button(LinearLayout parent, String label, String description, Runnable action, int weight) {
        TextView view = card.text(label, 18, NowCard.INK);
        view.setContentDescription(description); view.setFocusable(true); view.setClickable(true);
        view.setGravity(Gravity.CENTER); view.setPadding(px(12), px(10), px(12), px(10));
        view.setBackground(shape(0xff302b3e, 0));
        view.setOnFocusChangeListener((v, focused) -> {
            view.setBackground(shape(focused ? NowCard.PEACH : 0xff302b3e, focused ? NowCard.LAVENDER : 0));
            view.setTextColor(focused ? 0xff14121c : NowCard.INK);
        });
        if (action != null) view.setOnClickListener(v -> action.run());
        LayoutParams place = new LayoutParams(weight > 0 ? 0 : LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, weight);
        place.setMargins(px(3), px(5), px(3), px(5));
        parent.addView(view, place); return view;
    }
    private GradientDrawable shape(int fill, int stroke) {
        GradientDrawable shape = new GradientDrawable(); shape.setColor(fill); shape.setCornerRadius(px(14));
        if (stroke != 0) shape.setStroke(px(2), stroke);
        return shape;
    }
    private int px(int dp) { return Math.round(dp * density); }
    void release() { clearFocus(); removeAllViews(); }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) actions.close();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    WindowManager.LayoutParams window() {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(px(320), WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.END; return params;
    }
}
