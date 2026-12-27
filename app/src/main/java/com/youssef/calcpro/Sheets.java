package com.youssef.calcpro;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/** The three bottom sheets: history, themes, settings. */
final class Sheets {

    interface HistoryCb {
        void useResult(String r);

        void useExpression(String e);

        void clearHistory();
    }

    interface ThemeCb {
        void onTheme(Theme t);

        void onStyle(String id);

        void onShape(int shape);
    }

    interface SettingsCb {
        void onChanged();
    }

    private Sheets() {
    }

    static void style(Dialog d) {
        Window w = d.getWindow();
        if (w == null) {
            return;
        }
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        w.setWindowAnimations(R.style.SheetAnim);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.dimAmount = 0.58f;
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setAttributes(lp);
    }

    private static LinearLayout base(Context c, Theme th, String title, final Dialog d, String action,
                                     final Runnable onAction) {
        LinearLayout sheet = Ui.vertical(c);
        sheet.setBackground(Ui.roundTop(th.sheetBg, Ui.dp(c, 26)));
        sheet.setPadding(Ui.dpi(c, 20), Ui.dpi(c, 10), Ui.dpi(c, 20), Ui.dpi(c, 24));

        View handle = new View(c);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dpi(c, 40), Ui.dpi(c, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        handle.setLayoutParams(hp);
        handle.setBackground(Ui.round(Theme.alpha(th.sheetFg, 70), Ui.dp(c, 2)));
        sheet.addView(handle);

        LinearLayout head = Ui.horizontal(c);
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        headLp.topMargin = Ui.dpi(c, 12);
        headLp.bottomMargin = Ui.dpi(c, 6);
        head.setLayoutParams(headLp);

        TextView t = Ui.text(c, title, 21, th.sheetFg, true);
        head.addView(t, Ui.lpw(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (action != null) {
            TextView act = Ui.text(c, action, 15, th.accent, true);
            act.setPadding(Ui.dpi(c, 10), Ui.dpi(c, 6), Ui.dpi(c, 10), Ui.dpi(c, 6));
            act.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onAction.run();
                }
            });
            head.addView(act);
        }

        IconView close = new IconView(c);
        close.config(IconView.CLOSE, Theme.alpha(th.sheetFg, 180));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.dpi(c, 34), Ui.dpi(c, 34));
        clp.leftMargin = Ui.dpi(c, 6);
        close.setLayoutParams(clp);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        head.addView(close);

