package com.youssef.calcpro;

import java.util.ArrayList;
import java.util.List;

/**
 * Recursive-descent parser and evaluator.
 *
 * Understands implicit multiplication, precedence, unary minus, nested brackets,
 * postfix factorial and percent, constants, and function calls with arity checks.
 * Every failure is a positioned {@link CalcError} so the repair pass can point at it.
 */
final class Parser {

    private static final int NUM = 0;
    private static final int NAME = 1;
    private static final int OP = 2;
    private static final int LP = 3;
    private static final int RP = 4;
    private static final int COMMA = 5;
    private static final int END = 6;

    private static final class Tok {
        final int t;
        final String s;
        final int pos;
        final int len;

        Tok(int t, String s, int pos, int len) {
            this.t = t;
            this.s = s;
            this.pos = pos;
            this.len = len;
        }
    }

    static final String[] FUNCS = {
            "sin", "cos", "tan", "asin", "acos", "atan",
            "sinh", "cosh", "tanh", "asinh", "acosh", "atanh",
            "ln", "log", "log2", "exp", "sqrt", "cbrt", "abs",
            "floor", "ceil", "round", "sign", "fact", "mod",
            "ncr", "npr", "gcd", "lcm", "min", "max", "root"
    };

    static final String[] CONSTS = {"pi", "e", "tau", "phi"};

    private final String src;
    private final List<Tok> toks = new ArrayList<Tok>();
    private final boolean deg;
    private final Val ans;
    private double xv;
    private double yv;
    private boolean hasY;

    private int p;
    private boolean pctSeen;
    private double pctFactor;
    private boolean hadOp;
    private boolean lastTermPct;
    private double lastTermPctVal;

    private Parser(String s, boolean deg, double x, Val ans) {
        this(s, deg, x, Double.NaN, false, ans);
    }

    /** The same parser with a second variable bound, for a curve drawn in the plane. */
    private Parser(String s, boolean deg, double x, double y, boolean withY, Val ans) {
        this.src = s == null ? "" : s;
        this.deg = deg;
        this.xv = x;
        this.yv = y;
        this.hasY = withY;
        this.ans = ans;
    }

    static Val eval(String s, boolean deg, double x, Val ans) throws CalcError {
        return run(new Parser(s, deg, x, ans));
    }

    /** Evaluates with both x and y bound, for an equation that is drawn rather than worked out. */
    static Val eval2(String s, boolean deg, double x, double y, Val ans) throws CalcError {
        return run(new Parser(s, deg, x, y, true, ans));
    }

    /**
     * One expression lexed once and evaluated many times: a curve in the plane needs tens of
     * thousands of values, and lexing the same text for each of them is the whole cost.
     */
    static final class Reuse {
        private final Parser ps;
        /** The first reason the expression could not be read as a formula, or null. */
        String err;

        Reuse(String s, boolean deg, Val ans) {
            ps = new Parser(s, deg, Double.NaN, Double.NaN, true, ans);
            try {
                ps.lex();
            } catch (CalcError e) {
                // nothing to evaluate: every value reads as undefined
                if (err == null) {
                    err = e.msg;
                }
                ps.toks.clear();
            }
        }

        /** The value at this point, or NaN where the expression has none. */
        double at(double x, double y) {
            ps.xv = x;
            ps.yv = y;
            ps.p = 0;
            ps.pctSeen = false;
            ps.pctFactor = 0;
            ps.hadOp = false;
            ps.lastTermPct = false;
            ps.lastTermPctVal = 0;
            try {
                Val v = ps.expr();
                if (ps.peek().t != END) {
                    if (err == null) {
                        err = "This expression stops too early";
                    }
                    return Double.NaN;
                }
                double d = v.d;
                return Double.isNaN(d) || Double.isInfinite(d) ? Double.NaN : d;
            } catch (CalcError e) {
                if (err == null) {
                    err = e.msg;
                }
                return Double.NaN;
            } catch (Throwable t) {
                return Double.NaN;
            }
        }
    }

