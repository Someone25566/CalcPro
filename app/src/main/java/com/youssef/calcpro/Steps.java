package com.youssef.calcpro;

import java.util.ArrayList;
import java.util.List;

/**
 * The working of a calculation, as structure rather than prose.
 *
 * Each step says which rule is being applied, what it is applied to, and what that gives.
 * {@link #sentence} turns one step into a sentence in English or Arabic at render time, so
 * there is one set of logic and two languages, never a translation of finished text.
 *
 * It explains what the engine can actually compute: the order of operations over a numeric
 * expression - brackets, powers and roots, multiplication and division, addition and
 * subtraction - and it shows the work a lecturer would show rather than restating the answer:
 * fractions are brought to a common denominator, their numerators added, and the result
 * simplified; a root is explained by the number that produces it. Anything it cannot reduce
 * cleanly returns an empty list, and the app then shows the answer with no written explanation
 * rather than inventing one.
 */
final class Steps {

    enum Rule {BRACKETS, POWERS, ROOT, FUNCTION, MULTIPLY, ADD, COMMON_DENOM, NUMERATORS,
        SIMPLIFY, FRACTION_PRODUCT, CARRIED, MOD}

    static final class Step {
        final Rule rule;
        /** The piece that was worked out, e.g. "3+4". */
        final String before;
        /** What it came to, e.g. "7". */
        final String value;
        /** A number the sentence needs: a common denominator, a divisor, an index. */
        final int extra;
        /** True when the value shown is rounded, so the line says approximately. */
        final boolean approx;

        Step(Rule rule, String before, String value) {
            this(rule, before, value, 0);
        }

        Step(Rule rule, String before, String value, int extra) {
            this(rule, before, value, extra, rounded(value));
        }

        Step(Rule rule, String before, String value, int extra, boolean approx) {
            this.rule = rule;
            this.before = before;
            this.value = value;
            this.extra = extra;
            this.approx = approx;
        }

        /** A long decimal is a rounded one; the page says so rather than claiming equality. */
        private static boolean rounded(String v) {
            int dot = v == null ? -1 : v.indexOf('.');
            return dot >= 0 && v.length() - dot - 1 > 4;
        }

        String mathLine() {
            return left() + (approx ? " \u2248 " : " = ") + right();
        }

        /** The piece being worked out, spaced so stacked fractions never touch. */
        String left() {
            return spaced(before);
        }

        /** What it came to. */
        String right() {
            return spaced(value);
        }
    }

    private Steps() {
    }

