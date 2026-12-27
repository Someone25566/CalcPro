package com.youssef.calcpro;

import java.util.ArrayList;
import java.util.List;

/** The one door the UI uses to turn an expression into a result or a diagnosis. */
final class Engine {

    static final class Out {
        boolean ok;
        Val val;
        String text = "";
        String exact;
        CalcError err;
        List<Repair.Fix> fixes = new ArrayList<Repair.Fix>();
    }

    private Engine() {
    }

    static Out calc(String expr, boolean deg, int sig, double x, Val ans) {
        Out o = new Out();
        try {
            Val v = Parser.eval(expr, deg, x, ans);
            o.ok = true;
            o.val = v;
            o.text = display(v, sig);
            o.exact = exactOf(v, o.text);
            return o;
        } catch (CalcError e) {
            o.ok = false;
            o.err = e;
            o.fixes = Repair.suggest(expr, e, deg, x, ans);
            return o;
        } catch (RuntimeException e) {
            o.ok = false;
            o.err = new CalcError("This expression cannot be worked out");
            return o;
        }
    }

    static String display(Val v, int sig) {
        if (v.rat && v.q == 1) {
            return Long.toString(v.n);
        }
        return Fmt.dec(v.d, sig);
    }

    static String exactOf(Val v, String shown) {
        String ex = v.exactText();
        if (ex == null) {
            return null;
        }
        if (ex.equals(shown)) {
            return null;
        }
        return ex;
    }

    /** A short live preview while typing; empty when the expression is not yet valid. */
    static String preview(String expr, boolean deg, int sig, Val ans) {
        if (expr == null || expr.trim().length() == 0) {
            return "";
        }
        try {
            Val v = Parser.eval(expr, deg, 0, ans);
            return Fmt.dec(v.d, Math.min(sig, 8));
        } catch (CalcError e) {
            return "";
        } catch (RuntimeException e) {
            return "";
        }
    }

    static double valueOf(String expr, boolean deg, double x, Val ans) {
        try {
            Val v = Parser.eval(expr, deg, x, ans);
            return v.d;
        } catch (CalcError e) {
            return Double.NaN;
        } catch (RuntimeException e) {
            return Double.NaN;
        }
    }
}
