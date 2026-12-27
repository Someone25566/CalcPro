package com.youssef.calcpro;

/**
 * What the problem is asking for, in one line, before the answer.
 *
 * A calculator that answers without saying what it is answering is a calculator you have to
 * interpret. This says it: a line that starts with a name defines that name, an expression with
 * a letter the engine does not know is asking for that letter, and anything else is asking to be
 * evaluated. It never invents a goal: if nothing is unknown, it says so plainly.
 */
final class Goal {

    private static final String[] KNOWN = {"sin", "cos", "tan", "asin", "acos", "atan",
        "sinh", "cosh", "tanh", "ln", "log", "log2", "log10", "exp", "sqrt", "cbrt", "abs",
        "ans", "ncr", "npr", "round", "gcd", "mod", "e", "pi"};

    private Goal() {
    }

    /** The line to show above the answer, or "" when there is no expression yet. */
    static String of(String expr, boolean arabic) {
        String e = expr == null ? "" : expr.trim();
        if (e.length() == 0) {
            return "";
        }
        int eq = e.indexOf('=');
        if (eq > 0) {
            String left = e.substring(0, eq).trim();
            if (isName(left)) {
                // a definition such as "y = x^2 - 3x + 1" is a curve, not a number to find: the
                // line says what the app will actually do with it
                String right = e.substring(eq + 1);
                String against = unknownOf(right);
                if (against.length() > 0) {
                    return arabic
                            ? "\u0627\u0644\u0631\u0633\u0645 \u0627\u0644\u0628\u064a\u0627\u0646\u064a \u0644\u0640 " + left
                              + " \u0628\u062f\u0644\u0627\u0644\u0629 " + against + "."
                            : "Graph of " + left + " against " + against + ".";
                }
                return arabic
                        ? "\u0627\u0644\u0645\u0637\u0644\u0648\u0628 \u0625\u064a\u062c\u0627\u062f \u0642\u064a\u0645\u0629 " + left + "."
                        : "Find the value of " + left + ".";
            }
        }
        if (PlotFigure.implicit(e)) {
            // both variables are in the formula: the picture is the answer, and there is no
            // value to give either of them
            return arabic
                    ? "\u0627\u0644\u0645\u0646\u062d\u0646\u0649 \u0627\u0644\u0630\u064a \u062a\u0631\u0633\u0645\u0647 \u0647\u0630\u0647 \u0627\u0644\u0645\u0639\u0627\u062f\u0644\u0629."
                    : "The curve this equation draws.";
        }
        String unknown = unknownOf(e);
        if (unknown.length() > 0) {
            // A free variable has no value here, so the line says what is actually true rather
            // than promising an answer the app cannot give.
            return arabic
                    ? "\u0644\u0627 \u0642\u064a\u0645\u0629 \u0644\u0640 " + unknown + " \u0628\u0639\u062f: \u0623\u0639\u0637\u0647 \u0642\u064a\u0645\u0629 \u0644\u064a\u064f\u062d\u0633\u0628 \u0627\u0644\u062a\u0639\u0628\u064a\u0631."
                    : unknown + " has no value: give it one to evaluate the expression.";
        }
        return arabic
                ? "\u0627\u0644\u0645\u0637\u0644\u0648\u0628 \u062d\u0633\u0627\u0628 \u0642\u064a\u0645\u0629 \u0627\u0644\u062a\u0639\u0628\u064a\u0631."
                : "Evaluate the expression.";
    }

    /** True when the text is a single name the reader could be solving for, such as "X". */
    private static boolean isName(String s) {
        if (s.length() == 0 || s.length() > 3) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isLetter(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /** The first letter run the engine has no value for, or "" when there is none. */
    static String unknownOf(String expr) {
        StringBuilder run = new StringBuilder();
        for (int i = 0; i <= expr.length(); i++) {
            char c = i < expr.length() ? expr.charAt(i) : ' ';
            if (Character.isLetter(c) && c != '\u03c0') {
                run.append(c);
                continue;
            }
            if (run.length() > 0) {
                String word = run.toString();
                if (!known(word)) {
                    return word;
                }
                run.setLength(0);
            }
        }
        return "";
    }

    private static boolean known(String word) {
        for (int i = 0; i < KNOWN.length; i++) {
            if (KNOWN[i].equalsIgnoreCase(word)) {
                return true;
            }
        }
        return false;
    }
}