    private static Val run(Parser ps) throws CalcError {
        ps.lex();
        if (ps.toks.size() <= 1) {
            throw new CalcError("Nothing to calculate", 0, Math.max(0, ps.src.length()));
        }
        Val v = ps.expr();
        Tok t = ps.peek();
        if (t.t != END) {
            if (t.t == RP) {
                throw new CalcError("Extra )", t.pos, 1);
            }
            throw new CalcError("Unexpected " + quote(t.s), t.pos, Math.max(1, t.len));
        }
        if (Double.isNaN(v.d)) {
            throw new CalcError("The result is not a number", 0, ps.src.length());
        }
        if (Double.isInfinite(v.d)) {
            throw new CalcError("The result is too large", 0, ps.src.length());
        }
        return v;
    }

    static boolean isFunction(String n) {
        for (int i = 0; i < FUNCS.length; i++) {
            if (FUNCS[i].equals(n)) {
                return true;
            }
        }
        return false;
    }

    static boolean isConstant(String n) {
        for (int i = 0; i < CONSTS.length; i++) {
            if (CONSTS[i].equals(n)) {
                return true;
            }
        }
        return false;
    }

    /** {min,max} argument count, or null when the name is not a function. */
    static int[] arity(String n) {
        if ("log".equals(n)) {
            return new int[]{1, 2};
        }
        if ("mod".equals(n) || "ncr".equals(n) || "npr".equals(n)
                || "gcd".equals(n) || "lcm".equals(n) || "root".equals(n)) {
            return new int[]{2, 2};
        }
        if ("min".equals(n) || "max".equals(n)) {
            return new int[]{1, 8};
        }
        if (isFunction(n)) {
            return new int[]{1, 1};
        }
        return null;
    }

    private static String quote(String s) {
        if (s == null || s.length() == 0) {
            return "character";
        }
        return "'" + s + "'";
    }

    // ---------------------------------------------------------------- lexer

