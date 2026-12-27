package com.youssef.calcpro;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Number formatting for the display. */
final class Fmt {

    private Fmt() {
    }

    /**
     * Formats a double with up to {@code sig} significant digits, trimming trailing zeros
     * and switching to exponent form for very large or very small magnitudes.
     */
    static String dec(double v, int sig) {
        if (Double.isNaN(v)) {
            return "NaN";
        }
        if (Double.isInfinite(v)) {
            return v > 0 ? "\u221e" : "-\u221e";
        }
        if (v == 0.0) {
            return "0";
        }
        double a = Math.abs(v);
        if (a >= 1.0e15 || a < 1.0e-9) {
            BigDecimal bd = new BigDecimal(v).round(new MathContext(sig, RoundingMode.HALF_EVEN));
            String s = bd.toString();
            if (s.indexOf('E') >= 0) {
                s = s.replace("E", "e");
            }
            return s;
        }
        BigDecimal bd = new BigDecimal(v).round(new MathContext(sig, RoundingMode.HALF_EVEN));
        bd = bd.stripTrailingZeros();
        if (bd.scale() < 0) {
            bd = bd.setScale(0);
        }
        String plain = bd.toPlainString();
        if (plain.equals("-0")) {
            return "0";
        }
        return plain;
    }

    /** Scientific notation with up to sig significant digits, e.g. 1.234568e+18. */
    static String sci(double v, int sig) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return dec(v, sig);
        }
        if (v == 0) {
            return "0";
        }
        int exp = (int) Math.floor(Math.log10(Math.abs(v)));
        double mant = v / Math.pow(10, exp);
        String m = dec(mant, sig);
        double mv = Double.parseDouble(m);
        if (Math.abs(mv) >= 10) {
            exp++;
            m = dec(v / Math.pow(10, exp), sig);
        } else if (Math.abs(mv) < 1 && mv != 0) {
            exp--;
            m = dec(v / Math.pow(10, exp), sig);
        }
        return m + "e" + (exp >= 0 ? "+" : "-") + Math.abs(exp);
    }

    /** Groups the integer part with thin spaces, leaving the fraction alone. */
    static String group(String plain) {
        int dot = plain.indexOf('.');
        String intPart = dot < 0 ? plain : plain.substring(0, dot);
        String frac = dot < 0 ? "" : plain.substring(dot);
        boolean neg = intPart.startsWith("-");
        if (neg) {
            intPart = intPart.substring(1);
        }
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (int i = intPart.length() - 1; i >= 0; i--) {
            sb.append(intPart.charAt(i));
            count++;
            if (count % 3 == 0 && i > 0) {
                sb.append('\u2009');
            }
        }
        sb.reverse();
        return (neg ? "-" : "") + sb + frac;
    }

    /** Rounds a decimal string to at most {@code places} decimals for a fixed-precision setting. */
    static String fixed(double v, int places) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return dec(v, 12);
        }
        BigDecimal bd = new BigDecimal(v).setScale(places, RoundingMode.HALF_UP);
        bd = bd.stripTrailingZeros();
        if (bd.scale() < 0) {
            bd = bd.setScale(0);
        }
        return bd.toPlainString();
    }
}
