package com.youssef.calcpro;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays an expression out the way it would be written on paper.
 *
 * The expression string stays the single source of truth and the caret stays a character
 * offset, so editing is unchanged; only the drawing differs. A '/' becomes a stacked
 * fraction, '^' raises what follows, a radical draws its sign and an overline over what it
 * covers, and '*' is shown as the multiplication sign.
 */
final class MathText {

    private static final float FRAC_GAP = 0.16f;
    private static final float SUP_SCALE = 0.66f;

    private MathText() {
    }

    // ------------------------------------------------------------------ nodes

    abstract static class Node {
        int start;
        int end;
        float w;
        float asc;
        float desc;

        abstract void measure(Paint p, float size);

        abstract void draw(Canvas c, float x, float baseline, Paint p, float size);

        /** Caret x for a character offset inside this node, relative to the node's left edge. */
        float caretX(int pos, Paint p, float size) {
            if (pos <= start) {
                return 0;
            }
            if (pos >= end) {
                return w;
            }
            return w / 2f;
        }
    }

    /** The upright maths face: digits, operators and punctuation. */
    static android.graphics.Typeface mathRoman;

    /** The italic maths face: variables, the way a book sets them. */
    static android.graphics.Typeface mathItalic;

    static void setMathFaces(android.graphics.Typeface roman, android.graphics.Typeface italic) {
        mathRoman = roman;
        mathItalic = italic;
    }

    static boolean isLetter(char c) {
        return Character.isLetter(c) && c != '\u03c0';
    }

    /** Digits of any keyboard, and the decimal point, take the upright face. */
    static boolean isDigit(char c) {
        return Character.isDigit(c) || c == '.' || c == '\u066B';
    }

    /**
     * Which face a character is drawn in. Segments are split on this, so a digit run and the
     * operator beside it are drawn separately: the operator keeps the maths face and its height,
     * and the digits keep their own.
     */
    private static int face(char c) {
        if (isLetter(c)) {
            return 1;
        }
        return isDigit(c) ? 2 : 3;
    }

    /**
     * A run drawn as one piece, held to the left-to-right order it was typed in. Arabic-Indic
     * digits are Arabic-Number characters, so on an Arabic phone a run of them would otherwise
     * resolve right to left and the line would read backwards.
     */
    private static String ltr(String s) {
        return "\u202A" + s + "\u202C";
    }

    static final class Text extends Node {
        final String s;

        Text(String s) {
            this.s = s;
        }

        @Override
        void measure(Paint p, float size) {
            p.setTextSize(size);
            android.graphics.Typeface keep = p.getTypeface();
            float total = 0;
            int i = 0;
            while (i < s.length()) {
                int j = i + 1;
                int f = face(s.charAt(i));
                while (j < s.length() && face(s.charAt(j)) == f) {
                    j++;
                }
                p.setTypeface(f == 1 && mathItalic != null ? mathItalic
                        : (mathRoman != null ? mathRoman : keep));
                total += p.measureText(s, i, j);
                i = j;
            }
            p.setTypeface(keep);
            w = total;
            p.setTypeface(mathRoman != null ? mathRoman : keep);
            Paint.FontMetrics fm = p.getFontMetrics();
            p.setTypeface(keep);
            asc = -fm.ascent;
            desc = fm.descent;
        }

        @Override
        void draw(Canvas c, float x, float baseline, Paint p, float size) {
            p.setTextSize(size);
            android.graphics.Typeface keep = p.getTypeface();
            float at = x;
            int i = 0;
            while (i < s.length()) {
                int j = i + 1;
                int f = face(s.charAt(i));
                while (j < s.length() && face(s.charAt(j)) == f) {
                    j++;
                }
                p.setTypeface(f == 1 && mathItalic != null ? mathItalic
                        : (mathRoman != null ? mathRoman : keep));
                // a single character has no order to hold, and wrapping it would put a neutral
                // mark inside the isolates where the Arabic fallback face picks the glyph up
                String run = j - i > 1 ? ltr(s.substring(i, j)) : s.substring(i, j);
                c.drawText(run, 0, run.length(), at, baseline, p);
                at += p.measureText(s, i, j);
                i = j;
            }
            p.setTypeface(keep);
        }

