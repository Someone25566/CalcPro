package com.youssef.calcpro;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** The calculator screen. */
public class MainActivity extends Activity {

    private static final String OP_CHARS = "+-\u2212\u00d7\u00f7*/^!%";

    private Prefs prefs;
    private Theme theme;
    private Style style;
    private boolean deg;
    private boolean second;
    private boolean sciOpen;
    private boolean justEvaluated;

    private String expr = "";
    private int cursor;
    private Val ans;
    private double mem;
    private String lastResult = "";
    /** The name a photographed "X = ..." was asking for, so the goal line can say so. */
    private String scanName = "";
    private android.graphics.Bitmap figureBitmap;
    private String figureExpr = "";
    private boolean figureDeg;
    private ArrayList<Prefs.Entry> history;

    private FrameLayout root;
    private LinearLayout column;
    private LinearLayout topBar;
    private DisplayView display;
    private LinearLayout suggestion;
    private android.widget.HorizontalScrollView chipScroll;
    private LinearLayout chipStrip;
    /** The repair offered after a failed =, waiting for one tap. */
    private Repair.Fix repairFix;
    private LinearLayout sciPanel;
    private LinearLayout keypad;
    private FrameLayout figureCard;
    private ImageView figureImage;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Runnable figureRunnable;

    /** The figure is drawn only when he asks for it, never on its own. */
    private boolean graphOn;
    private int cardHeight;
    private TextView graphChip;
    private TextView fxChip;
    private TextView degChip;
    private IconView historyIcon;
    private IconView themeIcon;
    private IconView settingsIcon;
    private IconView scanIcon;
    private IconView exportIcon;
    private android.net.Uri camUri;
    private static final int REQ_CAM = 4101;
    private static final int REQ_PICK = 4102;
    private final ArrayList<KeyButton> keys = new ArrayList<KeyButton>();

    /** The maths face: Computer Modern's own shapes, set the way a book sets them. */
    private void loadMathFaces() {
        try {
            android.graphics.Typeface roman =
                    android.graphics.Typeface.createFromAsset(getAssets(), "fonts/LMRoman.otf");
            android.graphics.Typeface italic = android.graphics.Typeface
                    .createFromAsset(getAssets(), "fonts/LMRoman-Italic.otf");
            MathText.setMathFaces(roman, italic);
        } catch (Throwable t) {
            // fall back to the platform face rather than crash over a font
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        loadMathFaces();
        theme = Theme.byId(prefs.theme());
        style = Style.byId(prefs.style());
        deg = prefs.degrees();
        history = prefs.history();
        mem = prefs.memory();
        sciOpen = prefs.sciDefault();

        build();
        applyTheme(theme, false);
        refreshChips();
        updatePreview();
        handleSendIntent(getIntent());
    }

    /** A photo shared into the app from anywhere else opens the reading flow directly. */
    private void handleSendIntent(android.content.Intent intent) {
        if (intent == null || !android.content.Intent.ACTION_SEND.equals(intent.getAction())) {
            return;
        }
        Object extra = intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM);
        if (extra instanceof android.net.Uri) {
            readPhoto((android.net.Uri) extra);
        }
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleSendIntent(intent);
    }

    // ------------------------------------------------------------------ build