    /**
     * Works the expression out one reduction at a time. Empty when there is nothing to explain
     * (a bare number) or when the expression does something this walker does not follow.
     */
    static List<Step> explain(String expr, boolean deg, Val ans) {
        List<Step> out = new ArrayList<Step>();
        if (expr == null) {
            return out;
        }
        List<String> pool = new ArrayList<String>();
        List<String> carried = new ArrayList<String>();
        String s = implicit(expr.replace(" ", ""));
        if (s.length() == 0) {
            return out;
        }
        for (int guard = 0; guard < 40; guard++) {
            int[] at = pick(s);
            if (at == null) {
                break;
            }
            String sub = expand(s.substring(at[0], at[1]), pool);
            // the walker works on a compact string; the parser wants "mod" as its own token
            Engine.Out o = Engine.calc(sub.replace("mod", " mod "), deg, 12, 0, ans);
            if (!o.ok) {
                // Beyond the walker: keep the piece as it stands and carry on with the rest,
                // so one hard part never costs the reader every other step.
                pool.add(sub);
                s = s.substring(0, at[0]) + MARK + (pool.size() - 1) + MARK + s.substring(at[1]);
                String standing = expand(s, pool);
                if (carried.indexOf(standing) < 0) {
                    carried.add(standing);
                }
                continue;
            }
            String raw = o.exact != null && o.exact.length() > 0 ? o.exact : o.text;
            String shown = round4(raw);
            boolean approx = !raw.equals(shown);

            // A sum or difference of fractions is where a student actually gets stuck, so it
            // gets the common denominator, the addition of the numerators, and the reduction.
            List<Step> worked = at[2] == 3 ? fractionSum(sub, shown) : null;
            if (worked != null && worked.size() > 0) {
                out.addAll(worked);
                String last = worked.get(worked.size() - 1).value;
                pool.add(last);
                s = s.substring(0, at[0]) + MARK + (pool.size() - 1) + MARK + s.substring(at[1]);
                continue;
            }
            List<Step> product = at[2] == 2 ? fractionProduct(sub, shown) : null;
            if (product != null && product.size() > 0) {
                out.addAll(product);
                pool.add(product.get(product.size() - 1).value);
                s = s.substring(0, at[0]) + MARK + (pool.size() - 1) + MARK + s.substring(at[1]);
                continue;
            }

            if (shown.equals(sub)) {
                pool.add(shown);
                s = s.substring(0, at[0]) + MARK + (pool.size() - 1) + MARK + s.substring(at[1]);
                continue;
            }
            if (!sameMaths(sub, shown)) {
                out.add(new Step(ruleOf(at[2], sub), sub, shown, 0, approx));
            }
            pool.add(shown);
            s = s.substring(0, at[0]) + MARK + (pool.size() - 1) + MARK + s.substring(at[1]);
            if (out.size() > 30) {
                break;
            }
        }
        boolean left = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '+' || c == '*' || c == '/' || c == '^' || c == '(') {
                left = true;
                break;
            }
            if (c == '-' && i > 0 && !isSign(s, i)) {
                left = true;
                break;
            }
        }
        if (left && carried.isEmpty()) {
            carried.add(expand(s, pool));
        }
        for (int i = 0; i < carried.size(); i++) {
            out.add(new Step(Rule.CARRIED, carried.get(i), carried.get(i)));
        }
        return out;
    }

    /** 2(3+4) and 2π are products; the walker needs the multiplication written out. */
    private static String implicit(String s) {
        StringBuilder b = new StringBuilder(s.length() + 4);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (i > 0) {
                char p = s.charAt(i - 1);
                boolean leftValue = Character.isDigit(p) || p == ')' || p == '\u03c0';
                boolean rightStarts = c == '(' || c == '\u03c0' || (p == ')' && Character.isDigit(c));
                if (leftValue && rightStarts && !(c == '(' && Character.isLetter(p))) {
                    b.append('*');
                }
            }
            b.append(c);
        }
        return b.toString();
    }

    /** Breathing room around the operators, so stacked fractions and the equals never touch. */
    private static String spaced(String s) {
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '+') {
                b.append(" + ");
            } else if (c == '*') {
                b.append(" \u00d7 ");
            } else if (c == 'm' && s.startsWith("mod", i)) {
                b.append(" mod ");
                i += 2;
            } else if (c == '-' && i > 0
                    && (Character.isDigit(s.charAt(i - 1)) || s.charAt(i - 1) == ')')) {
                b.append(" - ");
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }

    /** Four decimal places, which is what the sentence then says out loud. */
    /** "(568318)/(145)" and "568318/145" say the same thing: that is not a step. */
    /** Test hook: the first piece the walker would reduce, for diagnosing a walk. */
    static String debugFirst(String expr) {
        String s = implicit(expr.replace(" ", ""));
        int[] at = pick(s);
        return at == null ? "(none)" : s.substring(at[0], at[1]) + " kind=" + at[2];
    }

    private static boolean sameMaths(String a, String b) {
        return bare(a).equals(bare(b));
    }

    private static String bare(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '(' && c != ')' && c != ' ') {
                b.append(c);
            }
        }
        return b.toString();
    }

    private static String round4(String v) {
        int dot = v == null ? -1 : v.indexOf('.');
        if (dot < 0 || v.length() - dot - 1 <= 4) {
            return v;
        }
        try {
            java.math.BigDecimal d = new java.math.BigDecimal(v);
            return d.setScale(4, java.math.RoundingMode.HALF_UP).toPlainString();
        } catch (RuntimeException e) {
            return v;
        }
    }

    private static Rule ruleOf(int kind, String sub) {
        if (kind == 5) {
            return Rule.MOD;
        }
        if (kind == 3) {
            return Rule.ADD;
        }
        if (kind == 2) {
            return Rule.MULTIPLY;
        }
        if (kind == 1) {
            String name = functionName(sub);
            if (name == null) {
                return Rule.POWERS;
            }
            if (name.equals("sqrt") || name.equals("cbrt") || sub.indexOf('\u221a') >= 0
                    || sub.indexOf('\u221b') >= 0) {
                return Rule.ROOT;
            }
            return Rule.FUNCTION;
        }
        return Rule.BRACKETS;
    }

    // ------------------------------------------------------------------ fractions

    /**
     * The teaching sequence for a sum or difference of two fractions: rewrite both over the
     * smallest common denominator, add the numerators, then reduce. Null when the piece is not
     * two plain fractions, so the caller falls back to the single reduction.
     */
    private static List<Step> fractionSum(String sub, String shown) {
        long[] f = splitFractions(sub, true);
        if (f == null) {
            return null;
        }
        List<Step> out = new ArrayList<Step>();
        long n1 = f[1];
        long d1 = f[2];
        long n2 = f[3];
        long d2 = f[4];
        long lcm = d1 / gcd(Math.abs(d1), d2) * d2;
        String over;
        if (d1 == d2) {
            over = sub;
        } else {
            long c1 = n1 * (lcm / d1);
            long c2 = n2 * (lcm / d2);
            String rewritten = fracText(c1, lcm) + (c2 < 0 ? "-" : "+")
                    + fracText(Math.abs(c2), lcm);
            out.add(new Step(Rule.COMMON_DENOM, sub, rewritten, (int) lcm));
            over = rewritten;
        }
        long sum = n1 * (lcm / d1) + n2 * (lcm / d2);
        String added = fracText(sum, lcm);
        out.add(new Step(Rule.NUMERATORS, over, added, (int) lcm));
        long g = gcd(Math.abs(sum), lcm);
        if (g > 1) {
            out.add(new Step(Rule.SIMPLIFY, added, fracText(sum / g, lcm / g), (int) g));
        }
        return out;
    }

    /**
     * Finds where two fractions meet: the operator with a plain fraction on each side.
     * Returns {cut, numerator1, denominator1, numerator2, denominator2}, or null.
     */
    private static long[] splitFractions(String sub, boolean sum) {
        for (int i = 1; i < sub.length(); i++) {
            char c = sub.charAt(i);
            boolean ok = sum ? (c == '+' || c == '-')
                    : (c == '*' || c == '\u00d7' || c == '/' || c == '\u00f7');
            if (!ok) {
                continue;
            }
            long[] l = frac(sub.substring(0, i));
            long[] r = frac(sum ? sub.substring(i) : sub.substring(i + 1));
            if (l == null || r == null) {
                continue;
            }
            if (sum && l[1] == 1 && r[1] == 1) {
                continue;
            }
            if (!sum && (l[1] == 1 || r[1] == 1)) {
                continue;
            }
            return new long[]{i, l[0], l[1], r[0], r[1]};
        }
        return null;
    }

    /** The teaching sequence for a product of two fractions: top by top, bottom by bottom. */
    private static List<Step> fractionProduct(String sub, String shown) {
        long[] f = splitFractions(sub, false);
        if (f == null) {
            return null;
        }
        List<Step> out = new ArrayList<Step>();
        long n = f[1] * f[3];
        long d = f[2] * f[4];
        String made = fracText(n, d);
        out.add(new Step(Rule.FRACTION_PRODUCT, sub, made, 0));
        long g = gcd(Math.abs(n), d);
        if (g > 1) {
            out.add(new Step(Rule.SIMPLIFY, made, fracText(n / g, d / g), (int) g));
        }
        return out;
    }

    /** "-3/4" or "5" as {numerator, denominator}, or null when the text is not a plain fraction. */
    private static long[] frac(String t) {
        if (t == null || t.length() == 0) {
            return null;
        }
        String s = t.trim();
        if (s.startsWith("+")) {
            s = s.substring(1);
        }
        int slash = s.indexOf('/');
        if (slash < 0) {
            if (!isInt(s)) {
                return null;
            }
            return new long[]{Long.parseLong(s), 1};
        }
        if (slash == 0 || slash == s.length() - 1) {
            return null;
        }
        String a = s.substring(0, slash);
        String b = s.substring(slash + 1);
        if (!isInt(a) || !isInt(b)) {
            return null;
        }
        long d = Long.parseLong(b);
        if (d == 0) {
            return null;
        }
        return new long[]{Long.parseLong(a), d};
    }

    private static boolean isInt(String s) {
        if (s.length() == 0) {
            return false;
        }
        int i = s.charAt(0) == '-' ? 1 : 0;
        if (i >= s.length()) {
            return false;
        }
        for (; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(c >= '0' && c <= '9')) {
                return false;
            }
        }
        return true;
    }

    private static String fracText(long n, long d) {
        if (d == 1) {
            return Long.toString(n);
        }
        return n + "/" + d;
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

    // ------------------------------------------------------------------ walking

    /** A substituted value is held behind this marker so it is never reduced twice. */
    private static final char MARK = '\u00a7';

    private static String expand(String s, List<String> pool) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == MARK) {
                int j = s.indexOf(MARK, i + 1);
                if (j > i) {
                    try {
                        b.append(pool.get(Integer.parseInt(s.substring(i + 1, j))));
                    } catch (RuntimeException e) {
                        b.append(s, i, j + 1);
                    }
                    i = j;
                    continue;
                }
            }
            b.append(c);
        }
        return b.toString();
    }

    private static boolean isMarked(String s, int i) {
        return s.charAt(i) == MARK && s.indexOf(MARK, i + 1) > i;
    }

    /** The functions the engine knows, longest first so "asin" wins over "sin". */
    private static final String[] NAMES = {"asin", "acos", "atan", "sinh", "cosh", "tanh",
        "sqrt", "cbrt", "log10", "log2", "log", "ln", "exp", "abs", "sin", "cos", "tan"};

    /**
     * Finds the next piece to reduce: the highest-precedence operation at the deepest bracket
     * level. Returns {start, end, kind} or null when the string is a single value.
     */
    private static int[] pick(String s) {
        int depth = 0;
        int deepest = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                depth++;
                if (depth > deepest) {
                    deepest = depth;
                }
            } else if (c == ')') {
                depth--;
            } else if (c == MARK) {
                int j = s.indexOf(MARK, i + 1);
                if (j > i) {
                    i = j;
                }
            }
        }
        for (int want = deepest; want >= 0; want--) {
            int[] fn = functionAt(s, want);
            if (fn != null) {
                return fn;
            }
            for (int kind = 1; kind < 4; kind++) {
                int hit = -1;
                boolean modHit = false;
                int d = 0;
                for (int i = 0; i < s.length(); i++) {
                    char c = s.charAt(i);
                    if (c == '(') {
                        d++;
                        continue;
                    }
                    if (c == ')') {
                        d--;
                        continue;
                    }
                    if (c == MARK) {
                        int j = s.indexOf(MARK, i + 1);
                        if (j > i) {
                            i = j;
                        }
                        continue;
                    }
                    if (d != want) {
                        continue;
                    }
                    if (kind == 1) {
                        if (c == '^' || c == '\u221a' || c == '\u221b') {
                            hit = i;
                            break;
                        }
                    } else if (kind == 2) {
                        if ((c == '*' || c == '/' || c == '\u00d7' || c == '\u00f7') && i > 0) {
                            hit = i;
                            break;
                        }
                        if (c == 'm' && s.startsWith("mod", i) && i > 0) {
                            hit = i;
                            modHit = true;
                            break;
                        }
                    } else {
                        if ((c == '+' || c == '-') && i > 0 && !isSign(s, i)) {
                            hit = i;
                            break;
                        }
                    }
                }
                if (hit < 0) {
                    continue;
                }
                if (modHit) {
                    int left = leftStart(s, hit, true);
                    int right = rightEnd(s, hit + 3, false);
                    if (left >= 0 && right > hit + 3) {
                        return new int[]{left, right, 5};
                    }
                    continue;
                }
                int[] span = span(s, hit, kind);
                if (span != null) {
                    return span;
                }
            }
            // a bracket group at the deepest level that still has an operation inside it
            if (deepest > 0) {
                int open = s.lastIndexOf('(', s.length() - 1);
                if (open >= 0) {
                    int close = matchForward(s, open);
                    if (close > open + 1) {
                        int[] inner = pick(s.substring(open + 1, close));
                        if (inner != null) {
                            return new int[]{open + 1 + inner[0], open + 1 + inner[1], inner[2]};
                        }
                    }
                }
            }
        }
        return null;
    }

    /** A whole function call such as "sqrt(9)" at the given bracket level, or null. */
    private static int[] functionAt(String s, int want) {
        int d = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                d++;
                continue;
            }
            if (c == ')') {
                d--;
                continue;
            }
            if (c == MARK) {
                int j = s.indexOf(MARK, i + 1);
                if (j > i) {
                    i = j;
                }
                continue;
            }
            if (d != want || !Character.isLetter(c)) {
                continue;
            }
            for (int k = 0; k < NAMES.length; k++) {
                String name = NAMES[k];
                int end = i + name.length();
                if (end < s.length() && s.startsWith(name, i) && s.charAt(end) == '(') {
                    int close = matchForward(s, end);
                    if (close > end + 1) {
                        return new int[]{i, close + 1, 1};
                    }
                }
            }
        }
        return null;
    }


    /** "a mod b" at the given bracket level: the word is an operator, not a function. */
    private static int[] modAt(String s, int want) {
        int d = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                d++;
                continue;
            }
            if (c == ')') {
                d--;
                continue;
            }
            if (c == MARK) {
                int j = s.indexOf(MARK, i + 1);
                if (j > i) {
                    i = j;
                }
                continue;
            }
            if (d != want || !s.startsWith("mod", i)) {
                continue;
            }
            int before = i - 1;
            int after = i + 3;
            if (before < 0 || after >= s.length()) {
                continue;
            }
            int left = leftStart(s, i, true);
            // the divisor is the number straight after "mod"; a following / is another step
            int right = rightEnd(s, after, false);
            if (left >= 0 && right > after) {
                return new int[]{left, right, 5};
            }
        }
        return null;
    }

    private static String functionName(String sub) {
        for (int k = 0; k < NAMES.length; k++) {
            if (sub.startsWith(NAMES[k] + "(")) {
                return NAMES[k];
            }
        }
        return null;
    }

    private static boolean isSign(String s, int i) {
        char c = s.charAt(i);
        if (c != '+' && c != '-') {
            return false;
        }
        char prev = s.charAt(i - 1);
        return prev == '(' || prev == '+' || prev == '-' || prev == '*' || prev == '/'
                || prev == '^';
    }

    private static int matchForward(String s, int open) {
        int d = 0;
        for (int i = open; i < s.length(); i++) {
            if (s.charAt(i) == '(') {
                d++;
            } else if (s.charAt(i) == ')') {
                d--;
                if (d == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** The two operands around the operator at i, as a span of the string. */
    private static int[] span(String s, int i, int kind) {
        char op = s.charAt(i);
        if (kind == 1 && (op == '\u221a' || op == '\u221b')) {
            int right = rightEnd(s, i + 1, true);
            return right < 0 ? null : new int[]{i, right, 1};
        }
        boolean frac = kind != 1;
        int left = leftStart(s, i, frac);
        int right = rightEnd(s, i + 1, frac);
        if (left < 0 || right < 0 || right <= i + 1) {
            return null;
        }
        return new int[]{left, right, kind};
    }

    private static int leftStart(String s, int op, boolean acrossFraction) {
        int i = op - 1;
        if (i < 0) {
            return -1;
        }
        if (s.charAt(i) == MARK) {
            int j = s.lastIndexOf(MARK, i - 1);
            if (j >= 0) {
                return j;
            }
        }
        if (s.charAt(i) == ')') {
            int d = 0;
            for (; i >= 0; i--) {
                if (s.charAt(i) == ')') {
                    d++;
                } else if (s.charAt(i) == '(') {
                    d--;
                    if (d == 0) {
                        i--;
                        break;
                    }
                }
            }
            if (i < 0) {
                return 0;
            }
        }
        while (i >= 0 && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '.'
                || s.charAt(i) == ')' || s.charAt(i) == '!')) {
            if (i >= 2 && s.startsWith("mod", i - 2) && i - 2 > 0) {
                return i + 1;
            }
            if (s.charAt(i) == ')') {
                break;
            }
            i--;
        }
        if (acrossFraction && i >= 0 && s.charAt(i) == '/') {
            i--;
            while (i >= 0 && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
                i--;
            }
        }
        return i + 1;
    }

    private static int rightEnd(String s, int from, boolean acrossFraction) {
        int i = from;
        if (i >= s.length()) {
            return -1;
        }
        if (s.charAt(i) == MARK) {
            int j = s.indexOf(MARK, i + 1);
            if (j > i) {
                return j + 1;
            }
        }
        while (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) {
            i++;
        }
        if (i >= s.length()) {
            return -1;
        }
        if (s.charAt(i) == '(') {
            int close = matchForward(s, i);
            return close < 0 ? -1 : close + 1;
        }
        while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '.')) {
            if (s.startsWith("mod", i)) {
                break;
            }
            i++;
        }
        while (i < s.length() && s.charAt(i) == '!') {
            i++;
        }
        if (acrossFraction && i < s.length() && s.charAt(i) == '/') {
            i++;
            while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
                i++;
            }
        }
        return i;
    }

    // ------------------------------------------------------------------ words

    /**
     * One step as a sentence, in the language asked for. When the step is the whole problem
     * there is nothing to order and nothing to derive, so the sentence says what the operation
     * means instead of reciting a rule about precedence.
     */
    static String sentence(Step st, boolean arabic, boolean alone) {
        if (alone) {
            return aloneSentence(st, arabic);
        }
        return sentence(st, arabic);
    }

    private static String aloneSentence(Step st, boolean arabic) {
        boolean sum = st.before.indexOf('+') > 0;
        if (st.rule == Rule.ADD && sum) {
            return arabic
                    ? "\u0647\u0630\u0647 \u0639\u0645\u0644\u064a\u0629 \u062c\u0645\u0639: \u0646\u0636\u0645 \u0627\u0644\u0645\u0642\u062f\u0627\u0631\u064a\u0646 \u0625\u0644\u0649 \u0628\u0639\u0636\u0647\u0645\u0627 \u0641\u064a\u0635\u064a\u0631\u0627\u0646 \u0645\u0642\u062f\u0627\u0631\u064b\u0627 \u0648\u0627\u062d\u062f\u064b\u0627 \u0647\u0648 " + st.value + "."
                    : "This is addition: the two amounts are counted together into one total, and that total is " + st.value + ".";
        }
        if (st.rule == Rule.ADD) {
            return arabic
                    ? "\u0647\u0630\u0647 \u0639\u0645\u0644\u064a\u0629 \u0637\u0631\u062d: \u0646\u0623\u062e\u0630 \u0645\u0642\u062f\u0627\u0631\u064b\u0627 \u0645\u0646 \u0645\u0642\u062f\u0627\u0631\u060c \u0641\u064a\u062a\u0628\u0642\u0649 " + st.value + "."
                    : "This is subtraction: one amount is taken away from the other, which leaves " + st.value + ".";
        }
        if (st.rule == Rule.MULTIPLY) {
            return arabic
                    ? "\u0647\u0630\u0647 \u0639\u0645\u0644\u064a\u0629 \u0636\u0631\u0628\u060c \u0648\u0627\u0644\u0636\u0631\u0628 \u062c\u0645\u0639 \u0645\u062a\u0643\u0631\u0631: \u0646\u0623\u062e\u0630 \u0627\u0644\u0645\u0642\u062f\u0627\u0631 \u0646\u0641\u0633\u0647 \u0639\u062f\u0629 \u0645\u0631\u0627\u062a\u060c \u0641\u064a\u0643\u0648\u0646 \u0627\u0644\u0646\u0627\u062a\u062c " + st.value + "."
                    : "This is multiplication: it is repeated addition, the same amount taken several times, and the total is " + st.value + ".";
        }
        return sentence(st, arabic);
    }

    /** One step as a sentence, in the language asked for. */
    static String sentence(Step st, boolean arabic) {
        switch (st.rule) {
            case BRACKETS:
                return arabic ? "\u0646\u0628\u062f\u0623 \u0628\u0645\u0627 \u062f\u0627\u062e\u0644 \u0627\u0644\u0623\u0642\u0648\u0627\u0633\u060c \u0641\u0645\u0627 \u0628\u064a\u0646 \u0627\u0644\u0642\u0648\u0633\u064a\u0646 \u064a\u064f\u062d\u0633\u0628 \u0642\u0628\u0644 \u063a\u064a\u0631\u0647."
                        : "The brackets come first, because everything inside them is worked out before what surrounds them.";
            case POWERS:
                return powerSentence(st, arabic);
            case ROOT:
                return rootSentence(st, arabic);
            case FUNCTION:
                return functionSentence(st, arabic);
            case MULTIPLY:
                return binarySentence(st, arabic);
            case COMMON_DENOM:
                return arabic
                        ? "\u0627\u0644\u0645\u0642\u0627\u0645\u0627\u0646 \u0645\u062e\u062a\u0644\u0641\u0627\u0646\u060c \u0641\u0644\u0627 \u0628\u062f \u0645\u0646 \u062a\u0648\u062d\u064a\u062f\u0647\u0645\u0627 \u0642\u0628\u0644 \u0627\u0644\u062c\u0645\u0639. \u0623\u0635\u063a\u0631 \u0639\u062f\u062f \u064a\u0642\u0628\u0644 \u0627\u0644\u0642\u0633\u0645\u0629 \u0639\u0644\u0649 \u0627\u0644\u0645\u0642\u0627\u0645\u064a\u0646 \u0647\u0648 " + st.extra + "\u060c \u0641\u0646\u0643\u062a\u0628 \u0627\u0644\u0643\u0633\u0631\u064a\u0646 \u0641\u0648\u0642\u0647."
                        : "The denominators are different, so the fractions are put over the smallest number both divide into, which is " + st.extra + ".";
            case NUMERATORS:
                return arabic
                        ? "\u0635\u0627\u0631 \u0627\u0644\u0645\u0642\u0627\u0645\u0627\u0646 \u0645\u062a\u0633\u0627\u0648\u064a\u064a\u0646\u060c \u0641\u0646\u062c\u0645\u0639 \u0627\u0644\u0628\u0633\u0637\u064a\u0646 \u0648\u0646\u064f\u0628\u0642\u064a \u0627\u0644\u0645\u0642\u0627\u0645 " + st.extra + " \u0643\u0645\u0627 \u0647\u0648."
                        : "The denominators now match, so the numerators are added and the denominator " + st.extra + " stays as it is.";
            case SIMPLIFY:
                return arabic
                        ? "\u0646\u062e\u062a\u0635\u0631 \u0627\u0644\u0646\u0627\u062a\u062c: \u0646\u0642\u0633\u0645 \u0627\u0644\u0628\u0633\u0637 \u0648\u0627\u0644\u0645\u0642\u0627\u0645 \u0639\u0644\u0649 " + st.extra + "."
                        : "Then it is reduced: the top and bottom both divide by " + st.extra + ", so both are divided by it.";
            case FRACTION_PRODUCT:
                return arabic ? "\u0646\u0636\u0631\u0628 \u0628\u0633\u0637 \u0627\u0644\u0643\u0633\u0631 \u0627\u0644\u0623\u0648\u0644 \u0641\u064a \u0628\u0633\u0637 \u0627\u0644\u062b\u0627\u0646\u064a\u060c \u0648\u0645\u0642\u0627\u0645 \u0627\u0644\u0623\u0648\u0644 \u0641\u064a \u0645\u0642\u0627\u0645 \u0627\u0644\u062b\u0627\u0646\u064a."
                        : "Multiply top by top and bottom by bottom.";
            case MOD:
                return modSentence(st, arabic);
            case CARRIED:
                return arabic ? "\u0647\u0630\u0627 \u0627\u0644\u062c\u0632\u0621 \u064a\u0628\u0642\u0649 \u0643\u0645\u0627 \u0647\u0648\u060c \u0641\u0627\u0644\u0634\u0631\u062d \u0647\u0646\u0627 \u0644\u0627 \u064a\u062f\u062e\u0644 \u0641\u064a \u062a\u0641\u0627\u0635\u064a\u0644\u0647."
                        : "The steps above are the working. What remains, shown here as it stands, is evaluated in one go.";
            default:
                return binarySentence(st, arabic);
        }
    }


    /**
     * What this particular step does with its two sides. Every sentence names the operation and
     * the two values, so nothing is said that is not true of the step in front of the reader.
     */
    private static String binarySentence(Step st, boolean arabic) {
        String before = st.before;
        int at = -1;
        char op = 0;
        int depth = 0;
        // the operation the step is really about: addition and subtraction bind loosest, so
        // they are what a step containing them is doing, not the division inside a fraction
        for (int pass = 0; pass < 2 && at < 0; pass++) {
            depth = 0;
            for (int i = 0; i < before.length(); i++) {
                char c = before.charAt(i);
                if (c == '(') {
                    depth++;
                    continue;
                }
                if (c == ')') {
                    depth--;
                    continue;
                }
                if (depth != 0 || i == 0) {
                    continue;
                }
                boolean loose = c == '+' || c == '-';
                boolean tight = c == '*' || c == '\u00d7' || c == '/' || c == '\u00f7';
                if ((pass == 0 && loose) || (pass == 1 && tight)) {
                    at = i;
                    op = c;
                    break;
                }
            }
        }
        if (at < 0) {
            return arabic ? "\u064a\u064f\u062d\u0633\u0628 \u0647\u0630\u0627 \u0627\u0644\u062c\u0632\u0621 \u0643\u0645\u0627 \u0647\u0648." : "This part is worked out as it stands.";
        }
        String l = shorten(before.substring(0, at));
        String r = shorten(before.substring(at + 1));
        boolean fact = before.indexOf('!') >= 0;
        boolean exact = st.value != null && st.value.indexOf('/') >= 0;
        StringBuilder b = new StringBuilder();
        if (arabic) {
            if (op == '+') {
                b.append("\u0646\u062c\u0645\u0639 ").append(l).append(" \u0648").append(r)
                        .append(" \u0645\u0639\u064b\u0627.");
            } else if (op == '-') {
                b.append("\u0646\u0637\u0631\u062d ").append(r).append(" \u0645\u0646 ").append(l)
                        .append(".");
            } else if (op == '*' || op == '\u00d7') {
                b.append("\u0646\u0636\u0631\u0628 ").append(l).append(" \u0641\u064a ").append(r)
                        .append(".");
            } else {
                b.append("\u0646\u0642\u0633\u0645 ").append(l).append(" \u0639\u0644\u0649 ").append(r)
                        .append(".");
            }
            if (fact) {
                b.append(" \u0648\u0627\u0644\u0645\u0636\u0631\u0648\u0628 \u064a\u0639\u0646\u064a \u0636\u0631\u0628 \u0643\u0644 \u0627\u0644\u0623\u0639\u062f\u0627\u062f \u0627\u0644\u0635\u062d\u064a\u062d\u0629 \u062d\u062a\u0649 \u0647\u0630\u0627 \u0627\u0644\u0639\u062f\u062f.");
            }
            if (exact) {
                b.append(" \u0627\u0644\u0646\u0627\u062a\u062c \u0645\u0643\u062a\u0648\u0628 \u0643\u0643\u0633\u0631 \u062f\u0642\u064a\u0642 \u0644\u0623\u0646 \u0627\u0644\u0642\u0633\u0645\u0629 \u0644\u0627 \u062a\u0646\u062a\u0647\u064a.");
            }
        } else {
            if (op == '+') {
                b.append(l).append(" and ").append(r).append(" are added together.");
            } else if (op == '-') {
                b.append(r).append(" is taken away from ").append(l).append(".");
            } else if (op == '*' || op == '\u00d7') {
                b.append(l).append(" and ").append(r).append(" are multiplied.");
            } else {
                b.append(l).append(" is divided by ").append(r).append(".");
            }
            if (fact) {
                String f = whichFactorial(before);
                b.append(" A factorial multiplies every whole number up to it, so ").append(f)
                        .append(" is ").append(f.replace("!", "")).append(" \u00d7 ")
                        .append(next(f)).append(" \u00d7 ... \u00d7 1.");
            }
            if (exact) {
                b.append(" The result is kept exact as a fraction because the division does not come out even.");
            }
        }
        return b.toString();
    }


    /** The factorial actually written in this step, e.g. "18!" in "18!/(41845579776000)". */
    private static String whichFactorial(String s) {
        for (int i = 1; i < s.length(); i++) {
            if (s.charAt(i) == '!') {
                int j = i - 1;
                while (j >= 0 && Character.isDigit(s.charAt(j))) {
                    j--;
                }
                if (j < i - 1) {
                    return s.substring(j + 1, i + 1);
                }
            }
        }
        return "n!";
    }

    /** One less than a factorial's number, for the written-out form. */
    private static String next(String f) {
        try {
            return Integer.toString(Integer.parseInt(f.replace("!", "")) - 1);
        } catch (RuntimeException e) {
            return "...";
        }
    }

    /** A side of a step, short enough to sit inside a sentence. */
    private static String shorten(String s) {
        String t = s.trim();
        while (t.startsWith("(") && t.endsWith(")") && t.length() > 2) {
            t = t.substring(1, t.length() - 1).trim();
        }
        if (t.length() > 16) {
            t = t.substring(0, 15) + "\u2026";
        }
        return t;
    }

    /** "2^3 = 8" explained by writing the multiplication out. */
    private static String powerSentence(Step st, boolean arabic) {
        int hat = st.before.indexOf('^');
        String base = hat > 0 ? st.before.substring(0, hat) : null;
        String exp = hat > 0 ? st.before.substring(hat + 1) : null;
        String expansion = null;
        if (base != null && exp != null && isInt(base) && isInt(exp)) {
            int e = Integer.parseInt(exp);
            if (e >= 2 && e <= 8) {
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < e; i++) {
                    if (i > 0) {
                        b.append(" \u00d7 ");
                    }
                    b.append(base);
                }
                expansion = b.toString();
            }
        }
        if (expansion != null) {
            return arabic
                    ? "\u0627\u0644\u0623\u0633 " + exp + " \u064a\u0639\u0646\u064a \u0636\u0631\u0628 \u0627\u0644\u0623\u0633\u0627\u0633 \u0641\u064a \u0646\u0641\u0633\u0647 \u0647\u0630\u0627 \u0627\u0644\u0639\u062f\u062f \u0645\u0646 \u0627\u0644\u0645\u0631\u0627\u062a: " + expansion + " = " + st.value + "."
                    : "A power is the base multiplied by itself: " + expansion + " = " + st.value + ".";
        }
        if (base != null && exp != null) {
            return arabic
                    ? base + " \u0645\u0631\u0641\u0648\u0639\u0629 \u0644\u0644\u0642\u0648\u0629 " + exp + "\u060c \u0623\u064a \u0623\u0646\u0647\u0627 \u0645\u0636\u0631\u0648\u0628\u0629 \u0641\u064a \u0646\u0641\u0633\u0647\u0627 " + exp + " \u0645\u0631\u0627\u062a\u060c \u0641\u064a\u0643\u0648\u0646 \u0627\u0644\u0646\u0627\u062a\u062c " + st.value + "."
                    : base + " is multiplied by itself " + exp + " times, which gives " + st.value + ".";
        }
        return arabic
                ? "\u0627\u0644\u0623\u0633 \u064a\u0639\u0646\u064a \u0636\u0631\u0628 \u0627\u0644\u0623\u0633\u0627\u0633 \u0641\u064a \u0646\u0641\u0633\u0647."
                : "A power is the base multiplied by itself.";
    }

    /** "sqrt(9) = 3" explained by the number that produces it. */
    private static String rootSentence(Step st, boolean arabic) {
        String sub = st.before;
        String name = functionName(sub);
        String inner = null;
        int index = 2;
        if (name != null) {
            int open = sub.indexOf('(');
            int close = sub.lastIndexOf(')');
            if (open >= 0 && close > open) {
                inner = sub.substring(open + 1, close);
            }
            if (name.equals("cbrt")) {
                index = 3;
            }
        } else {
            int at = sub.indexOf('\u221a');
            if (at >= 0) {
                inner = sub.substring(at + 1);
            }
            if (sub.indexOf('\u221b') >= 0) {
                index = 3;
                inner = sub.substring(sub.indexOf('\u221b') + 1);
            }
        }
        if (inner == null) {
            return arabic
                    ? "\u0627\u0644\u062c\u0630\u0631 \u064a\u0628\u062d\u062b \u0639\u0646 \u0627\u0644\u0639\u062f\u062f \u0627\u0644\u0630\u064a \u064a\u0639\u0637\u064a \u0647\u0630\u0647 \u0627\u0644\u0642\u064a\u0645\u0629 \u0625\u0630\u0627 \u0636\u064f\u0631\u0628 \u0641\u064a \u0646\u0641\u0633\u0647."
                    : "A root asks which number produces the value underneath when multiplied by itself.";
        }
        String v = st.value;
        if (index == 2 && st.approx) {
            return arabic
                    ? "\u0627\u0644\u062c\u0630\u0631 \u0627\u0644\u062a\u0631\u0628\u064a\u0639\u064a \u064a\u0628\u062d\u062b \u0639\u0646 \u0627\u0644\u0639\u062f\u062f \u0627\u0644\u0630\u064a \u0625\u0630\u0627 \u0636\u064f\u0631\u0628 \u0641\u064a \u0646\u0641\u0633\u0647 \u0643\u0627\u0646 \u0627\u0644\u0646\u0627\u062a\u062c " + inner + "\u060c \u0648\u0647\u0648 \u0644\u064a\u0633 \u0639\u062f\u062f\u064b\u0627 \u0635\u062d\u064a\u062d\u064b\u0627: \u0642\u064a\u0645\u062a\u0647 \u0646\u062d\u0648 " + v + " \u0645\u0642\u0631\u0651\u0628\u0629 \u0625\u0644\u0649 \u0623\u0631\u0628\u0639 \u062e\u0627\u0646\u0627\u062a \u0639\u0634\u0631\u064a\u0629\u060c \u0648" + v + " \u00d7 " + v + " \u2248 " + inner + "."
                    : "A square root asks which number multiplied by itself gives " + inner + ". It is not a whole number: it is about " + v + ", rounded to four decimal places, and " + v + " \u00d7 " + v + " \u2248 " + inner + ".";
        }
        if (index == 2) {
            return arabic
                    ? "\u0627\u0644\u062c\u0630\u0631 \u0627\u0644\u062a\u0631\u0628\u064a\u0639\u064a \u064a\u0628\u062d\u062b \u0639\u0646 \u0627\u0644\u0639\u062f\u062f \u0627\u0644\u0630\u064a \u0625\u0630\u0627 \u0636\u064f\u0631\u0628 \u0641\u064a \u0646\u0641\u0633\u0647 \u0643\u0627\u0646 \u0627\u0644\u0646\u0627\u062a\u062c " + inner + "\u060c \u0648\u0647\u0630\u0627 \u0627\u0644\u0639\u062f\u062f \u0647\u0648 " + v + "\u060c \u0644\u0623\u0646 " + v + " \u00d7 " + v + " = " + inner + "."
                    : "A square root asks which number multiplied by itself gives " + inner + ". That number is " + v + ", because " + v + " \u00d7 " + v + " = " + inner + ".";
        }
        return arabic
                ? "\u0627\u0644\u062c\u0630\u0631 \u0627\u0644\u062a\u0643\u0639\u064a\u0628\u064a \u064a\u0628\u062d\u062b \u0639\u0646 \u0627\u0644\u0639\u062f\u062f \u0627\u0644\u0630\u064a \u0625\u0630\u0627 \u0636\u064f\u0631\u0628 \u0641\u064a \u0646\u0641\u0633\u0647 \u062b\u0644\u0627\u062b \u0645\u0631\u0627\u062a \u0643\u0627\u0646 \u0627\u0644\u0646\u0627\u062a\u062c " + inner + "\u060c \u0648\u0647\u0630\u0627 \u0627\u0644\u0639\u062f\u062f \u0647\u0648 " + v + "\u060c \u0644\u0623\u0646 " + v + " \u00d7 " + v + " \u00d7 " + v + " = " + inner + "."
                : "A cube root asks which number multiplied by itself three times gives " + inner + ". That number is " + v + ", because " + v + " \u00d7 " + v + " \u00d7 " + v + " = " + inner + ".";
    }


    /**
     * A modulo worked the way it is taught: how many whole times the divisor goes in, what that
     * product comes to, and what is left over.
     */
    private static String modSentence(Step st, boolean arabic) {
        String b = st.before;
        int at = b.indexOf("mod");
        if (at < 0) {
            return arabic ? "\u0627\u0644\u0628\u0627\u0642\u064a \u0628\u0639\u062f \u0627\u0644\u0642\u0633\u0645\u0629." : "The remainder after division.";
        }
        String left = b.substring(0, at).trim();
        String right = b.substring(at + 3).trim();
        String rem = st.value;
        String quotient = "";
        String product = "";
        try {
            java.math.BigDecimal a = new java.math.BigDecimal(bare(left));
            java.math.BigDecimal d = new java.math.BigDecimal(bare(right));
            java.math.BigDecimal r = new java.math.BigDecimal(bare(rem));
            java.math.BigDecimal q = a.subtract(r).divide(d, 0, java.math.RoundingMode.DOWN);
            quotient = q.toPlainString();
            product = q.multiply(d).toPlainString();
        } catch (RuntimeException e) {
            quotient = "";
        }
        if (quotient.length() == 0) {
            return arabic ? "\u0627\u0644\u0628\u0627\u0642\u064a \u0628\u0639\u062f \u0627\u0644\u0642\u0633\u0645\u0629." : "The remainder after division.";
        }
        return arabic
                ? "\u0627\u0644\u0645\u0642\u064a\u0627\u0633 (mod) \u064a\u0633\u0623\u0644 \u0639\u0646 \u0627\u0644\u0628\u0627\u0642\u064a \u0628\u0639\u062f \u0623\u062e\u0630 \u0623\u0643\u0628\u0631 \u0639\u062f\u062f \u0635\u062d\u064a\u062d \u0645\u0646 " + left + " \u0645\u0646 " + right + ": \u0627\u0644\u0639\u062f\u062f " + quotient
                        + " \u064a\u062f\u062e\u0644 \u0641\u064a \u0627\u0644\u0645\u0642\u0633\u0648\u0645 " + product + " \u0645\u0631\u0629\u060c \u0648" + left + " \u00d7 "
                        + rem + " = ..."
                : "Modulo asks what is left over after taking out as many whole " + right
                        + " as will fit: " + right + " goes into " + left + " " + quotient
                        + " whole times, " + quotient + " \u00d7 " + right + " = " + product
                        + ", and " + left + " \u2212 " + product + " leaves " + rem + ".";
    }

    /** A function the engine evaluates numerically. */
    private static String functionSentence(Step st, boolean arabic) {
        String name = functionName(st.before);
        if (name == null) {
            name = "f";
        }
        return arabic
                ? "\u0646\u062d\u0633\u0628 \u0627\u0644\u062f\u0627\u0644\u0629 " + name + " \u0639\u0646\u062f \u0647\u0630\u0647 \u0627\u0644\u0642\u064a\u0645\u0629\u060c \u0641\u064a\u0643\u0648\u0646 \u0646\u0627\u062a\u062c\u0647\u0627 " + st.value + "."
                : "The function " + name + " is evaluated at this value, and gives " + st.value + ".";
    }

    /**
     * What the page says under the working when there are no steps: either the expression is
     * already a number, or it uses a form the walker does not follow. A page never leaves the
     * reader with an answer and no explanation at all.
     */
    static String note(String expr, boolean arabic) {
        String e = expr == null ? "" : expr.replace(" ", "");
        boolean bare = e.length() > 0;
        for (int i = 0; i < e.length(); i++) {
            char c = e.charAt(i);
            if (!(Character.isDigit(c) || c == '.' || c == '-'
                    || (c >= '\u0660' && c <= '\u0669'))) {
                bare = false;
                break;
            }
        }
        if (bare) {
            return arabic ? "\u0627\u0644\u062a\u0639\u0628\u064a\u0631 \u0646\u0641\u0633\u0647 \u0639\u062f\u062f\u060c \u0641\u0644\u0627 \u0634\u064a\u0621 \u064a\u064f\u062d\u0633\u0628\u060c \u0648\u0627\u0644\u0646\u0627\u062a\u062c \u0647\u0648 \u0647\u0630\u0627 \u0627\u0644\u0639\u062f\u062f."
                    : "The expression is already a number, so there is nothing to work out: the answer is that number itself.";
        }
        return arabic ? "\u0627\u0644\u0646\u0627\u062a\u062c \u0645\u0639\u0631\u0648\u0636 \u0623\u0639\u0644\u0627\u0647\u060c \u0648\u0647\u0630\u0627 \u0627\u0644\u062a\u0639\u0628\u064a\u0631 \u064a\u062d\u062a\u0648\u064a \u0639\u0644\u0649 \u0635\u064a\u063a\u0629 \u0644\u0627 \u064a\u063a\u0637\u064a\u0647\u0627 \u0634\u0631\u062d \u0627\u0644\u062e\u0637\u0648\u0627\u062a \u0628\u0639\u062f."
                : "The answer is shown above. This expression uses a form that the step-by-step working does not cover yet.";
    }
}
