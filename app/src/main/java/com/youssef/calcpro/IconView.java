package com.youssef.calcpro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Small line icons drawn in code so they take the theme colour. */
final class IconView extends View {

    static final int HISTORY = 0;
    static final int THEME = 1;
    static final int SETTINGS = 2;
    static final int CLOSE = 3;
    static final int GRAPH = 4;
    static final int CAMERA = 5;
    static final int EXPORT = 6;

    private int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float den;

    IconView(Context c) {
        super(c);
        den = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.7f * den);
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    void config(int kind, int color) {
        this.kind = kind;
        p.setColor(color);
        invalidate();
    }

    void setColor(int color) {
        p.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) * 0.5f - 5 * den;
        switch (kind) {
            case HISTORY: {
                canvas.drawCircle(cx, cy, r * 0.82f, p);
                canvas.drawLine(cx, cy, cx, cy - r * 0.5f, p);
                canvas.drawLine(cx, cy, cx + r * 0.42f, cy + r * 0.16f, p);
                break;
            }
            case THEME: {
                canvas.drawCircle(cx, cy, r * 0.80f, p);
                Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
                f.setStyle(Paint.Style.FILL);
                f.setColor(p.getColor());
                canvas.drawArc(cx - r * 0.80f, cy - r * 0.80f, cx + r * 0.80f, cy + r * 0.80f,
                        90, 180, true, f);
                break;
            }
            case SETTINGS: {
                float[] ys = {cy - r * 0.58f, cy, cy + r * 0.58f};
                float[] knob = {cx - r * 0.30f, cx + r * 0.34f, cx - r * 0.05f};
                for (int i = 0; i < 3; i++) {
                    canvas.drawLine(cx - r * 0.82f, ys[i], cx + r * 0.82f, ys[i], p);
                    Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
                    f.setStyle(Paint.Style.FILL);
                    f.setColor(p.getColor());
                    canvas.drawCircle(knob[i], ys[i], r * 0.21f, f);
                }
                break;
            }
            case GRAPH: {
                canvas.drawLine(cx - r * 0.85f, cy + r * 0.75f, cx + r * 0.85f, cy + r * 0.75f, p);
                canvas.drawLine(cx - r * 0.85f, cy + r * 0.75f, cx - r * 0.85f, cy - r * 0.85f, p);
                Path curve = new Path();
                curve.moveTo(cx - r * 0.70f, cy + r * 0.40f);
                curve.cubicTo(cx - r * 0.30f, cy - r * 0.95f, cx + r * 0.10f, cy + r * 0.10f,
                        cx + r * 0.75f, cy - r * 0.70f);
                canvas.drawPath(curve, p);
                break;
            }
            case CAMERA: {
                float bw = r * 1.7f;
                float bh = r * 1.25f;
                canvas.drawRoundRect(cx - bw / 2, cy - bh / 2 + r * 0.10f, cx + bw / 2,
                        cy + bh / 2 + r * 0.10f, r * 0.22f, r * 0.22f, p);
                canvas.drawCircle(cx, cy + r * 0.12f, r * 0.40f, p);
                canvas.drawLine(cx - r * 0.42f, cy - bh / 2 + r * 0.10f, cx - r * 0.20f,
                        cy - bh / 2 - r * 0.22f, p);
                canvas.drawLine(cx - r * 0.20f, cy - bh / 2 - r * 0.22f, cx + r * 0.20f,
                        cy - bh / 2 - r * 0.22f, p);
                canvas.drawLine(cx + r * 0.20f, cy - bh / 2 - r * 0.22f, cx + r * 0.42f,
                        cy - bh / 2 + r * 0.10f, p);
                break;
            }
            case EXPORT: {
                float w2 = r * 1.15f;
                float h2 = r * 1.45f;
                canvas.drawRect(cx - w2 / 2, cy - h2 / 2, cx + w2 / 2, cy + h2 / 2, p);
                canvas.drawLine(cx, cy - h2 * 0.10f, cx, cy + h2 * 0.55f, p);
                canvas.drawLine(cx - r * 0.34f, cy + h2 * 0.18f, cx, cy + h2 * 0.55f, p);
                canvas.drawLine(cx + r * 0.34f, cy + h2 * 0.18f, cx, cy + h2 * 0.55f, p);
                break;
            }
            case CLOSE: {
                float d = r * 0.62f;
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, p);
                canvas.drawLine(cx + d, cy - d, cx - d, cy + d, p);
                break;
            }
            default:
                break;
        }
    }
}
