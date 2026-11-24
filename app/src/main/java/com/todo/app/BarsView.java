package com.todo.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Seven bars (minutes per day), the newest on the left like a right-to-left timeline, with a dashed goal line. */
final class BarsView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int[] values = new int[7];
    private String[] labels = new String[7];
    private int goal = 120;
    private float grow = 1f;
    private ValueAnimator anim;

    BarsView(Context c) {
        super(c);
        for (int i = 0; i < 7; i++) labels[i] = "";
    }

    void set(int[] v, String[] l, int goal) {
        values = v;
        labels = l;
        this.goal = goal;
        invalidate();
    }

    /** Bars rise from the baseline once; weak devices and "off" show them at full height straight away. */
    void animateIn() {
        if (anim != null) anim.cancel();
        if (Anim.level(getContext()) != Anim.FULL) {
            grow = 1f;
            invalidate();
            return;
        }
        grow = 0f;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setStartDelay(200);
        anim.setDuration(Anim.D_LONG + 300);
        anim.setInterpolator(Anim.OUT);
        anim.addUpdateListener(a -> {
            grow = (Float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        grow = 1f;
        super.onDetachedFromWindow();
    }

    private float fs() {
        return Screen.fontScale(getContext());
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(Ui.dp(getContext(), 200) * Math.max(1f, fs() * 0.9f)));
    }

    @Override
    protected void onDraw(Canvas cv) {
        Context c = getContext();
        float fs = fs();
        float w = getWidth();
        float top = Ui.dpf(c, 22) * fs;
        float bottom = getHeight() - Ui.dpf(c, 24) * fs;
        float slot = w / 7f;
        int max = Math.max(30, goal);
        for (int v : values) max = Math.max(max, v);
        float gy = bottom - (bottom - top) * goal / max;
        p.setStyle(Paint.Style.FILL);
        // faint track behind every bar so empty days still read as days
        p.setColor(Ui.alpha(Ui.color(c, R.color.text_hint), 0x1A));
        float tw = slot * 0.56f;
        for (int i = 0; i < 7; i++) {
            float cx = w - slot * (i + 0.5f);
            rect.set(cx - tw / 2f, top, cx + tw / 2f, bottom);
            cv.drawRoundRect(rect, Ui.dpf(c, 6), Ui.dpf(c, 6), p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Ui.hairPx(c) * 2);
        p.setColor(Ui.color(c, R.color.text_hint));
        if (goal > 0) for (float x = 0; x < w; x += Ui.dpf(c, 10)) cv.drawLine(x, gy, x + Ui.dpf(c, 5), gy, p);
        p.setStyle(Paint.Style.FILL);
        if (goal > 0) {
            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(Ui.dpf(c, 10) * fs);
            p.setColor(Ui.color(c, R.color.text_hint));
            cv.drawText(Fmt.n(c, "الهدف " + Fmt.dur(goal)), Ui.dpf(c, 2), gy - Ui.dpf(c, 3), p);
        }
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 7; i++) {
            float cx = w - slot * (i + 0.5f);
            int val = values[i];
            float bw = slot * 0.56f;
            float h = (bottom - top) * val / max * grow;
            rect.set(cx - bw / 2f, bottom - Math.max(h, Ui.dpf(c, 3)), cx + bw / 2f, bottom);
            RectF r = rect;
            boolean today = i == 6;
            p.setColor(val >= goal && goal > 0 ? Ui.color(c, R.color.ok) : today ? Ui.color(c, R.color.accent) : Ui.alpha(Ui.color(c, R.color.accent), 0x80));
            cv.drawRoundRect(r, Ui.dpf(c, 6), Ui.dpf(c, 6), p);
            p.setTypeface(today ? Ui.medium() : android.graphics.Typeface.DEFAULT);
            p.setColor(Ui.color(c, today ? R.color.text_primary : R.color.text_secondary));
            p.setTextSize(Ui.dpf(c, 11) * fs);
            cv.drawText(labels[i], cx, getHeight() - Ui.dpf(c, 6), p);
            p.setTypeface(android.graphics.Typeface.DEFAULT);
            if (val > 0) {
                // the number counts up together with the bar
                int shown = Math.round(val * Math.min(1f, grow));
                p.setTextSize(Ui.dpf(c, 10.5f) * fs);
                p.setColor(Ui.color(c, today ? R.color.text_primary : R.color.text_secondary));
                cv.drawText(Fmt.n(c, shown >= 60 ? Fmt.dur(shown) : String.valueOf(shown)), cx, r.top - Ui.dpf(c, 4), p);
            }
        }
    }
}
