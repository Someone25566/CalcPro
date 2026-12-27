package com.youssef.calcpro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;

/**
 * The graph, drawn as one printed figure.
 *
 * There is no plot to drag, pinch or trace. The app draws a single picture of the equation
 * that was written: a window chosen to show what the equation is about (its roots, its
 * turning point, where the two sides meet), axes carrying real numbers, the curve itself, and
 * a label on every point the picture is meant to answer. The result is a bitmap, so the same
 * drawing serves the card on the screen and the exported page.
 */
final class PlotFigure {

    private static final int PAPER = 0xFFFFFFFF;
    private static final int INK = 0xFF16181D;
    private static final int MUTED = 0xFF6B7280;
    private static final int GRID = 0xFFE9EAEE;
    private static final int RULE = 0xFFE2E4E9;
    private static final int AXIS = 0xFF8A929C;
    private static final int CURVE = 0xFF1D4ED8;
    private static final int SECOND = 0xFFB45309;

    private static final char MINUS = '\u2212';

    private static final class Series {
        String expr;
        GraphMath.Fn fn;
        int color;

        Series(String e, GraphMath.Fn f, int color) {
            this.expr = e;
            this.fn = f;
            this.color = color;
        }
    }

    private static final class Point {
        double x;
        double y;
        String text;
        String kind;
        boolean onAxis;
        int color;

