package local.hyprtv.preview;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import local.hyprtv.preview.domain.FavoritesPolicy;

/** Native modals for Library, Favorites customization, Settings and errors, matching the Hypr TV dialog design. */
final class HomeDialogs {
    interface Host {
        void launchApp(String packageName);
        void saveFavorites(List<String> packageNames);
        boolean isQuietMode();
        void setQuietMode(boolean enabled);
        void cleanRam(TextView feedbackView);
        void openSystemSettings();
        void openPreviousHome();
        void refreshAll();
    }

    private final Context context;
    private final HyprStyle style;
    private final AppCatalog catalog;
    private final Host host;
    private Dialog active;

    HomeDialogs(Context context, HyprStyle style, AppCatalog catalog, Host host) {
        this.context = context;
        this.style = style;
        this.catalog = catalog;
        this.host = host;
    }

    boolean isOpen() { return active != null && active.isShowing(); }

    void dismiss() {
        if (active != null) {
            try { active.dismiss(); } catch (RuntimeException ignored) { }
            active = null;
        }
    }

    private LinearLayout openShell(String titleText, View restoreFocus, View[] outCloseBtn) {
        dismiss();
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout overlay = new FrameLayout(context);
        HyprStyle.allowOverflow(overlay);
        overlay.setBackgroundColor(0xBB0C0916);
        overlay.setOnClickListener(v -> dialog.dismiss());

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        HyprStyle.allowOverflow(card);
        card.setPadding(style.px(34), style.px(30), style.px(34), style.px(30));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(HyprStyle.DIALOG_BG);
        cardBg.setCornerRadius(style.px(26));
        cardBg.setStroke(Math.max(1, style.px(1)), HyprStyle.DIALOG_BORDER);
        card.setBackground(cardBg);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(style.px(780), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        overlay.addView(card, cardLp);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.TOP);
        HyprStyle.allowOverflow(header);

        LinearLayout titles = new LinearLayout(context);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView eyebrow = style.text("hyprtv / tu espacio", 16, 400, HyprStyle.LAVENDER);
        TextView title = style.text(titleText, 38, 450, HyprStyle.INK);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = style.px(6);
        titles.addView(eyebrow);
        titles.addView(title, titleLp);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout closeBtn = new FrameLayout(context);
        closeBtn.setContentDescription("Cerrar panel");
        style.wireInteractive(closeBtn, HyprStyle.PILL, HyprStyle.PILL_BORDER, style.px(25), false);
        HyprIcons closeIcon = new HyprIcons(context, "close", style.px(22), HyprStyle.INK);
        closeBtn.addView(closeIcon, new FrameLayout.LayoutParams(style.px(22), style.px(22), Gravity.CENTER));
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        header.addView(closeBtn, new LinearLayout.LayoutParams(style.px(50), style.px(50)));
        outCloseBtn[0] = closeBtn;

        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = style.px(24);
        card.addView(header, headerLp);

        ScrollView scroller = new ScrollView(context);
        scroller.setVerticalScrollBarEnabled(false);
        HyprStyle.allowOverflow(scroller);
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        HyprStyle.allowOverflow(body);
        body.setPadding(style.px(8), style.px(8), style.px(8), style.px(8));
        scroller.addView(body, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.addView(scroller, scrollLp);

        dialog.setContentView(overlay);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            win.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
        dialog.setOnDismissListener(d -> {
            if (active == dialog) active = null;
            if (restoreFocus != null) restoreFocus.post(restoreFocus::requestFocus);
        });
        active = dialog;
        dialog.show();
        if (style.motionEnabled()) {
            card.setAlpha(0f);
            card.setScaleX(0.985f);
            card.setScaleY(0.985f);
            card.setTranslationY(style.px(8));
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(180).setInterpolator(new DecelerateInterpolator(1.8f)).start();
        }
        return body;
    }

    void showLibrary(List<AppCatalog.AppItem> apps, View restoreFocus) {
        View[] closeRef = new View[1];
        LinearLayout body = openShell("Tus aplicaciones", restoreFocus, closeRef);
        GridLayout grid = new GridLayout(context);
        grid.setColumnCount(3);
        HyprStyle.allowOverflow(grid);
        View firstTile = null;
        for (int i = 0; i < apps.size(); i++) {
            final AppCatalog.AppItem app = apps.get(i);
            LinearLayout tile = new LinearLayout(context);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(style.px(12), style.px(22), style.px(12), style.px(20));
            style.wireInteractive(tile, 0xFF353040, 0x33B9A5D3, style.px(16), true);
            tile.addView(appMark(app.id, style.px(150), style.px(56)));
            TextView label = style.text(app.name, 19, 400, HyprStyle.INK);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lpLabel = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpLabel.topMargin = style.px(16);
            tile.addView(label, lpLabel);
            tile.setOnClickListener(v -> {
                dismiss();
                host.launchApp(app.id);
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 3), GridLayout.spec(i % 3, 1f));
            glp.width = 0;
            int m = style.px(8);
            glp.setMargins(m, m, m, m);
            grid.addView(tile, glp);
            if (firstTile == null) firstTile = tile;
        }
        body.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView note = style.text("Aplicaciones instaladas en tu TV. Pulsa OK para abrir y Home para volver.", 15, 400, HyprStyle.MUTED);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = style.px(20);
        body.addView(note, noteLp);
        final View focusTarget = firstTile != null ? firstTile : closeRef[0];
        if (focusTarget != null) focusTarget.post(focusTarget::requestFocus);
    }

    void showFavorites(List<AppCatalog.AppItem> apps, List<String> initialFavorites, View restoreFocus) {
        View[] closeRef = new View[1];
        LinearLayout body = openShell("Accesos rápidos", restoreFocus, closeRef);
        final List<String> selected = new ArrayList<>(initialFavorites);

        TextView intro = style.text("Elige hasta " + FavoritesPolicy.LIMIT + " accesos. Los nuevos se añaden al final; usa las flechas para recorrer la fila.", 15, 400, HyprStyle.MUTED);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.bottomMargin = style.px(16);
        body.addView(intro, introLp);

        final TextView status = style.text("", 15, 400, HyprStyle.MUTED);
        Runnable updateStatus = () -> status.setText(selected.size() + " de " + FavoritesPolicy.LIMIT + " seleccionadas");

        GridLayout grid = new GridLayout(context);
        grid.setColumnCount(2);
        HyprStyle.allowOverflow(grid);
        View firstRow = null;
        for (int i = 0; i < apps.size(); i++) {
            final AppCatalog.AppItem app = apps.get(i);
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(style.px(14), style.px(12), style.px(14), style.px(12));
            style.wireInteractive(row, 0xFF353040, 0x33C7B6EC, style.px(14), false);

            row.addView(appMark(app.id, style.px(68), style.px(38)));
            TextView name = style.text(app.name, 18, 400, HyprStyle.INK);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nameLp.leftMargin = style.px(12);
            nameLp.rightMargin = style.px(10);
            row.addView(name, nameLp);

            final TextView check = style.text("", 18, 550, HyprStyle.PEACH_INK);
            check.setGravity(Gravity.CENTER);
            GradientDrawable boxBg = new GradientDrawable();
            boxBg.setCornerRadius(style.px(7));
            Runnable renderCheck = () -> {
                boolean on = selected.contains(app.id);
                boxBg.setColor(on ? HyprStyle.LAVENDER : 0xFF24212F);
                boxBg.setStroke(Math.max(1, style.px(1)), HyprStyle.LAVENDER);
                check.setBackground(boxBg);
                check.setText(on ? "✓" : "");
            };
            renderCheck.run();
            row.addView(check, new LinearLayout.LayoutParams(style.px(26), style.px(26)));

            row.setOnClickListener(v -> {
                if (selected.contains(app.id)) {
                    selected.remove(app.id);
                    updateStatus.run();
                } else if (selected.size() >= FavoritesPolicy.LIMIT) {
                    status.setText("Puedes fijar hasta " + FavoritesPolicy.LIMIT + " accesos.");
                } else {
                    selected.add(app.id);
                    updateStatus.run();
                }
                renderCheck.run();
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 2), GridLayout.spec(i % 2, 1f));
            glp.width = 0;
            int m = style.px(6);
            glp.setMargins(m, m, m, m);
            grid.addView(row, glp);
            if (firstRow == null) firstRow = row;
        }
        body.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        updateStatus.run();

        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = style.px(18);
        statusLp.bottomMargin = style.px(14);
        body.addView(status, statusLp);

        TextView save = actionPill("Guardar accesos", true, v -> {
            host.saveFavorites(new ArrayList<>(selected));
            dismiss();
        });
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        body.addView(save, saveLp);
        final View focusTarget = firstRow != null ? firstRow : save;
        focusTarget.post(focusTarget::requestFocus);
    }

    void showSettings(View restoreFocus) {
        View[] closeRef = new View[1];
        LinearLayout body = openShell("Ajustes", restoreFocus, closeRef);

        LinearLayout quietRow = new LinearLayout(context);
        quietRow.setOrientation(LinearLayout.HORIZONTAL);
        quietRow.setGravity(Gravity.CENTER_VERTICAL);
        quietRow.setPadding(style.px(18), style.px(16), style.px(18), style.px(16));
        style.wireInteractive(quietRow, 0xFF302B3E, 0x33C7B6EC, style.px(18), false);

        LinearLayout quietCopy = new LinearLayout(context);
        quietCopy.setOrientation(LinearLayout.VERTICAL);
        quietCopy.addView(style.text("Modo tranquilo", 20, 450, HyprStyle.INK));
        TextView quietSub = style.text("Oculta los widgets y deja respirar el fondo.", 15, 400, HyprStyle.MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = style.px(4);
        quietCopy.addView(quietSub, subLp);
        quietRow.addView(quietCopy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView pillSwitch = style.text("", 15, 550, HyprStyle.PEACH_INK);
        pillSwitch.setGravity(Gravity.CENTER);
        pillSwitch.setPadding(style.px(14), style.px(6), style.px(14), style.px(6));
        final GradientDrawable swBg = new GradientDrawable();
        swBg.setCornerRadius(style.px(999));
        Runnable renderQuiet = () -> {
            boolean on = host.isQuietMode();
            swBg.setColor(on ? HyprStyle.LAVENDER : 0xFF201C2B);
            swBg.setStroke(Math.max(1, style.px(1)), HyprStyle.LAVENDER);
            pillSwitch.setBackground(swBg);
            pillSwitch.setTextColor(on ? HyprStyle.PEACH_INK : HyprStyle.MUTED);
            pillSwitch.setText(on ? "Activo" : "Apagado");
        };
        renderQuiet.run();
        quietRow.addView(pillSwitch);
        quietRow.setOnClickListener(v -> {
            host.setQuietMode(!host.isQuietMode());
            renderQuiet.run();
        });
        body.addView(quietRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final TextView ramStatus = style.text("Tu preferencia se guarda en el televisor. Usa Liberar RAM para cerrar apps dormidas en segundo plano.", 15, 400, HyprStyle.MUTED);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = style.px(18);
        body.addView(ramStatus, noteLp);

        LinearLayout row1 = new LinearLayout(context);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        HyprStyle.allowOverflow(row1);
        LinearLayout.LayoutParams row1Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row1Lp.topMargin = style.px(20);
        TextView cleanBtn = actionPill("Liberar RAM ahora", true, v -> host.cleanRam(ramStatus));
        TextView sysBtn = actionPill("Ajustes del televisor", false, v -> { dismiss(); host.openSystemSettings(); });
        LinearLayout.LayoutParams gapLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gapLp.rightMargin = style.px(12);
        row1.addView(cleanBtn, gapLp);
        row1.addView(sysBtn);
        body.addView(row1, row1Lp);

        LinearLayout row2 = new LinearLayout(context);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        HyprStyle.allowOverflow(row2);
        LinearLayout.LayoutParams row2Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row2Lp.topMargin = style.px(12);
        TextView prevBtn = actionPill("Abrir inicio anterior", false, v -> { dismiss(); host.openPreviousHome(); });
        TextView refBtn = actionPill("Actualizar aplicaciones", false, v -> {
            host.refreshAll();
            ramStatus.setText("Aplicaciones y métricas actualizadas.");
        });
        LinearLayout.LayoutParams gap2Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gap2Lp.rightMargin = style.px(12);
        row2.addView(prevBtn, gap2Lp);
        row2.addView(refBtn);
        body.addView(row2, row2Lp);

        TextView credit = style.text("Clima: Open-Meteo · open-meteo.com · CC BY 4.0. Motor nativo Android (0 WebView).", 14, 400, HyprStyle.MUTED);
        LinearLayout.LayoutParams creditLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        creditLp.topMargin = style.px(22);
        body.addView(credit, creditLp);
        cleanBtn.post(cleanBtn::requestFocus);
    }

    void showMessage(String title, String message, View restoreFocus) {
        View[] closeRef = new View[1];
        LinearLayout body = openShell(title, restoreFocus, closeRef);
        body.addView(style.text(message, 19, 400, HyprStyle.MUTED));
        if (closeRef[0] != null) closeRef[0].post(closeRef[0]::requestFocus);
    }

    private TextView actionPill(String label, boolean primary, View.OnClickListener click) {
        TextView btn = style.text(label, 18, primary ? 550 : 400, primary ? HyprStyle.PEACH_INK : HyprStyle.INK);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(style.px(24), style.px(13), style.px(24), style.px(13));
        btn.setMinHeight(style.px(50));
        style.wireInteractive(btn, primary ? HyprStyle.PEACH : HyprStyle.PILL,
                primary ? 0 : HyprStyle.PILL_BORDER, style.px(999), false);
        btn.setOnClickListener(click);
        return btn;
    }

    private View appMark(String packageName, int widthPx, int heightPx) {
        ImageView iv = new ImageView(context);
        Bitmap brand = style.brandBitmap(packageName);
        if (brand != null) {
            iv.setImageBitmap(brand);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setLayoutParams(new LinearLayout.LayoutParams(widthPx, heightPx));
            return iv;
        }
        Bitmap icon = catalog.bitmap(packageName, false);
        if (icon != null) iv.setImageBitmap(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(heightPx, heightPx));
        return iv;
    }
}
