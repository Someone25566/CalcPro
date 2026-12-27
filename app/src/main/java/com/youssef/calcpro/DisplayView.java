package com.youssef.calcpro;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * The expression and the result.
 *
 * The expression is drawn with {@link MathText}, so fractions stack, powers sit up as
 * superscripts and roots carry their sign. A result is never clipped: it shrinks to fit,
 * falls back to a form that fits when it has one, and can be dragged sideways to read the
 * rest. Tapping the expression line drops the caret where the finger landed.
 */
final class DisplayView extends View {

    interface CaretListener {
        void onCaretMoved();
    }

    private String expr = "";
    private int cursor = 0;

    private String[] formLabels = new String[0];
    private String[] formValues = new String[0];
    private int selected = 0;
    private boolean preview;
    private boolean error;
    private boolean hasResult;

    private Theme theme;
    private Style style;
    private boolean animations = true;
    private CaretListener listener;

    private final Paint pExpr = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pResult = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pChip = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pCaret = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pCard = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pGoal = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String goal = "";
    private final RectF cardRect = new RectF();

    private final float den;
    private float curExprSize = -1;
    private float targetExprSize = 0;
    private ValueAnimator sizeAnim;
    private float settle = 1f;
    private ValueAnimator settleAnim;
    private long caretShownAt;
    private long caretUntil;

    private MathText.Layout lastLayout;
    private float lastLayoutRight;

    private float resultPan;
    private float maxPan;
    private final RectF chipRect = new RectF();
    private final float[] chipLeft = new float[6];
    private final float[] chipRight = new float[6];
    private int chipCount;
    private float chipTop;
    private float chipBottom;
    private boolean dragging;
    private float dragStartX;
    private float dragStartPan;
    private boolean dragIsResult;

