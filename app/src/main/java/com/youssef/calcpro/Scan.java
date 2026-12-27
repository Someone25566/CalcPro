package com.youssef.calcpro;

import android.content.Context;
import android.graphics.Bitmap;

import org.bytedeco.leptonica.PIX;
import org.bytedeco.tesseract.TessBaseAPI;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

import static org.bytedeco.leptonica.global.leptonica.pixDestroy;
import static org.bytedeco.leptonica.global.leptonica.pixRead;

/**
 * Reads an expression out of a photo, offline, with the Tesseract engine bundled in the app.
 *
 * Two halves: {@link #read} runs the engine, {@link #clean} turns whatever the engine saw into
 * something the parser can take. The cleaning is plain Java with no Android in it, so it is
 * tested on a desktop JVM; the engine only runs on a device.
 */
final class Scan {

    private Scan() {
    }

    /** The languages bundled in assets/tessdata. Arabic first: it also covers Latin digits. */
    private static final String LANGS = "ara+eng";

    /**
     * Reads the text in the picture. Returns the raw engine output, or "" when the engine
     * cannot run. Never throws: a photo that cannot be read is a normal outcome, not a crash.
     */
    static String read(Context c, Bitmap bmp) {
        if (bmp == null) {
            return "";
        }
        TessBaseAPI api = new TessBaseAPI();
        PIX pix = null;
        try {
            File dir = dataDir(c);
            if (dir == null) {
                return "";
            }
            if (api.Init(dir.getAbsolutePath(), LANGS) != 0) {
                return "";
            }
            File png = new File(c.getCacheDir(), "scan.png");
            OutputStream out = new FileOutputStream(png);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            pix = pixRead(png.getAbsolutePath());
            if (pix == null) {
                return "";
            }
            api.SetImage(pix);
            String text = api.GetUTF8Text().getString();
            png.delete();
            return text == null ? "" : text;
        } catch (Throwable t) {
            return "";
        } finally {
            try {
                api.End();
            } catch (Throwable ignored) {
            }
            if (pix != null) {
                try {
                    pixDestroy(pix);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** Copies the bundled language data out of the APK once, and returns its folder. */
    private static File dataDir(Context c) {
        File dir = new File(c.getFilesDir(), "tessdata");
        if (!dir.exists() && !dir.mkdirs()) {
            return null;
        }
        String[] files = {"ara.traineddata", "eng.traineddata"};
        for (int i = 0; i < files.length; i++) {
            File f = new File(dir, files[i]);
            if (f.length() > 1024) {
                continue;
            }
            try {
                InputStream in = c.getAssets().open("tessdata/" + files[i]);
                OutputStream out = new FileOutputStream(f);
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                in.close();
                out.close();
            } catch (Throwable t) {
                return null;
            }
        }
        return dir;
    }

    /** "X", "y", "ab": a name on its own, which is what a definition starts with. */
    static boolean isBareName(String s) {
        if (s == null || s.length() == 0 || s.length() > 3) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isLetter(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasDigit(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isDigit(s.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /** The name a photographed "X = ..." is asking for, or "" when it is not a definition. */
    static String definedName(String raw) {
        if (raw == null) {
            return "";
        }
        int eq = raw.indexOf('=');
        if (eq < 0) {
            return "";
        }
        String left = raw.substring(0, eq).trim();
        String right = raw.substring(eq + 1).trim();
        return isBareName(left) && hasDigit(right) ? left : "";
    }

    /** True when the cleaned text has at least one digit and something to operate on. */
    static boolean usable(String cleaned) {
        if (cleaned == null || cleaned.length() == 0) {
            return false;
        }
        boolean digit = false;
        for (int i = 0; i < cleaned.length(); i++) {
            if (Character.isDigit(cleaned.charAt(i))) {
                digit = true;
                break;
            }
        }
        return digit;
    }

    /**
     * Turns engine output into an expression string: Arabic-Indic digits become ASCII, the
     * Arabic decimal separator becomes a point, typographic operators become the plain ones,
     * a stray "=" and everything after it is dropped, spaces and Arabic letters go, and any
     * character the parser cannot use is removed. Returns "" when nothing usable is left.
     */
    static String clean(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch >= '\u0660' && ch <= '\u0669') {
                b.append((char) ('0' + (ch - '\u0660')));
            } else if (ch >= '\u06F0' && ch <= '\u06F9') {
                b.append((char) ('0' + (ch - '\u06F0')));
            } else if (ch >= '\u0966' && ch <= '\u096F') {
                b.append((char) ('0' + (ch - '\u0966')));
            } else if (ch == '\u066B') {
                b.append('.');
            } else if (ch == '\u00D7' || ch == '\u2715' || ch == '\u2716' || ch == '\u22C5'
                    || ch == '\u2217' || ch == '\u00B7') {
                b.append('*');
            } else if (ch == '\u00F7' || ch == '\u2215' || ch == '\u2044') {
                b.append('/');
            } else if (ch == '\u2212' || ch == '\u2013' || ch == '\u2014' || ch == '\u2012') {
                b.append('-');
            } else if (ch == '\uFF0B') {
                b.append('+');
            } else if (ch == '\uFF1D') {
                b.append('=');
            } else if (ch == '\u221A') {
                b.append("sqrt");
            } else if (ch == '\u00B2') {
                b.append("^2");
            } else if (ch == '\u00B3') {
                b.append("^3");
            } else if (ch == '\u00D7') {
                b.append('*');
            } else if (ch == '\u066A') {
                b.append('%');
            } else {
                b.append(ch);
            }
        }
        String s = b.toString();
        int eq = s.indexOf('=');
        if (eq >= 0) {
            String left = s.substring(0, eq).trim();
            String right = s.substring(eq + 1).trim();
            // "X = 2+3" is a definition: the thing to work out is the right-hand side, and the
            // name is what the answer is being given for. Anything else keeps the left side.
            s = (isBareName(left) && hasDigit(right)) ? right : left;
        }
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') {
                out.append(ch);
            } else if (ch == '.' || ch == ',' || ch == '+' || ch == '-' || ch == '*'
                    || ch == '/' || ch == '^' || ch == '(' || ch == ')' || ch == '!'
                    || ch == '%' || ch == ' ') {
                if (ch != ' ') {
                    out.append(ch);
                }
            } else if (ch >= 'a' && ch <= 'z') {
                out.append(ch);
            } else if (ch >= 'A' && ch <= 'Z') {
                out.append(Character.toLowerCase(ch));
            } else if (ch == '\u03C0' || ch == '\u221E') {
                out.append(ch);
            } else if (ch == '\u066B') {
                out.append('.');
            }
        }
        // OCR often reads a multiplication sign as the letter x between two numbers.
        String t = out.toString();
        StringBuilder fixed = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch == 'x' && i > 0 && i < t.length() - 1
                    && isDigitOrClose(t.charAt(i - 1)) && isDigitOrOpen(t.charAt(i + 1))) {
                fixed.append('*');
            } else {
                fixed.append(ch);
            }
        }
        return usable(fixed.toString()) ? fixed.toString() : "";
    }

    private static boolean isDigitOrClose(char c) {
        return (c >= '0' && c <= '9') || c == ')' || c == '!' || c == '%' || c == '\u03C0';
    }

    private static boolean isDigitOrOpen(char c) {
        return (c >= '0' && c <= '9') || c == '(' || c == '\u03C0';
    }
}
