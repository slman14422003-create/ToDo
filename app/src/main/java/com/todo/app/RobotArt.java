package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * Draws the study buddy (robot, cat or astronaut) with Canvas primitives only. Shared by RobotView and StandByView.
 * Everything is cached: no allocations while drawing. The drawing space is 100 x 100 units centered on (0, 0).
 */
final class RobotArt {
    static final int CHAR_ROBOT = 0, CHAR_CAT = 1, CHAR_ASTRONAUT = 2;
    static final int IDLE = 0, FOCUS = 1, BREAK = 2, DONE = 3, OVERDUE = 4, PAUSED = 5, STRICT = 6;
    static final int ACC_HAT = 1, ACC_BOWTIE = 2, ACC_HEADPHONES = 4;
    private static final int[] CONFETTI = {0xFFFF453A, 0xFFFFD60A, 0xFF30D158, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF9F0A};
    private static final int[] LEVELS = {0, 3, 7, 14, 30};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private int accent, surface, ink, hint, bg;

    RobotArt(Context c) {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setFakeBoldText(true);
        refreshColors(c);
    }

    void refreshColors(Context c) {
        accent = Ui.color(c, R.color.accent);
        surface = Ui.color(c, R.color.surface);
        ink = Ui.color(c, R.color.text_primary);
        hint = Ui.color(c, R.color.text_hint);
        bg = Ui.color(c, R.color.bg);
    }

    /** Streak level 0..4 for the thresholds 0, 3, 7, 14, 30. */
    static int level(int streak) {
        int l = 0;
        for (int i = 0; i < LEVELS.length; i++) if (streak >= LEVELS[i]) l = i;
        return l;
    }

    /** Head hit rectangle in the 100-unit space (for tap-on-face). */
    static boolean onFace(float x, float y) {
        return x >= -30 && x <= 30 && y >= -40 && y <= 14;
    }

    /**
     * @param size  diameter of the square the character fits in, in px
     * @param t     time in seconds (drives all motion)
     * @param react 0..1 reaction pulse after a tap on the face
     */
    void draw(Canvas cv, float cx, float cy, float size, float t, int state, int ch, int streak, int acc, float react) {
        int lv = level(streak);
        float u = size / 100f * (1f + 0.035f * lv);
        float bob = (float) Math.sin(t * 2.0) * 1.2f;
        float jump = 0f;
        float tilt = 0f;
        if (state == IDLE) tilt = (float) Math.sin(t * 0.7) * 3f;
        if (state == DONE) jump = -Math.abs((float) Math.sin(t * 6.0)) * 9f;
        if (state == PAUSED) tilt = 6f + (float) Math.sin(t * 0.8) * 1.5f;
        if (react > 0f) tilt += (float) Math.sin(react * 18.0) * 8f * react;
        cv.save();
        cv.translate(cx, cy + (bob + jump) * u);
        cv.scale(u, u);
        cv.rotate(tilt, 0f, 14f);

        drawBody(cv, t, state, ch, lv);
        drawHead(cv, t, state, ch, lv);
        drawFace(cv, t, state, ch, react);
        drawAccessories(cv, state, ch, acc, lv);
        drawExtras(cv, t, state);
        cv.restore();
    }

    private void drawBody(Canvas cv, float t, int state, int ch, int lv) {
        int bodyCol = ch == CHAR_ROBOT ? mix(accent, surface, 0.25f) : ch == CHAR_CAT ? 0xFFFF9F0A : 0xFFF2F2F7;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(bodyCol);
        r.set(-19f, 12f, 19f, 44f);
        cv.drawRoundRect(r, 11f, 11f, fill);
        line.setColor(bodyCol);
        line.setStrokeWidth(6f);
        // arms
        float ax = 0f, ay = 0f;
        float sway = (float) Math.sin(t * 2.0) * 2f;
        if (state == FOCUS) {
            ax = 10f;
            ay = 8f + (float) Math.sin(t * 14.0) * 2f; // typing
        } else if (state == BREAK) {
            ax = 14f;
            ay = -10f - (float) Math.abs(Math.sin(t * 2.0)) * 6f; // stretch up
        } else if (state == DONE) {
            ax = 16f;
            ay = -16f + (float) Math.sin(t * 12.0) * 4f;
        } else {
            ax = 14f;
            ay = 10f + sway;
        }
        cv.drawLine(-17f, 20f, -17f - ax * 0.4f, 20f + ay, line);
        cv.drawLine(17f, 20f, 17f + ax * 0.4f, 20f + (state == FOCUS ? ay : state == IDLE ? 10f - sway : ay), line);
        // belly light grows with the streak level
        if (ch == CHAR_ROBOT) {
            fill.setColor(accent);
            cv.drawCircle(0f, 28f, 3f + lv * 0.8f, fill);
        } else if (ch == CHAR_ASTRONAUT) {
            fill.setColor(0xFFFF453A);
            cv.drawCircle(-6f, 26f, 2.4f, fill);
            fill.setColor(0xFF30D158);
            cv.drawCircle(2f, 26f, 2.4f, fill);
        }
    }

