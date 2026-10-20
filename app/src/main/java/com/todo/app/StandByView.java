package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** StandBy faces for the timer: big digits, ring, tick dial and a dim red night face. */
final class StandByView extends View {
    static final int DIGITAL = 0, RING = 1, DIAL = 2, NIGHT = 3, COUNT = 4;
    private static final int ORANGE = 0xFFFF9F0A, GREEN = 0xFF30D158, RED = 0xCCFF453A, GREY = 0xFF8E8E93, TRACK = 0x26FFFFFF;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private int style;
    private String time = "", label = "", sub = "", clock = "";
    private float progress;
    private float dx, dy;

    StandByView(Context c) {
        super(c);
        text.setTextAlign(Paint.Align.CENTER);
        small.setTextAlign(Paint.Align.CENTER);
        small.setColor(GREY);
        small.setTextSize(Ui.dpf(c, 17));
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
    }

    int style() {
        return style;
    }

    void setStyle(int s) {
        style = ((s % COUNT) + COUNT) % COUNT;
        invalidate();
    }

    void setData(String time, String label, String sub, String clock, float progress) {
        this.time = time;
        this.label = label;
        this.sub = sub;
        this.clock = clock;
        this.progress = Math.max(0f, Math.min(1f, progress));
        invalidate();
    }

    /** Small drift against screen burn-in. */
    void setShift(float x, float y) {
        dx = x;
        dy = y;
        invalidate();
    }

    private static float baseline(Paint p, float cy) {
        Paint.FontMetrics fm = p.getFontMetrics();
        return cy - (fm.ascent + fm.descent) / 2f;
    }

    private void fit(Canvas c, String s, float cx, float cy, float maxW, float maxSize, int color, Typeface tf) {
        text.setTypeface(tf);
        text.setColor(color);
        text.setTextSize(maxSize);
        float w = text.measureText(s);
        if (w > maxW) text.setTextSize(maxSize * maxW / w);
        c.drawText(s, cx, baseline(text, cy), text);
    }

    private void line(Canvas c, String s, float cx, float cy, int color, float sizeDp) {
        small.setColor(color);
        small.setTextSize(Ui.dpf(getContext(), sizeDp));
        c.drawText(s, cx, baseline(small, cy), small);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Context ctx = getContext();
        float cx = w / 2f, cy = h / 2f;
        c.save();
        c.translate(dx, dy);
        boolean night = style == NIGHT;
        int dim = night ? 0x99FF453A : GREY;
        line(c, clock, cx, h * 0.07f, dim, 18);
        switch (style) {
            case RING: {
                float r = Math.min(w, h) * 0.34f;
                float sw = r * 0.16f;
                stroke.setStrokeWidth(sw);
                box.set(cx - r, cy - r, cx + r, cy + r);
                stroke.setColor(TRACK);
                c.drawCircle(cx, cy, r, stroke);
                stroke.setColor(GREEN);
                float sweep = 360f * (1f - progress);
                if (sweep > 0.5f) c.drawArc(box, -90f, sweep, false, stroke);
                fit(c, time, cx, cy - r * 0.06f, r * 1.5f, r * 0.62f, 0xFFFFFFFF, Ui.light());
                line(c, label, cx, cy + r * 0.42f, GREY, 16);
                line(c, sub, cx, cy + r + sw + Ui.dpf(ctx, 26), GREY, 15);
                break;
            }
            case DIAL: {
                float r = Math.min(w, h) * 0.38f;
                int lit = Math.round(60f * (1f - progress));
                stroke.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < 60; i++) {
                    double a = Math.toRadians(i * 6 - 90);
                    boolean big = i % 5 == 0;
                    float len = r * (big ? 0.13f : 0.07f);
                    stroke.setStrokeWidth(Ui.dpf(ctx, big ? 3.2f : 2f));
                    stroke.setColor(i < lit ? ORANGE : TRACK);
                    float x1 = cx + (float) Math.cos(a) * (r - len), y1 = cy + (float) Math.sin(a) * (r - len);
                    float x2 = cx + (float) Math.cos(a) * r, y2 = cy + (float) Math.sin(a) * r;
                    c.drawLine(x1, y1, x2, y2, stroke);
                }
                fit(c, time, cx, cy - r * 0.04f, r * 1.2f, r * 0.5f, 0xFFFFFFFF, Ui.thin());
                line(c, label, cx, cy + r * 0.34f, GREY, 16);
                line(c, sub, cx, cy + r + Ui.dpf(ctx, 34), GREY, 15);
                break;
            }
            default: {
                int color = night ? RED : ORANGE;
                fit(c, time, cx, cy - h * 0.02f, w * 0.88f, h * 0.55f, color, night ? Ui.light() : Ui.thin());
                line(c, label, cx, cy - h * 0.24f, dim, 20);
                float bw = Math.min(w * 0.5f, Ui.dpf(ctx, 360));
                float by = cy + h * 0.24f;
                stroke.setStrokeWidth(Ui.dpf(ctx, 6));
                stroke.setColor(night ? 0x33FF453A : TRACK);
                c.drawLine(cx - bw / 2, by, cx + bw / 2, by, stroke);
                stroke.setColor(color);
                float len = bw * (1f - progress);
                if (len > 1f) c.drawLine(cx - bw / 2, by, cx - bw / 2 + len, by, stroke);
                line(c, sub, cx, by + Ui.dpf(ctx, 34), dim, 16);
                break;
            }
        }
        c.restore();
    }
}