        @Override
        float caretX(int pos, Paint p, float size) {
            if (pos <= start) {
                return 0;
            }
            if (pos >= end) {
                return w;
            }
            p.setTextSize(size);
            return p.measureText(s.substring(0, Math.min(pos - start, s.length())));
        }
    }

    static final class Group extends Node {
        final String open;
        final String close;
        final List<Node> inner;

        Group(String open, List<Node> inner, String close) {
            this.open = open;
            this.inner = inner;
            this.close = close;
        }

        @Override
        void measure(Paint p, float size) {
            w = 0;
            asc = 0;
            desc = 0;
            p.setTextSize(size);
            Paint.FontMetrics fm = p.getFontMetrics();
            asc = -fm.ascent;
            desc = fm.descent;
            if (open != null && open.length() > 0) {
                w += p.measureText(open);
            }
            float iw = 0;
            for (int i = 0; i < inner.size(); i++) {
                Node n = inner.get(i);
                n.measure(p, size);
                iw += n.w;
                asc = Math.max(asc, n.asc);
                desc = Math.max(desc, n.desc);
            }
            w += iw;
            if (close != null && close.length() > 0) {
                w += p.measureText(close);
            }
        }

        @Override
        void draw(Canvas c, float x, float baseline, Paint p, float size) {
            p.setTextSize(size);
            float cur = x;
            if (open != null && open.length() > 0) {
                c.drawText(open, cur, baseline, p);
                cur += p.measureText(open);
            }
            for (int i = 0; i < inner.size(); i++) {
                Node n = inner.get(i);
                n.draw(c, cur, baseline, p, size);
                cur += n.w;
            }
            if (close != null && close.length() > 0) {
                c.drawText(close, cur, baseline, p);
            }
        }

        @Override
        float caretX(int pos, Paint p, float size) {
            if (pos <= start) {
                return 0;
            }
            if (pos >= end) {
                return w;
            }
            p.setTextSize(size);
            float cur = 0;
            if (open != null && open.length() > 0) {
                cur = p.measureText(open);
                if (pos <= start + open.length()) {
                    return cur;
                }
            }
            for (int i = 0; i < inner.size(); i++) {
                Node n = inner.get(i);
                if (pos <= n.end) {
                    return cur + n.caretX(pos, p, size);
                }
                cur += n.w;
            }
            return w;
        }
    }

    static final class Frac extends Node {
        final Node num;
        final Node den;
        final int barPos;

        Frac(Node num, Node den, int barPos) {
            this.num = num;
            this.den = den;
            this.barPos = barPos;
        }

        @Override
        void measure(Paint p, float size) {
            num.measure(p, size);
            den.measure(p, size);
            float pad = size * 0.10f;
            w = Math.max(num.w, den.w) + pad * 2;
            float gap = size * FRAC_GAP;
            float barY = -size * 0.28f;
            float numBase = barY - gap - num.desc;
            float denBase = barY + gap + den.asc;
            asc = -(numBase - num.asc);
            desc = denBase + den.desc;
        }

        @Override
        void draw(Canvas c, float x, float baseline, Paint p, float size) {
            float gap = size * FRAC_GAP;
            float barY = baseline - size * 0.28f;
            float numBase = barY - gap - num.desc;
            float denBase = barY + gap + den.asc;
            num.draw(c, x + (w - num.w) / 2f, numBase, p, size);
            den.draw(c, x + (w - den.w) / 2f, denBase, p, size);
            c.drawRect(x, barY - size * 0.028f, x + w, barY + size * 0.028f, p);
        }

