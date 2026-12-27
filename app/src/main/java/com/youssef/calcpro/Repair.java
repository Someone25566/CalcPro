package com.youssef.calcpro;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out what is wrong with an expression and proposes a corrected one.
 *
 * Every candidate is validated by actually parsing and evaluating it, so the app only
 * ever offers a fix that works. Ordering puts the most likely repair first.
 */
final class Repair {

    static final class Fix {
        final String label;
        final String expr;

        Fix(String label, String expr) {
            this.label = label;
            this.expr = expr;
        }
    }

    private Repair() {
    }

    static List<Fix> suggest(String src, CalcError err, boolean deg, double x, Val ans) {
        List<Fix> raw = new ArrayList<Fix>();
        if (src == null || src.trim().length() == 0) {
            return raw;
        }
        String s = src.trim();

        // 1. bracket balance
        int open = count(s, '(');
        int close = count(s, ')');
        if (open > close) {
            int need = open - close;
            raw.add(new Fix("Add " + (need == 1 ? "the missing )" : need + " missing )"), s + repeat(")", need)));
        }
        if (close > open) {
            raw.add(new Fix("Add the missing (", "(" + s));
            int idx = lastUnmatchedClose(s);
            if (idx >= 0) {
                raw.add(new Fix("Add the missing (", s.substring(0, idx) + "(" + s.substring(idx)));
            }
        }

        // 2. two operators in a row
        String collapsed = collapseOps(s);
        if (!collapsed.equals(s)) {
            raw.add(new Fix("Remove the doubled operator", collapsed));
        }

        // 3. operator at the end
        String trimmed = stripEndOps(s);
        if (trimmed.length() > 0 && !trimmed.equals(s)) {
            raw.add(new Fix("Remove the operator at the end", trimmed));
        }

        // 4. operator at the start
        String led = stripStartOps(s);
        if (led.length() > 0 && !led.equals(s)) {
            raw.add(new Fix("Remove the operator at the start", led));
        }

        // 5. empty brackets
        if (s.contains("()")) {
            raw.add(new Fix("Remove the empty brackets", s.replace("()", "")));
        }

        // 6. a number with two decimal points
        String dots = fixDoubleDots(s);
        if (!dots.equals(s)) {
            raw.add(new Fix("Remove the extra decimal point", dots));
        }

        // 7. a function typed without brackets
        String wrapped = wrapBareFunction(s);
        if (wrapped != null) {
            raw.add(new Fix("Put the value in brackets", wrapped));
        }

        // 8. a function called with the wrong number of values
        if (err.pos >= 0 && err.pos < s.length()) {
            String name = wordAt(s, err.pos);
            if (name != null && !Character.isLetter(name.charAt(0))) {
                name = null;
            }
            if (name != null && Parser.isFunction(name)) {
                int[] ar = Parser.arity(name);
                String trimmedArgs = trimArgs(s, err.pos, name, ar);
                if (trimmedArgs != null && !trimmedArgs.equals(s)) {
                    raw.add(new Fix(name + " takes " + (ar[0] == ar[1] ? String.valueOf(ar[0]) : (ar[0] + " or " + ar[1]))
                            + (ar[0] == 1 ? " value" : " values"), trimmedArgs));
                }
            }
            // 9. a misspelled name
            if (name != null && !Parser.isFunction(name) && !Parser.isConstant(name)
                    && !"x".equals(name) && !"ans".equals(name)) {
                String near = nearest(name);
                if (near != null) {
                    raw.add(new Fix("Did you mean " + near + "?", s.substring(0, err.pos) + near
                            + s.substring(err.pos + name.length())));
                }
            }
        }

        // 10. a character that does not belong
        if (err.msg != null && err.msg.startsWith("Unexpected character") && err.pos >= 0 && err.pos < s.length()) {
            raw.add(new Fix("Remove the stray character", s.substring(0, err.pos) + s.substring(err.pos + 1)));
        }

        // 11. an = with nothing on one side of it
        int eq = s.indexOf('=');
        if (eq >= 0) {
            String l = s.substring(0, eq).trim();
            String r = s.substring(eq + 1).trim();
            if (l.length() == 0 && r.length() > 0) {
                raw.add(new Fix("Remove the = with nothing before it", r));
            }
            if (r.length() == 0 && l.length() > 0) {
                raw.add(new Fix("Remove the = with nothing after it", l));
            }
        }

        // 12. digits and separators from a keyboard this calculator does not read
        String digits = asciiDigits(s);
        if (!digits.equals(s)) {
            raw.add(new Fix("Use the digits this keypad reads", digits));
        }
        String dotted = plainSeparators(digits);
        if (!dotted.equals(digits)) {
            raw.add(new Fix("Use a decimal point", dotted));
        }

        // keep only the candidates that really work, most likely first, no duplicates
        List<Fix> out = new ArrayList<Fix>();
        for (int i = 0; i < raw.size() && out.size() < 3; i++) {
            Fix f = raw.get(i);
            String cand = f.expr.trim();
            if (cand.length() == 0 || cand.equals(s)) {
                continue;
            }
            boolean dup = false;
            for (int j = 0; j < out.size(); j++) {
                if (out.get(j).expr.equals(cand)) {
                    dup = true;
                    break;
                }
            }
            if (dup) {
                continue;
            }
            if (valid(cand, deg, x, ans)) {
                out.add(new Fix(f.label, cand));
            }
        }
        return out;
    }

