package com.youssef.calcpro;

/**
 * A curve given as F(x, y) = 0, drawn by marching squares.
 *
 * Nothing is solved for y: the plane is sampled, every cell whose corners disagree in sign
 * carries a piece of the curve, and the crossing on each edge is interpolated so the result
 * reads as a curve rather than a staircase. A cell that touches a point where the expression
 * has no value is left empty, so the line breaks where the function does instead of jumping
 * the gap. Kept free of Android imports so it can be tested on a plain JVM.
 */
final class Implicit {

    /** The curve, in data coordinates, plus the window it was found in. */
    static final class Curve {
        boolean found;
        double[] xs = new double[]{-10, 10};
        double[] ys = new double[]{-10, 10};
        float[] segs = new float[0];
        int n;

        /** One segment: x1, y1, x2, y2. */
        float x1(int i) {
            return segs[i * 4];
        }

        float y1(int i) {
            return segs[i * 4 + 1];
        }

        float x2(int i) {
            return segs[i * 4 + 2];
        }

        float y2(int i) {
            return segs[i * 4 + 3];
        }
    }

    /** Which edges of a cell a case joins: 0 bottom, 1 right, 2 top, 3 left. */
    private static final int[][] CASES = {
            {},                 // 0000
            {3, 0},             // 0001
            {0, 1},             // 0010
            {3, 1},             // 0011
            {1, 2},             // 0100
            {3, 0, 1, 2},       // 0101  saddle
            {0, 2},             // 0110
            {3, 2},             // 0111
            {2, 3},             // 1000
            {0, 2},             // 1001
            {0, 1, 2, 3},       // 1010  saddle
            {1, 2},             // 1011
            {1, 3},             // 1100
            {0, 1},             // 1101
            {0, 3},             // 1110
            {}                  // 1111
    };

    private Implicit() {
    }

    /**
     * Finds the curve and the window that holds it.
     *
     * @param aspect the plot's width divided by its height, so a circle is drawn as one
     */
    /**
     * True when the expression has a value somewhere in the box. An empty window means two
     * different things, and this tells them apart: a curve that is simply not there, or an
     * expression that cannot be worked out at all.
     */
    static boolean definedSomewhere(GraphMath.Fn2 f, double x0, double x1, double y0, double y1) {
        for (int i = 0; i <= 12; i++) {
            double x = x0 + (x1 - x0) * i / 12.0;
            for (int j = 0; j <= 12; j++) {
                double y = y0 + (y1 - y0) * j / 12.0;
                double v = f.at(x, y);
                if (!Double.isNaN(v) && !Double.isInfinite(v)) {
                    return true;
                }
            }
        }
        return false;
    }

    static Curve window(GraphMath.Fn2 f, boolean deg) {
        Curve out = new Curve();
        // the sweep starts close in and widens only while the curve keeps running off the edge,
        // so a closed curve is framed tightly and an open one fills the picture
        double reach = deg ? 24 : 6;
        double aspect = 1;
        double[] box = null;
        for (int i = 0; i < 4 && box == null; i++) {
            box = find(f, reach, aspect, 64);
            if (box == null) {
                // a coarse sweep is the cheap first look; the fine one is for a thin curve it
                // stepped over
                box = find(f, reach, aspect, 140);
            }
            if (box == null) {
                reach *= 4;
            }
        }
        if (box == null) {
            out.found = false;
            out.xs = new double[]{-reach, reach};
            out.ys = new double[]{-reach, reach};
            return out;
        }
        for (int widen = 0; widen < 3 && touchesEdge(box, reach, aspect); widen++) {
            reach *= 3;
            double[] wider = find(f, reach, aspect, 96);
            if (wider == null) {
                break;
            }
            box = wider;
        }
        double cx = (box[0] + box[1]) / 2;
        double cy = (box[2] + box[3]) / 2;
        // the window is the curve's own box with room to breathe: the picture takes this shape,
        // so one unit across is one unit up and a circle is drawn as a circle
        double w = Math.max(box[1] - box[0], 1e-9) * 1.18;
        double h = Math.max(box[3] - box[2], 1e-9) * 1.18;
        out.xs = new double[]{cx - w / 2, cx + w / 2};
        out.ys = new double[]{cy - h / 2, cy + h / 2};
        out.found = true;
        return out;
    }

    /** True when the curve runs into the edge of the sweep, so the window is too small. */
    private static boolean touchesEdge(double[] box, double reach, double aspect) {
        double halfH = reach / Math.max(0.2, aspect);
        double slack = reach * 0.04;
        return box[0] <= -reach + slack || box[1] >= reach - slack
                || box[2] <= -halfH + slack || box[3] >= halfH - slack;
    }

