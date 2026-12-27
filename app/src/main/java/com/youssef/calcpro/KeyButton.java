package com.youssef.calcpro;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/** One calculator key. Draws its own shape so every theme and keypad style can recolour it. */
final class KeyButton extends View {

    static final int NUM = 0;
    static final int FN = 1;
    static final int OP = 2;
    static final int EQ = 3;

    private String label = "";
    private String action = "";
    private int kind = NUM;
    private boolean pill;
    private boolean active;
    private boolean soft;
    private Theme theme;
    private Style style = Style.ALL[0];
    private boolean animations = true;

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float den;
    private float press;
    private ValueAnimator pressAnim;

    KeyButton(Context c) {
        super(c);
        den = getResources().getDisplayMetrics().density;
        fg.setTextAlign(Paint.Align.CENTER);
        ring.setStyle(Paint.Style.STROKE);
        setClickable(true);
    }

    void config(String label, String action, int kind, boolean pill) {
        this.label = label;
        // maths symbols on the keys wear the maths face, the way a book prints them
        fg.setTypeface(hasMath(label) && MathText.mathRoman != null ? MathText.mathRoman
                : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        this.action = action;
        this.kind = kind;
        this.pill = pill;
        invalidate();
    }

    String action() {
        return action;
    }

    void setTheme(Theme t, Style s) {
        theme = t;
        if (s != null) {
            style = s;
        }
        invalidate();
    }

    void setAnimations(boolean on) {
        animations = on;
    }

    /** A control that lights softly when it is on, rather than taking an operator's weight. */
    void setSoft(boolean s) {
        soft = s;
        invalidate();
    }

    void setActive(boolean a) {
        if (active != a) {
            active = a;
            invalidate();
        }
    }

    private int bgColor() {
        if (theme == null) {
            return 0xFF333333;
        }
        switch (kind) {
            case FN:
                if (soft && active) {
                    return Theme.alpha(theme.accent, 48);
                }
                return active ? theme.accent : theme.fnBg;
            case OP:
                return style != null && style.accent != 0 ? style.accent : theme.opBg;
            case EQ:
                return style != null && style.accent != 0 ? style.accent : theme.opBg;
            default:
                return theme.numBg;
        }
    }

    private int fgColor() {
        if (theme == null) {
            return 0xFFFFFFFF;
        }
        switch (kind) {
            case FN:
                if (soft && active) {
                    return theme.accent;
                }
                return active ? (theme.light ? 0xFFFFFFFF : 0xFF000000) : theme.fnFg;
            case OP:
            case EQ:
                return theme.opFg;
            default:
                return theme.numFg;
        }
    }

    private static boolean hasMath(String s) {
        if (s == null) {
            return false;
        }
        String marks = "\u221a\u221b\u03c0\u00d7\u00f7\u00b2\u00b3\u207b\u02b8\u2260\u2264"
                + "\u2265\u2211\u222b\u2192\u221e\u00b1\u2044";
        for (int i = 0; i < s.length(); i++) {
            if (marks.indexOf(s.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float inset = 3.5f * den;
        rect.set(inset, inset, w - inset, h - inset);
        float radius;
        if (pill) {
            radius = rect.height() / 2f;
        } else {
            radius = rect.height() * style.radius;
            float maxR = Math.min(rect.width(), rect.height()) / 2f;
            if (radius > maxR) {
                radius = maxR;
            }
        }
        int base = bgColor();
        int pressedCol = theme == null ? base : theme.pressed(base, 0.18f * press);
        if (style.fillAlpha < 255) {
            pressedCol = Theme.alpha(pressedCol, style.fillAlpha);
        }
        bg.setShader(null);
        bg.setStyle(Paint.Style.FILL);
        bg.setColor(pressedCol);
        canvas.drawRoundRect(rect, radius, radius, bg);

        if (style.sheen) {
            bg.setShader(new LinearGradient(0, rect.top, 0, rect.top + rect.height() * 0.55f,
                    0x44FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, radius, radius, bg);
            bg.setShader(null);
        }
        if (style.strokeAlpha > 0 && theme != null) {
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(1.2f * den);
            ring.setColor(Theme.alpha(theme.light ? 0xFF000000 : 0xFFFFFFFF, style.strokeAlpha));
            canvas.drawRoundRect(rect, radius, radius, ring);
        }

        if (kind == FN && active && theme != null) {
            ring.setColor(theme.accent);
            ring.setStrokeWidth(2 * den);
            canvas.drawRoundRect(rect, radius, radius, ring);
        }

        float sc = 1f - style.pressDepth * press;
        canvas.save();
        canvas.scale(sc, sc, w / 2f, h / 2f);

        fg.setTypeface(style.bold
                ? Typeface.create("sans-serif", Typeface.BOLD)
                : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        fg.setColor(fgColor());
        float size = Math.min(h * 0.36f, w * 0.46f);
        if (label.length() >= 3) {
            size = Math.min(h * 0.30f, w * 0.36f);
        }
        if (label.length() >= 4) {
            size = Math.min(h * 0.26f, w * 0.30f);
        }
        fg.setTextSize(size);
        float maxW = w * 0.82f;
        while (fg.measureText(label) > maxW && size > 8 * den) {
            size -= 0.5f;
            fg.setTextSize(size);
        }
        Paint.FontMetrics fm = fg.getFontMetrics();
        float baseline = h / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, w / 2f, baseline, fg);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animatePress(1f, 70);
                break;
            case MotionEvent.ACTION_UP:
                animatePress(0f, 190);
                if (isInside(e)) {
                    performClick();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                animatePress(0f, 190);
                break;
            default:
                break;
        }
        return true;
    }

    private boolean isInside(MotionEvent e) {
        return e.getX() >= 0 && e.getX() <= getWidth() && e.getY() >= 0 && e.getY() <= getHeight();
    }

    private void animatePress(final float to, int ms) {
        if (pressAnim != null) {
            pressAnim.cancel();
        }
        if (!animations) {
            press = to;
            invalidate();
            return;
        }
        pressAnim = ValueAnimator.ofFloat(press, to);
        pressAnim.setDuration(ms);
        if (to > 0) {
            pressAnim.setInterpolator(null);
        } else {
            pressAnim.setInterpolator(new OvershootInterpolator(2.2f));
        }
        pressAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                press = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        pressAnim.start();
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
