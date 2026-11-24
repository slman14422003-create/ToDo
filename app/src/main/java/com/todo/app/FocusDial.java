package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.View;

/**
 * The timer face: 60 grey tick marks, a blue band that grows clockwise from 12 o'clock to the hand, and a thin hand with a
 * small hub. progress = 0 at the start of the session, 1 when it is over.
 */
final class FocusDial extends View {
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fan = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hand = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hubFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hubStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final RectF inner = new RectF();
    private float progress;
    private SweepGradient shader;
    private float shaderP = -1f;
    private float shaderCx, shaderCy;
    private int shaderAccent;
    private int accent;
    private int tickColor;
    private int hubBg;

    FocusDial(Context c) {
        super(c);
        accent = Ui.color(c, R.color.accent);
        tickColor = Ui.alpha(Ui.color(c, R.color.text_hint), 0xB0);
        hubBg = Ui.color(c, R.color.bg);
        setup();
    }

    private void setup() {
        Context c = getContext();
        tick.setStyle(Paint.Style.STROKE);
        tick.setStrokeWidth(Ui.dpf(c, 1.8f));
        tick.setStrokeCap(Paint.Cap.ROUND);
        tick.setColor(tickColor);
        band.setStyle(Paint.Style.STROKE);
        fan.setStyle(Paint.Style.FILL);
        hand.setStyle(Paint.Style.STROKE);
        hand.setStrokeWidth(Ui.dpf(c, 1.8f));
        hand.setStrokeCap(Paint.Cap.ROUND);
        hubFill.setStyle(Paint.Style.FILL);
        hubStroke.setStyle(Paint.Style.STROKE);
        hubStroke.setStrokeWidth(Ui.dpf(c, 1.8f));
        applyColors();
    }

    private void applyColors() {
        tick.setColor(tickColor);
        hand.setColor(accent);
        hubFill.setColor(hubBg);
        hubStroke.setColor(accent);
        fan.setColor(Ui.alpha(accent, 0x12));
    }

    /** Fixed colours for dark screens (strict mode). */
    void setColors(int accent, int tickColor, int hubBg) {
        this.accent = accent;
        this.tickColor = tickColor;
        this.hubBg = hubBg;
        applyColors();
        invalidate();
    }

    void setProgress(float p) {
        if (p < 0f) p = 0f;
        if (p > 1f) p = 1f;
        if (Math.abs(p - progress) > 0.00004f) {
            progress = p;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        int size = Math.min(View.getDefaultSize(getSuggestedMinimumWidth(), w), View.getDefaultSize(getSuggestedMinimumHeight(), h));
        if (MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED) size = View.getDefaultSize(getSuggestedMinimumWidth(), w);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float pad = Ui.dpf(getContext(), 3);
        float r = Math.min(w, h) / 2f - pad;
        float bw = r * 0.085f;

        for (int i = 0; i < 60; i++) {
            double a = Math.toRadians(i * 6.0 - 90.0);
            float cs = (float) Math.cos(a);
            float sn = (float) Math.sin(a);
            cv.drawLine(cx + cs * (r - bw), cy + sn * (r - bw), cx + cs * r, cy + sn * r, tick);
        }

        float sweep = progress * 360f;
        if (sweep > 0.4f) {
            float rr = r - bw / 2f;
            oval.set(cx - rr, cy - rr, cx + rr, cy + rr);
            float rin = r - bw;
            inner.set(cx - rin, cy - rin, cx + rin, cy + rin);
            band.setStrokeWidth(bw);
            float p = Math.max(progress, 0.01f);
            if (shader == null || Math.abs(p - shaderP) > 0.01f || shaderCx != cx || shaderCy != cy || shaderAccent != accent) {
                shader = new SweepGradient(cx, cy,
                        new int[]{Ui.alpha(accent, 0x58), accent, accent}, new float[]{0f, p, 1f});
                shaderP = p;
                shaderCx = cx;
                shaderCy = cy;
                shaderAccent = accent;
            }
            band.setShader(shader);
            cv.save();
            cv.rotate(-90f, cx, cy);
            cv.drawArc(inner, 0f, sweep, true, fan);
            cv.drawArc(oval, 0f, sweep, false, band);
            cv.restore();
        }

        double ang = Math.toRadians(sweep - 90.0);
        float cs = (float) Math.cos(ang);
        float sn = (float) Math.sin(ang);
        float tail = Ui.dpf(getContext(), 15);
        cv.drawLine(cx - cs * tail, cy - sn * tail, cx + cs * r, cy + sn * r, hand);
        float hub = Ui.dpf(getContext(), 5);
        cv.drawCircle(cx, cy, hub, hubFill);
        cv.drawCircle(cx, cy, hub, hubStroke);
    }
}
