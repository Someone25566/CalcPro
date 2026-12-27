package com.youssef.calcpro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * One problem, on as many pages as it needs, as a PDF.
 *
 * The page is laid out in points on A4. The expression and the answer go through the same
 * {@link MathText} layout the screen uses, so a fraction is a stacked fraction here too.
 * Arabic is drawn with an embedded Amiri face and the platform's own shaper, so the letters
 * join and run right to left; Latin uses the embedded Noto Sans. Both fonts are SIL Open Font
 * Licence, which allows embedding, and their licence files ship next to them.
 *
 * The working flows: when a step will not fit, the page ends and the next one starts with the
 * problem repeated at the top, so a long problem is never silently cut short.
 */
final class PdfExport {

    private static final int PAGE_W = 595;
    private static final int PAGE_H = 842;
    private static final float MARGIN = 56f;
    private static final float FOOT = 52f;

    private static final int INK = 0xFF14161A;
    private static final int MUTED = 0xFF6B7280;
    private static final int RULE = 0xFFD9DDE3;

    private PdfExport() {
    }

    /** ASCII digits as Arabic-Indic ones, which is how numbers are written in Arabic. */
    static String arabicDigits(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') {
                b.append((char) ('\u0660' + (ch - '0')));
            } else {
                b.append(ch);
            }
        }
        return b.toString();
    }

    /** True when the text has any Arabic letter in it, which decides the face and direction. */
    static boolean hasArabic(String s) {
        if (s == null) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch >= '\u0600' && ch <= '\u06FF') || (ch >= '\u0750' && ch <= '\u077F')
                    || (ch >= '\uFB50' && ch <= '\uFDFF') || (ch >= '\uFE70' && ch <= '\uFEFF')) {
                return true;
            }
        }
        return false;
    }

    static Typeface latin(Context c) {
        try {
            return Typeface.createFromAsset(c.getAssets(), "fonts/NotoSans.ttf");
        } catch (Throwable t) {
            return Typeface.DEFAULT;
        }
    }

    /** The maths face for the page: the same Computer Modern shapes the screen uses. */
    static Typeface maths(Context c) {
        try {
            Typeface roman = Typeface.createFromAsset(c.getAssets(), "fonts/LMRoman.otf");
            Typeface italic = Typeface.createFromAsset(c.getAssets(), "fonts/LMRoman-Italic.otf");
            MathText.setMathFaces(roman, italic);
            return roman;
        } catch (Throwable t) {
            return latin(c);
        }
    }

    static Typeface arabic(Context c) {
        try {
            return Typeface.createFromAsset(c.getAssets(), "fonts/Amiri-Regular.ttf");
        } catch (Throwable t) {
            return latin(c);
        }
    }

    /** Where the pages go: a PDF document, or bitmaps when the pages are being checked. */
    private interface Sink {
        Canvas newPage(int number);

        void finishPage();
    }

    private static final class PdfSink implements Sink {
        final PdfDocument doc;
        PdfDocument.Page open;

        PdfSink(PdfDocument doc) {
            this.doc = doc;
        }

        public Canvas newPage(int number) {
            open = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, number).create());
            return open.getCanvas();
        }

        public void finishPage() {
            if (open != null) {
                doc.finishPage(open);
                open = null;
            }
        }
    }

    private static final class BitmapSink implements Sink {
        final List<Bitmap> pages = new ArrayList<Bitmap>();
        final float scale;
        Canvas current;

        BitmapSink(float scale) {
            this.scale = scale;
        }

        public Canvas newPage(int number) {
            Bitmap bmp = Bitmap.createBitmap((int) (PAGE_W * scale), (int) (PAGE_H * scale),
                    Bitmap.Config.ARGB_8888);
            pages.add(bmp);
            current = new Canvas(bmp);
            current.scale(scale, scale);
            return current;
        }

        public void finishPage() {
        }
    }

    /** The pages being written, and where the pen is. */
    private static final class Flow {
        final Sink doc;
        Canvas canvas;
        float y;
        int number;

        Flow(Sink doc) {
            this.doc = doc;
        }

        float bottom() {
            return PAGE_H - FOOT;
        }

        void newPage() {
            if (canvas != null) {
                doc.finishPage();
                canvas = null;
            }
            number++;
            canvas = doc.newPage(number);
            canvas.drawColor(Color.WHITE);
            y = MARGIN + 14f;
        }

        /** Starts a new page when the next block would run past the bottom margin. */
        boolean room(float height) {
            if (y + height > bottom()) {
                newPage();
                return true;
            }
            return false;
        }

        void end() {
            if (canvas != null) {
                doc.finishPage();
                canvas = null;
            }
        }
    }

    /**
     * Writes the document and returns the file. The caller shares it. Returns null when the
     * document could not be written at all.
     */
    static File write(Context c, String expression, String result, Bitmap graph,
                      List<Steps.Step> steps, boolean degMode, boolean arabic) {
        PdfDocument doc = new PdfDocument();
        File out = new File(c.getCacheDir(), "calcpro-problem.pdf");
        try {
            draw(doc, c, expression, result, graph, steps, degMode, arabic);
            OutputStream os = new FileOutputStream(out);
            doc.writeTo(os);
            os.close();
            return out;
        } catch (Throwable t) {
            return null;
        } finally {
            doc.close();
        }
    }

    /** The same pages, drawn to bitmaps, so the page content can be checked without a device. */
    static List<Bitmap> renderPages(Context c, String expression, String result, Bitmap graph,
                                    List<Steps.Step> steps, boolean degMode, boolean arabic) {
        BitmapSink sink = new BitmapSink(3f);
        draw(new Flow(sink), c, expression, result, graph, steps, degMode, arabic);
        return sink.pages;
    }

    /** The whole document: the problem, the answer, then the working across as many pages as it needs. */
    static void draw(PdfDocument doc, Context c, String expression, String result, Bitmap graph,
                     List<Steps.Step> steps, boolean degMode, boolean arabic) {
        draw(new Flow(new PdfSink(doc)), c, expression, result, graph, steps, degMode, arabic);
    }

    private static void draw(Flow f, Context c, String expression, String result, Bitmap graph,
                             List<Steps.Step> steps, boolean degMode, boolean arabic) {
        boolean ar = arabic;
        Typeface body = ar ? arabic(c) : maths(c);
        Typeface proseFace = latin(c);
        Typeface labels = latin(c);
        String expr = ar ? arabicDigits(expression) : (expression == null ? "" : expression);
        String unknown = Goal.unknownOf(expression);
        // An equation that defines y is not unknown: it has no single number, and the figure is
        // the answer. Only a genuinely free variable gets the refusal wording.
        boolean plotted = graph != null && unknown.length() > 0;
        String raw = plotted
                ? (arabic ? "\u0627\u0644\u0631\u0633\u0645 \u0627\u0644\u0628\u064a\u0627\u0646\u064a \u0623\u062f\u0646\u0627\u0647"
                          : "plotted below")
                : unknown.length() > 0
                ? (arabic ? "\u0644\u0627 \u0642\u064a\u0645\u0629: " + unknown + " \u0645\u062c\u0647\u0648\u0644"
                          : "no value: " + unknown + " is unknown")
                : (result == null ? "" : result);
        String rounded = round4(raw);
        boolean wasRounded = !rounded.equals(raw);
        String ans = ar ? arabicDigits(rounded) : rounded;

        f.newPage();
        drawLabel(f, labels, ar, ar ? "\u0627\u0644\u0645\u0633\u0623\u0644\u0629" : "PROBLEM");
        f.y += 15f;
        f.y = drawMathFit(f, expr, body, 23f, 12f, ar);

        // what the problem is asking for, before the answer it gets
        String goal = Goal.of(expression, ar);
        if (goal.length() > 0) {
            Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
            gp.setTypeface(proseFace);
            gp.setColor(MUTED);
            gp.setTextSize(10.5f);
            f.y += 12f;
            f.y = drawParagraph(f.canvas, ar ? arabicDigits(goal) : goal, gp, MARGIN, f.y,
                    PAGE_W - 2 * MARGIN, ar);
        }

        f.y += 20f;
        drawRule(f);
        f.y += 26f;
        drawLabel(f, labels, ar, ar ? "\u0627\u0644\u0646\u0627\u062a\u062c" : "ANSWER");
        f.y += 18f;
        if (ar && hasArabic(ans)) {
            // Arabic words in the answer line need the whole line laid out at once, so the
            // shaper can order the Arabic and the variable name; the maths layout draws
            // token by token and would put the Arabic in the wrong order.
            Paint ap = new Paint(Paint.ANTI_ALIAS_FLAG);
            ap.setTypeface(arabic(c));
            ap.setColor(INK);
            ap.setTextSize(21f);
            f.y = drawParagraph(f.canvas, ans, ap, MARGIN, f.y + 6f, PAGE_W - 2 * MARGIN, true);
        } else {
            f.y = drawMath(f.canvas, ans, body, ans.indexOf('/') >= 0 ? 25f : 30f, f.y, ar);
        }
        if (wasRounded) {
            // the answer and the working must not disagree: both are to four decimal places
            Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setTypeface(proseFace);
            rp.setColor(MUTED);
            rp.setTextSize(9.5f);
            String note = ar ? "\u0645\u0642\u0631\u0651\u0628 \u0625\u0644\u0649 \u0623\u0631\u0628\u0639 \u062e\u0627\u0646\u0627\u062a \u0639\u0634\u0631\u064a\u0629"
                    : "rounded to four decimal places";
            f.y += 6f;
            f.y = drawParagraph(f.canvas, note, rp, MARGIN, f.y + 6f, PAGE_W - 2 * MARGIN, ar);
        }

        f.y += 26f;
        drawRule(f);
        f.y += 24f;
        drawLabel(f, labels, ar, ar ? "\u0627\u0644\u062e\u0637\u0648\u0627\u062a" : "WORKING");
        f.y += 16f;

        Paint prose = new Paint(Paint.ANTI_ALIAS_FLAG);
        prose.setTypeface(proseFace);
        prose.setColor(MUTED);
        prose.setTextSize(10.5f);

        if (unknown.length() > 0) {
            // A free variable has no value, so there is nothing to work out: the walk would be
            // arithmetic done at zero, which would print a false line next to the refusal.
            String words = plotted
                    ? (ar ? "\u0644\u0627 \u062d\u0633\u0627\u0628 \u0628\u0639\u062f: \u0627\u0644\u0631\u0633\u0645 \u0623\u062f\u0646\u0627\u0647 \u064a\u0628\u064a\u0651\u0646 \u0643\u0644 \u0646\u0642\u0637\u0629 \u062a\u0635\u0644\u0647\u0627 \u0627\u0644\u0645\u0639\u0627\u062f\u0644\u0629."
                          : "No working to show: the figure below plots every point the equation reaches.")
                    : ar
                    ? "\u0644\u0627 \u062d\u0633\u0627\u0628 \u0628\u0639\u062f: \u0644\u0627 \u0642\u064a\u0645\u0629 \u0644\u0640 "
                      + unknown + " \u0647\u0646\u0627."
                    : "No working to show: " + unknown
                      + " has no value here, so there is nothing to work out.";
            f.y = drawParagraph(f.canvas, ar ? arabicDigits(words) : words, prose, MARGIN,
                    f.y + 2f, PAGE_W - 2 * MARGIN, ar);
        } else if (steps == null || steps.isEmpty()) {
            String words = Steps.note(expression, ar);
            f.y = drawParagraph(f.canvas, ar ? arabicDigits(words) : words, prose, MARGIN,
                    f.y + 2f, PAGE_W - 2 * MARGIN, ar);
        } else {
            boolean alone = steps.size() == 1;
            for (int i = 0; i < steps.size(); i++) {
                Steps.Step one = steps.get(i);
                String words = Steps.sentence(one, ar, alone);
                String line = ar ? arabicDigits(words) : words;
                float need = 34f + proseLines(line, prose, PAGE_W - 2 * MARGIN) * 13f;
                if (f.room(need)) {
                    drawContinuation(f, labels, body, expr, ar);
                }
                f.y = drawStepLine(f.canvas, one, body, f.y, ar);
                f.y += 3f;
                f.y = drawParagraph(f.canvas, line, prose, MARGIN, f.y + 4f,
                        PAGE_W - 2 * MARGIN, ar);
                f.y += 12f;
            }
        }

        if (graph != null) {
            float maxW = PAGE_W - 2 * MARGIN;
            float w = maxW;
            float h = w * graph.getHeight() / (float) graph.getWidth();
            f.y += 16f;
            if (f.room(h + 24f)) {
                drawContinuation(f, labels, body, expr, ar);
            }
            Rect dst = new Rect((int) (MARGIN + (maxW - w) / 2), (int) f.y,
                    (int) (MARGIN + (maxW + w) / 2), (int) (f.y + h));
            Paint img = new Paint(Paint.FILTER_BITMAP_FLAG);
            f.canvas.drawBitmap(graph, null, dst, img);
            f.y += h + 10f;
        }

        f.end();
    }

    /** The top of a continuation page: the problem again, quietly, so the reader keeps the thread. */
    private static void drawContinuation(Flow f, Typeface labels, Typeface body, String expr,
                                         boolean ar) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(body);
        p.setColor(MUTED);
        p.setTextSize(10f);
        MathText.Layout lay = MathText.layout(expr, p, 10f);
        float x = ar ? PAGE_W - MARGIN - Math.min(lay.w, PAGE_W - 2 * MARGIN) : MARGIN;
        lay.draw(f.canvas, x + Math.min(lay.w, PAGE_W - 2 * MARGIN), f.y + lay.asc, p);
        f.y += lay.asc + lay.desc + 8f;
        drawRule(f);
        f.y += 20f;
        drawLabel(f, labels, ar, ar ? "\u0627\u0644\u062e\u0637\u0648\u0627\u062a" : "WORKING");
        f.y += 14f;
    }

    /** Four decimal places, the same rule the working uses. */
    private static String round4(String v) {
        int dot = v == null ? -1 : v.indexOf('.');
        if (dot < 0 || v.length() - dot - 1 <= 4) {
            return v == null ? "" : v;
        }
        try {
            return new java.math.BigDecimal(v).setScale(4, java.math.RoundingMode.HALF_UP)
                    .toPlainString();
        } catch (RuntimeException e) {
            return v;
        }
    }

    private static void drawRule(Flow f) {
        Paint rule = new Paint();
        rule.setColor(RULE);
        rule.setStrokeWidth(0.8f);
        f.canvas.drawLine(MARGIN, f.y, PAGE_W - MARGIN, f.y, rule);
    }

    private static void drawLabel(Flow f, Typeface labels, boolean ar, String text) {
        Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        label.setTypeface(labels);
        label.setColor(MUTED);
        label.setTextSize(9f);
        label.setLetterSpacing(0.18f);
        label.setTextAlign(ar ? Paint.Align.RIGHT : Paint.Align.LEFT);
        f.canvas.drawText(text, ar ? PAGE_W - MARGIN : MARGIN, f.y, label);
    }

    private static int proseLines(String text, Paint p, float width) {
        if (text == null || text.length() == 0) {
            return 1;
        }
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int lines = 1;
        for (int i = 0; i < words.length; i++) {
            String probe = line.length() == 0 ? words[i] : line + " " + words[i];
            if (p.measureText(probe) > width && line.length() > 0) {
                lines++;
                line.setLength(0);
                line.append(words[i]);
            } else {
                line.setLength(0);
                line.append(probe);
            }
        }
        return lines;
    }

    /**
     * One worked step: the piece, an equals sign with room around it, then what it came to.
     * The equals gets its own gap so it never reads as part of a fraction bar.
     */
    private static float drawStepLine(Canvas canvas, Steps.Step one, Typeface face, float y,
                                      boolean arabic) {
        if (one.rule == Steps.Rule.CARRIED) {
            String only = arabic ? arabicDigits(one.left()) : one.left();
            return drawMath(canvas, only, face, 14f, y, arabic);
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face);
        p.setColor(INK);
        p.setTextSize(14f);
        Paint pe = new Paint(p);
        pe.setTextSize(15f);
        String ls = one.left();
        String rs = one.right();
        if (arabic) {
            ls = arabicDigits(ls);
            rs = arabicDigits(rs);
        }
        MathText.Layout a = MathText.layout(ls, p, 14f);
        MathText.Layout e = MathText.layout(one.approx ? "\u2248" : "=", pe, 15f);
        MathText.Layout b = MathText.layout(rs, p, 14f);
        float gap = 9f;
        float total = a.w + gap + e.w + gap + b.w;
        float baseline = y + Math.max(a.asc, Math.max(e.asc, b.asc));
        float x = arabic ? PAGE_W - MARGIN - total : MARGIN;
        a.draw(canvas, x + a.w, baseline, p);
        e.draw(canvas, x + a.w + gap + e.w, baseline, pe);
        b.draw(canvas, x + a.w + gap + e.w + gap + b.w, baseline, p);
        return baseline + Math.max(a.desc, Math.max(e.desc, b.desc));
    }

    /**
     * The expression at the top of the page: shrunk until it fits the width, and only split
     * across lines, at an operator, when even the smallest readable size is too wide.
     */
    private static float drawMathFit(Flow f, String text, Typeface face, float big, float small,
                                     boolean ar) {
        float width = PAGE_W - 2 * MARGIN;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face);
        p.setColor(INK);
        float size = big;
        MathText.Layout lay = null;
        for (float s = big; s >= small - 0.01f; s -= 1f) {
            MathText.Layout probe = MathText.layout(text, p, s);
            if (probe.w <= width) {
                size = s;
                lay = probe;
                break;
            }
        }
        if (lay != null) {
            p.setTextSize(size);
            float baseline = f.y + lay.asc;
            float left = ar ? PAGE_W - MARGIN - lay.w : MARGIN;
            lay.draw(f.canvas, left + lay.w, baseline, p);
            return baseline + lay.desc;
        }
        // Too wide to shrink: break it at an operator and lay the parts as maths, one per line.
        List<String> parts = wrapMath(text, p, small, width);
        p.setTextSize(small);
        float y = f.y;
        for (int i = 0; i < parts.size(); i++) {
            MathText.Layout one = MathText.layout(parts.get(i), p, small);
            float baseline = y + one.asc;
            float left = ar ? PAGE_W - MARGIN - one.w : MARGIN;
            one.draw(f.canvas, left + one.w, baseline, p);
            y = baseline + one.desc + 4f;
        }
        return y;
    }

    /** Splits an expression into lines that fit, cutting after an operator, never inside one. */
    private static List<String> wrapMath(String text, Paint p, float size, float width) {
        List<String> out = new ArrayList<String>();
        String s = text == null ? "" : text;
        int start = 0;
        int lastCut = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '+' || c == '-' || c == '\u00d7' || c == '*' || c == '/' || c == '='
                    || c == '\u2212') {
                lastCut = i + 1;
            }
            if (p.measureText(s.substring(start, i + 1)) > width && lastCut > start) {
                out.add(s.substring(start, lastCut));
                start = lastCut;
                lastCut = -1;
            }
        }
        if (start < s.length()) {
            out.add(s.substring(start));
        }
        if (out.isEmpty()) {
            out.add(s);
        }
        return out;
    }

    /** Draws one expression with the maths layout and returns the y below it. */
    private static float drawMath(Canvas canvas, String text, Typeface face, float size,
                                  float y, boolean rightToLeft) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face);
        p.setColor(INK);
        p.setTextSize(size);
        MathText.Layout lay = MathText.layout(text == null ? "" : text, p, size);
        float baseline = y + lay.asc;
        float left = rightToLeft ? PAGE_W - MARGIN - lay.w : MARGIN;
        lay.draw(canvas, left + lay.w, baseline, p);
        return baseline + lay.desc;
    }

    /** Wraps one line of prose into the width. Arabic lines are laid out right to left. */
    private static float drawParagraph(Canvas canvas, String text, Paint p, float left, float y,
                                       float width, boolean rightToLeft) {
        if (text == null || text.length() == 0) {
            return y;
        }
        Paint.FontMetrics fm = p.getFontMetrics();
        float lineH = (fm.descent - fm.ascent) * 1.25f;
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        float baseline = y - fm.ascent;
        for (int i = 0; i < words.length; i++) {
            String probe = line.length() == 0 ? words[i] : line + " " + words[i];
            if (p.measureText(probe) > width && line.length() > 0) {
                drawLine(canvas, line.toString(), p, left, baseline, width, rightToLeft);
                line.setLength(0);
                line.append(words[i]);
                baseline += lineH;
            } else {
                line.setLength(0);
                line.append(probe);
            }
        }
        if (line.length() > 0) {
            drawLine(canvas, line.toString(), p, left, baseline, width, rightToLeft);
        }
        return baseline + fm.descent;
    }


    private static void drawLine(Canvas canvas, String s, Paint p, float left, float baseline,
                                 float width, boolean rightToLeft) {
        p.setTextAlign(Paint.Align.LEFT);
        float x = rightToLeft ? left + width - p.measureText(s) : left;
        canvas.drawText(s, x, baseline, p);
    }
}
