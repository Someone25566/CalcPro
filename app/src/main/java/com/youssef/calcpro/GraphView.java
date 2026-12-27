package com.youssef.calcpro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The graph screen.
 *
 * Draws one or more y = f(x) curves over an adaptive grid, with pinch zoom, drag to pan and
 * a trace line that reads coordinates off every curve. A curve is never drawn straight
 * across an asymptote: the sampler breaks the line when the function is undefined or jumps
 * further than most of the visible height in one step.
 *
 * The plot sits inside an inset rectangle so axis labels have room, the trace readout gets
 * its own band underneath, and coordinate labels are dropped rather than drawn on top of
 * one another.
 */
final class GraphView extends View {

    static final class Curve {
        String expr;
        int color;
        GraphMath.Fn fn;
        String label;

        Curve(String expr, int color, String label, GraphMath.Fn fn) {
            this.expr = expr;
            this.color = color;
            this.label = label;
            this.fn = fn;
        }
    }

    private static final class Mark {
        double x;
        double y;
        String text;
        int color;
        boolean onAxis;
    }

    private final List<Curve> curves = new ArrayList<Curve>();
    private final List<Mark> marks = new ArrayList<Mark>();
    private final List<RectF> placed = new ArrayList<RectF>();

    private double xMin = -10;
    private double xMax = 10;
    private double yMin = -10;
    private double yMax = 10;

    private Theme theme;
    private boolean showRoots = true;
    private boolean showCrossings = true;

    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final RectF plot = new RectF();
    private final float den;

    private float lastX = -1;
    private float lastY = -1;
    private float downX;
    private float downY;
    private boolean moved;
    private boolean pinching;
    private float pinchStartDist;
    private double pinchXMin;
    private double pinchXMax;
    private double pinchYMin;
    private double pinchYMax;
    private float pinchCx;
    private float pinchCy;
    private float traceX = Float.NaN;
    private boolean dirtyMarks = true;