        @Override
        float caretX(int pos, Paint p, float size) {
            if (pos <= start) {
                return 0;
            }
            if (pos >= end) {
                return w;
            }
            if (pos <= barPos) {
                return (w - num.w) / 2f + num.caretX(pos, p, size);
            }
            return (w - den.w) / 2f + den.caretX(pos, p, size);
        }
    }

    static final class Sup extends Node {
        final Node base;
        final Node sup;
        final int powPos;

        Sup(Node base, Node sup, int powPos) {
            this.base = base;
            this.sup = sup;
            this.powPos = powPos;
        }

        @Override
        void measure(Paint p, float size) {
            base.measure(p, size);
            sup.measure(p, size * SUP_SCALE);
            float supBase = -base.asc * 0.42f;
            w = base.w + sup.w + size * 0.04f;
            asc = Math.max(base.asc, -(supBase - sup.asc));
            desc = base.desc;
        }

        @Override
        void draw(Canvas c, float x, float baseline, Paint p, float size) {
            base.draw(c, x, baseline, p, size);
            float supBase = baseline - base.asc * 0.42f;
            sup.draw(c, x + base.w + size * 0.04f, supBase, p, size * SUP_SCALE);
        }

        @Override
        float caretX(int pos, Paint p, float size) {
            if (pos <= start) {
                return 0;
            }
            if (pos >= end) {
                return w;
            }
            if (pos <= powPos + 1) {
                return base.caretX(pos, p, size);
            }
            return base.w + size * 0.04f + sup.caretX(pos, p, size * SUP_SCALE);
        }
    }

    static final class Radical extends Node {
        final Node body;
        final boolean hasParens;
        final String index;

        Radical(Node body, boolean hasParens, String index) {
            this.body = body;
            this.hasParens = hasParens;
            this.index = index;
        }

        @Override
        void measure(Paint p, float size) {
            body.measure(p, size);
            float signW = size * 0.72f;
            float idxW = index == null ? 0 : size * 0.30f;
            w = idxW + signW + body.w + size * 0.08f;
            asc = body.asc + size * 0.30f;
            desc = body.desc;
        }

        @Override
        void draw(Canvas c, float x, float baseline, Paint p, float size) {
            float signW = size * 0.72f;
            if (index != null) {
                p.setTextSize(size * 0.46f);
                c.drawText(index, x, baseline - body.asc - size * 0.02f, p);
                x += size * 0.30f;
            }
            p.setTextSize(size);
            float top = baseline - body.asc - size * 0.14f;
            float bottom = baseline + body.desc;
            Path path = new Path();
            path.moveTo(x + size * 0.06f, baseline - size * 0.28f);
            path.lineTo(x + size * 0.22f, baseline - size * 0.40f);
            path.lineTo(x + signW * 0.62f, bottom);
            path.lineTo(x + signW, top);
            p.setStyle(Paint.Style.STROKE);
            float old = p.getStrokeWidth();
            p.setStrokeWidth(Math.max(1f, size * 0.055f));
            c.drawPath(path, p);
            p.setStrokeWidth(old);
            p.setStyle(Paint.Style.FILL);
            c.drawRect(x + signW, top, x + w, top + Math.max(1f, size * 0.045f), p);
            body.draw(c, x + signW + size * 0.06f, baseline, p, size);
        }

        @Override
        float caretX(int pos, Paint p, float size) {
            if (pos <= start) {
                return 0;
            }
            if (pos >= end) {
                return w;
            }
            float signW = size * 0.72f;
            float idxW = index == null ? 0 : size * 0.30f;
            return idxW + signW + size * 0.06f + body.caretX(pos, p, size);
        }
    }

    // ----------------------------------------------------------------- layout

    static final class Layout {
        final List<Node> nodes = new ArrayList<Node>();
        final String source;
        float w;
        float asc;
        float desc;
        float size;
        Paint paint;

        Layout(String source) {
            this.source = source;
        }

