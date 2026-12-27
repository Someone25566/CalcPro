package com.youssef.calcpro;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** A small pill switch that follows the theme. */
final class Toggle extends View {

    interface OnChange {
        void onChanged(boolean on);
    }

    private boolean on;
    private int accent = 0xFFFF9F0A;
    private int track = 0xFF3A3A3C;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float den;
    private float pos;
    private OnChange listener;

    Toggle(Context c) {
        super(c);
        den = getResources().getDisplayMetrics().density;
        setClickable(true);
    }

    void setColors(int accent, int track) {
        this.accent = accent;
        this.track = track;
        invalidate();
    }

    void setOn(boolean v) {
        on = v;
        pos = v ? 1f : 0f;
        invalidate();
    }

    boolean isOn() {
        return on;
    }

    void setListener(OnChange l) {
        listener = l;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension((int) (46 * den), (int) (28 * den));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float inset = 1.5f * den;
        rect.set(inset, inset, w - inset, h - inset);
        float r = rect.height() / 2f;
        p.setColor(on ? accent : track);
        canvas.drawRoundRect(rect, r, r, p);
        float kr = r - 3.2f * den;
        float kx = rect.left + r + (rect.width() - 2 * r) * pos;
        p.setColor(0xFFFFFFFF);
        canvas.drawCircle(kx, rect.centerY(), kr, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            on = !on;
            animateTo(on ? 1f : 0f);
            if (listener != null) {
                listener.onChanged(on);
            }
            performClick();
        }
        return true;
    }

    private void animateTo(float to) {
        ValueAnimator a = ValueAnimator.ofFloat(pos, to);
        a.setDuration(170);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                pos = (Float) anim.getAnimatedValue();
                invalidate();
            }
        });
        a.start();
    }
}