    GraphView(Context c) {
        super(c);
        den = getResources().getDisplayMetrics().density;
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(Math.max(1f, 0.7f * den));
        axis.setStyle(Paint.Style.STROKE);
        axis.setStrokeWidth(Math.max(1f, 1.1f * den));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.2f * den);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        box.setStyle(Paint.Style.FILL);
    }

    void setTheme(Theme t) {
        theme = t;
        invalidate();
    }

    void setCurves(List<Curve> list) {
        curves.clear();
        if (list != null) {
            curves.addAll(list);
        }
        dirtyMarks = true;
        invalidate();
    }

    void setShowRoots(boolean r) {
        showRoots = r;
        invalidate();
    }

    void setShowCrossings(boolean c) {
        showCrossings = c;
        invalidate();
    }

    void resetView() {
        xMin = -10;
        xMax = 10;
        yMin = -10;
        yMax = 10;
        traceX = Float.NaN;
        fitY();
        dirtyMarks = true;
        invalidate();
    }

    /** Fits the y-range to the curves over the visible x-range, keeping a minimum span. */
    void fitY() {
        if (curves.isEmpty()) {
            return;
        }
        GraphMath.Fn[] fns = new GraphMath.Fn[curves.size()];
        for (int i = 0; i < curves.size(); i++) {
            fns[i] = curves.get(i).fn;
        }
        double[] r = GraphMath.fitRange(fns, xMin, xMax, 240);
        if (r == null) {
            return;
        }
        yMin = r[0];
        yMax = r[1];
        dirtyMarks = true;
        invalidate();
    }

    // -------------------------------------------------------------- transform

    private void measurePlot() {
        float left = 34 * den;
        float top = 8 * den;
        float right = getWidth() - 6 * den;
        float bottom = getHeight() - 34 * den;
        if (right < left + 10) {
            right = left + 10;
        }
        if (bottom < top + 10) {
            bottom = top + 10;
        }
        plot.set(left, top, right, bottom);
    }

    private float sx(double x) {
        return (float) (plot.left + (x - xMin) / (xMax - xMin) * plot.width());
    }

    private float sy(double y) {
        return (float) (plot.bottom - (y - yMin) / (yMax - yMin) * plot.height());
    }

    private double wx(float px) {
        return xMin + ((px - plot.left) / Math.max(1f, plot.width())) * (xMax - xMin);
    }

    private double wy(float py) {
        return yMin + ((plot.bottom - py) / Math.max(1f, plot.height())) * (yMax - yMin);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (theme == null) {
            return;
        }
        c.drawColor(theme.sheetBg);
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        measurePlot();
        float w = getWidth();
        float h = getHeight();

        int save = c.save();
        c.clipRect(plot);

        // grid
        double stepX = GraphMath.niceStep(xMax - xMin, 6);
        double stepY = GraphMath.niceStep(yMax - yMin, 6);
        grid.setColor(Theme.alpha(theme.display, 22));
        double gx = Math.ceil(xMin / stepX) * stepX;
        for (int i = 0; i < 200 && gx <= xMax; i++) {
            float px = sx(gx);
            c.drawLine(px, plot.top, px, plot.bottom, grid);
            gx += stepX;
        }
        double gy = Math.ceil(yMin / stepY) * stepY;
        for (int i = 0; i < 200 && gy <= yMax; i++) {
            float py = sy(gy);
            c.drawLine(plot.left, py, plot.right, py, grid);
            gy += stepY;
        }

        // axes
        axis.setColor(Theme.alpha(theme.display, 90));
        if (yMin < 0 && yMax > 0) {
            c.drawLine(plot.left, sy(0), plot.right, sy(0), axis);
        }
        if (xMin < 0 && xMax > 0) {
            c.drawLine(sx(0), plot.top, sx(0), plot.bottom, axis);
        }

        // curves
        double ySpan = yMax - yMin;
        for (int k = 0; k < curves.size(); k++) {
            Curve cv = curves.get(k);
            line.setColor(cv.color);
            path.reset();
            boolean pen = false;
            double prevY = Double.NaN;
            float stepPx = 2.5f * den;
            for (float px = plot.left; px <= plot.right; px += stepPx) {
                double x = wx(px);
                double y = cv.fn.at(x);
                if (!GraphMath.defined(y) || y < yMin - ySpan * 4 || y > yMax + ySpan * 4) {
                    pen = false;
                    prevY = Double.NaN;
                    continue;
                }
                float py = sy(y);
                if (!pen) {
                    path.moveTo(px, py);
                    pen = true;
                } else if (GraphMath.breaks(prevY, y, ySpan)) {
                    path.moveTo(px, py);
                } else {
                    path.lineTo(px, py);
                }
                prevY = y;
            }
            c.drawPath(path, line);
        }

        // coordinate marks: dots first, then labels on top of everything
        if (dirtyMarks) {
            recomputeMarks();
        }
        placed.clear();
        List<Mark> visible = new ArrayList<Mark>();
        List<RectF> dots = new ArrayList<RectF>();
        text.setTextSize(10 * den);
        for (int i = 0; i < marks.size(); i++) {
            Mark m = marks.get(i);
            if (m.onAxis && !showRoots) {
                continue;
            }
            if (!m.onAxis && !showCrossings) {
                continue;
            }
            float px = sx(m.x);
            float py = m.onAxis ? sy(0) : sy(m.y);
            if (px < plot.left - 8 * den || px > plot.right + 8 * den) {
                continue;
            }
            if (py < plot.top - 8 * den || py > plot.bottom + 8 * den) {
                continue;
            }
            visible.add(m);
            dots.add(new RectF(px - 6 * den, py - 6 * den, px + 6 * den, py + 6 * den));
            box.setColor(Theme.alpha(theme.sheetBg, 225));
            c.drawCircle(px, py, 4.6f * den, box);
            line.setColor(m.color);
            line.setStrokeWidth(1.6f * den);
            c.drawCircle(px, py, 3.8f * den, line);
            line.setStrokeWidth(2.2f * den);
        }
        for (int i = 0; i < visible.size(); i++) {
            Mark m = visible.get(i);
            float px = sx(m.x);
            float py = m.onAxis ? sy(0) : sy(m.y);
            float tw = text.measureText(m.text);
            float ty = m.onAxis ? py + 17 * den : py - 11 * den;
            rect.set(px - tw / 2 - 4 * den, ty - 22 * den, px + tw / 2 + 4 * den, ty + 12 * den);
            if (!fits(rect)) {
                continue;
            }
            boolean hitsOtherDot = false;
            for (int j = 0; j < dots.size(); j++) {
                if (j != i && RectF.intersects(dots.get(j), rect)) {
                    hitsOtherDot = true;
                    break;
                }
            }
            if (hitsOtherDot) {
                continue;
            }
            placed.add(new RectF(rect));
            box.setColor(Theme.alpha(theme.sheetBg, 225));
            c.drawRect(rect, box);
            text.setColor(Theme.alpha(theme.display, 215));
            text.setTextAlign(Paint.Align.CENTER);
            c.drawText(m.text, px, ty, text);
            text.setTextAlign(Paint.Align.LEFT);
        }

        // trace line
        if (!Float.isNaN(traceX)) {
            line.setColor(Theme.alpha(theme.display, 110));
            line.setStrokeWidth(1 * den);
            c.drawLine(traceX, plot.top, traceX, plot.bottom, line);
            line.setStrokeWidth(2.2f * den);
            double x = wx(traceX);
            for (int k = 0; k < curves.size(); k++) {
                double y = curves.get(k).fn.at(x);
                if (!GraphMath.defined(y)) {
                    continue;
                }
                float py = sy(y);
                if (py > plot.top - 6 * den && py < plot.bottom + 6 * den) {
                    box.setColor(curves.get(k).color);
                    c.drawCircle(traceX, py, 3.6f * den, box);
                }
            }
        }
        c.restoreToCount(save);

        // tick labels, inside the plot so nothing is cut off
        text.setTextSize(9.5f * den);
        text.setColor(Theme.alpha(theme.display, 120));
        text.setTextAlign(Paint.Align.CENTER);
        gx = Math.ceil(xMin / stepX) * stepX;
        for (int i = 0; i < 200 && gx <= xMax; i++) {
            float px = sx(gx);
            if (Math.abs(gx) > stepX * 0.01 && px > plot.left + 10 * den && px < plot.right - 10 * den) {
                c.drawText(fmtTick(gx), px, plot.bottom - 4 * den, text);
            }
            gx += stepX;
        }
        text.setTextAlign(Paint.Align.RIGHT);
        gy = Math.ceil(yMin / stepY) * stepY;
        for (int i = 0; i < 200 && gy <= yMax; i++) {
            float py = sy(gy);
            if (Math.abs(gy) > stepY * 0.01 && py > plot.top + 8 * den && py < plot.bottom - 6 * den) {
                c.drawText(fmtTick(gy), plot.left - 4 * den, py - 3 * den, text);
            }
            gy += stepY;
        }
        text.setTextAlign(Paint.Align.LEFT);

        // legend, inside the top left of the plot
        float ly = plot.top + 4 * den;
        for (int k = 0; k < curves.size(); k++) {
            Curve cv = curves.get(k);
            box.setColor(cv.color);
            c.drawRect(plot.left + 6 * den, ly + 3 * den, plot.left + 18 * den, ly + 6 * den, box);
            text.setColor(Theme.alpha(theme.display, 200));
            text.setTextSize(11 * den);
            c.drawText(cv.label, plot.left + 23 * den, ly + 9 * den, text);
            ly += 15 * den;
        }

        // trace readout, in its own band under the plot
        if (!Float.isNaN(traceX)) {
            double x = wx(traceX);
            StringBuilder sb = new StringBuilder();
            sb.append("x = ").append(Fmt.dec(x, 6));
            for (int k = 0; k < curves.size(); k++) {
                double y = curves.get(k).fn.at(x);
                if (!GraphMath.defined(y)) {
                    continue;
                }
                sb.append("   y").append(k + 1).append(" = ").append(Fmt.dec(y, 6));
            }
            text.setTextSize(11 * den);
            text.setColor(theme.display);
            String s = sb.toString();
            float tw = text.measureText(s);
            if (tw > w - 16 * den) {
                text.setTextSize(9.5f * den);
                tw = text.measureText(s);
            }
            rect.set(8 * den, h - 30 * den, w - 8 * den, h - 6 * den);
            box.setColor(Theme.alpha(theme.display, 14));
            c.drawRoundRect(rect, 10 * den, 10 * den, box);
            c.drawText(s, 14 * den, h - 13 * den, text);
        }
    }

    private boolean fits(RectF r) {
        for (int i = 0; i < placed.size(); i++) {
            if (RectF.intersects(placed.get(i), r)) {
                return false;
            }
        }
        return true;
    }

    private static String fmtTick(double v) {
        if (Math.abs(v) < 1e-9) {
            return "0";
        }
        if (Math.abs(v) >= 1e5 || Math.abs(v) < 1e-3) {
            return Fmt.sci(v, 3);
        }
        return Fmt.dec(v, 6);
    }

    private void recomputeMarks() {
        dirtyMarks = false;
        marks.clear();
        int steps = 900;
        for (int k = 0; k < curves.size(); k++) {
            Curve cv = curves.get(k);
            double[] r = GraphMath.roots(cv.fn, xMin, xMax, steps);
            for (int i = 0; i < r.length && marks.size() < 60; i++) {
                Mark m = new Mark();
                m.x = r[i];
                m.y = 0;
                m.text = fmtTick(r[i]);
                m.color = cv.color;
                m.onAxis = true;
                marks.add(m);
            }
        }
        for (int a = 0; a < curves.size(); a++) {
            for (int b = a + 1; b < curves.size(); b++) {
                double[] xs = GraphMath.intersections(curves.get(a).fn, curves.get(b).fn, xMin, xMax, steps);
                for (int i = 0; i < xs.length && marks.size() < 60; i++) {
                    double y = curves.get(a).fn.at(xs[i]);
                    if (!GraphMath.defined(y)) {
                        continue;
                    }
                    Mark m = new Mark();
                    m.x = xs[i];
                    m.y = y;
                    m.text = fmtTick(xs[i]);
                    m.color = theme.accent;
                    m.onAxis = false;
                    marks.add(m);
                }
            }
        }
        // left to right, so the label that survives is the leftmost of a cluster
        Collections.sort(marks, new Comparator<Mark>() {
            @Override
            public int compare(Mark a, Mark b) {
                return Double.compare(a.x, b.x);
            }
        });
    }

    // ------------------------------------------------------------------ touch

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                measurePlot();
                downX = e.getX();
                downY = e.getY();
                lastX = downX;
                lastY = downY;
                moved = false;
                pinching = false;
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() >= 2) {
                    pinching = true;
                    pinchStartDist = dist(e);
                    pinchXMin = xMin;
                    pinchXMax = xMax;
                    pinchYMin = yMin;
                    pinchYMax = yMax;
                    pinchCx = (e.getX(0) + e.getX(1)) / 2f;
                    pinchCy = (e.getY(0) + e.getY(1)) / 2f;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pinching && e.getPointerCount() >= 2) {
                    float d = dist(e);
                    if (pinchStartDist > 10) {
                        double scale = pinchStartDist / Math.max(10f, d);
                        double cx = pinchXMin + ((pinchCx - plot.left) / Math.max(1f, plot.width())) * (pinchXMax - pinchXMin);
                        double cy = pinchYMax - ((pinchCy - plot.top) / Math.max(1f, plot.height())) * (pinchYMax - pinchYMin);
                        double hx = (pinchXMax - pinchXMin) / 2 * scale;
                        double hy = (pinchYMax - pinchYMin) / 2 * scale;
                        if (hx > 1e-6 && hx < 1e7 && hy > 1e-6 && hy < 1e7) {
                            xMin = cx - hx;
                            xMax = cx + hx;
                            yMin = cy - hy;
                            yMax = cy + hy;
                            dirtyMarks = true;
                            invalidate();
                        }
                    }
                    return true;
                }
                if (!pinching) {
                    float dx = e.getX() - lastX;
                    float dy = e.getY() - lastY;
                    if (Math.abs(e.getX() - downX) > 6 * den || Math.abs(e.getY() - downY) > 6 * den) {
                        moved = true;
                    }
                    double wxStep = (xMax - xMin) * dx / Math.max(1f, plot.width());
                    double wyStep = (yMax - yMin) * dy / Math.max(1f, plot.height());
                    xMin -= wxStep;
                    xMax -= wxStep;
                    yMin += wyStep;
                    yMax += wyStep;
                    lastX = e.getX();
                    lastY = e.getY();
                    dirtyMarks = true;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                pinching = false;
                lastX = e.getX(0);
                lastY = e.getY(0);
                return true;
            case MotionEvent.ACTION_UP:
                if (!moved) {
                    if (Float.isNaN(traceX) || Math.abs(e.getX() - traceX) > 12 * den) {
                        traceX = Math.max(plot.left, Math.min(plot.right, e.getX()));
                    } else {
                        traceX = Float.NaN;
                    }
                }
                dirtyMarks = true;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private static float dist(MotionEvent e) {
        float dx = e.getX(0) - e.getX(1);
        float dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
