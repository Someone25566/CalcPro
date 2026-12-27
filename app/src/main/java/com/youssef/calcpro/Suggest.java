package com.youssef.calcpro;

import java.util.ArrayList;
import java.util.List;

/**
 * The chips offered while he is writing: the function he is halfway through, the bracket he has
 * left open, and the piece that usually comes next.
 *
 * Nothing here inserts anything. A chip carries the text it would add; the input only changes when
 * he taps one, and typing never moves the cursor on its own.
 */
final class Suggest {

    static final class Chip {
        final String label;
        final String insert;

        Chip(String label, String insert) {
            this.label = label;
            this.insert = insert;
        }
    }

    /** The names a half-typed word can become. */
    private static final String[] NAMES = {"sin", "cos", "tan", "asin", "acos", "atan",
            "sinh", "cosh", "tanh", "ln", "log", "sqrt", "abs", "exp"};

    /** How many chips one moment is allowed: more than this is a menu, not a nudge. */
    private static final int MOST = 4;

    private Suggest() {
    }

    /** What a function looks like on a chip. */
    private static String labelFor(String name) {
        return name.equals("sqrt") ? "\u221a" : name;
    }

    private static String insertFor(String name) {
        return name + "(";
    }

    /**
     * The chips worth offering at this point in this expression.
     */
    static List<Chip> at(String expr, int cursor) {
        List<Chip> out = new ArrayList<Chip>();
        if (expr == null) {
            expr = "";
        }
        // chips belong to the end of the line, where he is writing: offering them anywhere else
        // would mean guessing where the text should land, and the cursor never moves on its own
        if (cursor != expr.length() || expr.length() == 0) {
            return out;
        }
        String word = tailWord(expr);

        // 1. the word he is typing, if it can still become a name
        if (word.length() > 0 && !isNumberWord(word)) {
            for (int i = 0; i < NAMES.length; i++) {
                if (NAMES[i].startsWith(word) && !NAMES[i].equals(word)) {
                    add(out, labelFor(NAMES[i]), insertFor(NAMES[i]));
                }
            }
            if (out.size() >= 2) {
                return out;
            }
        }

        // 2. a bracket he has left open
        int open = 0;
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if (c == '(') {
                open++;
            } else if (c == ')') {
                open--;
            }
        }
        if (open > 0) {
            add(out, ")", ")");
        }

        // 3. a function name that has no bracket yet: the bracket is the next piece
        if (Character.isLetter(expr.charAt(expr.length() - 1)) && Parser.isFunction(word)) {
            add(out, word + "(", word + "(");
            return out;
        }

        // 4. the piece that usually comes next, from the character in front of the cursor
        char last = expr.charAt(expr.length() - 1);
        if (last == '=' || isOperator(last)) {
            add(out, "\u221a", "sqrt(");
            add(out, "sin", "sin(");
            add(out, "x", "x");
            add(out, "y", "y");
        } else if (last == '(') {
            add(out, "x", "x");
            add(out, "y", "y");
            add(out, "\u03c0", "\u03c0");
        } else if (last == 'x' || last == 'y' || last == ')' || last == '\u03c0'
                || Character.isDigit(last)) {
            add(out, "\u00d7", "\u00d7");
            add(out, "+", "+");
            add(out, "\u2212", "-");
            add(out, "^2", "^2");
            if (hasVar(expr) && expr.indexOf('=') < 0) {
                add(out, "=", "=");
            }
        }
        return out;
    }

    private static void add(List<Chip> out, String label, String insert) {
        if (out.size() >= MOST) {
            return;
        }
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).insert.equals(insert)) {
                return;
            }
        }
        out.add(new Chip(label, insert));
    }

    /** The run of letters immediately before the cursor, or "". */
    private static String tailWord(String before) {
        int i = before.length();
        while (i > 0 && Character.isLetter(before.charAt(i - 1))) {
            i--;
        }
        return before.substring(i);
    }

    private static boolean isNumberWord(String w) {
        return w.equals("e") || w.equals("pi");
    }

    private static boolean isOperator(char c) {
        return c == '+' || c == '-' || c == '*' || c == '/' || c == '^'
                || c == '\u00d7' || c == '\u00f7' || c == '\u2212';
    }

    private static boolean hasVar(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == 'x' || c == 'y') {
                boolean before = i == 0 || !Character.isLetter(s.charAt(i - 1));
                boolean after = i == s.length() - 1 || !Character.isLetter(s.charAt(i + 1));
                if (before && after) {
                    return true;
                }
            }
        }
        return false;
    }
}
