package com.youssef.calcpro;

/**
 * Sampling, root finding and intersection finding for the graph mode.
 *
 * Kept free of Android imports so it can be tested on a plain JVM. Nothing in the UI
 * uses it yet; the graph screen is the next increment.
 */
final class GraphMath {

    interface Fn {
        double at(double x);
    }

    /** A value read off the whole plane, for an equation in both x and y. */
    interface Fn2 {
        double at(double x, double y);

        /** The first reason the expression could not be read as a formula, or null when it could. */
        default String error() {
            return null;
        }
    }

    /** The left side minus the right: its zero set is the curve. */
    static Fn2 implicit(final String expr, final boolean deg, final Val ans) {
        final Parser.Reuse reuse = new Parser.Reuse(expr, deg, ans);
        return new Fn2() {
            @Override
            public double at(double x, double y) {
                return reuse.at(x, y);
            }

            @Override
            public String error() {
                return reuse.err;
            }
        };
    }

    private GraphMath() {
    }

    /** A function of x backed by the calculator engine, or NaN where the expression is undefined. */
    static Fn fromExpression(final String expr, final boolean deg, final Val ans) {
        return new Fn() {
            @Override
            public double at(double x) {
                if (expr == null || expr.trim().length() == 0) {
                    return Double.NaN;
                }
                return Engine.valueOf(expr, deg, x, ans);
            }
        };
    }

    static boolean defined(double y) {
        return !Double.isNaN(y) && !Double.isInfinite(y);
    }

    /**
     * True when the step from y1 to y2 should not be drawn as a line: one side is
     * undefined, or the jump is so large that the true curve is almost certainly an
     * asymptote rather than a segment that steep.
     */
    static boolean breaks(double y1, double y2, double ySpan) {
        if (!defined(y1) || !defined(y2)) {
            return true;
        }
        // a step that climbs more than most of the visible height is an asymptote, not a curve
        if (Math.abs(y2 - y1) > ySpan * 0.75) {
            return true;
        }
        // a sign change between two large values is the far side of a pole
        if (y1 * y2 < 0 && Math.abs(y1) > ySpan * 0.4 && Math.abs(y2) > ySpan * 0.4) {
            return true;
        }
        return false;
    }

    /**
     * Roots of f in [lo, hi]. Sign changes are refined by bisection, and a change is only
     * accepted when the function really crosses zero: a sign change across an asymptote
     * such as 1/x is rejected because the values near the crossing do not get small.
     */
    static double[] roots(Fn f, double lo, double hi, int steps) {
        if (steps < 16) {
            steps = 16;
        }
        double[] found = new double[64];
        int n = 0;
        double dx = (hi - lo) / steps;
        double x1 = lo;
        double y1 = f.at(x1);
        for (int i = 1; i <= steps; i++) {
            double x2 = lo + dx * i;
            double y2 = f.at(x2);
            if (defined(y1) && defined(y2)) {
                if (y1 == 0) {
                    n = add(found, n, x1);
                } else if (y1 * y2 < 0) {
                    double r = bisect(f, x1, x2, y1);
                    if (!Double.isNaN(r)) {
                        n = add(found, n, r);
                    }
                }
            }
            x1 = x2;
            y1 = y2;
        }
        return trim(found, n);
    }

    /** x values in [lo, hi] where the two functions meet. */
    static double[] intersections(final Fn a, final Fn b, double lo, double hi, int steps) {
        Fn diff = new Fn() {
            @Override
            public double at(double x) {
                double ya = a.at(x);
                double yb = b.at(x);
                if (!defined(ya) || !defined(yb)) {
                    return Double.NaN;
                }
                return ya - yb;
            }
        };
        return roots(diff, lo, hi, steps);
    }

    private static double bisect(Fn f, double lo, double hi, double yLo) {
        double a = lo;
        double b = hi;
        for (int i = 0; i < 80; i++) {
            double m = (a + b) / 2;
            double ym = f.at(m);
            if (!defined(ym)) {
                return Double.NaN;
            }
            if (ym == 0) {
                return m;
            }
            if (yLo * ym < 0) {
                b = m;
            } else {
                a = m;
                yLo = ym;
            }
        }
        double r = (a + b) / 2;
        double yr = f.at(r);
        if (!defined(yr)) {
            return Double.NaN;
        }
        // an asymptote also changes sign, but the value there does not settle to zero
        double scale = Math.max(Math.abs(f.at(lo)), Math.abs(f.at(hi)));
        double near = Math.max(Math.abs(yr), Math.abs(f.at(r - (hi - lo) / 1000)));
        if (near > Math.max(1e-6, scale * 0.5)) {
            return Double.NaN;
        }
        return r;
    }

    private static int add(double[] arr, int n, double v) {
        for (int i = 0; i < n; i++) {
            if (Math.abs(arr[i] - v) < 1e-9) {
                return n;
            }
        }
        if (n < arr.length) {
            arr[n] = v;
            return n + 1;
        }
        return n;
    }

    private static double[] trim(double[] arr, int n) {
        double[] out = new double[n];
        System.arraycopy(arr, 0, out, 0, n);
        return out;
    }


    /**
     * A y-range that fits the curves over [xLo, xHi]: the middle 96% of the sampled values,
     * padded a little, with a floor on the span so a constant or a nearly flat function does
     * not zoom to absurdity. Null when nothing is defined in the window.
     */
    static double[] fitRange(Fn[] fns, double xLo, double xHi, int steps) {
        if (fns == null || fns.length == 0 || steps < 2 || !(xHi > xLo)) {
            return null;
        }
        double[] ys = new double[fns.length * (steps + 1)];
        int n = 0;
        for (int k = 0; k < fns.length; k++) {
            Fn f = fns[k];
            if (f == null) {
                continue;
            }
            for (int i = 0; i <= steps && n < ys.length; i++) {
                double x = xLo + (xHi - xLo) * i / steps;
                double y = f.at(x);
                if (defined(y) && Math.abs(y) < 1e12) {
                    ys[n++] = y;
                }
            }
        }
        if (n == 0) {
            return null;
        }
        double[] v = trim(ys, n);
        java.util.Arrays.sort(v);
        int lo = (int) Math.floor(n * 0.02);
        int hi = Math.min(n - 1, (int) Math.ceil(n * 0.98));
        double a = v[lo];
        double b = v[hi];
        double span = b - a;
        if (!(span > 0)) {
            double mid = (a + b) / 2;
            a = mid - MIN_SPAN / 2;
            b = mid + MIN_SPAN / 2;
            span = MIN_SPAN;
        }
        double pad = Math.max(span * 0.12, MIN_SPAN * 0.06);
        return new double[]{a - pad, b + pad};
    }

    /** Never fit tighter than this, so a flat function still reads as a line in a window. */
    static final double MIN_SPAN = 2;

    /** Picks a readable grid step (1, 2 or 5 times a power of ten) for a span. */
    static double niceStep(double span, int targetLines) {
        if (span <= 0 || targetLines < 1) {
            return 1;
        }
        double raw = span / targetLines;
        double mag = Math.pow(10, Math.floor(Math.log10(raw)));
        double norm = raw / mag;
        double mult;
        if (norm <= 1) {
            mult = 1;
        } else if (norm <= 2) {
            mult = 2;
        } else if (norm <= 5) {
            mult = 5;
        } else {
            mult = 10;
        }
        return mult * mag;
    }
}