        Point(double x, double y, String text, String kind, boolean onAxis, int color) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.kind = kind;
            this.onAxis = onAxis;
            this.color = color;
        }
    }

    private PlotFigure() {
    }

    // ------------------------------------------------------------------ input

    /**
     * The sides of the expression the picture is drawn from: one side for "y = f(x)" or a
     * bare expression, two when both sides carry the variable, as in "x^2 - 2 = x".
     */
    private static String[] sides(String expression) {
        if (expression == null) {
            return null;
        }
        String e = expression.trim();
        if (e.length() == 0) {
            return null;
        }
        int eq = e.indexOf('=');
        if (eq < 0) {
            return new String[]{e};
        }
        String left = e.substring(0, eq).trim();
        String right = e.substring(eq + 1).trim();
        if (left.length() == 0 || right.length() == 0) {
            return null;
        }
        if (nameish(left)) {
            return new String[]{right};
        }
        String lv = Goal.unknownOf(left);
        if (nameish(right) && !right.equals(lv)) {
            return new String[]{left};
        }
        if (!hasLetter(right)) {
            return new String[]{left};
        }
        if (!hasLetter(left)) {
            return new String[]{right};
        }
        return new String[]{left, right};
    }

    /** A label rather than a formula: "y", "f(x)", "g". */
    private static boolean nameish(String s) {
        if (s.length() == 0 || s.length() > 4) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (!Character.isLetter(ch) && ch != '(' && ch != ')') {
                return false;
            }
        }
        return true;
    }

    private static boolean hasLetter(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isLetter(s.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /** True when the function has real values somewhere in the window we would draw. */
    private static boolean samples(GraphMath.Fn fn) {
        for (int i = 0; i <= 40; i++) {
            double x = -10 + 20.0 * i / 40;
            if (GraphMath.defined(fn.at(x))) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when the equation belongs to the plane rather than to a function of x: y turns up
     * inside a formula instead of standing alone on one side. "y = x sin x" is still a function;
     * "x^2 + (5y/4 - sqrt(x))^2 = 1" is a curve, and nothing is solved to draw it.
     */
    static boolean implicit(String expression) {
        if (expression == null) {
            return false;
        }
        int eq = expression.indexOf('=');
        if (eq < 0) {
            return false;
        }
        String left = expression.substring(0, eq).trim();
        String right = expression.substring(eq + 1).trim();
        if (left.length() == 0 || right.length() == 0) {
            return false;
        }
        if (left.equals("y") || right.equals("y")) {
            return false;
        }
        return varIn(left, 'y') || varIn(right, 'y');
    }

    /** A lone letter used as a variable, not part of a longer name such as "sqrt". */
    private static boolean varIn(String s, char v) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) != v) {
                continue;
            }
            boolean before = i == 0 || !Character.isLetter(s.charAt(i - 1));
            boolean after = i == s.length() - 1 || !Character.isLetter(s.charAt(i + 1));
            if (before && after) {
                return true;
            }
        }
        return false;
    }

    /**
     * How wide the curve is compared with how tall it is, so the card can take its shape.
     * Zero when this expression is not an implicit curve or nothing was found in it.
     */
    static double implicitAspect(String expression, boolean deg, Val ans) {
        if (!implicit(expression)) {
            return 0;
        }
        int eq = expression.indexOf('=');
        String left = expression.substring(0, eq).trim();
        String right = expression.substring(eq + 1).trim();
        GraphMath.Fn2 f = GraphMath.implicit("(" + left + ")-(" + right + ")", deg, ans);
        Implicit.Curve cur = Implicit.window(f, deg);
        if (!cur.found) {
            return 0;
        }
        double sx = cur.xs[1] - cur.xs[0];
        double sy = cur.ys[1] - cur.ys[0];
        if (!(sx > 0) || !(sy > 0)) {
            return 0;
        }
        return sx / sy;
    }

    /**
     * The same figure for an equation in both variables: the zero set of the left side minus the
     * right, drawn by marching squares over a window fitted to the curve. No point is labelled
     * here: a name on a curve that has not been found by solving would be a guess.
     */
    /**
     * The width a card needs for a curve of this shape at this height: the picture the curve
     * fills, plus the small margin the card keeps around it.
     */
    static int implicitWidth(Context c, int h, double aspect) {
        float d = c.getResources().getDisplayMetrics().density;
        float top = 20 * d;
        float plotH = h - top - 14 * d;
        float plotW = (float) Math.max(60 * d, plotH * aspect);
        return (int) (plotW + 24 * d);
    }

    private static Bitmap renderImplicit(Context c, String expression, boolean deg, Val ans,
                                         int w, int h, float boost) {
        int eq = expression.indexOf('=');
        String left = expression.substring(0, eq).trim();
        String right = expression.substring(eq + 1).trim();

        float d = c.getResources().getDisplayMetrics().density;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(PAPER);

        // a narrow card is a card even when it is tall: the equation is already set above it
        boolean compact = h < 620 || w < 900;
        float margin = compact ? 12 * d : 16 * d;
        // on the card the numbers are left off the axes, so the strip that would hold them is
        // not reserved: the picture sits in a small margin instead of a wide white page
        float gutter = compact ? 0 : 38 * d;

        // on the card the equation is already set above the picture in the display: repeating it
        // here would cost the height the curve needs, so the card gives the whole height to the plot
        float headerBottom = margin;
        if (!compact) {
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setTypeface(PdfExport.maths(c));
            mp.setColor(INK);
            String title = expression.trim().replace('-', MINUS);
            float tsize = 16 * d;
            MathText.Layout lay = MathText.layout(title, mp, tsize);
            float room = w - 2 * margin;
            if (lay.w > room && lay.w > 0) {
                tsize = Math.max(9 * d, tsize * room / lay.w);
                lay = MathText.layout(title, mp, tsize);
            }
            float tbase = margin + lay.asc;
            lay.draw(cv, margin + lay.w, tbase, mp);
            headerBottom = tbase + lay.desc + 9 * d;
            Paint rule = new Paint(Paint.ANTI_ALIAS_FLAG);
            rule.setColor(RULE);
            rule.setStrokeWidth(Math.max(1f, 1f * d));
            cv.drawLine(margin, headerBottom, w - margin, headerBottom, rule);
        }

        GraphMath.Fn2 f = GraphMath.implicit("(" + left + ")-(" + right + ")", deg, ans);
        Implicit.Curve cur = Implicit.window(f, deg);
        // an empty window means one of two different things, and they are not the same to the
        // person reading it: an expression that cannot be worked out at all, or a sound
        // expression whose curve simply never crosses. The second keeps the neutral line; the
        // first says why in the app's own error voice instead of pretending the curve is absent.
        String cannot = null;
        if (!cur.found) {
            boolean defined = Implicit.definedSomewhere(f, -3, 3, -3, 3)
                    || Implicit.definedSomewhere(f, cur.xs[0], cur.xs[1], cur.ys[0], cur.ys[1]);
            if (!defined) {
                cannot = f.error() == null ? "This expression cannot be worked out" : f.error();
                // the search for a curve that does not exist has run far out; the panel is drawn
                // in an ordinary window so it looks like the empty picture it is
                cur.xs = new double[]{-3, 3};
                cur.ys = new double[]{-3, 3};
            }
        }
        double[] xs = cur.xs;
        double[] ys = cur.ys;

        // the picture takes the shape of the curve's own box: one unit across is one unit up,
        // so a circle is drawn as a circle, and a tall curve gets a tall picture inside the card
        float top = headerBottom + (compact ? 8 : 14) * d;
        float availW = w - 2 * margin - gutter;
        float availH = h - top - (compact ? 14 : 24) * d;
        double spanX = Math.max(1e-9, xs[1] - xs[0]);
        double spanY = Math.max(1e-9, ys[1] - ys[0]);
        float plotW = availW;
        float plotH = (float) (plotW * spanY / spanX);
        if (plotH > availH) {
            plotH = availH;
            plotW = (float) (plotH * spanX / spanY);
        }
        float plotLeft = margin + (compact ? 0 : 30 * d) + Math.max(0f, (availW - plotW) / 2f);
        RectF plot = new RectF(plotLeft, top, plotLeft + plotW, top + plotH);
        if (plot.width() < 24 * d || plot.height() < 24 * d) {
            return null;
        }

        int nx = (int) Math.max(90, Math.min(320, plot.width() / (3.6f * d)));
        int ny = (int) Math.max(70, Math.min(280, plot.height() / (3.6f * d)));
        if (cur.found) {
            Implicit.march(f, xs[0], xs[1], ys[0], ys[1], nx, ny, cur);
        }

        int wantX = (int) Math.max(3, Math.min(7, plot.width() / (120 * d) + 2));
        int wantY = (int) Math.max(3, Math.min(7, plot.height() / (55 * d) + 2));
        double stepX = GraphMath.niceStep(xs[1] - xs[0], wantX);
        double stepY = GraphMath.niceStep(ys[1] - ys[0], wantY);

        Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(Math.max(1f, 0.8f * d));
        grid.setColor(GRID);
        Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
        axis.setStyle(Paint.Style.STROKE);
        axis.setStrokeWidth(Math.max(1f, 1.1f * d));
        axis.setColor(AXIS);

        int clip = cv.save();
        cv.clipRect(plot);
        for (double gx = Math.ceil(xs[0] / stepX) * stepX; gx <= xs[1] + 1e-9; gx += stepX) {
            float px = sx(gx, plot, xs);
            cv.drawLine(px, plot.top, px, plot.bottom, grid);
        }
        for (double gy = Math.ceil(ys[0] / stepY) * stepY; gy <= ys[1] + 1e-9; gy += stepY) {
            float py = sy(gy, plot, ys);
            cv.drawLine(plot.left, py, plot.right, py, grid);
        }
        boolean hasX = ys[0] < 0 && ys[1] > 0;
        boolean hasY = xs[0] < 0 && xs[1] > 0;
        if (hasX) {
            cv.drawLine(plot.left, sy(0, plot, ys), plot.right, sy(0, plot, ys), axis);
        }
        if (hasY) {
            cv.drawLine(sx(0, plot, xs), plot.top, sx(0, plot, xs), plot.bottom, axis);
        }

        if (cur.found) {
            Paint curve = new Paint(Paint.ANTI_ALIAS_FLAG);
            curve.setStyle(Paint.Style.STROKE);
            curve.setStrokeWidth(1.8f * d);
            curve.setStrokeJoin(Paint.Join.ROUND);
            curve.setStrokeCap(Paint.Cap.ROUND);
            curve.setColor(CURVE);
            Path path = new Path();
            for (int i = 0; i < cur.n; i++) {
                path.moveTo(sx(cur.x1(i), plot, xs), sy(cur.y1(i), plot, ys));
                path.lineTo(sx(cur.x2(i), plot, xs), sy(cur.y2(i), plot, ys));
            }
            cv.drawPath(path, curve);
        }
        cv.restoreToCount(clip);

        if (!cur.found) {
            // one neutral line, in the picture rather than over it, when nothing crosses
            Paint none = new Paint(Paint.ANTI_ALIAS_FLAG);
            none.setTypeface(PdfExport.latin(c));
            none.setTextSize(10.5f * d * boost);
            none.setColor(MUTED);
            none.setTextAlign(Paint.Align.CENTER);
            float mx = (plot.left + plot.right) / 2;
            float my = (plot.top + plot.bottom) / 2;
            String line = cannot != null ? cannot : "No curve crosses this window.";
            // the line sits over the axes: it gets its own clear panel, so no gridline or axis
            // runs through the gaps between the words
            float tw = none.measureText(line);
            float room = plot.width() - 16 * d;
            if (tw > room && tw > 0) {
                // a long sentence still has to sit inside the card
                none.setTextSize(Math.max(7 * d, none.getTextSize() * room / tw));
                tw = none.measureText(line);
            }
            float pad = 10 * d;
            RectF box = new RectF(mx - tw / 2 - pad, my - 12 * d - pad * 0.5f,
                    mx + tw / 2 + pad, my + 4 * d + pad * 0.5f);
            Paint panel = new Paint(Paint.ANTI_ALIAS_FLAG);
            panel.setColor(PAPER);
            cv.drawRoundRect(box, 8 * d, 8 * d, panel);
            Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(Math.max(1f, 0.9f * d));
            edge.setColor(RULE);
            cv.drawRoundRect(box, 8 * d, 8 * d, edge);
            cv.drawText(line, mx, my, none);
        }

        Paint xname = new Paint(Paint.ANTI_ALIAS_FLAG);
        xname.setTypeface(PdfExport.maths(c));
        xname.setTextSize(11 * d * boost);
        xname.setColor(MUTED);
        if (!compact) {
            MathText.Layout vx = MathText.layout("x", xname, 11 * d * boost);
            vx.draw(cv, plot.right, h - 6 * d, xname);
        }
        return bm;
    }

    // ----------------------------------------------------------------- render

    /**
     * The figure for this expression, or null when the expression is not something to plot
     * (no variable, two different variables, or nothing defined).
     */
    static Bitmap render(Context c, String expression, boolean deg, Val ans, int w, int h) {
        return render(c, expression, deg, ans, w, h, 1f);
    }

    /**
     * The same figure with its type sized for where it will be printed. A picture rendered large
     * and then scaled down to the page carries its labels down with it, which is how a label that
     * is readable on the card becomes unreadable on the page.
     */
    static Bitmap render(Context c, String expression, boolean deg, Val ans, int w, int h,
                         float boost) {
        if (c == null || w < 60 || h < 60) {
            return null;
        }
        if (implicit(expression)) {
            return renderImplicit(c, expression, deg, ans, w, h, boost);
        }
        String[] parts = sides(expression);
        if (parts == null) {
            return null;
        }
        String var = Goal.unknownOf(parts[0]);
        if (var.length() == 0 && parts.length > 1) {
            var = Goal.unknownOf(parts[1]);
        }
        if (var.length() == 0) {
            return null;
        }
        List<Series> list = new ArrayList<Series>();
        for (int i = 0; i < parts.length; i++) {
            String other = Goal.unknownOf(parts[i]);
            if (other.length() > 0 && !other.equals(var)) {
                return null;
            }
            GraphMath.Fn fn = GraphMath.fromExpression(parts[i], deg, ans);
            if (!samples(fn)) {
                return null;
            }
            list.add(new Series(parts[i], fn, i == 0 ? CURVE : SECOND));
        }

        double[] xs = pickX(list, deg);
        GraphMath.Fn[] fns = new GraphMath.Fn[list.size()];
        for (int i = 0; i < list.size(); i++) {
            fns[i] = list.get(i).fn;
        }
        double[] ys = GraphMath.fitRange(fns, xs[0], xs[1], 480);
        if (ys == null) {
            return null;
        }
        ys = aroundZero(ys);

        float d = c.getResources().getDisplayMetrics().density;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(PAPER);

        boolean compact = h < 620;
        float margin = compact ? 12 * d : 16 * d;
        Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        ink.setColor(INK);

        // the equation itself, set in the maths face
        Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
        mp.setTypeface(PdfExport.maths(c));
        mp.setColor(INK);
        String title = expression.trim().replace('-', MINUS);
        float tsize = compact ? 13 * d : 16 * d;
        MathText.Layout lay = MathText.layout(title, mp, tsize);
        float room = w - 2 * margin;
        if (lay.w > room && lay.w > 0) {
            tsize = Math.max(9 * d, tsize * room / lay.w);
            lay = MathText.layout(title, mp, tsize);
        }
        float tbase = margin + lay.asc;
        lay.draw(cv, margin + lay.w, tbase, mp);
        float headerBottom = tbase + lay.desc + 9 * d;
        Paint rule = new Paint(Paint.ANTI_ALIAS_FLAG);
        rule.setColor(RULE);
        rule.setStrokeWidth(Math.max(1f, 1f * d));
        cv.drawLine(margin, headerBottom, w - margin, headerBottom, rule);

        RectF plot = new RectF(margin + 30 * d, headerBottom + (compact ? 8 : 14) * d,
                w - margin - 8 * d, h - (compact ? 20 : 30) * d);
        if (plot.width() < 40 * d || plot.height() < 40 * d) {
            return null;
        }

        // how many numbers the picture can carry: a small card gets fewer, not smaller ones
        int wantX = (int) Math.max(3, Math.min(7, plot.width() / (120 * d) + 2));
        int wantY = (int) Math.max(3, Math.min(7, plot.height() / (55 * d) + 2));
        double stepX = GraphMath.niceStep(xs[1] - xs[0], wantX);
        double stepY = GraphMath.niceStep(ys[1] - ys[0], wantY);
        // the ticks are worth rounding the window out to only while that barely widens it:
        // a coarse step on a narrow window used to double the range, which shrank the curve
        // into the middle and dragged a neighbouring period in at the edges
        snapAxis(xs, stepX);
        snapAxis(ys, stepY);
        if (!(xs[1] > xs[0]) || !(ys[1] > ys[0])) {
            return null;
        }

        Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(Math.max(1f, 0.8f * d));
        grid.setColor(GRID);
        Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
        axis.setStyle(Paint.Style.STROKE);
        axis.setStrokeWidth(Math.max(1f, 1.1f * d));
        axis.setColor(AXIS);
        Paint curve = new Paint(Paint.ANTI_ALIAS_FLAG);
        curve.setStyle(Paint.Style.STROKE);
        curve.setStrokeWidth(1.8f * d);
        curve.setStrokeJoin(Paint.Join.ROUND);
        curve.setStrokeCap(Paint.Cap.ROUND);

        // grid
        for (double gx = Math.ceil(xs[0] / stepX) * stepX; gx <= xs[1] + 1e-9; gx += stepX) {
            float px = sx(gx, plot, xs);
            cv.drawLine(px, plot.top, px, plot.bottom, grid);
        }
        for (double gy = Math.ceil(ys[0] / stepY) * stepY; gy <= ys[1] + 1e-9; gy += stepY) {
            float py = sy(gy, plot, ys);
            cv.drawLine(plot.left, py, plot.right, py, grid);
        }

        // axes, drawn only where the origin is actually in the picture
        boolean hasX = ys[0] < 0 && ys[1] > 0;
        boolean hasY = xs[0] < 0 && xs[1] > 0;
        if (hasX) {
            cv.drawLine(plot.left, sy(0, plot, ys), plot.right, sy(0, plot, ys), axis);
        }
        if (hasY) {
            cv.drawLine(sx(0, plot, xs), plot.top, sx(0, plot, xs), plot.bottom, axis);
        }

        // curves, never drawn straight across a pole, and never outside the frame
        int clip = cv.save();
        cv.clipRect(plot);
        List<float[]> curveInk = new ArrayList<float[]>();
        Path path = new Path();
        double ySpan = ys[1] - ys[0];
        for (int k = 0; k < list.size(); k++) {
            Series s = list.get(k);
            curve.setColor(s.color);
            path.reset();
            boolean pen = false;
            double prev = Double.NaN;
            float stepPx = 1.5f * d;
            for (float px = plot.left; px <= plot.right; px += stepPx) {
                double x = wx(px, plot, xs);
                double y = s.fn.at(x);
                if (!GraphMath.defined(y) || y < ys[0] - ySpan * 4 || y > ys[1] + ySpan * 4) {
                    pen = false;
                    prev = Double.NaN;
                    continue;
                }
                float py = sy(y, plot, ys);
                if (px < plot.left || px > plot.right || py < plot.top || py > plot.bottom) {
                    pen = false;
                    prev = Double.NaN;
                    continue;
                }
                curveInk.add(new float[]{px, py});
                if (!pen) {
                    path.moveTo(px, py);
                    pen = true;
                } else if (GraphMath.breaks(prev, y, ySpan)) {
                    path.moveTo(px, py);
                } else {
                    path.lineTo(px, py);
                }
                prev = y;
            }
            cv.drawPath(path, curve);
        }
        cv.restoreToCount(clip);

        List<Point> points = features(list, xs, ys, var, compact);

        // the points the picture is meant to answer: a point is drawn only together with
        // its name, so the picture never shows a dot the reader cannot identify
        // the type follows the plot it sits in: a short card carries smaller names, not names
        // that crowd each other and push the points out
        float labelSize = Math.max(7.2f * d * boost,
                Math.min(10.4f * d * boost, plot.height() * 0.078f));
        float dotR = Math.max(2.6f * d, Math.min(4.0f * d, labelSize * 0.42f));
        Paint dotFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotFill.setStyle(Paint.Style.FILL);
        Paint dotEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotEdge.setStyle(Paint.Style.STROKE);
        dotEdge.setStrokeWidth(Math.max(1.2f * d, labelSize * 0.16f));
        Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        label.setTypeface(PdfExport.latin(c));
        label.setTextSize(labelSize);
        label.setTextAlign(Paint.Align.CENTER);

        List<Point> shown = new ArrayList<Point>();
        List<float[]> at = new ArrayList<float[]>();
        List<RectF> dots = new ArrayList<RectF>();
        for (int i = 0; i < points.size(); i++) {
            Point pt = points.get(i);
            float qx = sx(pt.x, plot, xs);
            float qy = pt.onAxis ? sy(0, plot, ys) : sy(pt.y, plot, ys);
            float edge = plot.width() * 0.06f;
            if (qx < plot.left - 6 * d || qx > plot.right + 6 * d) {
                continue;
            }
            if (qx < plot.left + edge || qx > plot.right - edge) {
                continue;
            }
            if (qy < plot.top - 6 * d || qy > plot.bottom + 6 * d) {
                continue;
            }
            shown.add(pt);
            at.add(new float[]{qx, qy});
            dots.add(new RectF(qx - dotR * 1.5f, qy - dotR * 1.5f,
                    qx + dotR * 1.5f, qy + dotR * 1.5f));
        }

        List<RectF> placed = new ArrayList<RectF>();
        RectF[] boxes = new RectF[shown.size()];
        float[] bases = new float[shown.size()];
        for (int i = 0; i < shown.size(); i++) {
            Point pt = shown.get(i);
            float px = at.get(i)[0];
            float py = at.get(i)[1];
            float tw = label.measureText(pt.text);
            // a label is worth placing only where it can be read: away from the curve, the
            // other labels and the dots. Above and below first, then the four corners.
            float gap = tw / 2 + labelSize * 0.75f;
            float near = labelSize * 1.55f;
            float far = labelSize * 2.7f;
            float[] dxs = {0, 0, 0, 0, gap, gap, -gap, -gap, 8 * d, -8 * d,
                    gap * 0.55f, -gap * 0.55f, 0, 0, 4 * d, -4 * d, 12 * d, -12 * d,
                    4 * d, -4 * d};
            float[] dys = {pt.onAxis ? near : -near, pt.onAxis ? -near : near, -far, far,
                    -near, near, -near, near, -near, -near, -near, -near,
                    -near * 1.6f, near * 1.6f, -near, -near, -near, -near, near, near};
            RectF box = null;
            float ty = 0;
            // the first pass keeps off the axes and the curve; the second gives up the curve
            // (the halo keeps the text readable) but never the axes, because an axis line
            // running through the gap in a label reads as a minus sign; the third lets the
            // box reach a little past the plot, for a point that sits against its top or
            // bottom edge and has nowhere else to put its name
            for (int pass = 0; pass < 3 && box == null; pass++) {
                boolean avoidAxis = true;
                boolean avoidCurve = pass == 0;
                float slack = pass < 2 ? 2 * d : -7 * d;
                for (int a = 0; a < dxs.length && box == null; a++) {
                    float cx = px + dxs[a];
                    float base = py + dys[a];
                    RectF probe = new RectF(cx - tw / 2 - labelSize * 0.22f,
                            base - labelSize * 1.12f,
                            cx + tw / 2 + labelSize * 0.22f, base + labelSize * 0.44f);
                    if (probe.left < plot.left + 2 * d || probe.right > plot.right - 2 * d
                            || probe.top < plot.top + slack || probe.bottom > plot.bottom - slack) {
                        continue;
                    }
                    // a name that falls outside the picture is not a name the reader can see,
                    // and its dot would be left behind without one
                    if (probe.left < 1 || probe.right > w - 1
                            || probe.top < 1 || probe.bottom > h - 1) {
                        continue;
                    }
                    boolean clash = avoidCurve && onCurve(curveInk, probe);
                    if (!clash && avoidAxis && hasX && !pt.onAxis) {
                        float ay = sy(0, plot, ys);
                        clash = probe.top < ay + 4 * d && probe.bottom > ay - 4 * d;
                    }
                    if (!clash && avoidAxis && hasY && Math.abs(pt.x) > 1e-9) {
                        float ax = sx(0, plot, xs);
                        clash = probe.left < ax + 4 * d && probe.right > ax - 4 * d;
                    }
                    for (int j = 0; j < placed.size() && !clash; j++) {
                        if (RectF.intersects(placed.get(j), probe)) {
                            clash = true;
                        }
                    }
                    for (int j = 0; j < dots.size() && !clash; j++) {
                        if (j != i && RectF.intersects(dots.get(j), probe)) {
                            clash = true;
                        }
                    }
                    if (!clash) {
                        box = probe;
                        ty = base;
                    }
                }
            }
            boxes[i] = box;
            bases[i] = ty;
            if (box != null) {
                placed.add(new RectF(box));
            }
        }

        for (int i = 0; i < shown.size(); i++) {
            if (boxes[i] == null) {
                continue;
            }
            Point pt = shown.get(i);
            float px = at.get(i)[0];
            float py = at.get(i)[1];
            dotFill.setColor(PAPER);
            cv.drawCircle(px, py, dotR, dotFill);
            dotEdge.setColor(pt.color);
            cv.drawCircle(px, py, dotR * 0.8f, dotEdge);
            // the text carries its own halo, so an axis line behind it stays visible
            label.setStyle(Paint.Style.STROKE);
            label.setStrokeWidth(labelSize * 0.34f);
            label.setColor(PAPER);
            cv.drawText(pt.text, (boxes[i].left + boxes[i].right) / 2, bases[i], label);
            label.setStyle(Paint.Style.FILL);
            label.setColor(INK);
            cv.drawText(pt.text, (boxes[i].left + boxes[i].right) / 2, bases[i], label);
        }

        // what the dots mean, and the window they sit in
        StringBuilder key = new StringBuilder();
        for (int i = 0; i < points.size(); i++) {
            String what = points.get(i).kind;
            if (key.indexOf(what) < 0) {
                if (key.length() > 0) {
                    key.append("    ");
                }
                key.append("\u2022 ").append(what);
            }
        }
        Paint foot = new Paint(Paint.ANTI_ALIAS_FLAG);
        foot.setTypeface(PdfExport.latin(c));
        foot.setTextSize(9 * d * boost);
        foot.setColor(MUTED);
        foot.setTextAlign(Paint.Align.LEFT);
        if (key.length() > 0 && !compact) {
            cv.drawText(key.toString(), margin, h - 9 * d, foot);
        }
        Paint xname = new Paint(Paint.ANTI_ALIAS_FLAG);
        xname.setTypeface(PdfExport.maths(c));
        xname.setTextSize(11 * d * boost);
        xname.setColor(MUTED);
        if (!compact) {
            MathText.Layout vx = MathText.layout(var, xname, 11 * d * boost);
            vx.draw(cv, plot.right, h - 6 * d, xname);
        }
        foot.setTextAlign(Paint.Align.LEFT);
        return bm;
    }

    // ------------------------------------------------------------- the window

    /**
     * The x-range worth drawing: the part of the plane the equation is about. The roots of the
     * curve (or where the two sides meet) set the window, so the curve fills the picture and the
     * answer is in it; a curve with no roots is centred where it comes closest to the axis.
     */
    private static double[] pickX(List<Series> list, boolean deg) {
        double lo = -5;
        double hi = 5;
        boolean set = false;
        if (list.size() == 1) {
            GraphMath.Fn fn = list.get(0).fn;
            // the search has to cover a period either way: radians are small, degrees are not
            double reach = deg ? 720 : 60;
            double[] roots = GraphMath.roots(fn, -reach, reach, 4000);
            if (roots.length > 0) {
                java.util.Arrays.sort(roots);
                double[] near = nearestZero(roots, 3);
                // padding is in the unit in use: a flat 1.5 is generous in radians and a sliver
                // in degrees, which left the outer roots sitting on the frame edge with no room
                // for their names
                double pad = Math.max((near[near.length - 1] - near[0]) * 0.07, deg ? 14 : 0.6);
                lo = near[0] - pad;
                hi = near[near.length - 1] + pad;
                set = true;
            } else if (!Double.isNaN(pole(fn))) {
                double at = pole(fn);
                lo = at - 4;
                hi = at + 4;
                set = true;
            } else {
                double best = 0;
                double bestAbs = Double.MAX_VALUE;
                for (int i = 0; i <= 800; i++) {
                    double x = -10 + 20.0 * i / 800;
                    double y = fn.at(x);
                    if (!GraphMath.defined(y)) {
                        continue;
                    }
                    if (Math.abs(y) < bestAbs) {
                        bestAbs = Math.abs(y);
                        best = x;
                    }
                }
                if (bestAbs < Double.MAX_VALUE) {
                    lo = best - 3;
                    hi = best + 3;
                    set = true;
                }
            }
        } else {
            double[] meet = GraphMath.intersections(list.get(0).fn, list.get(1).fn, -60, 60, 3000);
            if (meet.length > 0) {
                java.util.Arrays.sort(meet);
                lo = meet[0] - 2;
                hi = meet[meet.length - 1] + 2;
                set = true;
            }
        }
        if (!set) {
            lo = -5;
            hi = 5;
        }
        // the window stays readable, but its limits are in the angle unit in use: a degree
        // plot needs a period's worth of degrees where a radian plot needs a couple of units
        double minSpan = deg ? 60 : 6;
        double maxSpan = deg ? 720 : 20;
        if (hi - lo < minSpan) {
            double mid = (lo + hi) / 2;
            lo = mid - minSpan / 2;
            hi = mid + minSpan / 2;
        }
        if (hi - lo > maxSpan) {
            double mid = (lo + hi) / 2;
            lo = mid - maxSpan / 2;
            hi = mid + maxSpan / 2;
        }
        return new double[]{lo, hi};
    }


    /** Rounds a window out to whole tick steps, unless that widens it by more than a third. */
    private static void snapAxis(double[] v, double step) {
        if (!(step > 0) || !(v[1] > v[0])) {
            return;
        }
        double lo = Math.floor(v[0] / step) * step;
        double hi = Math.ceil(v[1] / step) * step;
        if (hi - lo <= (v[1] - v[0]) * 1.35) {
            v[0] = lo;
            v[1] = hi;
        }
    }

    /** The few values closest to zero, kept in order: a periodic curve must not stretch the picture. */
    private static double[] nearestZero(double[] sorted, int want) {
        if (sorted.length <= want) {
            return sorted;
        }
        int centre = 0;
        for (int i = 0; i < sorted.length; i++) {
            if (Math.abs(sorted[i]) < Math.abs(sorted[centre])) {
                centre = i;
            }
        }
        int from = Math.max(0, Math.min(sorted.length - want, centre - want / 2));
        double[] out = new double[want];
        System.arraycopy(sorted, from, out, 0, want);
        return out;
    }

    /**
     * Where a curve blows up, if it does: the largest value in the window, when it is far out
     * of scale with the rest, is a pole rather than a peak, and for something like 1/x the
     * picture is about the pole.
     */
    private static double pole(GraphMath.Fn fn) {
        int n = 2000;
        double bestX = Double.NaN;
        double best = 0;
        double[] mags = new double[n + 1];
        int count = 0;
        for (int i = 0; i <= n; i++) {
            double x = -10 + 20.0 * i / n;
            double y = fn.at(x);
            if (!GraphMath.defined(y)) {
                continue;
            }
            mags[count++] = Math.abs(y);
            if (Math.abs(y) > best) {
                best = Math.abs(y);
                bestX = x;
            }
        }
        if (count < 10 || !(best > 0)) {
            return Double.NaN;
        }
        double[] sorted = new double[count];
        System.arraycopy(mags, 0, sorted, 0, count);
        java.util.Arrays.sort(sorted);
        double median = sorted[count / 2];
        if (median <= 0) {
            return best > 1e3 ? bestX : Double.NaN;
        }
        return best > median * 20 ? bestX : Double.NaN;
    }

    /** Nudges an estimated extremum onto the real one with a short ternary search. */
    private static double refine(GraphMath.Fn fn, double x, double reach) {
        double lo = x - reach;
        double hi = x + reach;
        double y0 = fn.at(x);
        double yl = fn.at(lo);
        double yr = fn.at(hi);
        if (!GraphMath.defined(y0) || !GraphMath.defined(yl) || !GraphMath.defined(yr)) {
            return x;
        }
        boolean minimum = y0 <= yl && y0 <= yr;
        for (int i = 0; i < 60; i++) {
            double a = lo + (hi - lo) / 3;
            double b = hi - (hi - lo) / 3;
            double ya = fn.at(a);
            double yb = fn.at(b);
            if (!GraphMath.defined(ya) || !GraphMath.defined(yb)) {
                break;
            }
            if (minimum ? ya < yb : ya > yb) {
                hi = b;
            } else {
                lo = a;
            }
        }
        return (lo + hi) / 2;
    }

    /** Keeps the x-axis in the picture when it is nearly there, so roots can be seen. */
    private static double[] aroundZero(double[] ys) {
        double span = ys[1] - ys[0];
        if (!(span > 0)) {
            return new double[]{-1, 1};
        }
        if (ys[0] > 0 && ys[0] < span * 0.8) {
            ys[0] = -span * 0.15;
        }
        if (ys[1] < 0 && -ys[1] < span * 0.8) {
            ys[1] = span * 0.15;
        }
        return ys;
    }

    // ------------------------------------------------------------ the points

    private static List<Point> features(List<Series> list, double[] xs, double[] ys, String var,
                                        boolean compact) {
        List<Point> out = new ArrayList<Point>();
        Series first = list.get(0);
        if (list.size() == 1) {
            double[] roots = GraphMath.roots(first.fn, xs[0], xs[1], 900);
            for (int i = 0; i < roots.length && i < 6; i++) {
                out.add(new Point(roots[i], 0, "x = " + shortNum(roots[i]), "root", true, first.color));
            }
        } else {
            double[] meet = GraphMath.intersections(first.fn, list.get(1).fn, xs[0], xs[1], 900);
            for (int i = 0; i < meet.length && i < 4; i++) {
                double y = first.fn.at(meet[i]);
                if (!GraphMath.defined(y)) {
                    continue;
                }
                out.add(new Point(meet[i], y, "meet (" + shortNum(meet[i]) + ", " + shortNum(y) + ")",
                        "meet", false, SECOND));
            }
        }
        // turning points: a sample changes direction and is not just noise
        double[] turn = turning(first.fn, xs[0], xs[1], ys[1] - ys[0]);
        for (int i = 0; i < turn.length && i < 4; i++) {
            turn[i] = refine(first.fn, turn[i], (xs[1] - xs[0]) / 400);
            double y = first.fn.at(turn[i]);
            if (!GraphMath.defined(y)) {
                continue;
            }
            double h = (xs[1] - xs[0]) / 200;
            double before = first.fn.at(turn[i] - h);
            double after = first.fn.at(turn[i] + h);
            String kind = y <= before && y <= after ? "min" : y >= before && y >= after ? "max" : "turning point";
            // on the small card the name carries the x alone: the coordinates do not fit
            // beside the other labels, and the axis already gives the height
            String turnText = compact ? kind + " at " + shortNum(turn[i])
                    : kind + " (" + shortNum(turn[i]) + ", " + shortNum(y) + ")";
            out.add(new Point(turn[i], y, turnText, "turning point", false, first.color));
        }
        // where the curve crosses the y-axis
        if (xs[0] < 0 && xs[1] > 0) {
            double y = first.fn.at(0);
            boolean sameAsTurn = false;
            for (int i = 0; i < turn.length; i++) {
                if (Math.abs(turn[i]) < (xs[1] - xs[0]) * 0.03) {
                    sameAsTurn = true;
                }
            }
            if (!sameAsTurn && GraphMath.defined(y) && y > ys[0] && y < ys[1]
                    && Math.abs(y) > 1e-9) {
                out.add(new Point(0, y, "(0, " + shortNum(y) + ")", "y-intercept", false, first.color));
            }
        }
        return out;
    }

    /** Local extrema of the curve, from the sign of its slope, deduplicated. */
    private static double[] turning(GraphMath.Fn fn, double lo, double hi, double ySpan) {
        int n = 600;
        double h = (hi - lo) / 4000;
        double eps = Math.max(1e-12, ySpan * 1e-9);
        double[] out = new double[6];
        int count = 0;
        int prevSign = 0;
        for (int i = 0; i <= n; i++) {
            double x = lo + (hi - lo) * i / n;
            double a = fn.at(x - h);
            double b = fn.at(x + h);
            if (!GraphMath.defined(a) || !GraphMath.defined(b)) {
                prevSign = 0;
                continue;
            }
            double slope = b - a;
            int sign = slope > eps ? 1 : slope < -eps ? -1 : 0;
            if (sign == 0) {
                // a flat spot is an extremum only when the curve arrives at it from one side
                if (prevSign != 0 && (count == 0 || Math.abs(out[count - 1] - x) > (hi - lo) * 0.02)) {
                    out[count++] = x;
                }
                if (count >= out.length) {
                    break;
                }
                continue;
            }
            if (prevSign != 0 && sign != prevSign
                    && (count == 0 || Math.abs(out[count - 1] - x) > (hi - lo) * 0.02)) {
                out[count++] = x;
                if (count >= out.length) {
                    break;
                }
            }
            prevSign = sign;
        }
        double[] trimmed = new double[count];
        System.arraycopy(out, 0, trimmed, 0, count);
        return trimmed;
    }

    // ---------------------------------------------------------------- helpers

    private static float sx(double x, RectF plot, double[] xs) {
        return (float) (plot.left + (x - xs[0]) / (xs[1] - xs[0]) * plot.width());
    }

    private static float sy(double y, RectF plot, double[] ys) {
        return (float) (plot.bottom - (y - ys[0]) / (ys[1] - ys[0]) * plot.height());
    }

    private static double wx(float px, RectF plot, double[] xs) {
        return xs[0] + (px - plot.left) / Math.max(1f, plot.width()) * (xs[1] - xs[0]);
    }

    /** True when a label placed in this box would sit on the drawn curve. */
    private static boolean onCurve(List<float[]> pts, RectF box) {
        for (int i = 0; i < pts.size(); i++) {
            float[] p = pts.get(i);
            if (p[0] > box.left - 2 && p[0] < box.right + 2 && p[1] > box.top - 2
                    && p[1] < box.bottom + 2) {
                return true;
            }
        }
        return false;
    }

    /** A coordinate: whole numbers whole, everything else to three figures. */
    private static String shortNum(double v) {
        if (Math.abs(v) < 1e-4) {
            return "0";
        }
        double r = Math.rint(v);
        if (Math.abs(v - r) < 1e-9) {
            return num(r);
        }
        return Fmt.dec(v, 3).replace('-', MINUS);
    }

    /** A number as a printed figure would carry it: a real minus sign, no trailing zeros. */
    private static String num(double v) {
        String s;
        double a = Math.abs(v);
        if (a != 0 && (a >= 1e5 || a < 1e-3)) {
            s = Fmt.sci(v, 3);
        } else {
            s = Fmt.dec(v, 6);
        }
        return s.replace('-', MINUS);
    }
}