    private void drawHead(Canvas cv, float t, int state, int ch, int lv) {
        fill.setStyle(Paint.Style.FILL);
        if (ch == CHAR_ROBOT) {
            line.setColor(accent);
            line.setStrokeWidth(2.4f);
            cv.drawLine(0f, -34f, 0f, -42f, line);
            boolean blink = ((int) (t * 2f)) % 2 == 0;
            fill.setColor(state == OVERDUE ? 0xFFFF453A : (blink ? accent : mix(accent, bg, 0.5f)));
            cv.drawCircle(0f, -43f, 3.4f + lv * 0.5f, fill);
            fill.setColor(surface);
            r.set(-27f, -34f, 27f, 13f);
            cv.drawRoundRect(r, 13f, 13f, fill);
            line.setColor(mix(accent, surface, 0.4f));
            line.setStrokeWidth(2.2f);
            cv.drawRoundRect(r, 13f, 13f, line);
            fill.setColor(0xFF1C1C1E);
            r.set(-21f, -27f, 21f, 5f);
            cv.drawRoundRect(r, 9f, 9f, fill);
        } else if (ch == CHAR_CAT) {
            fill.setColor(0xFFFF9F0A);
            path.reset();
            path.moveTo(-26f, -22f);
            path.lineTo(-24f, -44f);
            path.lineTo(-9f, -33f);
            path.close();
            path.moveTo(26f, -22f);
            path.lineTo(24f, -44f);
            path.lineTo(9f, -33f);
            path.close();
            cv.drawPath(path, fill);
            r.set(-28f, -36f, 28f, 14f);
            cv.drawOval(r, fill);
            fill.setColor(0xFFFFD9A0);
            r.set(-15f, -8f, 15f, 12f);
            cv.drawOval(r, fill);
        } else {
            fill.setColor(0xFFF2F2F7);
            cv.drawCircle(0f, -11f, 30f, fill);
            line.setColor(hint);
            line.setStrokeWidth(2.2f);
            cv.drawCircle(0f, -11f, 30f, line);
            fill.setColor(0xFF1C1C1E);
            r.set(-23f, -28f, 23f, 7f);
            cv.drawRoundRect(r, 16f, 16f, fill);
            // glass shine
            line.setColor(0x55FFFFFF);
            line.setStrokeWidth(2f);
            cv.drawLine(-16f, -22f, -9f, -24f, line);
        }
    }

    private void drawFace(Canvas cv, float t, int state, int ch, float react) {
        float open = 1f;
        float phase = t % 4f;
        if (phase < 0.14f) open = 0.1f; // blink
        if (state == PAUSED) open = 0.2f;
        if (state == DONE) open = 0.2f; // happy squint
        if (react > 0f) open = 0.15f;
        int eyeCol = ch == CHAR_ROBOT ? 0xFF64D2FF : 0xFF1C1C1E;
        if (ch == CHAR_ASTRONAUT) eyeCol = 0xFF64D2FF;
        float ex = 10f, ey = -12f;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(eyeCol);
        if (state == FOCUS) {
            // eyes follow the "screen": small left-right reading motion
            float look = (float) Math.sin(t * 1.6) * 2.2f;
            r.set(-ex - 4f + look, ey - 4.5f * open, -ex + 4f + look, ey + 4.5f * open);
            cv.drawOval(r, fill);
            r.set(ex - 4f + look, ey - 4.5f * open, ex + 4f + look, ey + 4.5f * open);
            cv.drawOval(r, fill);
        } else {
            r.set(-ex - 4f, ey - 4.5f * open, -ex + 4f, ey + 4.5f * open);
            cv.drawOval(r, fill);
            r.set(ex - 4f, ey - 4.5f * open, ex + 4f, ey + 4.5f * open);
            cv.drawOval(r, fill);
        }
        // brows for strict / overdue
        line.setColor(ch == CHAR_CAT ? 0xFF1C1C1E : 0xFF64D2FF);
        line.setStrokeWidth(2.4f);
        if (state == STRICT) {
            cv.drawLine(-16f, ey - 9f, -5f, ey - 5f, line);
            cv.drawLine(16f, ey - 9f, 5f, ey - 5f, line);
        } else if (state == OVERDUE) {
            cv.drawLine(-16f, ey - 5f, -5f, ey - 9f, line);
            cv.drawLine(16f, ey - 5f, 5f, ey - 9f, line);
        }
        // mouth
        float my = -1f;
        line.setStrokeWidth(2.6f);
        if (state == DONE || state == BREAK || (state == IDLE && react > 0f)) {
            r.set(-8f, my - 5f, 8f, my + 5f);
            cv.drawArc(r, 20f, 140f, false, line); // smile
        } else if (state == OVERDUE) {
            r.set(-6f, my - 1f, 6f, my + 8f);
            cv.drawArc(r, 200f, 140f, false, line); // frown
        } else if (state == STRICT) {
            cv.drawLine(-6f, my + 2f, 6f, my + 2f, line);
        } else if (state == PAUSED) {
            fill.setColor(line.getColor());
            cv.drawCircle(0f, my + 2f, 2.6f, fill);
        } else {
            r.set(-6f, my - 3f, 6f, my + 3f);
            cv.drawArc(r, 20f, 140f, false, line);
        }
        if (ch == CHAR_CAT) {
            line.setColor(0xFF1C1C1E);
            line.setStrokeWidth(1.4f);
            cv.drawLine(-14f, 0f, -26f, -2f, line);
            cv.drawLine(-14f, 3f, -26f, 5f, line);
            cv.drawLine(14f, 0f, 26f, -2f, line);
            cv.drawLine(14f, 3f, 26f, 5f, line);
        }
    }

