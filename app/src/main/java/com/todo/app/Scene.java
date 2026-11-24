package com.todo.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Small looping animated illustrations drawn with Canvas (no images, no video files). Every scene lives in a
 * 100 x 100 box centred on the view, loops every {@link #LOOP} seconds and fades out at the end of each loop.
 */
final class Scene extends View {
    static final int LOGO = 0, SUBJECTS = 1, EXAMS = 2, DAYS = 3, TIME = 4, SESSION = 5, WEEK = 6,
            FOCUS = 7, TASKS = 8, ALERTS = 9, DONE = 10, LECTURES = 11, CREDITS = 12, STRICT = 13, SOUNDS = 14,
            CARDS = 15, STATS = 16, THEME = 17;

    private static final float LOOP = 5f;
    private static final int BLUE = 0xFF1560E8, SKY = 0xFF6EB0F7, ORANGE = 0xFFFF9F0A, CLAUDE = 0xFFD97757;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();
    private final Path seg = new Path();
    private final PathMeasure pm = new PathMeasure();
    private final ValueAnimator clock = ValueAnimator.ofFloat(0f, LOOP);

    private int kind;
    private float t;

    Scene(Context c, int kind) {
        super(c);
        this.kind = kind;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        clock.setDuration((long) (LOOP * 1000));
        clock.setRepeatCount(ValueAnimator.INFINITE);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(a -> {
            t = (Float) a.getAnimatedValue();
            if (isShown()) invalidate();
        });
    }

    /** Runs the loop only while the view is attached, visible and its window has focus. */
    private void sync() {
        boolean on = isAttachedToWindow() && isShown() && hasWindowFocus();
        if (on) {
            if (!clock.isStarted()) clock.start();
            else if (clock.isPaused()) clock.resume();
        } else if (clock.isRunning()) {
            clock.pause();
        }
    }

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        sync();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        sync();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        sync();
    }

    void setKind(int k) {
        kind = k;
        clock.cancel();
        t = 0f;
        sync();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        sync();
    }

    @Override
    protected void onDetachedFromWindow() {
        clock.cancel();
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ helpers

    private int col(int res) {
        return Ui.color(getContext(), res);
    }

    /** 0..1 progress of the time t between a and b, soft landing. */
    private float ease(float a, float b) {
        float x = (t - a) / (b - a);
        x = Math.max(0f, Math.min(1f, x));
        return 1f - (1f - x) * (1f - x) * (1f - x);
    }

    /** 0..1.07..1 pop (damped spring) between a and b. */
    private float pop(float a, float b) {
        float x = (t - a) / (b - a);
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return Anim.SPRING.getInterpolation(x);
    }

    private void rrect(Canvas c, float l, float tp, float r, float b, float rad, int color) {
        fill.setColor(color);
        rf.set(l, tp, r, b);
        c.drawRoundRect(rf, rad, rad, fill);
    }

    private void stroke(int color, float w) {
        line.setColor(color);
        line.setStrokeWidth(w);
    }

    /** Draws the first {@code frac} of the path with the current stroke paint. */
    private void trimmed(Canvas c, Path p, float frac) {
        if (frac <= 0f) return;
        pm.setPath(p, false);
        float len = pm.getLength();
        seg.reset();
        pm.getSegment(0f, len * Math.min(1f, frac), seg, true);
        c.drawPath(seg, line);
    }

    private void check(Canvas c, float x1, float y1, float xm, float ym, float x2, float y2, float w, int c1, int c2, float a, float b) {
        path.reset();
        path.moveTo(x1, y1);
        path.lineTo(xm, ym);
        stroke(c1, w);
        trimmed(c, path, ease(a, a + (b - a) * 0.4f));
        path.reset();
        path.moveTo(xm, ym);
        path.lineTo(x2, y2);
        stroke(c2, w);
        trimmed(c, path, ease(a + (b - a) * 0.4f, b));
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float u = Math.min(w, h) / 100f;
        float fade = 1f - ease(LOOP - 0.45f, LOOP);
        int save = c.saveLayerAlpha(0, 0, w, h, Math.round(255 * Math.max(0.02f, fade)));
        c.translate(w / 2f, h / 2f);
        c.scale(u, u);
        switch (kind) {
            case SUBJECTS:
                subjects(c);
                break;
            case EXAMS:
                exams(c);
                break;
            case DAYS:
                days(c);
                break;
            case TIME:
                time(c);
                break;
            case SESSION:
                session(c);
                break;
            case WEEK:
                week(c);
                break;
            case FOCUS:
                focus(c);
                break;
            case TASKS:
                tasks(c);
                break;
            case ALERTS:
                alerts(c);
                break;
            case DONE:
                done(c);
                break;
            case LECTURES:
                lectures(c);
                break;
            case CREDITS:
                credits(c);
                break;
            case STRICT:
                strict(c);
                break;
            case SOUNDS:
                sounds(c);
                break;
            case CARDS:
                cards(c);
                break;
            case STATS:
                stats(c);
                break;
            case THEME:
                theme(c);
                break;
            default:
                logo(c);
                break;
        }
        c.restoreToCount(save);
    }

    /** The app icon: a clock face whose ticks appear one by one and a check mark that draws itself. */
    private void logo(Canvas c) {
        float s = 0.7f + 0.3f * pop(0f, 0.8f);
        c.save();
        c.scale(s, s);
        fill.setColor(col(R.color.accent_soft));
        c.drawCircle(0, 0, 40, fill);
        stroke(Ui.alpha(BLUE, 70), 1.4f);
        c.drawCircle(0, 0, 40, line);
        int[] shades = {0xFF9BD8FF, 0xFF85C4FB, 0xFF6EB0F7, 0xFF589CF4, 0xFF4288F0, 0xFF2B74EC, 0xFF1560E8, 0xFF2B74EC, 0xFF4288F0, 0xFF589CF4, 0xFF6EB0F7, 0xFF85C4FB};
        for (int i = 0; i < 12; i++) {
            float k = ease(0.2f + i * 0.07f, 0.45f + i * 0.07f);
            if (k <= 0f) continue;
            boolean big = i % 3 == 0;
            double a = Math.toRadians(i * 30 - 90);
            float r1 = big ? 27f : 30f, r2 = 35f;
            stroke(Ui.alpha(shades[i], Math.round(255 * k)), big ? 3.8f : 2.8f);
            c.drawLine((float) (Math.cos(a) * r1), (float) (Math.sin(a) * r1), (float) (Math.cos(a) * r2), (float) (Math.sin(a) * r2), line);
        }
        check(c, -13f, 2f, -3f, 12f, 17f, -12f, 7f, BLUE, ORANGE, 1.1f, 1.9f);
        c.restore();
    }

    private void subjects(Canvas c) {
        int[] colors = {Subject.PALETTE[0], Subject.PALETTE[1], Subject.PALETTE[2]};
        for (int i = 0; i < 3; i++) {
            float y = -28f + i * 28f;
            float k = pop(0.15f + i * 0.35f, 0.75f + i * 0.35f);
            float dx = (1f - k) * 40f;
            c.save();
            c.translate(dx, 0f);
            rrect(c, -44f, y - 11f, 44f, y + 11f, 11f, col(R.color.surface));
            stroke(col(R.color.stroke_soft), 0.8f);
            rf.set(-44f, y - 11f, 44f, y + 11f);
            c.drawRoundRect(rf, 11f, 11f, line);
            fill.setColor(colors[i]);
            c.drawCircle(34f, y, 5f, fill);
            rrect(c, 0f, y - 2f, 26f, y + 2f, 2f, col(R.color.neutral_soft));
            // difficulty: 1, 2, 3 bars
            for (int b = 0; b < 3; b++) {
                float bh = 5f + b * 3.5f;
                float fillK = ease(1.2f + i * 0.35f + b * 0.12f, 1.6f + i * 0.35f + b * 0.12f);
                boolean on = b <= i;
                int cc = on ? Ui.alpha(colors[i], Math.round(255 * (0.25f + 0.75f * fillK))) : col(R.color.neutral_soft);
                rrect(c, -36f + b * 6f, y + 7f - bh, -33f + b * 6f, y + 7f, 1.2f, cc);
            }
            c.restore();
        }
    }

    private void exams(Canvas c) {
        // calendar card
        float k = pop(0f, 0.7f);
        c.save();
        c.translate(-20f, 0f);
        c.scale(k, k);
        rrect(c, -26f, -32f, 26f, 30f, 8f, col(R.color.surface));
        stroke(col(R.color.stroke_soft), 0.8f);
        rf.set(-26f, -32f, 26f, 30f);
        c.drawRoundRect(rf, 8f, 8f, line);
        rrect(c, -26f, -32f, 26f, -18f, 8f, 0xFFFF3B30);
        rrect(c, -26f, -24f, 26f, -18f, 0f, 0xFFFF3B30);
        for (int r = 0; r < 4; r++) {
            for (int q = 0; q < 5; q++) {
                fill.setColor(col(R.color.neutral_soft));
                c.drawCircle(-16f + q * 8f, -8f + r * 9f, 2f, fill);
            }
        }
        float pulse = 1f + 0.18f * (float) Math.sin(t * 5f);
        float hk = pop(0.8f, 1.4f);
        fill.setColor(ORANGE);
        c.drawCircle(8f, 10f, 4.6f * hk * pulse, fill);
        c.restore();
        // study time grows as the exam gets closer
        for (int i = 0; i < 4; i++) {
            float g = ease(1.4f + i * 0.3f, 2.2f + i * 0.3f);
            float bh = (8f + i * 9f) * g;
            rrect(c, 20f + i * 8f, 28f - bh, 26f + i * 8f, 28f, 2.5f, i == 3 ? ORANGE : Ui.alpha(BLUE, 90 + i * 45));
        }
    }

    private void days(Canvas c) {
        for (int i = 0; i < 7; i++) {
            float x = 39f - i * 13f;
            boolean friday = i == 6;
            float k = pop(0.2f + i * 0.28f, 0.7f + i * 0.28f);
            float s = friday ? 1f : 0.6f + 0.4f * k;
            fill.setColor(friday ? col(R.color.neutral_soft) : (k > 0.02f ? Ui.alpha(col(R.color.accent), Math.round(255 * Math.min(1f, k))) : col(R.color.neutral_soft)));
            c.drawCircle(x, 0f, 5.8f * s, fill);
            if (!friday && k > 0.5f) {
                stroke(0xFFFFFFFF, 1.6f);
                path.reset();
                path.moveTo(x - 2.2f, 0.2f);
                path.lineTo(x - 0.5f, 2f);
                path.lineTo(x + 2.4f, -1.8f);
                c.drawPath(path, line);
            }
        }
        rrect(c, -40f, 18f, 40f, 21f, 1.5f, col(R.color.neutral_soft));
        rrect(c, 40f - 80f * ease(1.8f, 3.2f), 18f, 40f, 21f, 1.5f, col(R.color.accent));
    }

    private void time(Canvas c) {
        rrect(c, -40f, -6f, 40f, 6f, 6f, col(R.color.neutral_soft));
        float a = ease(0.3f, 1.4f), b = ease(1.2f, 2.6f);
        float left = 40f - 80f * (0.20f + 0.10f * a);
        float right = 40f - 80f * (0.20f + 0.55f * b);
        // the window runs from right (start) to left (end) in a right-to-left layout
        rf.set(Math.min(left, right), -6f, Math.max(left, right), 6f);
        fill.setColor(col(R.color.accent));
        c.drawRoundRect(rf, 6f, 6f, fill);
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? left : right;
            fill.setColor(0x33000000);
            c.drawCircle(x, 1.5f, 7.5f, fill);
            fill.setColor(0xFFFFFFFF);
            c.drawCircle(x, 0f, 7f, fill);
        }
        // sun (start of the window) and moon (end of the window)
        float sk = pop(0.1f, 0.8f);
        fill.setColor(ORANGE);
        c.drawCircle(34f, -26f, 6f * sk, fill);
        stroke(ORANGE, 1.8f);
        for (int i = 0; i < 8; i++) {
            double an = Math.toRadians(i * 45);
            c.drawLine(34f + (float) Math.cos(an) * 9f * sk, -26f + (float) Math.sin(an) * 9f * sk, 34f + (float) Math.cos(an) * 12f * sk, -26f + (float) Math.sin(an) * 12f * sk, line);
        }
        float mk = pop(1.0f, 1.7f);
        path.reset();
        path.addCircle(-34f, -26f, 8f * mk, Path.Direction.CW);
        seg.reset();
        seg.addCircle(-31f, -28f, 7f * mk, Path.Direction.CW);
        path.op(seg, Path.Op.DIFFERENCE);
        fill.setColor(0xFF5856D6);
        c.drawPath(path, fill);
        // hours ticks
        for (int i = 0; i < 9; i++) {
            rrect(c, -40f + i * 10f - 0.5f, 14f, -40f + i * 10f + 0.5f, i % 2 == 0 ? 22f : 19f, 0.5f, col(R.color.stroke));
        }
    }

    private void session(Canvas c) {
        float x = 40f;
        float[] lens = {26f, 7f, 26f, 7f, 14f};
        for (int i = 0; i < lens.length; i++) {
            boolean study = i % 2 == 0;
            float grow = ease(0.3f + i * 0.55f, 0.85f + i * 0.55f);
            float wd = lens[i] * grow;
            int cc = study ? col(R.color.accent) : 0xFF34C759;
            rrect(c, x - wd, -12f, x, 4f, 4f, cc);
            x -= lens[i] + 2.5f;
        }
        // ring: goal of the day
        float r = 16f;
        stroke(col(R.color.neutral_soft), 5f);
        c.drawCircle(0f, 26f, r, line);
        stroke(ORANGE, 5f);
        rf.set(-r, 26f - r, r, 26f + r);
        float sweep = 300f * ease(0.6f, 3.4f);
        c.drawArc(rf, -90f, sweep, false, line);
    }

    private void week(Canvas c) {
        int[] palette = {Subject.PALETTE[0], Subject.PALETTE[1], Subject.PALETTE[2], Subject.PALETTE[3], Subject.PALETTE[4]};
        int cols = 6, rows = 5;
        float cell = 12f, gap = 3f;
        float totalW = cols * cell + (cols - 1) * gap, totalH = rows * cell + (rows - 1) * gap;
        for (int r = 0; r < rows; r++) {
            for (int q = 0; q < cols; q++) {
                float x = totalW / 2f - cell - q * (cell + gap);
                float y = -totalH / 2f + r * (cell + gap);
                boolean on = ((q * 7 + r * 3) % 5) < 3 && !(q == 5 && r < 4);
                rrect(c, x, y, x + cell, y + cell, 3f, col(R.color.neutral_soft));
                if (on) {
                    float k = pop(0.3f + (q + r) * 0.17f, 0.8f + (q + r) * 0.17f);
                    float m = (cell / 2f) * (1f - k);
                    rrect(c, x + m, y + m, x + cell - m, y + cell - m, 3f, palette[(q + r * 2) % palette.length]);
                }
            }
        }
    }

    private void focus(Canvas c) {
        float r = 30f;
        stroke(col(R.color.neutral_soft), 7f);
        c.drawCircle(0f, 0f, r, line);
        float p = ease(0.2f, 4.4f);
        stroke(col(R.color.accent), 7f);
        rf.set(-r, -r, r, r);
        c.drawArc(rf, -90f, 360f * p, false, line);
        int secs = Math.round(25 * 60 * (1f - p));
        String s = Fmt.two(secs / 60) + ":" + Fmt.two(secs % 60);
        fill.setColor(col(R.color.text_primary));
        fill.setTextSize(15f);
        fill.setTextAlign(Paint.Align.CENTER);
        fill.setFakeBoldText(true);
        fill.setFontFeatureSettings("tnum");
        c.drawText(s, 0f, 5.5f, fill);
        fill.setFakeBoldText(false);
        fill.setTextAlign(Paint.Align.LEFT);
        float k = pop(0f, 0.6f);
        fill.setColor(ORANGE);
        c.drawCircle(0f, -r, 4.2f * k, fill);
    }

    private void tasks(Canvas c) {
        for (int i = 0; i < 3; i++) {
            float y = -26f + i * 26f;
            float k = pop(0.1f + i * 0.2f, 0.6f + i * 0.2f);
            c.save();
            c.translate(0f, (1f - k) * 14f);
            rrect(c, -44f, y - 10f, 44f, y + 10f, 8f, col(R.color.surface));
            stroke(col(R.color.stroke_soft), 0.8f);
            rf.set(-44f, y - 10f, 44f, y + 10f);
            c.drawRoundRect(rf, 8f, 8f, line);
            float ck = pop(1.0f + i * 0.9f, 1.5f + i * 0.9f);
            stroke(col(R.color.stroke), 1.6f);
            c.drawCircle(34f, y, 5.5f, line);
            if (ck > 0f) {
                fill.setColor(0xFF34C759);
                c.drawCircle(34f, y, 5.5f * Math.min(1f, ck), fill);
                stroke(0xFFFFFFFF, 1.7f);
                path.reset();
                path.moveTo(31.4f, y + 0.2f);
                path.lineTo(33.3f, y + 2.2f);
                path.lineTo(36.8f, y - 1.8f);
                trimmed(c, path, ck);
            }
            float lw = 46f;
            rrect(c, 20f - lw, y - 2f, 20f, y + 2f, 2f, ck > 0.5f ? col(R.color.text_hint) : col(R.color.neutral_soft));
            if (ck > 0f) rrect(c, 20f - lw * Math.min(1f, ck), y - 0.5f, 20f, y + 0.5f, 0.5f, col(R.color.text_secondary));
            c.restore();
        }
    }

    private void alerts(Canvas c) {
        float k = pop(0f, 0.7f);
        float swing = (float) Math.sin(t * 9f) * 16f * Math.max(0f, 1f - ease(2.6f, 4.4f)) * ease(0.5f, 0.9f);
        // ring waves
        for (int i = 0; i < 2; i++) {
            float ph = ((t * 0.9f + i * 0.5f) % 1f);
            float on = ease(0.6f, 0.9f);
            stroke(Ui.alpha(ORANGE, Math.round(150 * (1f - ph) * on)), 2.2f);
            rf.set(-14f - ph * 20f, -14f - ph * 20f, 14f + ph * 20f, 14f + ph * 20f);
            c.drawArc(rf, 200f, 55f, false, line);
            c.drawArc(rf, 285f, 55f, false, line);
        }
        c.save();
        c.scale(k, k);
        c.rotate(swing, 0f, -24f);
        path.reset();
        path.moveTo(-16f, 10f);
        path.cubicTo(-16f, -12f, -9f, -20f, 0f, -20f);
        path.cubicTo(9f, -20f, 16f, -12f, 16f, 10f);
        path.lineTo(21f, 16f);
        path.lineTo(-21f, 16f);
        path.close();
        fill.setColor(ORANGE);
        c.drawPath(path, fill);
        c.drawCircle(0f, 21f, 4.2f, fill);
        c.drawCircle(0f, -23f, 2.8f, fill);
        c.restore();
    }

    private void lectures(Canvas c) {
        // a column of the week with fixed lecture blocks and free gaps that fill with study blocks
        rrect(c, -34f, -38f, 34f, 38f, 8f, col(R.color.surface));
        stroke(col(R.color.stroke_soft), 0.8f);
        rf.set(-34f, -38f, 34f, 38f);
        c.drawRoundRect(rf, 8f, 8f, line);
        float[][] lec = {{-32f, -14f}, {6f, 20f}};
        for (int i = 0; i < lec.length; i++) {
            float k = pop(0.2f + i * 0.4f, 0.8f + i * 0.4f);
            float mid = (lec[i][0] + lec[i][1]) / 2f;
            float half = (lec[i][1] - lec[i][0]) / 2f * k;
            rrect(c, -28f, mid - half, 28f, mid + half, 5f, 0xFF5856D6);
        }
        float[][] free = {{-10f, 2f}, {24f, 34f}};
        for (int i = 0; i < free.length; i++) {
            float k = pop(1.6f + i * 0.5f, 2.2f + i * 0.5f);
            float mid = (free[i][0] + free[i][1]) / 2f;
            float half = (free[i][1] - free[i][0]) / 2f * k;
            rrect(c, -28f, mid - half, 28f, mid + half, 5f, col(R.color.accent));
        }
    }

    // ------------------------------------------------------------------ welcome and feature scenes

    /** The finished app mark at scale k: clock face, twelve ticks and the check. */
    private void mark(Canvas c, float k) {
        if (k <= 0f) return;
        c.save();
        c.scale(k, k);
        fill.setColor(col(R.color.accent_soft));
        c.drawCircle(0, 0, 26, fill);
        stroke(Ui.alpha(BLUE, 70), 1.2f);
        c.drawCircle(0, 0, 26, line);
        for (int i = 0; i < 12; i++) {
            boolean big = i % 3 == 0;
            double a = Math.toRadians(i * 30 - 90);
            float r1 = big ? 17.5f : 19.5f, r2 = 23f;
            stroke(Ui.alpha(BLUE, big ? 255 : 170), big ? 2.6f : 1.9f);
            c.drawLine((float) (Math.cos(a) * r1), (float) (Math.sin(a) * r1), (float) (Math.cos(a) * r2), (float) (Math.sin(a) * r2), line);
        }
        path.reset();
        path.moveTo(-8.5f, 1.5f);
        path.lineTo(-2f, 8f);
        stroke(BLUE, 4.6f);
        c.drawPath(path, line);
        path.reset();
        path.moveTo(-2f, 8f);
        path.lineTo(11f, -8f);
        stroke(ORANGE, 4.6f);
        c.drawPath(path, line);
        c.restore();
    }

    private void sparkle(Canvas c, float x, float y, float size, int color, float k) {
        if (k <= 0.02f) return;
        float s = size * k;
        stroke(Ui.alpha(color, Math.round(255 * Math.min(1f, k))), 1.5f);
        c.drawLine(x - s, y, x + s, y, line);
        c.drawLine(x, y - s, x, y + s, line);
        float d = s * 0.55f;
        stroke(Ui.alpha(color, Math.round(150 * Math.min(1f, k))), 1f);
        c.drawLine(x - d, y - d, x + d, y + d, line);
        c.drawLine(x - d, y + d, x + d, y - d, line);
    }

    /** Orb of the developer: accent disc with code brackets. */
    private void devOrb(Canvas c, float x, float y, float r) {
        fill.setColor(0x33000000);
        c.drawCircle(x, y + 1.2f, r, fill);
        fill.setColor(col(R.color.accent));
        c.drawCircle(x, y, r, fill);
        float u = r / 9f;
        stroke(0xFFFFFFFF, 1.9f);
        path.reset();
        path.moveTo(x - 1.6f * u, y - 3.6f * u);
        path.lineTo(x - 5f * u, y);
        path.lineTo(x - 1.6f * u, y + 3.6f * u);
        c.drawPath(path, line);
        path.reset();
        path.moveTo(x + 1.6f * u, y - 3.6f * u);
        path.lineTo(x + 5f * u, y);
        path.lineTo(x + 1.6f * u, y + 3.6f * u);
        c.drawPath(path, line);
    }

    /** Orb of Claude: warm disc with a burst of rounded rays that turns slowly. */
    private void claudeOrb(Canvas c, float x, float y, float r, float spin) {
        fill.setColor(0x33000000);
        c.drawCircle(x, y + 1.2f, r, fill);
        fill.setColor(CLAUDE);
        c.drawCircle(x, y, r, fill);
        float u = r / 9f;
        stroke(0xFFFFFFFF, 1.7f);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45 + spin);
            float r1 = (i % 2 == 0 ? 1.4f : 2.2f) * u, r2 = (i % 2 == 0 ? 6.4f : 5.2f) * u;
            c.drawLine(x + (float) Math.cos(a) * r1, y + (float) Math.sin(a) * r1, x + (float) Math.cos(a) * r2, y + (float) Math.sin(a) * r2, line);
        }
    }

    /** Two orbs rush together, the mark is born in a flash, then they circle it with sparkles around. */
    private void credits(Canvas c) {
        float in = ease(0.15f, 1.0f);
        float out = ease(1.25f, 2.1f);
        float radius = in < 1f ? 46f * (1f - in) : 42f * out;
        float ang = t < 1.25f ? 0f : (t - 1.25f) * 0.95f;
        float flash = ease(0.95f, 1.2f) * (1f - ease(1.2f, 1.9f));
        if (flash > 0.01f) {
            fill.setColor(Ui.alpha(0xFFFFFFFF, Math.round(170 * flash)));
            c.drawCircle(0, 0, 14f + 40f * ease(0.95f, 1.9f), fill);
            stroke(Ui.alpha(ORANGE, Math.round(200 * flash)), 2f);
            c.drawCircle(0, 0, 10f + 46f * ease(0.95f, 1.9f), line);
        }
        mark(c, pop(1.1f, 1.9f));
        float vis = Math.max(0f, Math.min(1f, 1f - ease(0.9f, 1.15f) + ease(1.3f, 1.7f)));
        float pk = pop(0f, 0.7f) * vis;
        float ax = (float) Math.cos(Math.PI + ang) * radius, ay = (float) Math.sin(Math.PI + ang) * radius;
        float bx = (float) Math.cos(ang) * radius, by = (float) Math.sin(ang) * radius;
        if (pk > 0.02f) {
            c.save();
            c.translate(ax, ay);
            c.scale(pk, pk);
            devOrb(c, 0f, 0f, 8.5f);
            c.restore();
            c.save();
            c.translate(bx, by);
            c.scale(pk, pk);
            claudeOrb(c, 0f, 0f, 8.5f, t * 40f);
            c.restore();
        }
        float[][] sp = {{-34f, -28f}, {36f, -24f}, {-38f, 24f}, {32f, 30f}, {2f, -42f}, {-6f, 43f}};
        for (int i = 0; i < sp.length; i++) {
            float k = (float) Math.sin(Math.PI * Math.max(0f, Math.min(1f, (t - 1.7f - i * 0.28f) / 1.1f)));
            sparkle(c, sp[i][0], sp[i][1], 3f + (i % 3), i % 2 == 0 ? ORANGE : CLAUDE, k);
        }
    }

    /** A padlock that snaps shut, a ring that pulses around it and a StandBy clock card next to it. */
    private void strict(Canvas c) {
        float k = pop(0f, 0.7f);
        float snap = ease(0.9f, 1.15f);
        c.save();
        c.translate(-20f, 2f);
        c.scale(k, k);
        float pulse = ease(1.1f, 2.4f);
        stroke(Ui.alpha(col(R.color.accent), Math.round(160 * (1f - pulse))), 2f);
        c.drawCircle(0f, 0f, 22f + 16f * pulse, line);
        float lift = (1f - snap) * 7f;
        stroke(col(R.color.text_secondary), 4f);
        path.reset();
        path.moveTo(-8f, -6f);
        path.lineTo(-8f, -14f - lift);
        path.cubicTo(-8f, -25f - lift, 8f, -25f - lift, 8f, -14f - lift);
        path.lineTo(8f, -6f);
        c.drawPath(path, line);
        rrect(c, -15f, -6f, 15f, 20f, 6f, col(R.color.accent));
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(0f, 6.5f, 3f, fill);
        rrect(c, -1.3f, 8f, 1.3f, 14f, 1.3f, 0xFFFFFFFF);
        c.restore();
        float ck = pop(0.5f, 1.2f);
        c.save();
        c.translate(26f, 0f);
        c.scale(ck, ck);
        rrect(c, -22f, -17f, 22f, 17f, 8f, 0xFF111114);
        fill.setColor(0xFFFFFFFF);
        fill.setTextSize(14f);
        fill.setTextAlign(Paint.Align.CENTER);
        fill.setFakeBoldText(true);
        fill.setFontFeatureSettings("tnum");
        boolean colon = ((int) (t * 2f)) % 2 == 0;
        c.drawText(colon ? "10:09" : "10 09", 0f, 5f, fill);
        fill.setFakeBoldText(false);
        fill.setTextAlign(Paint.Align.LEFT);
        rrect(c, -9f, 11f, 9f, 13f, 1f, Ui.alpha(0xFFFFFFFF, 90));
        c.restore();
    }

    /** Headphones over a breathing circle and an equaliser that moves. */
    private void sounds(Canvas c) {
        float breath = 0.8f + 0.2f * (float) Math.sin(t * 1.3f);
        float k = pop(0f, 0.7f);
        fill.setColor(col(R.color.accent_soft));
        c.drawCircle(0f, -4f, 32f * breath * k, fill);
        c.save();
        c.translate(0f, -8f);
        c.scale(k, k);
        stroke(col(R.color.accent), 4.4f);
        rf.set(-19f, -22f, 19f, 16f);
        c.drawArc(rf, 180f, 180f, false, line);
        rrect(c, -24f, -4f, -15f, 16f, 4.5f, col(R.color.accent));
        rrect(c, 15f, -4f, 24f, 16f, 4.5f, col(R.color.accent));
        c.restore();
        for (int i = 0; i < 9; i++) {
            float on = ease(0.5f + i * 0.06f, 1f + i * 0.06f);
            float hgt = (4f + 11f * (0.5f + 0.5f * (float) Math.sin(t * 4.2f + i * 0.9f))) * on;
            int cc = i % 3 == 0 ? ORANGE : col(R.color.accent);
            rrect(c, -34f + i * 8f, 36f - hgt, -30f + i * 8f, 36f, 2f, cc);
        }
    }

    /** A review card that flips to its answer, with the next card waiting behind. */
    private void cards(Canvas c) {
        rrect(c, -30f, -22f, 30f, 30f, 9f, col(R.color.neutral_soft));
        c.save();
        c.translate(0f, -4f);
        c.scale(0.9f, 0.9f);
        rrect(c, -32f, -24f, 32f, 28f, 9f, col(R.color.stroke_soft));
        c.restore();
        float flip = ease(1.3f, 2.0f) - ease(3.6f, 4.2f);
        float sx = Math.abs((float) Math.cos(Math.PI * flip));
        boolean back = flip > 0.5f;
        float pp = pop(0f, 0.7f);
        c.save();
        c.translate(0f, -2f);
        c.scale(Math.max(0.02f, sx) * pp, pp);
        rrect(c, -34f, -26f, 34f, 26f, 10f, back ? 0xFF34C759 : col(R.color.surface));
        if (!back) {
            stroke(col(R.color.stroke_soft), 0.8f);
            rf.set(-34f, -26f, 34f, 26f);
            c.drawRoundRect(rf, 10f, 10f, line);
            fill.setColor(col(R.color.accent));
            fill.setTextSize(30f);
            fill.setTextAlign(Paint.Align.CENTER);
            fill.setFakeBoldText(true);
            c.drawText("?", 0f, 10.5f, fill);
            fill.setFakeBoldText(false);
            fill.setTextAlign(Paint.Align.LEFT);
        } else {
            stroke(0xFFFFFFFF, 5f);
            path.reset();
            path.moveTo(-12f, 1f);
            path.lineTo(-3f, 10f);
            path.lineTo(14f, -10f);
            c.drawPath(path, line);
        }
        c.restore();
        float bk = pop(2.3f, 3.0f) * (1f - ease(3.6f, 4.0f));
        if (bk > 0.02f) {
            rrect(c, -26f, 32f, -4f, 42f, 5f, Ui.alpha(0xFF34C759, Math.round(255 * bk)));
            rrect(c, 4f, 32f, 26f, 42f, 5f, Ui.alpha(0xFFFF3B30, Math.round(255 * bk)));
        }
    }

    /** Seven bars of the week growing, today in orange, and a badge with a star popping above. */
    private void stats(Canvas c) {
        float[] hs = {16f, 24f, 14f, 30f, 22f, 36f, 28f};
        for (int i = 0; i < 7; i++) {
            float g = ease(0.2f + i * 0.2f, 0.9f + i * 0.2f);
            float hgt = hs[i] * g;
            boolean today = i == 6;
            rrect(c, 31f - i * 10f - 3.6f, 38f - hgt, 31f - i * 10f + 3.6f, 38f, 3f, today ? ORANGE : Ui.alpha(col(R.color.accent), 110 + i * 20));
        }
        rrect(c, -40f, 40f, 40f, 41.4f, 0.7f, col(R.color.stroke));
        float k = pop(2.0f, 2.9f);
        if (k > 0.02f) {
            c.save();
            c.translate(0f, -22f);
            c.scale(k, k);
            fill.setColor(0xFFFFCC00);
            c.drawCircle(0f, 0f, 14f, fill);
            path.reset();
            for (int i = 0; i < 10; i++) {
                double a = Math.toRadians(i * 36 - 90);
                float rr = i % 2 == 0 ? 9f : 4f;
                float px = (float) Math.cos(a) * rr, py = (float) Math.sin(a) * rr;
                if (i == 0) path.moveTo(px, py);
                else path.lineTo(px, py);
            }
            path.close();
            fill.setColor(0xFFFFFFFF);
            c.drawPath(path, fill);
            c.restore();
        }
    }

    /** The eight accent colours around a centre that takes the colour of the selected one. */
    private void theme(Canvas c) {
        int sel = ((int) (Math.max(0f, t - 0.6f) * 2.2f)) % Ui.ACCENTS.length;
        for (int i = 0; i < Ui.ACCENTS.length; i++) {
            float k = pop(0.1f + i * 0.08f, 0.6f + i * 0.08f);
            double a = Math.toRadians(i * 45 - 90);
            float x = (float) Math.cos(a) * 32f, y = (float) Math.sin(a) * 32f;
            fill.setColor(Ui.ACCENTS[i]);
            c.drawCircle(x, y, 6.2f * k, fill);
            if (i == sel && t > 0.6f) {
                stroke(col(R.color.text_primary), 1.6f);
                c.drawCircle(x, y, 9.5f, line);
            }
        }
        float ck = pop(0.3f, 1.0f);
        fill.setColor(Ui.ACCENTS[sel]);
        c.drawCircle(0f, 0f, 17f * ck, fill);
        path.reset();
        path.addCircle(0f, 0f, 17f * ck, Path.Direction.CW);
        seg.reset();
        seg.addRect(-20f, -20f, 0f, 20f, Path.Direction.CW);
        path.op(seg, Path.Op.INTERSECT);
        fill.setColor(0x66000000);
        c.drawPath(path, fill);
        stroke(0xFFFFFFFF, 1.4f);
        c.drawCircle(0f, 0f, 17f * ck, line);
    }

    private void done(Canvas c) {
        float k = pop(0f, 0.8f);
        fill.setColor(0xFF34C759);
        c.drawCircle(0f, 0f, 30f * k, fill);
        check(c, -12f, 1f, -3f, 10f, 14f, -9f, 6f, 0xFFFFFFFF, 0xFFFFFFFF, 0.5f, 1.2f);
        int[] cc = {0xFF007AFF, 0xFFFF9500, 0xFFAF52DE, 0xFFFF2D55, 0xFF30B0C7, 0xFF34C759};
        float burst = ease(0.7f, 2.2f);
        for (int i = 0; i < 14; i++) {
            double an = Math.toRadians(i * (360f / 14f) + 8f);
            float dist = 34f + (i % 3) * 5f;
            float x = (float) Math.cos(an) * dist * burst;
            float y = (float) Math.sin(an) * dist * burst + 8f * burst * burst;
            fill.setColor(Ui.alpha(cc[i % cc.length], Math.round(255 * (1f - burst * 0.6f))));
            c.drawCircle(x, y, 2.4f - burst * 0.6f, fill);
        }
    }
}
