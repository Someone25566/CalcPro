package com.youssef.calcpro;

/**
 * A calculator value.
 *
 * Carries a double for numeric work and, when the whole computation stayed rational,
 * an exact numerator/denominator pair so the app can show 1/3 instead of 0.3333.
 * A few special angles also carry an exact symbolic string such as "sqrt(3)/2".
 */
final class Val {

    final double d;
    final boolean rat;
    final long n;
    final long q;
    final String sym;

    private Val(double d, boolean rat, long n, long q, String sym) {
        this.d = d;
        this.rat = rat;
        this.n = n;
        this.q = q;
        this.sym = sym;
    }

    static Val of(double v) {
        return new Val(v, false, 0, 1, null);
    }

    static Val of(long v) {
        return new Val((double) v, true, v, 1, null);
    }

    static Val rat(long nn, long qq) {
        if (qq == 0) {
            return of(Double.NaN);
        }
        if (qq < 0) {
            nn = -nn;
            qq = -qq;
        }
        long g = gcd(Math.abs(nn), qq);
        if (g > 1) {
            nn /= g;
            qq /= g;
        }
        return new Val((double) nn / (double) qq, true, nn, qq, null);
    }

    static Val sym(String s, double v) {
        return new Val(v, false, 0, 1, s);
    }

    private static long gcd(long a, long b) {
        if (a == 0 && b == 0) {
            return 1;
        }
        while (b != 0) {
            long t = a % b;
            a = b;
            b = t;
        }
        return a == 0 ? 1 : a;
    }

    private static long mulEx(long a, long b) {
        if (a == 0 || b == 0) {
            return 0;
        }
        long r = a * b;
        if (r / a != b) {
            throw new ArithmeticException("overflow");
        }
        return r;
    }

    private static long addEx(long a, long b) {
        long r = a + b;
        if (((a ^ r) & (b ^ r)) < 0) {
            throw new ArithmeticException("overflow");
        }
        return r;
    }

    boolean isZero() {
        return d == 0.0;
    }

    boolean isFinite() {
        return !Double.isNaN(d) && !Double.isInfinite(d);
    }

    boolean isInt() {
        return rat ? q == 1 : (isFinite() && d == Math.rint(d) && Math.abs(d) < 9.0e15);
    }

    long asLong() {
        if (rat) {
            return n / q;
        }
        return (long) Math.rint(d);
    }

    Val neg() {
        if (rat) {
            return rat(-n, q);
        }
        return of(-d);
    }

    Val add(Val o) {
        if (rat && o.rat) {
            try {
                long nn = addEx(mulEx(n, o.q), mulEx(o.n, q));
                long qq = mulEx(q, o.q);
                return rat(nn, qq);
            } catch (ArithmeticException ignored) {
                // fall through to double
            }
        }
        return of(d + o.d);
    }

    Val sub(Val o) {
        return add(o.neg());
    }

    Val mul(Val o) {
        if (rat && o.rat) {
            try {
                return rat(mulEx(n, o.n), mulEx(q, o.q));
            } catch (ArithmeticException ignored) {
                // fall through to double
            }
        }
        return of(d * o.d);
    }

    /** Returns null when the divisor is zero so the caller can raise a positioned error. */
    Val div(Val o) {
        if (o.d == 0.0) {
            return null;
        }
        if (rat && o.rat) {
            try {
                return rat(mulEx(n, o.q), mulEx(q, o.n));
            } catch (ArithmeticException ignored) {
                // fall through to double
            }
        }
        return of(d / o.d);
    }

    Val pow(Val e) {
        if (rat && e.rat && e.q == 1 && Math.abs(e.n) <= 128) {
            try {
                int k = (int) e.n;
                long nn = 1;
                long qq = 1;
                for (int t = 0; t < Math.abs(k); t++) {
                    nn = mulEx(nn, n);
                    qq = mulEx(qq, q);
                }
                if (k < 0) {
                    if (nn == 0) {
                        return of(Double.POSITIVE_INFINITY);
                    }
                    long t2 = nn;
                    nn = qq;
                    qq = t2;
                    if (qq < 0) {
                        nn = -nn;
                        qq = -qq;
                    }
                }
                return rat(nn, qq);
            } catch (ArithmeticException ignored) {
                // fall through to double
            }
        }
        return of(Math.pow(d, e.d));
    }

    /** The exact text for this value, or null when the value is only approximate. */
    String exactText() {
        if (sym != null) {
            return sym;
        }
        if (rat && q != 1) {
            return n + "/" + q;
        }
        return null;
    }
}