    private void drawAccessories(Canvas cv, int state, int ch, int acc, int lv) {
        if (state == FOCUS) {
            // reading glasses
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(2f);
            cv.drawCircle(-10f, -12f, 8f, line);
            cv.drawCircle(10f, -12f, 8f, line);
            cv.drawLine(-2f, -12f, 2f, -12f, line);
        }
        if ((acc & ACC_HAT) != 0) {
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0xFFBF5AF2);
            path.reset();
            path.moveTo(-10f, -33f);
            path.lineTo(0f, -54f);
            path.lineTo(10f, -33f);
            path.close();
            cv.drawPath(path, fill);
            fill.setColor(0xFFFFD60A);
            cv.drawCircle(0f, -54f, 3f, fill);
        }
        if ((acc & ACC_BOWTIE) != 0) {
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0xFFFF453A);
            path.reset();
            path.moveTo(0f, 15f);
            path.lineTo(-9f, 10f);
            path.lineTo(-9f, 20f);
            path.close();
            path.moveTo(0f, 15f);
            path.lineTo(9f, 10f);
            path.lineTo(9f, 20f);
            path.close();
            cv.drawPath(path, fill);
            cv.drawCircle(0f, 15f, 2.4f, fill);
        }
        if ((acc & ACC_HEADPHONES) != 0) {
            line.setColor(ink);
            line.setStrokeWidth(3f);
            r.set(-31f, -42f, 31f, 10f);
            cv.drawArc(r, 180f, 180f, false, line);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(ink);
            r.set(-34f, -20f, -26f, -4f);
            cv.drawRoundRect(r, 3f, 3f, fill);
            r.set(26f, -20f, 34f, -4f);
            cv.drawRoundRect(r, 3f, 3f, fill);
        }
    }

    private void drawExtras(Canvas cv, float t, int state) {
        fill.setStyle(Paint.Style.FILL);
        if (state == BREAK) {
            // coffee cup with steam
            fill.setColor(0xFFFFFFFF);
            r.set(24f, 22f, 36f, 36f);
            cv.drawRoundRect(r, 3f, 3f, fill);
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(2f);
            r.set(32f, 25f, 40f, 33f);
            cv.drawArc(r, -90f, 180f, false, line);
            line.setColor(hint);
            line.setStrokeWidth(1.6f);
            float s = (float) Math.sin(t * 3.0) * 1.5f;
            cv.drawLine(28f + s, 18f, 28f - s, 12f, line);
            cv.drawLine(33f - s, 18f, 33f + s, 12f, line);
        } else if (state == DONE) {
            for (int i = 0; i < 12; i++) {
                float ph = (t * 1.1f + i * 0.083f) % 1f;
                float ang = i * 0.5236f;
                float x = (float) Math.cos(ang) * 46f * ph;
                float y = -32f + (float) Math.sin(ang) * 20f * ph + 58f * ph * ph;
                fill.setColor(CONFETTI[i % CONFETTI.length]);
                cv.drawCircle(x, y, 2.2f, fill);
            }
        } else if (state == OVERDUE) {
            float d = (t * 12f) % 10f;
            fill.setColor(0xFF64D2FF);
            cv.drawCircle(27f, -26f + d, 2.8f, fill);
        } else if (state == PAUSED) {
            txt.setColor(hint);
            for (int i = 0; i < 3; i++) {
                float ph = (t * 0.5f + i * 0.33f) % 1f;
                txt.setTextSize(7f + 5f * ph);
                txt.setAlpha((int) (255 * (1f - ph)));
                cv.drawText("z", 26f + ph * 8f, -30f - ph * 16f, txt);
            }
        }
    }

    private static int mix(int a, int b, float k) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg2 = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * k) << 16) | ((int) (ag + (bg2 - ag) * k) << 8) | (int) (ab + (bb - ab) * k);
    }
}