        sheet.addView(head);
        return sheet;
    }

    // ------------------------------------------------------------------ history

    static Dialog history(Context c, final Theme th, final Prefs p, final HistoryCb cb) {
        final Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = base(c, th, "History", d, "Clear", new Runnable() {
            @Override
            public void run() {
                cb.clearHistory();
                d.dismiss();
            }
        });

        TextView hint = Ui.text(c, "Tap a result to use it, hold to edit the expression.", 12,
                Theme.alpha(th.sheetFg, 120), false);
        sheet.addView(hint);

        ArrayList<Prefs.Entry> list = p.history();
        if (list.isEmpty()) {
            TextView empty = Ui.text(c, "Nothing here yet. Every result you work out lands here.", 15,
                    Theme.alpha(th.sheetFg, 150), false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dpi(c, 24);
            lp.bottomMargin = Ui.dpi(c, 24);
            empty.setLayoutParams(lp);
            sheet.addView(empty);
        } else {
            ScrollView sv = new ScrollView(c);
            sv.setVerticalScrollBarEnabled(false);
            LinearLayout box = Ui.vertical(c);
            SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.getDefault());
            for (int i = 0; i < list.size(); i++) {
                final Prefs.Entry e = list.get(i);
                LinearLayout row = Ui.vertical(c);
                row.setPadding(Ui.dpi(c, 14), Ui.dpi(c, 11), Ui.dpi(c, 14), Ui.dpi(c, 11));
                row.setBackground(Ui.round(Theme.alpha(th.sheetFg, 12), Ui.dp(c, 16)));

                LinearLayout top = Ui.horizontal(c);
                TextView ex = Ui.text(c, e.expr, 14, Theme.alpha(th.sheetFg, 160), false);
                top.addView(ex, Ui.lpw(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView when = Ui.text(c, f.format(new Date(e.when)), 11, Theme.alpha(th.sheetFg, 100), false);
                top.addView(when);
                row.addView(top);

                String shown = p.grouping() ? Fmt.group(e.result) : e.result;
                TextView res = Ui.text(c, "= " + shown, 24, th.resultText, false);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = Ui.dpi(c, 3);
                row.addView(res, rlp);

                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rowLp.bottomMargin = Ui.dpi(c, 8);
                row.setLayoutParams(rowLp);
                row.setClickable(true);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        cb.useResult(e.result);
                        d.dismiss();
                    }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        cb.useExpression(e.expr);
                        d.dismiss();
                        return true;
                    }
                });
                box.addView(row);
            }
            sv.addView(box);
            int h = c.getResources().getDisplayMetrics().heightPixels;
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, (int) (h * 0.56f));
            slp.topMargin = Ui.dpi(c, 8);
            sheet.addView(sv, slp);
        }

        d.setContentView(sheet);
        style(d);
        d.show();
        return d;
    }

    // ------------------------------------------------------------------- themes

    static Dialog themes(final Context c, final Theme th0, final Prefs p, final ThemeCb cb) {
        final Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final Theme[] current = {th0};
        final LinearLayout sheet = base(c, th0, "Theme", d, null, null);
        final LinearLayout box = Ui.vertical(c);
        fillThemes(c, box, sheet, current[0], p, cb, current);

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);
        int h = c.getResources().getDisplayMetrics().heightPixels;
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (h * 0.70f));
        slp.topMargin = Ui.dpi(c, 6);
        sheet.addView(sv, slp);
        d.setContentView(sheet);
        style(d);
        d.show();
        return d;
    }

    private static void fillThemes(final Context c, final LinearLayout box, final LinearLayout sheet,
                                   final Theme th, final Prefs p, final ThemeCb cb,
                                   final Theme[] current) {
        box.removeAllViews();

        TextView label = Ui.text(c, "PALETTE", 11, Theme.alpha(th.sheetFg, 120), true);
        label.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dpi(c, 10);
        llp.bottomMargin = Ui.dpi(c, 8);
        box.addView(label, llp);

        LinearLayout grid = Ui.vertical(c);
        for (int i = 0; i < Theme.ALL.length; i += 2) {
            LinearLayout line = Ui.horizontal(c);
            for (int j = i; j < i + 2 && j < Theme.ALL.length; j++) {
                final Theme t = Theme.ALL[j];
                LinearLayout cell = Ui.horizontal(c);
                cell.setPadding(Ui.dpi(c, 8), Ui.dpi(c, 8), Ui.dpi(c, 8), Ui.dpi(c, 8));
                boolean sel = t.id.equals(th.id);
                cell.setBackground(Ui.outlined(sel ? Theme.alpha(t.accent, 40) : Theme.alpha(th.sheetFg, 10),
                        sel ? t.accent : Theme.alpha(th.sheetFg, 0), Ui.dp(c, 16), Ui.dp(c, 1.6f)));

                Swatch sw = new Swatch(c, t);
                cell.addView(sw, new LinearLayout.LayoutParams(Ui.dpi(c, 34), Ui.dpi(c, 34)));
                TextView nm = Ui.text(c, t.name, 13, sel ? th.sheetFg : Theme.alpha(th.sheetFg, 190), sel);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                nlp.leftMargin = Ui.dpi(c, 8);
                cell.addView(nm, nlp);

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                clp.rightMargin = Ui.dpi(c, 5);
                cell.setLayoutParams(clp);
                cell.setClickable(true);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        current[0] = t;
                        cb.onTheme(t);
                        sheet.setBackground(Ui.roundTop(t.sheetBg, Ui.dp(c, 26)));
                        fillThemes(c, box, sheet, t, p, cb, current);
                    }
                });
                line.addView(cell);
            }
            if (line.getChildCount() == 1) {
                View filler = new View(c);
                line.addView(filler, new LinearLayout.LayoutParams(0, 1, 1f));
            }
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lineLp.bottomMargin = Ui.dpi(c, 8);
            line.setLayoutParams(lineLp);
            grid.addView(line);
        }
        box.addView(grid);

        TextView styleLabel = Ui.text(c, "STYLE", 11, Theme.alpha(th.sheetFg, 120), true);
        styleLabel.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dpi(c, 14);
        slp.bottomMargin = Ui.dpi(c, 8);
        box.addView(styleLabel, slp);

        for (int i = 0; i < Style.ALL.length; i += 3) {
            LinearLayout line = Ui.horizontal(c);
            for (int j = i; j < i + 3 && j < Style.ALL.length; j++) {
                final Style st = Style.ALL[j];
                boolean sel = st.id.equals(p.style());
                TextView chip = Ui.text(c, st.name, 13, sel ? (th.light ? 0xFFFFFFFF : 0xFF000000)
                        : Theme.alpha(th.sheetFg, 200), sel);
                chip.setGravity(Gravity.CENTER);
                chip.setPadding(Ui.dpi(c, 6), Ui.dpi(c, 9), Ui.dpi(c, 6), Ui.dpi(c, 9));
                chip.setBackground(Ui.round(sel ? th.accent : Theme.alpha(th.sheetFg, 14), Ui.dp(c, 20)));
                LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                chlp.rightMargin = j == i + 2 ? 0 : Ui.dpi(c, 6);
                chlp.bottomMargin = Ui.dpi(c, 6);
                chip.setLayoutParams(chlp);
                chip.setClickable(true);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        p.setStyle(st.id);
                        cb.onStyle(st.id);
                        fillThemes(c, box, sheet, current[0], p, cb, current);
                    }
                });
                line.addView(chip);
            }
            for (int j = Style.ALL.length - i; j < 3; j++) {
                View filler = new View(c);
                LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, 1, 1f);
                flp.rightMargin = j == 2 ? 0 : Ui.dpi(c, 6);
                line.addView(filler, flp);
            }
            box.addView(line);
        }

        TextView shapeLabel = Ui.text(c, "KEYPAD SHAPE", 11, Theme.alpha(th.sheetFg, 120), true);
        shapeLabel.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        shlp.topMargin = Ui.dpi(c, 8);
        shlp.bottomMargin = Ui.dpi(c, 8);
        box.addView(shapeLabel, shlp);

        LinearLayout shapes = Ui.horizontal(c);
        String[] shapeNames = {"Round", "Squircle", "Square"};
        for (int i = 0; i < shapeNames.length; i++) {
            final int shape = i;
            boolean sel = p.shape() == i;
            TextView chip = Ui.text(c, shapeNames[i], 13, sel ? (th.light ? 0xFFFFFFFF : 0xFF000000)
                    : Theme.alpha(th.sheetFg, 200), sel);
            chip.setPadding(Ui.dpi(c, 14), Ui.dpi(c, 8), Ui.dpi(c, 14), Ui.dpi(c, 8));
            chip.setBackground(Ui.round(sel ? th.accent : Theme.alpha(th.sheetFg, 14), Ui.dp(c, 20)));
            chip.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            chlp.rightMargin = i == shapeNames.length - 1 ? 0 : Ui.dpi(c, 6);
            chlp.bottomMargin = Ui.dpi(c, 6);
            chip.setLayoutParams(chlp);
            chip.setClickable(true);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    p.setShape(shape);
                    cb.onShape(shape);
                    fillThemes(c, box, sheet, current[0], p, cb, current);
                }
            });
            shapes.addView(chip);
        }
        box.addView(shapes);
    }

    private static final class Swatch extends View {
        private final Theme t;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Swatch(Context c, Theme t) {
            super(c);
            this.t = t;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            p.setColor(t.bg);
            canvas.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, p);
            p.setColor(t.opBg);
            canvas.drawCircle(w * 0.66f, h * 0.34f, w * 0.16f, p);
            p.setColor(t.numBg);
            canvas.drawCircle(w * 0.36f, h * 0.40f, w * 0.15f, p);
            p.setColor(t.fnBg);
            canvas.drawCircle(w * 0.40f, h * 0.68f, w * 0.13f, p);
        }
    }

    // ----------------------------------------------------------------- settings

    static Dialog settings(final Context c, final Theme th, final Prefs p, final SettingsCb cb) {
        final Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = base(c, th, "Settings", d, null, null);

        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout box = Ui.vertical(c);

        box.addView(toggleRow(c, th, "Haptic feedback", "A small tap for every key",
                p.haptics(), new Toggle.OnChange() {
                    @Override
                    public void onChanged(boolean on) {
                        p.setHaptics(on);
                        cb.onChanged();
                    }
                }));
        box.addView(toggleRow(c, th, "Animations", "Press feedback, transitions, the result arriving",
                p.animations(), new Toggle.OnChange() {
                    @Override
                    public void onChanged(boolean on) {
                        p.setAnimations(on);
                        cb.onChanged();
                    }
                }));
        box.addView(toggleRow(c, th, "Thousands separator", "Group long numbers as 1 234 567",
                p.grouping(), new Toggle.OnChange() {
                    @Override
                    public void onChanged(boolean on) {
                        p.setGrouping(on);
                        cb.onChanged();
                    }
                }));
        box.addView(toggleRow(c, th, "Scientific keys at start", "Open with the extra row of functions",
                p.sciDefault(), new Toggle.OnChange() {
                    @Override
                    public void onChanged(boolean on) {
                        p.setSciDefault(on);
                        cb.onChanged();
                    }
                }));

        TextView label = Ui.text(c, "DIGITS SHOWN", 11, Theme.alpha(th.sheetFg, 120), true);
        label.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dpi(c, 16);
        llp.bottomMargin = Ui.dpi(c, 8);
        box.addView(label, llp);

        LinearLayout chips = Ui.horizontal(c);
        final int[] opts = {6, 8, 10, 12};
        for (int i = 0; i < opts.length; i++) {
            final int sig = opts[i];
            boolean sel = p.sig() == sig;
            TextView chip = Ui.text(c, String.valueOf(sig), 13,
                    sel ? (th.light ? 0xFFFFFFFF : 0xFF000000) : Theme.alpha(th.sheetFg, 200), sel);
            chip.setPadding(Ui.dpi(c, 15), Ui.dpi(c, 8), Ui.dpi(c, 15), Ui.dpi(c, 8));
            chip.setBackground(Ui.round(sel ? th.accent : Theme.alpha(th.sheetFg, 14), Ui.dp(c, 20)));
            LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            chlp.rightMargin = Ui.dpi(c, 8);
            chip.setLayoutParams(chlp);
            chip.setClickable(true);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    p.setSig(sig);
                    cb.onChanged();
                    d.dismiss();
                }
            });
            chips.addView(chip);
        }
        box.addView(chips);

        TextView langLabel = Ui.text(c, "EXPORTED PAGE", 11, Theme.alpha(th.sheetFg, 120), true);
        langLabel.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams llp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        llp2.topMargin = Ui.dpi(c, 16);
        llp2.bottomMargin = Ui.dpi(c, 8);
        box.addView(langLabel, llp2);

        LinearLayout langs = Ui.horizontal(c);
        final String[] langNames = {"English", "\u0627\u0644\u0639\u0631\u0628\u064a\u0629"};
        for (int i = 0; i < langNames.length; i++) {
            final boolean ar = i == 1;
            boolean selLang = p.arabicPage() == ar;
            TextView lchip = Ui.text(c, langNames[i], 13,
                    selLang ? (th.light ? 0xFFFFFFFF : 0xFF000000) : Theme.alpha(th.sheetFg, 200),
                    selLang);
            lchip.setPadding(Ui.dpi(c, 15), Ui.dpi(c, 8), Ui.dpi(c, 15), Ui.dpi(c, 8));
            lchip.setBackground(Ui.round(selLang ? th.accent : Theme.alpha(th.sheetFg, 14),
                    Ui.dp(c, 20)));
            LinearLayout.LayoutParams lclp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lclp.rightMargin = Ui.dpi(c, 8);
            lchip.setLayoutParams(lclp);
            lchip.setClickable(true);
            lchip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    p.setArabicPage(ar);
                    cb.onChanged();
                    d.dismiss();
                }
            });
            langs.addView(lchip);
        }
        box.addView(langs);

        TextView about = Ui.text(c, "Calc Pro 1.7.0", 12, Theme.alpha(th.sheetFg, 110), false);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dpi(c, 22);
        about.setLayoutParams(alp);
        box.addView(about);

        sv.addView(box);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (c.getResources().getDisplayMetrics().heightPixels * 0.62f));
        slp.topMargin = Ui.dpi(c, 6);
        sheet.addView(sv, slp);

        d.setContentView(sheet);
        style(d);
        d.show();
        return d;
    }

    private static View toggleRow(Context c, Theme th, String title, String sub, boolean on,
                                  final Toggle.OnChange listener) {
        LinearLayout row = Ui.horizontal(c);
        row.setPadding(0, Ui.dpi(c, 10), 0, Ui.dpi(c, 10));

        LinearLayout left = Ui.vertical(c);
        TextView t = Ui.text(c, title, 15, th.sheetFg, true);
        TextView s = Ui.text(c, sub, 12, Theme.alpha(th.sheetFg, 130), false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dpi(c, 2);
        left.addView(t);
        left.addView(s, slp);
        row.addView(left, Ui.lpw(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Toggle tg = new Toggle(c);
        tg.setColors(th.accent, Theme.alpha(th.sheetFg, 60));
        tg.setOn(on);
        tg.setListener(listener);
        row.addView(tg);
        return row;
    }
}
