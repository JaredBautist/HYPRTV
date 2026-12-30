package local.hyprtv.preview;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Lightweight 24x24 Canvas vector icons matching the approved Hypr TV icon set. */
final class HyprIcons extends View {
    private String kind;
    private int color;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();

    HyprIcons(Context context, String kind, int sizePx, int color) {
        super(context);
        this.kind = kind;
        this.color = color;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        setMinimumWidth(sizePx);
        setMinimumHeight(sizePx);
    }

    void setIcon(String nextKind) {
        if (nextKind != null && !nextKind.equals(kind)) {
            kind = nextKind;
            invalidate();
        }
    }

    void setColor(int nextColor) {
        if (color != nextColor) {
            color = nextColor;
            invalidate();
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = resolveSize(getSuggestedMinimumWidth(), widthSpec);
        int h = resolveSize(getSuggestedMinimumHeight(), heightSpec);
        setMeasuredDimension(w, h);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float u = Math.min(w, h) / 24f;
        c.save();
        c.translate((w - 24f * u) * 0.5f, (h - 24f * u) * 0.5f);
        stroke.setColor(color);
        stroke.setStrokeWidth(1.85f * u);
        fill.setColor(color);
        path.reset();
        switch (kind) {
            case "star":
                path.moveTo(12 * u, 1 * u);
                path.cubicTo(12 * u, 8 * u, 8 * u, 12 * u, 1 * u, 12 * u);
                path.cubicTo(8 * u, 12 * u, 12 * u, 16 * u, 12 * u, 23 * u);
                path.cubicTo(12 * u, 16 * u, 16 * u, 12 * u, 23 * u, 12 * u);
                path.cubicTo(16 * u, 12 * u, 12 * u, 8 * u, 12 * u, 1 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case "play":
                path.moveTo(8 * u, 5 * u);
                path.lineTo(19 * u, 12 * u);
                path.lineTo(8 * u, 19 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case "pause":
                stroke.setStrokeWidth(3.4f * u);
                c.drawLine(8.5f * u, 5.5f * u, 8.5f * u, 18.5f * u, stroke);
                c.drawLine(15.5f * u, 5.5f * u, 15.5f * u, 18.5f * u, stroke);
                break;
            case "previous":
                c.drawLine(6 * u, 5 * u, 6 * u, 19 * u, stroke);
                path.moveTo(18 * u, 5 * u);
                path.lineTo(8 * u, 12 * u);
                path.lineTo(18 * u, 19 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case "next":
                c.drawLine(18 * u, 5 * u, 18 * u, 19 * u, stroke);
                path.moveTo(6 * u, 5 * u);
                path.lineTo(16 * u, 12 * u);
                path.lineTo(6 * u, 19 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case "arrow":
                c.drawLine(4 * u, 12 * u, 19 * u, 12 * u, stroke);
                path.moveTo(14 * u, 7 * u);
                path.lineTo(19 * u, 12 * u);
                path.lineTo(14 * u, 17 * u);
                c.drawPath(path, stroke);
                break;
            case "close":
                c.drawLine(6 * u, 6 * u, 18 * u, 18 * u, stroke);
                c.drawLine(6 * u, 18 * u, 18 * u, 6 * u, stroke);
                break;
            case "settings":
                c.drawCircle(12 * u, 12 * u, 3.2f * u, stroke);
                c.drawCircle(12 * u, 12 * u, 7.6f * u, stroke);
                for (int deg = 0; deg < 360; deg += 45) {
                    double rad = Math.toRadians(deg);
                    float cx = (float) Math.cos(rad), sy = (float) Math.sin(rad);
                    c.drawLine((12 + cx * 7.6f) * u, (12 + sy * 7.6f) * u, (12 + cx * 9.8f) * u, (12 + sy * 9.8f) * u, stroke);
                }
                break;
            case "headphones":
                box.set(4 * u, 3 * u, 20 * u, 19 * u);
                c.drawArc(box, 180, 180, false, stroke);
                box.set(3 * u, 12 * u, 7 * u, 20 * u);
                c.drawRoundRect(box, 2 * u, 2 * u, stroke);
                box.set(17 * u, 12 * u, 21 * u, 20 * u);
                c.drawRoundRect(box, 2 * u, 2 * u, stroke);
                break;
            case "music":
                c.drawLine(9 * u, 18 * u, 9 * u, 5 * u, stroke);
                c.drawLine(9 * u, 5 * u, 20 * u, 3 * u, stroke);
                c.drawLine(20 * u, 3 * u, 20 * u, 16 * u, stroke);
                c.drawLine(9 * u, 9 * u, 20 * u, 7 * u, stroke);
                box.set(3 * u, 16 * u, 9 * u, 20 * u);
                c.drawOval(box, stroke);
                box.set(14 * u, 14 * u, 20 * u, 18 * u);
                c.drawOval(box, stroke);
                break;
            case "memory":
                box.set(3 * u, 5 * u, 21 * u, 18 * u);
                c.drawRoundRect(box, 2 * u, 2 * u, stroke);
                for (float x : new float[]{7f, 12f, 17f}) {
                    c.drawLine(x * u, 9 * u, x * u, 14 * u, stroke);
                    c.drawLine(x * u, 18 * u, x * u, 21 * u, stroke);
                }
                break;
            case "storage":
                box.set(3 * u, 4 * u, 21 * u, 20 * u);
                c.drawRoundRect(box, 3 * u, 3 * u, stroke);
                c.drawLine(3 * u, 14 * u, 21 * u, 14 * u, stroke);
                c.drawLine(16 * u, 17 * u, 18 * u, 17 * u, stroke);
                break;
            case "arrows":
                c.drawLine(12 * u, 3 * u, 12 * u, 21 * u, stroke);
                c.drawLine(3 * u, 12 * u, 21 * u, 12 * u, stroke);
                path.moveTo(9 * u, 6 * u); path.lineTo(12 * u, 3 * u); path.lineTo(15 * u, 6 * u);
                path.moveTo(9 * u, 18 * u); path.lineTo(12 * u, 21 * u); path.lineTo(15 * u, 18 * u);
                path.moveTo(6 * u, 9 * u); path.lineTo(3 * u, 12 * u); path.lineTo(6 * u, 15 * u);
                path.moveTo(18 * u, 9 * u); path.lineTo(21 * u, 12 * u); path.lineTo(18 * u, 15 * u);
                c.drawPath(path, stroke);
                break;
            case "sun":
                c.drawCircle(12 * u, 12 * u, 4.2f * u, stroke);
                for (int deg = 0; deg < 360; deg += 45) {
                    double rad = Math.toRadians(deg);
                    float cx = (float) Math.cos(rad), sy = (float) Math.sin(rad);
                    c.drawLine((12 + cx * 7.2f) * u, (12 + sy * 7.2f) * u, (12 + cx * 9.8f) * u, (12 + sy * 9.8f) * u, stroke);
                }
                break;
            case "moon":
                box.set(4 * u, 4 * u, 20 * u, 20 * u);
                c.drawArc(box, 35, 250, false, stroke);
                box.set(8 * u, 2 * u, 22 * u, 16 * u);
                c.drawArc(box, 80, 175, false, stroke);
                break;
            case "rain":
                drawCloudShape(c, u, 15f);
                c.drawLine(8 * u, 18 * u, 7 * u, 21 * u, stroke);
                c.drawLine(13 * u, 18 * u, 12 * u, 21 * u, stroke);
                c.drawLine(18 * u, 18 * u, 17 * u, 21 * u, stroke);
                break;
            case "storm":
                drawCloudShape(c, u, 15f);
                path.moveTo(13 * u, 13 * u);
                path.lineTo(10 * u, 18 * u);
                path.lineTo(14 * u, 18 * u);
                path.lineTo(11.5f * u, 22 * u);
                c.drawPath(path, stroke);
                break;
            case "cloud":
            case "moon-cloud":
            case "overcast":
                drawCloudShape(c, u, 18.5f);
                if (!"overcast".equals(kind)) {
                    c.drawLine(17 * u, 3.2f * u, 17 * u, 5.2f * u, stroke);
                    c.drawLine(20.8f * u, 5.2f * u, 19.4f * u, 6.4f * u, stroke);
                }
                break;
            case "grid":
            default:
                for (float y : new float[]{3f, 14f}) {
                    for (float x : new float[]{3f, 14f}) {
                        box.set(x * u, y * u, (x + 7f) * u, (y + 7f) * u);
                        c.drawRoundRect(box, 1.5f * u, 1.5f * u, stroke);
                    }
                }
                break;
        }
        c.restore();
    }

    private void drawCloudShape(Canvas c, float u, float baseY) {
        Path p = new Path();
        p.moveTo(6 * u, baseY * u);
        p.cubicTo(2.5f * u, baseY * u, 2.2f * u, (baseY - 6.5f) * u, 5.8f * u, (baseY - 7f) * u);
        p.cubicTo(6.8f * u, (baseY - 11.5f) * u, 14.5f * u, (baseY - 11.8f) * u, 16.2f * u, (baseY - 7.8f) * u);
        p.cubicTo(20.8f * u, (baseY - 7.8f) * u, 21.4f * u, baseY * u, 17.5f * u, baseY * u);
        p.close();
        c.drawPath(p, stroke);
    }
}