        void draw(Canvas c, float rightX, float baseline, Paint p) {
            float x = rightX - w;
            for (int i = 0; i < nodes.size(); i++) {
                Node n = nodes.get(i);
                n.draw(c, x, baseline, p, size);
                x += n.w;
            }
        }

        float caretX(int pos) {
            float x = 0;
            int p = Math.max(0, Math.min(pos, source.length()));
            for (int i = 0; i < nodes.size(); i++) {
                Node n = nodes.get(i);
                if (p <= n.end) {
                    return x + n.caretX(p, paint, size);
                }
                x += n.w;
            }
            return w;
        }

        int posAt(float localX) {
            int best = 0;
            float bestD = Float.MAX_VALUE;
            for (int p = 0; p <= source.length(); p++) {
                float x = caretXAt(p);
                float d = Math.abs(x - localX);
                if (d < bestD) {
                    bestD = d;
                    best = p;
                }
            }
            return best;
        }

        private float caretXAt(int pos) {
            float x = 0;
            for (int i = 0; i < nodes.size(); i++) {
                Node n = nodes.get(i);
                if (pos <= n.end) {
                    return x + n.caretX(pos, paint, size);
                }
                x += n.w;
            }
            return w;
        }
    }

    /** Lays the expression out at the given text size. */
    static Layout layout(String s, Paint p, float size) {
        Layout lay = new Layout(s);
        lay.size = size;
        lay.paint = p;
        try {
            lay.nodes.addAll(parse(s, 0, s.length(), p, size));
        } catch (RuntimeException e) {
            lay.nodes.clear();
            Text t = new Text(s);
            t.start = 0;
            t.end = s.length();
            lay.nodes.add(t);
        }
        lay.w = 0;
        lay.asc = size;
        lay.desc = size * 0.3f;
        for (int i = 0; i < lay.nodes.size(); i++) {
            Node n = lay.nodes.get(i);
            n.measure(p, size);
            lay.w += n.w;
            lay.asc = Math.max(lay.asc, n.asc);
            lay.desc = Math.max(lay.desc, n.desc);
        }
        return lay;
    }

    private static boolean isOperandChar(char c) {
        return Character.isDigit(c) || c == '.' || Character.isLetter(c);
    }

