package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** GitHub-style activity grid: the last N weeks, one column per week, one row per day, darker = more minutes. */
final class HeatmapView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int[] minutes = new int[0];
    private int goal = 120;
    private int weeks = 12;
    private int empty, accent;

    HeatmapView(Context c) {
        super(c);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        applyColors();
    }

    private void applyColors() {
        empty = Ui.color(getContext(), R.color.neutral_soft);
        accent = Ui.color(getContext(), R.color.accent);
    }

    void set(int[] minutes, int goal, int weeks) {
        this.minutes = minutes == null ? new int[0] : minutes;
        this.goal = Math.max(1, goal);
        this.weeks = Math.max(1, weeks);
        setContentDescription("نشاط آخر " + weeks + " أسبوع");
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        float cell = width / (float) weeks;
        setMeasuredDimension(width, Math.round(cell * 7f) + Ui.dp(getContext(), 4));
    }

    @Override
    protected void onDraw(Canvas cv) {
        float cell = getWidth() / (float) weeks;
        float gap = cell * 0.12f;
        int n = minutes.length;
        for (int i = 0; i < weeks * 7; i++) {
            int col = i / 7, row = i % 7;
            int idx = n - weeks * 7 + i;
            int m = idx >= 0 && idx < n ? minutes[idx] : 0;
            if (m <= 0) {
                p.setColor(empty);
            } else {
                float k = Math.min(1f, m / (float) goal);
                int a = 70 + (int) (185 * k);
                p.setColor(Ui.alpha(accent, a));
            }
            float x = col * cell, y = row * cell;
            r.set(x + gap, y + gap, x + cell - gap, y + cell - gap);
            cv.drawRoundRect(r, cell * 0.22f, cell * 0.22f, p);
        }
    }
}
