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

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 190));
    }

    @Override
    protected void onDraw(Canvas cv) {
        Context c = getContext();
        float w = getWidth();
        float top = Ui.dpf(c, 22);
        float bottom = getHeight() - Ui.dpf(c, 24);
        float slot = w / 7f;
        int max = Math.max(30, goal);
        for (int v : values) max = Math.max(max, v);
        float gy = bottom - (bottom - top) * goal / max;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Ui.hairPx(c) * 2);
        p.setColor(Ui.color(c, R.color.text_hint));
        for (float x = 0; x < w; x += Ui.dpf(c, 10)) cv.drawLine(x, gy, x + Ui.dpf(c, 5), gy, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 7; i++) {
            int k = 6 - i;               // i = 0 is the rightmost slot = oldest day
            float cx = w - slot * (i + 0.5f);
            int val = values[i];
            float bw = slot * 0.46f;
            float h = (bottom - top) * val / max * grow;
            RectF r = new RectF(cx - bw / 2f, bottom - Math.max(h, Ui.dpf(c, 3)), cx + bw / 2f, bottom);
            boolean today = i == 6;
            p.setColor(val >= goal ? Ui.color(c, R.color.ok) : today ? Ui.color(c, R.color.accent) : Ui.alpha(Ui.color(c, R.color.accent), 0x70));
            cv.drawRoundRect(r, Ui.dpf(c, 5), Ui.dpf(c, 5), p);
            p.setColor(Ui.color(c, today ? R.color.text_primary : R.color.text_secondary));
            p.setTextSize(Ui.dpf(c, 11));
            cv.drawText(labels[i], cx, getHeight() - Ui.dpf(c, 6), p);
            if (val > 0 && grow > 0.85f) {
                p.setTextSize(Ui.dpf(c, 10));
                p.setColor(Ui.color(c, R.color.text_secondary));
                cv.drawText(Fmt.n(c, String.valueOf(val)), cx, r.top - Ui.dpf(c, 4), p);
            }
        }
    }
}
