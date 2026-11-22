package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A circle that grows while you breathe in, rests, and shrinks while you breathe out. */
final class BreathView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] phases = {4000, 4000, 6000, 0};   // in, hold, out, hold (ms)
    private long t0;
    private boolean running;
    private String label = "";
    private int cycles;
    private int lastCycle = -1;

    BreathView(Context c) {
        super(c);
        p.setTextAlign(Paint.Align.CENTER);
    }

    void setPattern(int in, int hold, int out, int hold2) {
        phases = new int[]{in * 1000, hold * 1000, out * 1000, hold2 * 1000};
        if (running) t0 = System.currentTimeMillis();
        cycles = 0;
        lastCycle = -1;
    }

    void start() {
        running = true;
        t0 = System.currentTimeMillis();
        cycles = 0;
        lastCycle = -1;
        invalidate();
    }

    void stop() {
        running = false;
        label = "";
        invalidate();
    }

    boolean isRunning() {
        return running;
    }

    int cycles() {
        return cycles;
    }

    @Override
    protected void onDraw(Canvas cv) {
        Context c = getContext();
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float max = Math.min(cx, cy) - Ui.dpf(c, 6);
        float min = max * 0.42f;
        float scale = 0f;
        if (running) {
            int total = phases[0] + phases[1] + phases[2] + phases[3];
            long el = System.currentTimeMillis() - t0;
            int cyc = (int) (el / total);
            if (cyc != lastCycle) {
                lastCycle = cyc;
                cycles = cyc;
            }
            long t = el % total;
            if (t < phases[0]) {
                scale = ease(t / (float) phases[0]);
                label = "شهيق";
            } else if (t < phases[0] + phases[1]) {
                scale = 1f;
                label = "احبس";
            } else if (t < phases[0] + phases[1] + phases[2]) {
                scale = 1f - ease((t - phases[0] - phases[1]) / (float) phases[2]);
                label = "زفير";
            } else {
                scale = 0f;
                label = "استرح";
            }
        }
        float r = min + (max - min) * scale;
        int accent = Ui.color(c, R.color.accent);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.alpha(accent, 0x22));
        cv.drawCircle(cx, cy, max, p);
        p.setColor(Ui.alpha(accent, 0x55));
        cv.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Ui.dpf(c, 2));
        p.setColor(accent);
        cv.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.color(c, R.color.text_primary));
        p.setTextSize(Ui.dpf(c, 26));
        cv.drawText(running ? label : "جاهز؟", cx, cy + Ui.dpf(c, 9), p);
        if (running) postInvalidateOnAnimation();
    }

    private static float ease(float x) {
        return (float) (0.5 - 0.5 * Math.cos(Math.PI * x));
    }
}