    private void lex() throws CalcError {
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\u00a0' || c == '\u2009') {
                i++;
                continue;
            }
            if (c == '=') {
                i++;
                continue;
            }
            if (c == '(') {
                toks.add(new Tok(LP, "(", i, 1));
                i++;
                continue;
            }
            if (c == ')') {
                toks.add(new Tok(RP, ")", i, 1));
                i++;
                continue;
            }
            if (c == ',' || c == '\u060c') {
                toks.add(new Tok(COMMA, ",", i, 1));
                i++;
                continue;
            }
            if (c == '\u00d7' || c == '\u00f7' || c == '\u2212' || c == '\u00b7'
                    || c == '\u2217' || c == '*' || c == '/' || c == '+' || c == '-'
                    || c == '^' || c == '!' || c == '%' || c == '|') {
                toks.add(new Tok(OP, normOp(c), i, 1));
                i++;
                continue;
            }
            if (c == '\u03c0') {
                toks.add(new Tok(NAME, "pi", i, 1));
                i++;
                continue;
            }
            if (c == '\u221a') {
                toks.add(new Tok(OP, "sqrt", i, 1));
                i++;
                continue;
            }
            if (c == '\u221b') {
                toks.add(new Tok(NAME, "cbrt", i, 1));
                i++;
                continue;
            }
            if (c == '\u00b2') {
                toks.add(new Tok(OP, "^", i, 1));
                toks.add(new Tok(NUM, "2", i, 1));
                i++;
                continue;
            }
            if (c == '\u00b3') {
                toks.add(new Tok(OP, "^", i, 1));
                toks.add(new Tok(NUM, "3", i, 1));
                i++;
                continue;
            }
            if (c == '.' || (c >= '0' && c <= '9')) {
                int st = i;
                int dots = 0;
                while (i < n) {
                    char d = src.charAt(i);
                    if (d >= '0' && d <= '9') {
                        i++;
                    } else if (d == '.') {
                        dots++;
                        i++;
                    } else {
                        break;
                    }
                }
                if (dots > 1) {
                    int second = src.indexOf('.', src.indexOf('.', st) + 1);
                    throw new CalcError("Two decimal points in one number", second, 1);
                }
                String num = src.substring(st, i);
                if (num.equals(".")) {
                    throw new CalcError("A decimal point with no digit", st, 1);
                }
                toks.add(new Tok(NUM, num, st, i - st));
                continue;
            }
            if (Character.isLetter(c)) {
                int st = i;
                while (i < n && Character.isLetter(src.charAt(i))) {
                    i++;
                }
                String name = src.substring(st, i).toLowerCase();
                if (name.equals("log") && i < n && src.charAt(i) == '2') {
                    i++;
                    name = "log2";
                }
                toks.add(new Tok(NAME, name, st, i - st));
                continue;
            }
            throw new CalcError("Unexpected character " + quote(String.valueOf(c)), i, 1);
        }
        toks.add(new Tok(END, "", n, 0));
    }

    private static String normOp(char c) {
        switch (c) {
            case '\u00d7':
            case '\u00b7':
            case '\u2217':
                return "*";
            case '\u00f7':
                return "/";
            case '\u2212':
                return "-";
            default:
                return String.valueOf(c);
        }
    }

    // ---------------------------------------------------------------- parser

    private Tok peek() {
        return toks.get(p);
    }

    private Tok next() {
        return toks.get(p++);
    }

    private boolean isOp(String s) {
        Tok t = peek();
        return t.t == OP && t.s.equals(s);
    }

    private Val expr() throws CalcError {
        Val left = term();
        boolean leftPct = lastTermPct;
        double leftPctVal = lastTermPctVal;
        while (true) {
            Tok t = peek();
            if (t.t != OP || (!t.s.equals("+") && !t.s.equals("-"))) {
                return left;
            }
            next();
            boolean add = t.s.equals("+");
            Val right = term();
            if (lastTermPct) {
                // 200 + 10% means 200 + 10% of 200, the way the iPhone calculator does it
                Val delta = left.mul(Val.of(lastTermPctVal));
                left = add ? left.add(delta) : left.sub(delta);
            } else {
                left = add ? left.add(right) : left.sub(right);
            }
            leftPct = false;
        }
    }

    private Val term() throws CalcError {
        boolean sp = pctSeen;
        double sf = pctFactor;
        boolean sh = hadOp;
        pctSeen = false;
        pctFactor = 0;
        hadOp = false;

        Val left = unary();
        while (true) {
            Tok t = peek();
            if (t.t == OP && (t.s.equals("*") || t.s.equals("/"))) {
                next();
                hadOp = true;
                Val right = unary();
                if (t.s.equals("*")) {
                    left = left.mul(right);
                } else {
                    Val r = left.div(right);
                    if (r == null) {
                        throw new CalcError("Division by zero", t.pos, 1);
                    }
                    left = r;
                }
                continue;
            }
            if (t.t == NAME && "mod".equals(t.s)) {
                next();
                hadOp = true;
                Val right = unary();
                if (right.d == 0) {
                    throw new CalcError("mod by zero", t.pos, t.len);
                }
                left = Val.of(left.d - right.d * Math.floor(left.d / right.d));
                continue;
            }
            if (startsValue(t)) {
                hadOp = true;
                Val right = unary();
                left = left.mul(right);
                continue;
            }
            break;
        }

        boolean p = pctSeen;
        double pf = pctFactor;
        boolean h = hadOp;
        pctSeen = sp;
        pctFactor = sf;
        hadOp = sh;
        lastTermPct = p && !h;
        lastTermPctVal = pf;
        return left;
    }

    private boolean startsValue(Tok t) {
        if (t.t == NUM || t.t == NAME || t.t == LP) {
            return true;
        }
        return t.t == OP && t.s.equals("sqrt");
    }

    private Val unary() throws CalcError {
        Tok t = peek();
        if (t.t == OP) {
            if (t.s.equals("-")) {
                next();
                return unary().neg();
            }
            if (t.s.equals("+")) {
                next();
                return unary();
            }
            if (t.s.equals("sqrt")) {
                next();
                Val v = unary();
                if (v.d < 0) {
                    throw new CalcError("Square root of a negative number", t.pos, 1);
                }
                if (v.rat && v.q == 1) {
                    long sq = (long) Math.sqrt(v.d);
                    if (sq * sq == v.n) {
                        return Val.of(sq);
                    }
                }
                return Val.of(Math.sqrt(v.d));
            }
        }
        return power();
    }

    private Val power() throws CalcError {
        Val base = postfix();
        if (isOp("^")) {
            Tok t = next();
            Val e = unary();
            Val r = base.pow(e);
            if (Double.isNaN(r.d)) {
                throw new CalcError("That power is not a real number", t.pos, 1);
            }
            return r;
        }
        return base;
    }

    private Val postfix() throws CalcError {
        Val v = primary();
        while (true) {
            Tok t = peek();
            if (t.t != OP) {
                return v;
            }
            if (t.s.equals("!")) {
                next();
                v = factorial(v, t);
                continue;
            }
            if (t.s.equals("%")) {
                next();
                pctSeen = true;
                pctFactor = v.d / 100.0;
                v = Val.of(v.d / 100.0);
                continue;
            }
            return v;
        }
    }

    private Val factorial(Val v, Tok t) throws CalcError {
        if (!v.isInt() || v.d < 0) {
            throw new CalcError("Factorial needs a whole number that is not negative", t.pos, 1);
        }
        long n = v.asLong();
        if (n > 170) {
            throw new CalcError("Factorial is too large for this calculator", t.pos, 1);
        }
        if (n <= 20) {
            long r = 1;
            for (long i = 2; i <= n; i++) {
                r *= i;
            }
            return Val.of(r);
        }
        double r = 1;
        for (long i = 2; i <= n; i++) {
            r *= i;
        }
        return Val.of(r);
    }

    private Val primary() throws CalcError {
        Tok t = peek();
        if (t.t == NUM) {
            next();
            try {
                double d = Double.parseDouble(t.s);
                // keep exactness for plain integers
                if (t.s.indexOf('.') < 0 && t.s.length() <= 18) {
                    return Val.of(Long.parseLong(t.s));
                }
                return Val.of(d);
            } catch (NumberFormatException e) {
                throw new CalcError("That number is too long", t.pos, t.len);
            }
        }
        if (t.t == LP) {
            next();
            if (peek().t == RP) {
                throw new CalcError("Empty brackets", t.pos, 2);
            }
            Val v = expr();
            Tok c = peek();
            if (c.t != RP) {
                throw new CalcError("Missing )", t.pos, 1);
            }
            next();
            return v;
        }
        if (t.t == OP && t.s.equals("|")) {
            next();
            Val v = expr();
            Tok c = peek();
            if (!(c.t == OP && c.s.equals("|"))) {
                throw new CalcError("Missing |", t.pos, 1);
            }
            next();
            return Val.of(Math.abs(v.d));
        }
        if (t.t == RP) {
            throw new CalcError("This ) has no matching (", t.pos, 1);
        }
        if (t.t == OP) {
            throw new CalcError("There is an operator with nothing before it", t.pos, Math.max(1, t.len));
        }
        if (t.t == NAME) {
            String n = t.s;
            next();
            if ("x".equals(n)) {
                return Val.of(xv);
            }
            if ("y".equals(n) && hasY) {
                return Val.of(yv);
            }
            if ("ans".equals(n)) {
                return ans == null ? Val.of(0) : ans;
            }
            if (isConstant(n)) {
                return constant(n);
            }
            Tok c = peek();
            if (c.t != LP) {
                if (isFunction(n)) {
                    throw new CalcError(n + " needs its value in brackets", t.pos, t.len);
                }
                throw new CalcError("Unknown name '" + n + "'", t.pos, t.len);
            }
            next();
            List<Val> args = new ArrayList<Val>();
            if (peek().t != RP) {
                args.add(expr());
                while (peek().t == COMMA) {
                    next();
                    args.add(expr());
                }
            }
            Tok close = peek();
            if (close.t != RP) {
                throw new CalcError("Missing )", c.pos, 1);
            }
            next();
            if (args.isEmpty()) {
                throw new CalcError("Empty brackets after " + n, c.pos, 1);
            }
            return call(n, args, t);
        }
        throw new CalcError("This expression stops too early", t.pos, Math.max(1, t.len));
    }

    private static Val constant(String n) {
        if ("pi".equals(n)) {
            return Val.sym("\u03c0", Math.PI);
        }
        if ("e".equals(n)) {
            return Val.sym("e", Math.E);
        }
        if ("tau".equals(n)) {
            return Val.sym("2\u03c0", 2 * Math.PI);
        }
        if ("phi".equals(n)) {
            return Val.of(1.618033988749895);
        }
        return Val.of(0);
    }

    // ------------------------------------------------------------- functions

    private static final String[] SIN_SYM = new String[24];
    private static final double[] SIN_VAL = new double[24];
    private static final String[] TAN_SYM = new String[24];
    private static final boolean[] TAN_UNDEF = new boolean[24];

    static {
        // exact values at 15-degree steps, filled only where the value is exact
        setS(0, "0", 0);
        setS(2, "1/2", 0.5);
        setS(3, "\u221a2/2", Math.sqrt(2) / 2);
        setS(4, "\u221a3/2", Math.sqrt(3) / 2);
        setS(6, "1", 1);
        setS(8, "\u221a3/2", Math.sqrt(3) / 2);
        setS(9, "\u221a2/2", Math.sqrt(2) / 2);
        setS(10, "1/2", 0.5);
        setS(12, "0", 0);
        setS(14, "-1/2", -0.5);
        setS(15, "-\u221a2/2", -Math.sqrt(2) / 2);
        setS(16, "-\u221a3/2", -Math.sqrt(3) / 2);
        setS(18, "-1", -1);
        setS(20, "-\u221a3/2", -Math.sqrt(3) / 2);
        setS(21, "-\u221a2/2", -Math.sqrt(2) / 2);
        setS(22, "-1/2", -0.5);

        setT(0, "0");
        setT(2, "\u221a3/3");
        setT(3, "1");
        setT(4, "\u221a3");
        TAN_UNDEF[6] = true;
        setT(8, "-\u221a3");
        setT(9, "-1");
        setT(10, "-\u221a3/3");
        setT(12, "0");
        setT(14, "\u221a3/3");
        setT(15, "1");
        setT(16, "\u221a3");
        TAN_UNDEF[18] = true;
        setT(20, "-\u221a3");
        setT(21, "-1");
        setT(22, "-\u221a3/3");
    }

    private static void setS(int k, String sym, double v) {
        SIN_SYM[k] = sym;
        SIN_VAL[k] = v;
    }

    private static void setT(int k, String sym) {
        TAN_SYM[k] = sym;
    }

    private Val call(String n, List<Val> a, Tok at) throws CalcError {
        int[] ar = arity(n);
        if (ar == null) {
            throw new CalcError("Unknown name '" + n + "'", at.pos, at.len);
        }
        if (a.size() < ar[0] || a.size() > ar[1]) {
            String want = ar[0] == ar[1]
                    ? (ar[0] == 1 ? "one value" : ar[0] + " values")
                    : (ar[0] + " or " + ar[1] + " values");
            throw new CalcError(n + " takes " + want + ", got " + a.size(), at.pos, at.len);
        }
        double v = a.get(0).d;
        if ("sin".equals(n)) {
            return trig(n, a.get(0), at);
        }
        if ("cos".equals(n)) {
            return trig(n, a.get(0), at);
        }
        if ("tan".equals(n)) {
            return trig(n, a.get(0), at);
        }
        if ("asin".equals(n)) {
            if (v < -1 || v > 1) {
                throw new CalcError("asin only takes values from -1 to 1", at.pos, at.len);
            }
            double r = Math.asin(v);
            return Val.of(deg ? Math.toDegrees(r) : r);
        }
        if ("acos".equals(n)) {
            if (v < -1 || v > 1) {
                throw new CalcError("acos only takes values from -1 to 1", at.pos, at.len);
            }
            double r = Math.acos(v);
            return Val.of(deg ? Math.toDegrees(r) : r);
        }
        if ("atan".equals(n)) {
            double r = Math.atan(v);
            return Val.of(deg ? Math.toDegrees(r) : r);
        }
        if ("sinh".equals(n)) {
            return Val.of(Math.sinh(v));
        }
        if ("cosh".equals(n)) {
            return Val.of(Math.cosh(v));
        }
        if ("tanh".equals(n)) {
            return Val.of(Math.tanh(v));
        }
        if ("asinh".equals(n)) {
            return Val.of(Math.log(v + Math.sqrt(v * v + 1)));
        }
        if ("acosh".equals(n)) {
            if (v < 1) {
                throw new CalcError("acosh only takes values of 1 or more", at.pos, at.len);
            }
            return Val.of(Math.log(v + Math.sqrt(v * v - 1)));
        }
        if ("atanh".equals(n)) {
            if (v <= -1 || v >= 1) {
                throw new CalcError("atanh only takes values between -1 and 1", at.pos, at.len);
            }
            return Val.of(0.5 * Math.log((1 + v) / (1 - v)));
        }
        if ("ln".equals(n)) {
            if (v <= 0) {
                throw new CalcError("ln needs a number above zero", at.pos, at.len);
            }
            return Val.of(Math.log(v));
        }
        if ("log".equals(n)) {
            if (a.size() == 2) {
                double b = a.get(0).d;
                double val = a.get(1).d;
                if (b <= 0 || b == 1) {
                    throw new CalcError("The log base must be above zero and not 1", at.pos, at.len);
                }
                if (val <= 0) {
                    throw new CalcError("log needs a number above zero", at.pos, at.len);
                }
                return Val.of(Math.log(val) / Math.log(b));
            }
            if (v <= 0) {
                throw new CalcError("log needs a number above zero", at.pos, at.len);
            }
            return Val.of(Math.log10(v));
        }
        if ("log2".equals(n)) {
            if (v <= 0) {
                throw new CalcError("log2 needs a number above zero", at.pos, at.len);
            }
            return Val.of(Math.log(v) / Math.log(2));
        }
        if ("exp".equals(n)) {
            return Val.of(Math.exp(v));
        }
        if ("sqrt".equals(n)) {
            if (v < 0) {
                throw new CalcError("Square root of a negative number", at.pos, at.len);
            }
            if (a.get(0).rat && a.get(0).q == 1) {
                long s = (long) Math.sqrt(v);
                if (s * s == a.get(0).n) {
                    return Val.of(s);
                }
            }
            return Val.of(Math.sqrt(v));
        }
        if ("cbrt".equals(n)) {
            return Val.of(Math.cbrt(v));
        }
        if ("root".equals(n)) {
            double k = a.get(1).d;
            if (k == 0) {
                throw new CalcError("A 0th root does not exist", at.pos, at.len);
            }
            if (v < 0 && Math.abs(k % 2) == 1) {
                return Val.of(-Math.pow(-v, 1 / k));
            }
            if (v < 0) {
                throw new CalcError("That root is not a real number", at.pos, at.len);
            }
            return Val.of(Math.pow(v, 1 / k));
        }
        if ("abs".equals(n)) {
            return Val.of(Math.abs(v));
        }
        if ("floor".equals(n)) {
            return Val.of(Math.floor(v));
        }
        if ("ceil".equals(n)) {
            return Val.of(Math.ceil(v));
        }
        if ("round".equals(n)) {
            return Val.of(Math.rint(v));
        }
        if ("sign".equals(n)) {
            return Val.of(Math.signum(v));
        }
        if ("fact".equals(n)) {
            return factorial(a.get(0), at);
        }
        if ("mod".equals(n)) {
            double b = a.get(1).d;
            if (b == 0) {
                throw new CalcError("mod by zero", at.pos, at.len);
            }
            return Val.of(v - b * Math.floor(v / b));
        }
        if ("ncr".equals(n) || "npr".equals(n)) {
            long nn = a.get(0).asLong();
            long rr = a.get(1).asLong();
            if (!a.get(0).isInt() || !a.get(1).isInt() || nn < 0 || rr < 0 || rr > nn) {
                throw new CalcError(n + " needs whole numbers with the second not bigger than the first", at.pos, at.len);
            }
            if (nn > 1000) {
                throw new CalcError(n + " is too large for this calculator", at.pos, at.len);
            }
            if ("ncr".equals(n)) {
                double r = 1;
                for (long i = 1; i <= rr; i++) {
                    r = r * (nn - rr + i) / i;
                }
                return Val.of(Math.rint(r));
            }
            double r = 1;
            for (long i = 0; i < rr; i++) {
                r *= (nn - i);
            }
            return Val.of(r);
        }
        if ("gcd".equals(n) || "lcm".equals(n)) {
            long p = a.get(0).asLong();
            long q = a.get(1).asLong();
            if (!a.get(0).isInt() || !a.get(1).isInt()) {
                throw new CalcError(n + " needs whole numbers", at.pos, at.len);
            }
            p = Math.abs(p);
            q = Math.abs(q);
            long x = p;
            long y = q;
            while (y != 0) {
                long t = x % y;
                x = y;
                y = t;
            }
            if (x == 0) {
                x = 1;
            }
            if ("gcd".equals(n)) {
                return Val.of(x);
            }
            return Val.of(p / x * q);
        }
        if ("min".equals(n) || "max".equals(n)) {
            double best = a.get(0).d;
            for (int i = 1; i < a.size(); i++) {
                double d = a.get(i).d;
                if ("min".equals(n) ? d < best : d > best) {
                    best = d;
                }
            }
            return Val.of(best);
        }
        throw new CalcError("Unknown name '" + n + "'", at.pos, at.len);
    }

    private Val trig(String n, Val arg, Tok at) throws CalcError {
        double v = arg.d;
        if (deg && arg.rat && arg.q == 1) {
            long degs = arg.n % 360;
            if (degs < 0) {
                degs += 360;
            }
            if (degs % 15 == 0) {
                int k = (int) (degs / 15);
                if ("tan".equals(n) && TAN_UNDEF[k]) {
                    throw new CalcError("tan(" + degs + "\u00b0) is undefined", at.pos, at.len);
                }
                if ("sin".equals(n) && SIN_SYM[k] != null) {
                    return exactTrig(SIN_SYM[k], SIN_VAL[k]);
                }
                if ("cos".equals(n)) {
                    int kk = (k + 6) % 24;
                    if (SIN_SYM[kk] != null) {
                        return exactTrig(SIN_SYM[kk], SIN_VAL[kk]);
                    }
                }
                if ("tan".equals(n) && TAN_SYM[k] != null) {
                    double tv = Math.tan(Math.toRadians(degs));
                    if (TAN_SYM[k].equals("0")) {
                        return Val.of(0);
                    }
                    return Val.sym(TAN_SYM[k], tv);
                }
            }
        }
        double rad = deg ? Math.toRadians(v) : v;
        if ("sin".equals(n)) {
            return Val.of(Math.sin(rad));
        }
        if ("cos".equals(n)) {
            double c = Math.cos(rad);
            if (Math.abs(c) < 1e-15) {
                c = 0;
            }
            return Val.of(c);
        }
        double c = Math.cos(rad);
        if (Math.abs(c) < 1e-12) {
            throw new CalcError("tan is undefined here", at.pos, at.len);
        }
        return Val.of(Math.tan(rad));
    }

    private static Val exactTrig(String sym, double v) {
        if ("1/2".equals(sym)) {
            return Val.rat(1, 2);
        }
        if ("-1/2".equals(sym)) {
            return Val.rat(-1, 2);
        }
        if ("0".equals(sym)) {
            return Val.of(0);
        }
        if ("1".equals(sym)) {
            return Val.of(1);
        }
        if ("-1".equals(sym)) {
            return Val.of(-1);
        }
        return Val.sym(sym, v);
    }
}