    DisplayView(Context c, AttributeSet a) {
        super(c, a);
        den = getResources().getDisplayMetrics().density;
        Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL);
        Typeface maths = MathText.mathRoman != null ? MathText.mathRoman : light;
        pExpr.setTypeface(maths);
        pResult.setTypeface(maths);
        pChip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pCaret.setTypeface(light);
        pResult.setTextAlign(Paint.Align.RIGHT);
        pExpr.setTextAlign(Paint.Align.LEFT);
        pChip.setTextAlign(Paint.Align.CENTER);
        pGoal.setTextAlign(Paint.Align.LEFT);
    }

    void setTheme(Theme t) {
        theme = t;
        applyColors();
        invalidate();
    }

    void setStyle(Style s) {
        style = s;
        invalidate();
    }

    void setAnimations(boolean on) {
        animations = on;
    }

    void setCaretListener(CaretListener l) {
        listener = l;
    }

    private void applyColors() {
        if (theme == null) {
            return;
        }
        pExpr.setColor(theme.exprText);
        pResult.setColor(error ? 0xFFFF6B6B : theme.resultText);
        pCaret.setColor(theme.accent);
    }

    /** The line that says what the problem is asking for, above the expression. */
    void setGoal(String g) {
        String n = g == null ? "" : g;
        if (!n.equals(goal)) {
            goal = n;
            invalidate();
        }
    }

    void setExpression(String e, int c) {
        expr = e == null ? "" : e;
        cursor = Math.max(0, Math.min(c, expr.length()));
        caretShownAt = SystemClock.uptimeMillis();
        caretUntil = caretShownAt + 1400;
        invalidate();
    }

    int cursor() {
        return cursor;
    }

    String expression() {
        return expr;
    }

    /** Shows a result with the forms it can be read in: exact, decimal, scientific. */
    void setResult(String[] labels, String[] values, int sel, boolean isPreview) {
        formLabels = labels == null ? new String[0] : labels;
        formValues = values == null ? new String[0] : values;
        selected = Math.max(0, Math.min(sel, formValues.length - 1));
        preview = isPreview;
        error = false;
        hasResult = formValues.length > 0;
        resultPan = 0;
        applyColors();
        if (!isPreview && animations) {
            animateSettle();
        } else {
            settle = 1f;
        }
        invalidate();
    }

    void setError(String message) {
        formValues = new String[0];
        formLabels = new String[0];
        hasResult = false;
        error = true;
        resultPan = 0;
        applyColors();
        invalidate();
    }

    void clear() {
        expr = "";
        cursor = 0;
        formValues = new String[0];
        formLabels = new String[0];
        hasResult = false;
        error = false;
        resultPan = 0;
        applyColors();
        invalidate();
    }

    private void animateSettle() {
        if (settleAnim != null) {
            settleAnim.cancel();
        }
        settleAnim = ValueAnimator.ofFloat(0.72f, 1f);
        settleAnim.setDuration(230);
        settleAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        settleAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                settle = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        settleAnim.start();
    }

    /** The display surface itself follows the style: a tonal card, a glass panel, an outline. */
    private void drawCard(Canvas canvas, float w, float h) {
        if (style == null || "ios".equals(style.id)) {
            return;
        }
        float inset = 5 * den;
        float r;
        if ("brutal".equals(style.id)) {
            r = 2 * den;
        } else if ("spotify".equals(style.id)) {
            r = 14 * den;
        } else {
            r = Math.min(w, h) * 0.10f;
        }
        cardRect.set(inset, inset, w - inset, h - inset);
        int fillAlpha;
        if ("glass".equals(style.id)) {
            fillAlpha = 16;
        } else if ("outline".equals(style.id)) {
            fillAlpha = 0;
        } else if ("brutal".equals(style.id)) {
            fillAlpha = 10;
        } else {
            fillAlpha = 9;
        }
        if (fillAlpha > 0) {
            pCard.setStyle(Paint.Style.FILL);
            pCard.setColor(Theme.alpha(theme.display, fillAlpha));
            canvas.drawRoundRect(cardRect, r, r, pCard);
        }
        if ("glass".equals(style.id) || "outline".equals(style.id) || "brutal".equals(style.id)) {
            pCard.setStyle(Paint.Style.STROKE);
            pCard.setStrokeWidth(("brutal".equals(style.id) ? 1.6f : 1.1f) * den);
            pCard.setColor(Theme.alpha(theme.display, "glass".equals(style.id) ? 40 : 70));
            canvas.drawRoundRect(cardRect, r, r, pCard);
        }
    }

    /** The answer as it is shown on screen, for export. */
    String resultText() {
        return shownResult();
    }

    private String shownResult() {
        if (formValues.length == 0) {
            return "";
        }
        return formValues[Math.max(0, Math.min(selected, formValues.length - 1))];
    }

    private float resultWidth(String s, float size) {
        pResult.setTextSize(size);
        return pResult.measureText(s);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (theme == null) {
            return;
        }
        float w = getWidth();
        float h = getHeight();
        drawCard(canvas, w, h);
        float padR = 20 * den;
        float padL = 20 * den;
        float padB = 8 * den;
        float avail = w - padL - padR;

        // ---- form chips along the top
        chipCount = 0;
        if (hasResult && formValues.length > 1) {
            float cs = Math.max(10 * den, Math.min(12 * den, h * 0.045f));
            pChip.setTextSize(cs);
            float ph = cs + 12 * den;
            chipTop = 6 * den;
            chipBottom = chipTop + ph;
            float x = w - padR;
            for (int i = formValues.length - 1; i >= 0 && chipCount < 6; i--) {
                float tw = pChip.measureText(formLabels[i]) + 18 * den;
                float left = x - tw;
                if (left < padL) {
                    break;
                }
                chipLeft[chipCount] = left;
                chipRight[chipCount] = x;
                pChip.setColor(theme.chipBg);
                if (i == selected) {
                    pChip.setColor(Theme.alpha(theme.accent, 70));
                }
                chipRect.set(left, chipTop, x, chipBottom);
                canvas.drawRoundRect(chipRect, ph / 2f, ph / 2f, pChip);
                pChip.setColor(i == selected ? theme.accent : Theme.alpha(theme.display, 170));
                canvas.drawText(formLabels[i], (left + x) / 2f, chipTop + ph / 2f + cs * 0.36f, pChip);
                chipCount++;
                x = left - 6 * den;
            }
        }

        // ---- result sizing: shrink, then fall back to a form that fits, then allow dragging
        String res = shownResult();
        float baseSize = Math.min(h * 0.30f, 62 * den);
        if (baseSize < 24 * den) {
            baseSize = 24 * den;
        }
        float floorSize = Math.max(17 * den, Math.min(baseSize, 20 * den));
        float size = baseSize;
        float rw = 0;
        if (hasResult) {
            rw = resultWidth(res, baseSize);
            if (rw > avail) {
                size = Math.max(floorSize, baseSize * (avail - 2 * den) / rw);
                rw = resultWidth(res, size);
            }
            if (rw > avail && formValues.length > 1) {
                int best = -1;
                float bestW = Float.MAX_VALUE;
                for (int i = 0; i < formValues.length; i++) {
                    if (i == selected) {
                        continue;
                    }
                    float cw = resultWidth(formValues[i], floorSize);
                    if (cw <= avail && cw < bestW) {
                        bestW = cw;
                        best = i;
                    }
                }
                if (best >= 0) {
                    selected = best;
                    res = shownResult();
                    rw = resultWidth(res, floorSize);
                    size = floorSize;
                }
            }
        }
        pResult.setTextSize(size);
        Paint.FontMetrics rfm = pResult.getFontMetrics();
        float resultBaseline = h - padB - rfm.descent;
        maxPan = Math.max(0, rw - avail);
        if (maxPan < 4 * den) {
            maxPan = 0;
            resultPan = 0;
        }
        if (resultPan > maxPan) {
            resultPan = maxPan;
        }

        // ---- expression
        String shown = expr.length() == 0 ? "0" : expr;
        MathText.Layout probe = MathText.layout(shown, pExpr, 100f);
        float fit = 100f * (avail / Math.max(1f, probe.w));
        float wanted = Math.min(size * 0.50f, fit);
        wanted = Math.max(wanted, 11 * den);
        if (curExprSize < 0) {
            curExprSize = wanted;
        }
        if (Math.abs(wanted - targetExprSize) > 0.5f) {
            targetExprSize = wanted;
            if (animations) {
                if (sizeAnim != null) {
                    sizeAnim.cancel();
                }
                sizeAnim = ValueAnimator.ofFloat(curExprSize, wanted);
                sizeAnim.setDuration(130);
                sizeAnim.setInterpolator(new DecelerateInterpolator());
                sizeAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator a) {
                        curExprSize = (Float) a.getAnimatedValue();
                        invalidate();
                    }
                });
                sizeAnim.start();
            } else {
                curExprSize = wanted;
            }
        }
        MathText.Layout lay = MathText.layout(shown, pExpr, curExprSize);
        float exprBottom = hasResult ? resultBaseline - size * 1.02f : resultBaseline - curExprSize * 0.1f;
        float exprBase = exprBottom - lay.desc;
        float topLimit = chipCount > 0 ? chipBottom + 4 * den : 6 * den;
        if (exprBase - lay.asc < topLimit) {
            exprBase = topLimit + lay.asc;
        }
        float shift = 0;
        if (lay.w > avail) {
            float caret = lay.caretX(Math.min(cursor, shown.length()));
            float want = caret - avail + 28 * den;
            shift = Math.max(0, Math.min(lay.w - avail, want));
        }
        float rightX = w - padR + shift;
        if (goal.length() > 0) {
            pGoal.setColor(Theme.alpha(theme.display, 120));
            pGoal.setTextSize(Math.max(9 * den, Math.min(11 * den, h * 0.038f)));
            float gy = exprBase - lay.asc - pGoal.getTextSize() * 0.85f;
            if (gy < topLimit + pGoal.getTextSize()) {
                gy = topLimit + pGoal.getTextSize();
            }
            canvas.drawText(goal, padL, gy, pGoal);
        }
        lastLayout = lay;
        lastLayoutRight = rightX;
        lay.draw(canvas, rightX, exprBase, pExpr);

        // ---- caret
        long now = SystemClock.uptimeMillis();
        if (now < caretUntil && expr.length() > 0) {
            boolean on = ((now - caretShownAt) % 1100) < 620;
            if (on) {
                float cx = rightX - lay.w + lay.caretX(Math.min(cursor, shown.length()));
                float ch = curExprSize * 1.12f;
                canvas.drawRect(cx, exprBase - ch * 0.80f, cx + 1.9f * den, exprBase + ch * 0.16f, pCaret);
            }
            postInvalidateDelayed(110);
        }

        // ---- result
        if (hasResult) {
            float sc = 1f;
            float alpha = 1f;
            float dy = 0;
            if (!preview && animations) {
                sc = 0.90f + 0.10f * settle;
                alpha = Math.min(1f, 0.3f + settle);
                dy = (1f - settle) * 8 * den;
            }
            pResult.setColor(preview ? theme.exprText : (error ? 0xFFFF6B6B : theme.resultText));
            pResult.setTextSize(size);
            pResult.setTextAlign(Paint.Align.RIGHT);
            pResult.setAlpha((int) (255 * alpha));
            canvas.save();
            canvas.scale(sc, sc, w - padR, resultBaseline);
            canvas.drawText(res, w - padR + resultPan, resultBaseline + dy, pResult);
            canvas.restore();
            pResult.setAlpha(255);
            if (maxPan > 0) {
                pChip.setColor(Theme.alpha(theme.accent, 110));
                pChip.setStrokeWidth(1.4f * den);
                pChip.setStyle(Paint.Style.STROKE);
                canvas.drawRect(padL, resultBaseline - size * 0.86f, w - padR, resultBaseline + size * 0.10f, pChip);
                pChip.setStyle(Paint.Style.FILL);
            }
        }
    }

    private int chipAt(float x, float y) {
        if (chipCount == 0 || y < chipTop - 6 * den || y > chipBottom + 6 * den) {
            return -1;
        }
        for (int i = 0; i < chipCount; i++) {
            if (x >= chipLeft[i] && x <= chipRight[i]) {
                // chips are laid out from the right, so map back to the form index
                int fromRight = i;
                return Math.max(0, formValues.length - 1 - fromRight);
            }
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                int ci = chipAt(e.getX(), e.getY());
                if (ci >= 0) {
                    selected = ci;
                    resultPan = 0;
                    invalidate();
                    return true;
                }
                dragStartX = e.getX();
                dragStartPan = resultPan;
                dragging = true;
                dragIsResult = false;
                if (hasResult && maxPan > 0) {
                    float resultTop = getHeight() - Math.max(17 * den, getHeight() * 0.30f) - 4 * den;
                    if (e.getY() > resultTop) {
                        dragIsResult = true;
                    }
                }
                if (!dragIsResult) {
                    placeCaret(e.getX());
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!dragging) {
                    return true;
                }
                float dx = e.getX() - dragStartX;
                if (dragIsResult) {
                    if (Math.abs(dx) > 3 * den) {
                        resultPan = Math.max(0, Math.min(maxPan, dragStartPan + dx));
                        invalidate();
                    }
                } else if (Math.abs(dx) > 6 * den) {
                    placeCaret(e.getX());
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private void placeCaret(float x) {
        if (lastLayout == null || expr.length() == 0) {
            cursor = 0;
            return;
        }
        float local = x - (lastLayoutRight - lastLayout.w);
        int pos = lastLayout.posAt(local);
        cursor = Math.min(pos, expr.length());
        caretShownAt = SystemClock.uptimeMillis();
        caretUntil = caretShownAt + 1400;
        if (listener != null) {
            listener.onCaretMoved();
        }
        invalidate();
    }
}