    /** Arabic-Indic and Persian digits as the digits this keypad has. */
    static String asciiDigits(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') {
                c = (char) ('0' + (c - '\u0660'));
            } else if (c >= '\u06F0' && c <= '\u06F9') {
                c = (char) ('0' + (c - '\u06F0'));
            }
            b.append(c);
        }
        return b.toString();
    }

    /** A comma or an Arabic separator between two digits, as the decimal point this keypad has. */
    static String plainSeparators(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u066B') {
                c = '.';
            } else if (c == '\u066C') {
                continue;
            } else if (c == ',' || c == '\u060C') {
                boolean digitBefore = i > 0 && Character.isDigit(s.charAt(i - 1));
                boolean digitAfter = i + 1 < s.length() && Character.isDigit(s.charAt(i + 1));
                if (digitBefore && digitAfter) {
                    c = '.';
                }
            }
            b.append(c);
        }
        return b.toString();
    }

    private static boolean valid(String s, boolean deg, double x, Val ans) {
        try {
            Parser.eval(s, deg, x, ans);
            return true;
        } catch (CalcError e) {
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }

    static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            sb.append(s);
        }
        return sb.toString();
    }

    /** Index of the closing bracket that has no opener, or -1. */
    private static int lastUnmatchedClose(String s) {
        int depth = 0;
        int bad = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth < 0) {
                    bad = i;
                    depth = 0;
                }
            }
        }
        return bad;
    }

    private static boolean isOpChar(char c) {
        return c == '+' || c == '-' || c == '*' || c == '/' || c == '^'
                || c == '\u00d7' || c == '\u00f7' || c == '\u2212' || c == '\u00b7';
    }

    private static boolean isTightOp(char c) {
        return c == '*' || c == '/' || c == '^'
                || c == '\u00d7' || c == '\u00f7' || c == '\u00b7';
    }

    private static String collapseOps(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (sb.length() > 0 && isOpChar(c)) {
                char prev = sb.charAt(sb.length() - 1);
                if (isOpChar(prev) && isTightOp(c)) {
                    // "5+*3" becomes "5+3": drop the operator that cannot stand there
                    sb.setLength(sb.length() - 1);
                    sb.append(c);
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static String stripEndOps(String s) {
        int end = s.length();
        while (end > 0 && isOpChar(s.charAt(end - 1))) {
            end--;
        }
        return s.substring(0, end);
    }

    private static String stripStartOps(String s) {
        int st = 0;
        while (st < s.length() && isOpChar(s.charAt(st)) && s.charAt(st) != '-' && s.charAt(st) != '+') {
            st++;
        }
        return s.substring(st);
    }

    private static String fixDoubleDots(String s) {
        StringBuilder sb = new StringBuilder();
        boolean inNum = false;
        boolean sawDot = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean digit = c >= '0' && c <= '9';
            if (digit) {
                inNum = true;
                sb.append(c);
                continue;
            }
            if (c == '.') {
                if (inNum && sawDot) {
                    continue; // drop the second point
                }
                sawDot = inNum;
                inNum = true;
                sb.append(c);
                continue;
            }
            inNum = false;
            sawDot = false;
            sb.append(c);
        }
        return sb.toString();
    }

    /** "sin30" becomes "sin(30)", "cos 45+1" becomes "cos(45)+1". */
    private static String wrapBareFunction(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isLetter(s.charAt(i))) {
                continue;
            }
            int st = i;
            while (i < s.length() && Character.isLetterOrDigit(s.charAt(i))) {
                i++;
            }
            String name = s.substring(st, i).toLowerCase();
            if (!Parser.isFunction(name)) {
                continue;
            }
            int j = i;
            while (j < s.length() && s.charAt(j) == ' ') {
                j++;
            }
            if (j < s.length() && s.charAt(j) == '(') {
                continue;
            }
            if (j >= s.length()) {
                return null;
            }
            int k = j;
            if (s.charAt(k) == '-' || s.charAt(k) == '+') {
                k++;
            }
            int numStart = k;
            while (k < s.length() && ((s.charAt(k) >= '0' && s.charAt(k) <= '9') || s.charAt(k) == '.')) {
                k++;
            }
            if (k > numStart) {
                return s.substring(0, i) + "(" + s.substring(j, k) + ")" + s.substring(k);
            }
            return null;
        }
        return null;
    }

    /** Keeps only the arguments the function accepts. */
    private static String trimArgs(String s, int pos, String name, int[] ar) {
        if (ar == null) {
            return null;
        }
        int open = s.indexOf('(', pos);
        if (open < 0) {
            return null;
        }
        int depth = 0;
        int closeIdx = -1;
        List<Integer> commas = new ArrayList<Integer>();
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    closeIdx = i;
                    break;
                }
            } else if (c == ',' && depth == 1) {
                commas.add(i);
            }
        }
        if (closeIdx < 0) {
            return null;
        }
        List<String> parts = new ArrayList<String>();
        int from = open + 1;
        for (int i = 0; i < commas.size(); i++) {
            parts.add(s.substring(from, commas.get(i)));
            from = commas.get(i) + 1;
        }
        parts.add(s.substring(from, closeIdx));
        int want = Math.min(ar[1], Math.max(ar[0], 1));
        if (parts.size() <= want) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < want; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(parts.get(i).trim());
        }
        return s.substring(0, open + 1) + sb + s.substring(closeIdx);
    }

    private static String wordAt(String s, int pos) {
        int st = pos;
        while (st > 0 && Character.isLetterOrDigit(s.charAt(st - 1))) {
            st--;
        }
        int en = pos;
        while (en < s.length() && Character.isLetterOrDigit(s.charAt(en))) {
            en++;
        }
        if (en <= st) {
            return null;
        }
        return s.substring(st, en).toLowerCase();
    }

    private static String nearest(String name) {
        String best = null;
        int bestD = 3;
        for (int i = 0; i < Parser.FUNCS.length; i++) {
            int d = distance(name, Parser.FUNCS[i]);
            if (d < bestD) {
                bestD = d;
                best = Parser.FUNCS[i];
            }
        }
        for (int i = 0; i < Parser.CONSTS.length; i++) {
            int d = distance(name, Parser.CONSTS[i]);
            if (d < bestD) {
                bestD = d;
                best = Parser.CONSTS[i];
            }
        }
        return best;
    }

    private static int distance(String a, String b) {
        int n = a.length();
        int m = b.length();
        int[] prev = new int[m + 1];
        int[] cur = new int[m + 1];
        for (int j = 0; j <= m; j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int v = Math.min(prev[j] + 1, cur[j - 1] + 1);
                v = Math.min(v, prev[j - 1] + cost);
                cur[j] = v;
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[m];
    }
}