    private void build() {
        root = new FrameLayout(this);
        column = Ui.vertical(this);
        column.setPadding(Ui.dpi(this, 7), 0, Ui.dpi(this, 7), Ui.dpi(this, 8));
        root.addView(column, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        buildTopBar();
        column.addView(topBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(this, 50)));

        display = new DisplayView(this, null);
        display.setCaretListener(new DisplayView.CaretListener() {
            @Override
            public void onCaretMoved() {
                cursor = display.cursor();
            }
        });
        column.addView(display, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        figureCard = new FrameLayout(this);
        figureCard.setBackground(Ui.round(theme.cardBg, Ui.dp(this, 16)));
        figureCard.setPadding(Ui.dpi(this, 6), Ui.dpi(this, 6), Ui.dpi(this, 6), Ui.dpi(this, 6));
        figureCard.setVisibility(View.GONE);
        figureCard.setClickable(true);
        figureCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                exportPdf();
            }
        });
        figureImage = new ImageView(this);
        figureImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        figureCard.addView(figureImage, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        float heightDp = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density;
        cardHeight = Ui.dpi(this, heightDp < 700 ? 150 : 192);
        LinearLayout.LayoutParams figLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, cardHeight);
        figLp.bottomMargin = Ui.dpi(this, 6);
        column.addView(figureCard, figLp);

        suggestion = Ui.vertical(this);
        suggestion.setVisibility(View.GONE);
        LinearLayout.LayoutParams sugLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sugLp.bottomMargin = Ui.dpi(this, 6);
        column.addView(suggestion, sugLp);

        // the chips sit on the input surface, between the display and the keypad, and take no
        // room at all when there is nothing worth offering
        chipScroll = new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setVisibility(View.GONE);
        chipStrip = Ui.horizontal(this);
        chipScroll.addView(chipStrip, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(this, 38));
        chipLp.bottomMargin = Ui.dpi(this, 4);
        column.addView(chipScroll, chipLp);

        sciPanel = buildSciPanel();
        sciPanel.setVisibility(sciOpen ? View.VISIBLE : View.GONE);
        column.addView(sciPanel, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        keypad = buildKeypad();
        column.addView(keypad, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.28f));

    }

    private void buildTopBar() {
        topBar = Ui.horizontal(this);

        historyIcon = new IconView(this);
        historyIcon.config(IconView.HISTORY, 0xFFFFFFFF);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dpi(this, 34), Ui.dpi(this, 34));
        historyIcon.setLayoutParams(ilp);
        historyIcon.setClickable(true);
        historyIcon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                openHistory();
            }
        });
        topBar.addView(historyIcon);

        fxChip = makeChip("fx");
        fxChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                setSci(!sciOpen, true);
            }
        });
        topBar.addView(fxChip);

        graphChip = makeChip("graph");
        graphChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                onKey("graph");
                if (graphOn) {
                    hideSuggestion();
                }
            }
        });
        topBar.addView(graphChip);

        degChip = makeChip("DEG");
        degChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                deg = !deg;
                prefs.setDegrees(deg);
                refreshChips();
                updatePreview();
            }
        });
        topBar.addView(degChip);

        View fill = new View(this);
        topBar.addView(fill, new LinearLayout.LayoutParams(0, 1, 1f));

        scanIcon = new IconView(this);
        scanIcon.config(IconView.CAMERA, 0xFFFFFFFF);
        scanIcon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(this, 34), Ui.dpi(this, 34)));
        scanIcon.setClickable(true);
        scanIcon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                openScan();
            }
        });
        topBar.addView(scanIcon);

        themeIcon = new IconView(this);
        themeIcon.config(IconView.THEME, 0xFFFFFFFF);
        themeIcon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(this, 34), Ui.dpi(this, 34)));
        themeIcon.setClickable(true);
        themeIcon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                openThemes();
            }
        });
        topBar.addView(themeIcon);

        exportIcon = new IconView(this);
        exportIcon.config(IconView.EXPORT, 0xFFFFFFFF);
        exportIcon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(this, 34), Ui.dpi(this, 34)));
        exportIcon.setClickable(true);
        exportIcon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                exportPdf();
            }
        });
        topBar.addView(exportIcon);

        settingsIcon = new IconView(this);
        settingsIcon.config(IconView.SETTINGS, 0xFFFFFFFF);
        settingsIcon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(this, 34), Ui.dpi(this, 34)));
        settingsIcon.setClickable(true);
        settingsIcon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                openSettings();
            }
        });
        topBar.addView(settingsIcon);
    }

    private TextView makeChip(String label) {
        TextView t = Ui.text(this, label, 13, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dpi(this, 11), Ui.dpi(this, 6), Ui.dpi(this, 11), Ui.dpi(this, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dpi(this, 6);
        t.setLayoutParams(lp);
        t.setClickable(true);
        return t;
    }

    private LinearLayout buildKeypad() {
        LinearLayout pad = Ui.vertical(this);
        // the row that makes an equation typeable: a variable, brackets, a function, and the
        // key that draws it. Without these the figure could not be asked for at all.
        String[][] alg = {{"x", "x"}, {"y", "y"}, {"(", "("}, {")", ")"}, {"sin", "sin("},
                {"\u232b", "DEL"}};
        LinearLayout algRow = Ui.horizontal(this);
        algRow.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.92f));
        for (int i = 0; i < alg.length; i++) {
            String label = alg[i][0];
            boolean fn = !label.equals("x") && !label.equals("y");
            KeyButton k = makeKey(label, alg[i][1], fn ? KeyButton.FN : KeyButton.NUM, false);
            k.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.MATCH_PARENT, 1f));
            algRow.addView(k);
        }
        pad.addView(algRow);
        String[][] rows = {
                {"AC", "\u00b1", "%", "\u00f7"},
                {"7", "8", "9", "\u00d7"},
                {"4", "5", "6", "\u2212"},
                {"1", "2", "3", "+"},
                {"0", ".", "="}
        };
        for (int r = 0; r < rows.length; r++) {
            LinearLayout row = Ui.horizontal(this);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            for (int i = 0; i < rows[r].length; i++) {
                String label = rows[r][i];
                boolean zero = label.equals("0");
                KeyButton k = makeKey(label, label, kindOf(label), zero);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.MATCH_PARENT, zero ? 2.04f : 1f);
                k.setLayoutParams(lp);
                row.addView(k);
            }
            pad.addView(row);
        }
        return pad;
    }

    private int kindOf(String label) {
        if (label.equals("AC") || label.equals("\u00b1") || label.equals("%")) {
            return KeyButton.FN;
        }
        if (label.equals("+") || label.equals("\u2212") || label.equals("\u00d7")
                || label.equals("\u00f7") || label.equals("=")) {
            return KeyButton.OP;
        }
        return KeyButton.NUM;
    }

    /** The chosen style with the keypad-shape setting folded in. */
    private Style look() {
        return style.forShape(prefs.shape());
    }

    private KeyButton makeKey(String label, String action, int kind, boolean pill) {
        KeyButton k = new KeyButton(this);
        k.config(label, action, kind, pill);
        k.setTheme(theme, look());
        k.setAnimations(prefs.animations());
        final String act = action;
        k.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                onKey(act);
            }
        });
        keys.add(k);
        return k;
    }

    private LinearLayout buildSciPanel() {
        LinearLayout panel = Ui.vertical(this);
        for (int r = 0; r < 5; r++) {
            LinearLayout row = Ui.horizontal(this);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(this, 45)));
            for (int i = 0; i < 5; i++) {
                KeyButton k = new KeyButton(this);
                k.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.MATCH_PARENT, 1f));
                k.setTheme(theme, look());
                k.setAnimations(prefs.animations());
                keys.add(k);
                row.addView(k);
            }
            panel.addView(row);
        }
        fillSci(panel);
        return panel;
    }

    private static final String[][] SCI_LABEL = {
            {"2nd", "sin", "cos", "tan", "ln"},
            {"x\u02b8", "x\u00b2", "\u221a", "log", "e\u02e3"},
            {"(", ")", "\u03c0", "e", "n!"},
            {"1/x", "|x|", "mod", "Ans", "\u232b"},
            {",", "MC", "MR", "M+", "M\u2212"}
    };

    private static final String[][] SCI_ACTION = {
            {"2nd", "sin(", "cos(", "tan(", "ln("},
            {"^", "^2", "\u221a(", "log(", "exp("},
            {"(", ")", "\u03c0", "e", "!"},
            {"1/(", "|PAIR|", " mod ", "ans", "DEL"},
            {",", "MC", "MR", "M+", "M\u2212"}
    };

    private static final String[][] SCI_LABEL2 = {
            {"2nd", "sin\u207b\u00b9", "cos\u207b\u00b9", "tan\u207b\u00b9", "e\u02e3"},
            {"\u02b8\u221ax", "x\u00b3", "\u221b", "10\u02e3", "ln"},
            {"(", ")", "\u03c0", "e", "nCr"},
            {"nPr", "round", "gcd", "Ans", "\u232b"},
            {",", "MC", "MR", "M+", "M\u2212"}
    };

    private static final String[][] SCI_ACTION2 = {
            {"2nd", "asin(", "acos(", "atan(", "exp("},
            {"root(", "^3", "\u221b(", "10^", "ln("},
            {"(", ")", "\u03c0", "e", "ncr("},
            {"npr(", "round(", "gcd(", "ans", "DEL"},
            {",", "MC", "MR", "M+", "M\u2212"}
    };

    private void fillSci(LinearLayout panel) {
        String[][] labels = second ? SCI_LABEL2 : SCI_LABEL;
        String[][] actions = second ? SCI_ACTION2 : SCI_ACTION;
        int idx = 0;
        for (int r = 0; r < panel.getChildCount(); r++) {
            ViewGroup row = (ViewGroup) panel.getChildAt(r);
            for (int i = 0; i < 5; i++) {
                KeyButton k = (KeyButton) row.getChildAt(i);
                String label = labels[r][i];
                final String act = actions[r][i];
                k.config(label, act, KeyButton.FN, false);
                k.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        tick();
                        onKey(act);
                    }
                });
                if (label.equals("2nd")) {
                    k.setActive(second);
                }
                idx++;
            }
        }
    }

    // ------------------------------------------------------------------ figure

    /**
     * The picture of the equation, drawn fresh when the expression settles. Only an expression
     * with a variable in it has a picture; a plain sum keeps the card hidden, so nothing on the
     * screen suggests a plot that does not exist.
     */
    private void scheduleFigure() {
        if (figureRunnable != null) {
            ui.removeCallbacks(figureRunnable);
        }
        figureRunnable = new Runnable() {
            @Override
            public void run() {
                updateFigure();
            }
        };
        ui.postDelayed(figureRunnable, 260);
    }

    private void updateFigure() {
        if (figureCard == null) {
            return;
        }
        String e = expr == null ? "" : expr.trim();
        if (!graphOn) {
            figureBitmap = null;
            figureExpr = "";
            figureImage.setImageDrawable(null);
            figureCard.setVisibility(View.GONE);
            refreshTypingChips();
            return;
        }
        if (e.equals(figureExpr) && deg == figureDeg && figureBitmap != null) {
            return;
        }
        android.graphics.Bitmap bm = null;
        if (e.length() > 0) {
            float d = getResources().getDisplayMetrics().density;
            int full = Math.max(480, getResources().getDisplayMetrics().widthPixels
                    - Ui.dpi(this, 14));
            int w = full;
            int h = Math.max(300, cardHeight - Ui.dpi(this, 12));
            double aspect = PlotFigure.implicitAspect(e, deg, ans);
            int cardH = cardHeight;
            if (aspect > 0) {
                // a curve in the plane gets a card shaped like itself: as tall as it can be read
                // off, and only as wide as the figure, so it is not a mark in a white letterbox.
                // The height is bounded by the keypad: on a 640dp screen its six rows are already
                // at their floor, so there the card keeps its usual height and only narrows.
                float screenH = getResources().getDisplayMetrics().heightPixels;
                int tall = h;
                if (screenH / d >= 700) {
                    tall = (int) Math.min(Math.min(screenH * 0.38f, Ui.dpi(this, 220)),
                            h + Ui.dpi(this, 44));
                }
                int wide = Math.min(full, PlotFigure.implicitWidth(this, tall, aspect));
                wide = Math.max(wide, Ui.dpi(this, 88));
                w = wide;
                h = tall;
                cardH = h + Ui.dpi(this, 12);
            }
            bm = PlotFigure.render(this, e, deg, ans, w, h);
            android.view.ViewGroup.LayoutParams lp = figureCard.getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams flp = (LinearLayout.LayoutParams) lp;
                flp.width = w;
                flp.height = cardH;
                int side = Math.max(0, (full - w) / 2);
                flp.leftMargin = side;
                flp.rightMargin = side;
                figureCard.setLayoutParams(flp);
            }
        }
        figureExpr = e;
        figureDeg = deg;
        if (bm == null) {
            figureBitmap = null;
            figureImage.setImageDrawable(null);
            figureCard.setVisibility(View.GONE);
            return;
        }
        figureBitmap = bm;
        figureImage.setImageBitmap(bm);
        figureCard.setVisibility(View.VISIBLE);
        // the card takes the room the chips were using: they come back when it goes
        refreshTypingChips();
    }

    /** The figure at print size, for the exported page. */
    private android.graphics.Bitmap figureForPage() {
        String e = expr == null ? "" : expr.trim();
        if (e.length() == 0) {
            return null;
        }
        return PlotFigure.render(this, e, deg, ans, 1400, 1120, 1.4f);
    }

    // ------------------------------------------------------------------- theme

    private void applyTheme(final Theme t, boolean animate) {
        final int from = theme.bg;
        theme = t;
        prefs.setTheme(t.id);
        if (animate && prefs.animations()) {
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(260);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator anim) {
                    float f = (Float) anim.getAnimatedValue();
                    int c = (Integer) new ArgbEvaluator().evaluate(f, from, t.bg);
                    root.setBackgroundColor(c);
                }
            });
            a.start();
        } else {
            root.setBackgroundColor(t.bg);
        }
        display.setTheme(t);
        display.setStyle(look());
        display.setAnimations(prefs.animations());
        for (int i = 0; i < keys.size(); i++) {
            keys.get(i).setTheme(t, look());
        }
        if (figureCard != null) {
            figureCard.setBackground(Ui.round(t.cardBg, Ui.dp(this, 16)));
        }
        historyIcon.setColor(Theme.alpha(t.display, 220));
        themeIcon.setColor(Theme.alpha(t.display, 220));
        settingsIcon.setColor(Theme.alpha(t.display, 220));
        refreshChips();
        Window w = getWindow();
        w.setStatusBarColor(t.bg);
        w.setNavigationBarColor(t.bg);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (t.light) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    private void refreshChips() {
        boolean on = theme.light;
        fxChip.setTextColor(sciOpen ? theme.accent : Theme.alpha(theme.display, 220));
        fxChip.setBackground(Ui.round(Theme.alpha(theme.display, sciOpen ? 26 : 14), Ui.dp(this, 14)));
        if (graphChip != null) {
            graphChip.setTextColor(graphOn ? theme.accent : Theme.alpha(theme.display, 220));
            graphChip.setBackground(Ui.round(Theme.alpha(theme.display, graphOn ? 26 : 14),
                    Ui.dp(this, 14)));
        }
        degChip.setText(deg ? "DEG" : "RAD");
        degChip.setTextColor(Theme.alpha(theme.display, 220));
        degChip.setBackground(Ui.round(Theme.alpha(theme.display, 14), Ui.dp(this, 14)));
    }

    // -------------------------------------------------------------------- keys

    private void onKey(String a) {
        if (a.equals("AC")) {
            clearAll();
            return;
        }
        if (a.equals("DEL")) {
            backspace();
            return;
        }
        if (a.equals("=")) {
            // an equation is written with = before it is worked out: while the expression holds
            // a variable and no equals sign yet, this key writes the equals sign
            if (expr.indexOf('=') < 0 && Goal.unknownOf(expr).length() > 0) {
                insert(" = ");
                return;
            }
            evaluate();
            return;
        }
        if (a.equals("\u00b1")) {
            toggleSign();
            return;
        }
        if (a.equals("MC")) {
            mem = 0;
            prefs.setMemory(0);
            Toast.makeText(this, "Memory cleared", Toast.LENGTH_SHORT).show();
            return;
        }
        if (a.equals("MR")) {
            String t = Fmt.dec(mem, prefs.sig());
            if (parseable(t)) {
                insert(t);
            }
            return;
        }
        if (a.equals("M+") || a.equals("M\u2212")) {
            double v;
            if (expr.trim().length() > 0) {
                Engine.Out o = Engine.calc(expr, deg, prefs.sig(), 0, ans);
                if (!o.ok) {
                    fail(o);
                    return;
                }
                v = o.val.d;
            } else if (ans != null) {
                v = ans.d;
            } else {
                v = 0;
            }
            mem += a.equals("M+") ? v : -v;
            prefs.setMemory(mem);
            Toast.makeText(this, "Memory " + Fmt.dec(mem, 8), Toast.LENGTH_SHORT).show();
            return;
        }
        if (a.equals("graph")) {
            graphOn = !graphOn;
            figureExpr = "";
            updateFigure();
            refreshChips();
            if (graphOn && (figureCard == null || figureCard.getVisibility() != View.VISIBLE)) {
                Toast.makeText(this, "Write an equation with x, like y = sin(x)",
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (a.equals("2nd")) {
            second = !second;
            fillSci(sciPanel);
            return;
        }
        if (a.equals("|PAIR|")) {
            // one tap on |x| gives both bars with the caret between them: an odd number of bars
            // is a formula that cannot be read, and that is a worse surprise than a second tap
            insert("|");
            insert("|");
            if (cursor > 0 && cursor <= expr.length()) {
                cursor--;
                display.setExpression(expr, cursor);
            }
            return;
        }
        insert(a);
    }

    private boolean isOperator(String s) {
        if (s.length() != 1) {
            return s.trim().equals("mod");
        }
        return OP_CHARS.indexOf(s.charAt(0)) >= 0;
    }

    /** Puts one space on each side of + and =, whatever the typist did. */
    private static String spaceOperators(String e) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < e.length(); i++) {
            char c = e.charAt(i);
            if (c == '+' || c == '=') {
                while (b.length() > 0 && b.charAt(b.length() - 1) == ' ') {
                    b.setLength(b.length() - 1);
                }
                if (b.length() > 0) {
                    b.append(' ');
                }
                b.append(c).append(' ');
                while (i + 1 < e.length() && e.charAt(i + 1) == ' ') {
                    i++;
                }
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }

    private void insert(String s) {
        repairFix = null;
        if (justEvaluated) {
            justEvaluated = false;
            if (isOperator(s) || s.equals("!") || s.equals("%")) {
                String carry = parseable(lastResult) ? lastResult : "ans";
                expr = carry;
                cursor = expr.length();
            } else {
                expr = "";
                cursor = 0;
            }
        }
        if (expr.length() > 220) {
            return;
        }
        if (s.equals(".") && dotInCurrentNumber()) {
            return;
        }
        String before = expr.substring(0, Math.min(cursor, expr.length()));
        String after = expr.substring(Math.min(cursor, expr.length()));
        // one spelling of an operator for every surface: the display, the figure and the page
        // all lay out the same string, so none of them can disagree about spacing
        String head = spaceOperators(before + s);
        expr = head + after;
        cursor = head.length();
        hideSuggestion();
        updatePreview();
    }

    private boolean parseable(String s) {
        if (s == null || s.length() == 0) {
            return false;
        }
        return Engine.calc(s, deg, 10, 0, null).ok;
    }

    private boolean dotInCurrentNumber() {
        int i = cursor - 1;
        while (i >= 0) {
            char c = expr.charAt(i);
            if (c >= '0' && c <= '9') {
                i--;
                continue;
            }
            if (c == '.') {
                return true;
            }
            break;
        }
        return false;
    }

    private void backspace() {
        if (justEvaluated) {
            justEvaluated = false;
        }
        if (expr.length() == 0 || cursor == 0) {
            return;
        }
        String[] fns = {"asin(", "acos(", "atan(", "sqrt(", "cbrt(", "sin(", "cos(", "tan(",
                "log(", "ln(", "exp(", "abs(", "ncr(", "npr(", "gcd(", "lcm(", "mod ", "ans", "\u221a("};
        String before = expr.substring(0, cursor);
        int cut = 1;
        for (int i = 0; i < fns.length; i++) {
            if (before.endsWith(fns[i])) {
                cut = fns[i].length();
                break;
            }
        }
        expr = expr.substring(0, cursor - cut) + expr.substring(cursor);
        cursor -= cut;
        hideSuggestion();
        updatePreview();
    }

    private void toggleSign() {
        if (expr.length() == 0) {
            return;
        }
        int start = Math.min(cursor, expr.length());
        while (start > 0) {
            char c = expr.charAt(start - 1);
            if ((c >= '0' && c <= '9') || c == '.') {
                start--;
            } else {
                break;
            }
        }
        if (start > 0 && expr.charAt(start - 1) == '-') {
            expr = expr.substring(0, start - 1) + expr.substring(start);
            cursor = Math.max(0, cursor - 1);
        } else {
            expr = expr.substring(0, start) + "-" + expr.substring(start);
            cursor = start + 1;
        }
        hideSuggestion();
        updatePreview();
    }

    private void clearAll() {
        expr = "";
        cursor = 0;
        justEvaluated = false;
        display.clear();
        hideSuggestion();
        updatePreview();
    }

    private void updatePreview() {
        display.setExpression(expr, cursor);
        refreshTypingChips();
        display.setGoal(scanName != null && scanName.length() > 0
                ? Goal.of(scanName + " = 0", false) : Goal.of(expr, false));
        if (expr.length() == 0) {
            display.setResult(new String[0], new String[0], 0, true);
            scheduleFigure();
            return;
        }
        // a variable with no value has no number: the result area stays empty rather than
        // printing an evaluation at zero, which would look like an answer and is not one
        if (Goal.unknownOf(expr).length() > 0) {
            display.setResult(new String[0], new String[0], 0, true);
            scheduleFigure();
            return;
        }
        scheduleFigure();
        String p = Engine.preview(expr, deg, prefs.sig(), ans);
        if (p.length() > 0 && !justEvaluated) {
            display.setResult(new String[]{"\u2248"},
                    new String[]{prefs.grouping() ? Fmt.group(p) : p}, 0, true);
        } else if (!justEvaluated) {
            display.setResult(new String[0], new String[0], 0, true);
        }
    }

    private void evaluate() {
        if (expr.trim().length() == 0) {
            return;
        }
        String unknown = Goal.unknownOf(expr);
        if (unknown.length() > 0) {
            lastResult = "";
            justEvaluated = false;
            display.setResult(new String[0], new String[0], 0, true);
            display.setGoal(Goal.of(expr, false));
            // an equation is not wrong, it is just not arithmetic: name the control that
            // answers it and point at the chip, with nothing red and nothing modal
            showHintCard(PlotFigure.implicit(expr)
                    ? "Press graph to see the curve."
                    : expr.indexOf('=') >= 0
                    ? "Press graph to see " + unknown + " against x."
                    : "Press graph to see it plotted.");
            refreshTypingChips();
            return;
        }
        Engine.Out o = Engine.calc(expr, deg, prefs.sig(), 0, ans);
        if (o.ok) {
            ans = o.val;
            lastResult = o.text;
            justEvaluated = true;
            cursor = expr.length();
            display.setExpression(expr, cursor);
            showForms(o);
            hideSuggestion();
            refreshTypingChips();
            addHistory(expr, o.text);
            tick();
        } else {
            fail(o);
        }
    }

    /**
     * A failed working: the corrected line as a chip he can take in one tap, and no red over it.
     * Only when no repair is close does the line say what the piece wants.
     */
    private void fail(Engine.Out o) {
        List<Repair.Fix> fixes = o.fixes;
        if (fixes != null && !fixes.isEmpty()) {
            repairFix = fixes.get(0);
            lastResult = "";
            justEvaluated = false;
            display.setResult(new String[0], new String[0], 0, true);
            display.setGoal(Goal.of(expr, false));
            hideSuggestion();
        } else {
            repairFix = null;
            display.setError(o.err == null ? "Something is wrong" : o.err.msg);
        }
        refreshTypingChips();
    }

    /** The same answer in every form worth showing: exact, decimal, scientific. */
    private void showForms(Engine.Out o) {
        ArrayList<String> labels = new ArrayList<String>();
        ArrayList<String> values = new ArrayList<String>();
        String dec = prefs.grouping() ? Fmt.group(o.text) : o.text;
        if (o.exact != null && !o.exact.equals(o.text)) {
            labels.add("exact");
            values.add(o.exact);
        }
        labels.add("decimal");
        values.add(dec);
        int sel = labels.size() - 1;
        String sci = Fmt.sci(o.val.d, prefs.sig());
        boolean worthSci = !sci.equals(o.text)
                && (Math.abs(o.val.d) >= 1e6 || (o.val.d != 0 && Math.abs(o.val.d) < 1e-4) || dec.length() > 12);
        if (worthSci) {
            labels.add("sci");
            values.add(sci);
        }
        display.setResult(labels.toArray(new String[labels.size()]),
                values.toArray(new String[values.size()]), sel, false);
    }

    private void addHistory(String e, String r) {
        history.add(0, new Prefs.Entry(e, r, System.currentTimeMillis()));
        while (history.size() > 100) {
            history.remove(history.size() - 1);
        }
        prefs.saveHistory(history);
    }

    // -------------------------------------------------------------- suggestion

    private void hideSuggestion() {
        suggestion.setVisibility(View.GONE);
        suggestion.removeAllViews();
    }

    // ------------------------------------------------------------ typing chips

    /**
     * Redraws the chips: the repair first when a failed = left one waiting, otherwise what he is
     * halfway through typing. Nothing is inserted here; a chip only carries what a tap would add.
     */
    private void refreshTypingChips() {
        if (chipStrip == null || chipScroll == null) {
            return;
        }
        chipStrip.removeAllViews();
        if (repairFix != null) {
            addChip("Did you mean: " + repairFix.expr, null, true);
            chipScroll.setVisibility(View.VISIBLE);
            return;
        }
        boolean cardShown = (figureCard != null && figureCard.getVisibility() == View.VISIBLE)
                || sciOpen;
        List<Suggest.Chip> chips = cardShown
                ? new ArrayList<Suggest.Chip>() : Suggest.at(expr, cursor);
        if (chips.isEmpty()) {
            chipScroll.setVisibility(View.GONE);
            return;
        }
        for (int i = 0; i < chips.size(); i++) {
            Suggest.Chip c = chips.get(i);
            addChip(c.label, c.insert, false);
        }
        chipScroll.setVisibility(View.VISIBLE);
    }

    private void addChip(String label, final String insert, boolean repair) {
        TextView chip = Ui.text(this, label, 14, repair ? theme.accent : theme.display, repair);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dpi(this, 14), 0, Ui.dpi(this, 14), 0);
        chip.setBackground(Ui.outlined(
                repair ? Theme.alpha(theme.accent, 22) : theme.cardBg,
                Theme.alpha(repair ? theme.accent : theme.display, repair ? 150 : 40),
                Ui.dp(this, 13), Ui.dp(this, 1f)));
        chip.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT);
        lp.rightMargin = Ui.dpi(this, 8);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tick();
                if (insert == null) {
                    acceptRepair();
                } else {
                    insert(insert);
                }
            }
        });
        chipStrip.addView(chip);
    }

    /** Takes the offered repair as the new line, and works it out. */
    private void acceptRepair() {
        if (repairFix == null) {
            return;
        }
        expr = repairFix.expr;
        cursor = expr.length();
        repairFix = null;
        justEvaluated = false;
        hideSuggestion();
        evaluate();
    }

    // ------------------------------------------------------------------- modes

    private void setSci(final boolean open, boolean animate) {
        sciOpen = open;
        prefs.setSciDefault(open);
        refreshChips();
        // the panel and the card cannot both have the room on a short screen: the panel would
        // squeeze the keypad into slivers, so the card steps aside while the panel is open and
        // comes back the moment it closes
        if (figureCard != null) {
            if (open && figureCard.getVisibility() == View.VISIBLE) {
                figureCard.setVisibility(View.GONE);
            } else if (!open && graphOn && figureBitmap != null
                    && figureCard.getVisibility() != View.VISIBLE) {
                figureCard.setVisibility(View.VISIBLE);
            }
        }
        if (!animate || !prefs.animations()) {
            sciPanel.setVisibility(open ? View.VISIBLE : View.GONE);
            return;
        }
        int w = column.getWidth();
        sciPanel.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int full = sciPanel.getMeasuredHeight();
        final ViewGroup.LayoutParams lp = sciPanel.getLayoutParams();
        if (open) {
            sciPanel.setVisibility(View.VISIBLE);
            sciPanel.setAlpha(0f);
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(200);
            a.setInterpolator(new DecelerateInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator anim) {
                    float f = (Float) anim.getAnimatedValue();
                    lp.height = (int) (full * f);
                    sciPanel.setAlpha(f);
                    sciPanel.requestLayout();
                }
            });
            a.start();
        } else {
            ValueAnimator a = ValueAnimator.ofFloat(1f, 0f);
            a.setDuration(170);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator anim) {
                    float f = (Float) anim.getAnimatedValue();
                    lp.height = (int) (full * f);
                    sciPanel.setAlpha(f);
                    sciPanel.requestLayout();
                    if (f <= 0.01f) {
                        sciPanel.setVisibility(View.GONE);
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    }
                }
            });
            a.start();
        }
    }

    private void openHistory() {
        Sheets.history(this, theme, prefs, new Sheets.HistoryCb() {
            @Override
            public void useResult(String r) {
                justEvaluated = false;
                insert(parseable(r) ? r : "ans");
            }

            @Override
            public void useExpression(String e) {
                expr = e;
                cursor = e.length();
                justEvaluated = false;
                hideSuggestion();
                updatePreview();
            }

            @Override
            public void clearHistory() {
                history.clear();
                prefs.saveHistory(history);
            }
        });
    }

    // ------------------------------------------------------------- photo scan

    /** Camera or gallery, then the recognised text lands in the expression line. */
    private void openScan() {
        final android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout sheet = Ui.vertical(this);
        sheet.setBackground(Ui.roundTop(theme.sheetBg, Ui.dp(this, 26)));
        sheet.setPadding(Ui.dpi(this, 18), Ui.dpi(this, 14), Ui.dpi(this, 18), Ui.dpi(this, 22));

        TextView title = Ui.text(this, "Read a problem from a photo", 19, theme.sheetFg, true);
        sheet.addView(title);
        TextView sub = Ui.text(this, "The picture is read on the phone. Nothing is uploaded.",
                12, Theme.alpha(theme.sheetFg, 150), false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dpi(this, 4);
        slp.bottomMargin = Ui.dpi(this, 12);
        sheet.addView(sub, slp);

        LinearLayout cam = scanRow("Take a photo", "Point the camera at the printed problem");
        cam.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                takePhoto();
            }
        });
        sheet.addView(cam);

        LinearLayout gal = scanRow("Choose from gallery", "Pick a screenshot or a picture you already have");
        gal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                pickPhoto();
            }
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.topMargin = Ui.dpi(this, 8);
        sheet.addView(gal, glp);

        d.setContentView(sheet);
        Sheets.style(d);
        d.show();
    }

    private LinearLayout scanRow(String label, String sub) {
        LinearLayout row = Ui.horizontal(this);
        row.setPadding(Ui.dpi(this, 14), Ui.dpi(this, 12), Ui.dpi(this, 14), Ui.dpi(this, 12));
        row.setBackground(Ui.round(Theme.alpha(theme.sheetFg, 12), Ui.dp(this, 16)));
        LinearLayout left = Ui.vertical(this);
        left.addView(Ui.text(this, label, 15, theme.sheetFg, true));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dpi(this, 2);
        left.addView(Ui.text(this, sub, 12, Theme.alpha(theme.sheetFg, 140), false), slp);
        row.addView(left, Ui.lpw(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.setClickable(true);
        return row;
    }

    private void takePhoto() {
        try {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "calcpro_scan.jpg");
            cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            camUri = getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (camUri == null) {
                showScanCard("The camera could not be opened on this phone.", false);
                return;
            }
            android.content.Intent i = new android.content.Intent(
                    android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, camUri);
            startActivityForResult(i, REQ_CAM);
        } catch (Throwable t) {
            showScanCard("No camera app answered. Pick a photo from the gallery instead.", false);
        }
    }

    private void pickPhoto() {
        try {
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            startActivityForResult(android.content.Intent.createChooser(i, "Choose a photo"), REQ_PICK);
        } catch (Throwable t) {
            showScanCard("No gallery app answered on this phone.", false);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK) {
            return;
        }
        android.net.Uri uri = req == REQ_CAM ? camUri
                : (data == null ? null : data.getData());
        if (uri == null) {
            showScanCard("Nothing came back from that app.", false);
            return;
        }
        readPhoto(uri);
    }

    /** Decodes the picture at a workable size and runs the engine off the UI thread. */
    private void readPhoto(final android.net.Uri uri) {
        showScanCard("Reading the photo…", true);
        new Thread(new Runnable() {
            @Override
            public void run() {
                android.graphics.Bitmap bmp = null;
                try {
                    android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    java.io.InputStream in = getContentResolver().openInputStream(uri);
                    android.graphics.BitmapFactory.decodeStream(in, null, o);
                    in.close();
                    int scale = 1;
                    while (o.outWidth / scale > 1800 || o.outHeight / scale > 1800) {
                        scale *= 2;
                    }
                    o.inJustDecodeBounds = false;
                    o.inSampleSize = scale;
                    in = getContentResolver().openInputStream(uri);
                    bmp = android.graphics.BitmapFactory.decodeStream(in, null, o);
                    in.close();
                } catch (Throwable t) {
                    bmp = null;
                }
                final String raw = bmp == null ? "" : Scan.read(MainActivity.this, bmp);
                final String cleaned = Scan.clean(raw);
                final String named = Scan.definedName(raw);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        applyScan(cleaned, named);
                    }
                });
            }
        }).start();
    }

    /** Puts the read expression in the line for him to check. Never evaluates it. */
    private void applyScan(String cleaned, String named) {
        if (cleaned == null || cleaned.length() == 0) {
            showScanCard("Could not read an expression here. Try again with the problem filling the frame and flat, in good light.", false);
            return;
        }
        // A read that the engine cannot make sense of is a failed read, not something to hand
        // him: an unknown name or a jumble of letters is refused, and the line stays as it was.
        Engine.Out check = Engine.calc(cleaned, deg, prefs.sig(), 0, ans);
        if (!check.ok) {
            showScanCard("The photo could not be read as an expression, so nothing was changed. "
                    + "Try again with just the problem in frame, flat, in good light.", false);
            return;
        }
        justEvaluated = false;
        expr = cleaned;
        cursor = expr.length();
        scanName = named == null ? "" : named;
        hideSuggestion();
        updatePreview();
        String what = scanName.length() > 0 ? "Read: " + scanName + " = " + cleaned
                : "Read: " + cleaned;
        showScanCard(what + " — check it, then press = when it looks right.", true);
    }

    /** A neutral note that names the control to use: nothing here is wrong, so nothing is red. */
    private void showHintCard(String message) {
        suggestion.removeAllViews();
        suggestion.setVisibility(View.VISIBLE);
        suggestion.setBackground(Ui.outlined(theme.cardBg, Theme.alpha(theme.display, 46),
                Ui.dp(this, 18), Ui.dp(this, 1f)));
        int pad = Ui.dpi(this, 14);
        suggestion.setPadding(pad, Ui.dpi(this, 11), pad, Ui.dpi(this, 11));
        TextView msg = Ui.text(this, message, 13, Theme.alpha(theme.display, 235), true);
        suggestion.addView(msg);
        pointAtGraph();
    }

    /** One short pulse on the graph chip, so the note has something to point at. */
    private void pointAtGraph() {
        if (graphChip == null) {
            return;
        }
        graphChip.animate().cancel();
        graphChip.setScaleX(1f);
        graphChip.setScaleY(1f);
        graphChip.animate().scaleX(1.14f).scaleY(1.14f).setDuration(150)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        graphChip.animate().scaleX(1f).scaleY(1f).setDuration(240)
                                .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
                                .start();
                    }
                }).start();
    }

    private void showScanCard(String message, boolean ok) {
        suggestion.removeAllViews();
        suggestion.setVisibility(View.VISIBLE);
        int edge = ok ? theme.accent : 0xFFFF6B6B;
        suggestion.setBackground(Ui.outlined(theme.cardBg, Theme.alpha(edge, 90),
                Ui.dp(this, 18), Ui.dp(this, 1f)));
        int pad = Ui.dpi(this, 14);
        suggestion.setPadding(pad, Ui.dpi(this, 11), pad, Ui.dpi(this, 11));
        LinearLayout head = Ui.horizontal(this);
        TextView msg = Ui.text(this, message, 13, ok ? theme.display : 0xFFFF8A8A, true);
        head.addView(msg, Ui.lpw(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        IconView close = new IconView(this);
        close.config(IconView.CLOSE, Theme.alpha(theme.display, 140));
        close.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(this, 26), Ui.dpi(this, 26)));
        close.setClickable(true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideSuggestion();
            }
        });
        head.addView(close);
        suggestion.addView(head);
    }

    // -------------------------------------------------------------- pdf export

    /** Writes this problem to a one-page PDF and hands it to the share sheet. */
    private void exportPdf() {
        if (expr == null || expr.trim().length() == 0) {
            showScanCard("There is nothing to export yet. Work out a problem first.", false);
            return;
        }
        android.graphics.Bitmap graph = figureForPage();
        String answer = lastResult == null || lastResult.length() == 0 ? previewText() : lastResult;
        java.util.List<Steps.Step> steps = Steps.explain(expr, deg, ans);
        java.io.File f = PdfExport.write(this, expr, answer, graph, steps, deg, prefs.arabicPage());
        if (f == null) {
            showScanCard("The PDF could not be written on this phone.", false);
            return;
        }
        try {
            android.net.Uri u = androidx.core.content.FileProvider.getUriForFile(this,
                    getPackageName() + ".files", f);
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
            i.setType("application/pdf");
            i.putExtra(android.content.Intent.EXTRA_STREAM, u);
            i.putExtra(android.content.Intent.EXTRA_SUBJECT, "Calc Pro problem");
            i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(android.content.Intent.createChooser(i, "Share the PDF"));
        } catch (Throwable t) {
            showScanCard("The PDF was written but nothing could share it.", false);
        }
    }

    /** The answer shown while typing, used when he exports before pressing =. */
    private String previewText() {
        try {
            return display.resultText();
        } catch (Throwable t) {
            return "";
        }
    }

    private void openThemes() {
        Sheets.themes(this, theme, prefs, new Sheets.ThemeCb() {
            @Override
            public void onTheme(Theme t) {
                applyTheme(t, true);
            }

            @Override
            public void onStyle(String id) {
                style = Style.byId(id);
                prefs.setStyle(id);
                for (int i = 0; i < keys.size(); i++) {
                    keys.get(i).setTheme(theme, look());
                }
                display.setStyle(look());
                display.invalidate();
            }

            @Override
            public void onShape(int shape) {
                prefs.setShape(shape);
                for (int i = 0; i < keys.size(); i++) {
                    keys.get(i).setTheme(theme, look());
                }
                display.setStyle(look());
                display.invalidate();
            }
        });
    }

    private void openSettings() {
        Sheets.settings(this, theme, prefs, new Sheets.SettingsCb() {
            @Override
            public void onChanged() {
                display.setAnimations(prefs.animations());
                for (int i = 0; i < keys.size(); i++) {
                    keys.get(i).setAnimations(prefs.animations());
                }
                updatePreview();
            }
        });
    }

    private void tick() {
        if (prefs.haptics()) {
            root.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }
}