    /**
     * The box the curve lives in: a coarse sweep for cells whose corners disagree in sign.
     * Null when nothing changes sign anywhere in the sweep.
     */
    private static double[] find(GraphMath.Fn2 f, double reach, double aspect, int n) {
        double halfH = reach / Math.max(0.2, aspect);
        double x0 = -reach;
        double x1 = reach;
        double y0 = -halfH;
        double y1 = halfH;
        double dx = (x1 - x0) / n;
        double dy = (y1 - y0) / n;
        double[] prev = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            prev[i] = f.at(x0 + i * dx, y0);
        }
        double bx0 = Double.MAX_VALUE;
        double bx1 = -Double.MAX_VALUE;
        double by0 = Double.MAX_VALUE;
        double by1 = -Double.MAX_VALUE;
        boolean any = false;
        for (int j = 0; j < n; j++) {
            double yb = y0 + j * dy;
            double yt = yb + dy;
            double[] cur = new double[n + 1];
            for (int i = 0; i <= n; i++) {
                cur[i] = f.at(x0 + i * dx, yt);
            }
            for (int i = 0; i < n; i++) {
                double a = prev[i];
                double b = prev[i + 1];
                double c = cur[i + 1];
                double d = cur[i];
                if (!GraphMath.defined(a) || !GraphMath.defined(b)
                        || !GraphMath.defined(c) || !GraphMath.defined(d)) {
                    continue;
                }
                boolean pos = a > 0;
                if (pos == (b > 0) && pos == (c > 0) && pos == (d > 0)) {
                    continue;
                }
                any = true;
                double xa = x0 + i * dx;
                double xb = xa + dx;
                if (xa < bx0) {
                    bx0 = xa;
                }
                if (xb > bx1) {
                    bx1 = xb;
                }
                if (yb < by0) {
                    by0 = yb;
                }
                if (yt > by1) {
                    by1 = yt;
                }
            }
            prev = cur;
        }
        return any ? new double[]{bx0, bx1, by0, by1} : null;
    }

    /** Walks every cell of the window and writes the pieces of the curve. */
    static void march(GraphMath.Fn2 f, double x0, double x1, double y0, double y1,
                              int nx, int ny, Curve out) {
        if (nx < 2) {
            nx = 2;
        }
        if (ny < 2) {
            ny = 2;
        }
        int cols = nx + 1;
        float[] grid = new float[cols * (ny + 1)];
        double dx = (x1 - x0) / nx;
        double dy = (y1 - y0) / ny;
        for (int j = 0; j <= ny; j++) {
            double y = y0 + j * dy;
            for (int i = 0; i <= nx; i++) {
                grid[j * cols + i] = (float) f.at(x0 + i * dx, y);
            }
        }
        float[] buf = new float[Math.max(1024, nx * ny)];
        int len = 0;
        for (int j = 0; j < ny; j++) {
            double yb = y0 + j * dy;
            double yt = yb + dy;
            for (int i = 0; i < nx; i++) {
                double xa = x0 + i * dx;
                double xb = xa + dx;
                float a = grid[j * cols + i];
                float b = grid[j * cols + i + 1];
                float c = grid[(j + 1) * cols + i + 1];
                float d = grid[(j + 1) * cols + i];
                if (Float.isNaN(a) || Float.isNaN(b) || Float.isNaN(c) || Float.isNaN(d)
                        || Float.isInfinite(a) || Float.isInfinite(b)
                        || Float.isInfinite(c) || Float.isInfinite(d)) {
                    continue;
                }
                int idx = 0;
                if (a > 0) {
                    idx |= 1;
                }
                if (b > 0) {
                    idx |= 2;
                }
                if (c > 0) {
                    idx |= 4;
                }
                if (d > 0) {
                    idx |= 8;
                }
                int[] table = CASES[idx];
                for (int k = 0; k + 1 < table.length; k += 2) {
                    double[] p = edge(table[k], xa, xb, yb, yt, a, b, c, d);
                    double[] q = edge(table[k + 1], xa, xb, yb, yt, a, b, c, d);
                    if (len + 4 > buf.length) {
                        float[] bigger = new float[buf.length * 2];
                        System.arraycopy(buf, 0, bigger, 0, len);
                        buf = bigger;
                    }
                    buf[len++] = (float) p[0];
                    buf[len++] = (float) p[1];
                    buf[len++] = (float) q[0];
                    buf[len++] = (float) q[1];
                }
            }
        }
        out.segs = buf;
        out.n = len / 4;
    }

    /** Where the crossing sits on one edge, interpolated between its two corners. */
    private static double[] edge(int e, double xa, double xb, double yb, double yt,
                                 double a, double b, double c, double d) {
        switch (e) {
            case 0: // bottom, a to b
                return new double[]{xa + (xb - xa) * t(a, b), yb};
            case 1: // right, b to c
                return new double[]{xb, yb + (yt - yb) * t(b, c)};
            case 2: // top, d to c
                return new double[]{xa + (xb - xa) * t(d, c), yt};
            default: // left, a to d
                return new double[]{xa, yb + (yt - yb) * t(a, d)};
        }
    }

    private static double t(double fa, double fb) {
        double den = fa - fb;
        if (den == 0 || Double.isNaN(den)) {
            return 0.5;
        }
        double v = fa / den;
        if (v < 0) {
            return 0;
        }
        if (v > 1) {
            return 1;
        }
        return v;
    }
}