    private static int matchParen(String s, int open, int to) {
        int depth = 0;
        for (int i = open; i < to; i++) {
            char c = s.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** End of the operand that starts at j, or j when there is none. */
    private static int operandEnd(String s, int j, int to) {
        int i = j;
        while (i < to && s.charAt(i) == ' ') {
            i++;
        }
        if (i >= to) {
            return j;
        }
        char c = s.charAt(i);
        if (c == '(') {
            int close = matchParen(s, i, to);
            return close < 0 ? to : close + 1;
        }
        if (c == '-') {
            int k = i + 1;
            while (k < to && s.charAt(k) == ' ') {
                k++;
            }
            if (k < to && isOperandChar(s.charAt(k))) {
                int m = k;
                while (m < to && isOperandChar(s.charAt(m))) {
                    m++;
                }
                return m;
            }
            return j;
        }
        if (isOperandChar(c)) {
            int m = i;
            while (m < to && isOperandChar(s.charAt(m))) {
                m++;
            }
            return m;
        }
        return j;
    }

    /**
     * The node a fraction, power or root applies to. When the last plain run ends with an
     * operator ("1+2") the operand is only the part after it, so "1+2/3" puts 2 over 3
     * rather than "1+2" over 3.
     */
    private static Node splitOperand(List<Node> out) {
        if (out.isEmpty()) {
            return null;
        }
        Node last = out.get(out.size() - 1);
        if (!(last instanceof Text)) {
            return last;
        }
        Text t = (Text) last;
        String str = t.s;
        int cut = -1;
        for (int i = str.length() - 1; i >= 0; i--) {
            char c = str.charAt(i);
            if (c == '+' || c == '-' || c == '\u2212' || c == '\u00d7' || c == '*'
                    || c == '=' || c == ',' || c == ' ' || c == '%' || c == '!') {
                cut = i;
                break;
            }
        }
        if (cut < 0) {
            return last;
        }
        if (cut == str.length() - 1) {
            return null;
        }
        String keep = str.substring(0, cut + 1);
        String operand = str.substring(cut + 1);
        Text k = new Text(keep);
        k.start = t.start;
        k.end = t.start + keep.length();
        Text o = new Text(operand);
        o.start = t.start + keep.length();
        o.end = t.end;
        out.remove(out.size() - 1);
        out.add(k);
        out.add(o);
        return o;
    }

    private static List<Node> parse(String s, int from, int to, Paint p, float size) {
        List<Node> out = new ArrayList<Node>();
        int i = from;
        while (i < to) {
            char c = s.charAt(i);
            if (c == '(') {
                int close = matchParen(s, i, to);
                int innerTo = close < 0 ? to : close;
                List<Node> inner = parse(s, i + 1, innerTo, p, size);
                Group g = new Group("(", inner, close < 0 ? "" : ")");
                g.start = i;
                g.end = close < 0 ? to : close + 1;
                out.add(g);
                i = g.end;
                continue;
            }
            if (c == '^') {
                Node base = splitOperand(out);
                int k = operandEnd(s, i + 1, to);
                if (base != null && k > i + 1) {
                    out.remove(out.size() - 1);
                    List<Node> supNodes = parse(s, i + 1, k, p, size);
                    Node sup = new Group("", supNodes, "");
                    sup.start = i + 1;
                    sup.end = k;
                    Sup node = new Sup(base, sup, i);
                    node.start = base.start;
                    node.end = k;
                    out.add(node);
                    i = k;
                    continue;
                }
                Text t = new Text("^");
                t.start = i;
                t.end = i + 1;
                out.add(t);
                i++;
                continue;
            }
            if (c == '/' || c == '\u00f7') {
                Node num = splitOperand(out);
                int k = operandEnd(s, i + 1, to);
                if (num != null && k > i + 1) {
                    out.remove(out.size() - 1);
                    List<Node> denNodes = parse(s, i + 1, k, p, size);
                    Group den = new Group("", denNodes, "");
                    den.start = i + 1;
                    den.end = k;
                    Frac f = new Frac(num, den, i);
                    f.start = num.start;
                    f.end = k;
                    out.add(f);
                    i = k;
                    continue;
                }
                Text t = new Text(c == '\u00f7' ? "\u00f7" : "/");
                t.start = i;
                t.end = i + 1;
                out.add(t);
                i++;
                continue;
            }
            if (c == '\u221a' || c == '\u221b') {
                int k = operandEnd(s, i + 1, to);
                if (k > i + 1) {
                    boolean parens = s.charAt(i + 1) == '(';
                    List<Node> body = parse(s, i + 1, k, p, size);
                    Group g = new Group("", body, "");
                    g.start = i + 1;
                    g.end = k;
                    Radical r = new Radical(g, parens, c == '\u221b' ? "3" : null);
                    r.start = i;
                    r.end = k;
                    out.add(r);
                    i = k;
                    continue;
                }
                Text t = new Text(String.valueOf(c));
                t.start = i;
                t.end = i + 1;
                out.add(t);
                i++;
                continue;
            }
            int j = i;
            while (j < to) {
                char d = s.charAt(j);
                if (d == '(' || d == '^' || d == '/' || d == '\u00f7' || d == '\u221a' || d == '\u221b') {
                    break;
                }
                j++;
            }
            if (j == i) {
                j = i + 1;
            }
            String run = s.substring(i, j);
            run = run.replace("*", "\u00d7");
            Text t = new Text(run);
            t.start = i;
            t.end = j;
            out.add(t);
            i = j;
        }
        return out;
    }
}
