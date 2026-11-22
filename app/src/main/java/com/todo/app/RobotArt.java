package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Draws the study buddy (soft robot, kitten or owl) with Canvas primitives only. Shared by RobotView and StandByView.
 * Everything is cached: no allocations while drawing. The drawing space is 100 x 100 units centered on (0, 0).
 * Characters use soft gradients, glossy eye highlights, rounded shapes and gentle motion.
 */
final class RobotArt {
    static final int CHAR_ROBOT = 0, CHAR_CAT = 1, CHAR_OWL = 2;
    /** Old name kept so older code still compiles; slot 2 is now the owl. */
    static final int CHAR_ASTRONAUT = CHAR_OWL;
    static final int IDLE = 0, FOCUS = 1, BREAK = 2, DONE = 3, OVERDUE = 4, PAUSED = 5, STRICT = 6;
    static final int ACC_HAT = 1, ACC_BOWTIE = 2, ACC_HEADPHONES = 4;
    private static final int[] CONFETTI = {0xFFFF6B6B, 0xFFFFD66B, 0xFF6BE3A0, 0xFF6BB8FF, 0xFFC79BFF, 0xFFFFB36B};
    private static final int[] LEVELS = {0, 3, 7, 14, 30};

    // robot palette
    private static final int SHELL_HI = 0xFFFDFDFF, SHELL_LO = 0xFFC8D0E0, SHELL_DARK = 0xFF9AA6BC;
    private static final int VISOR_HI = 0xFF263248, VISOR_LO = 0xFF0B1019, CYAN = 0xFF6BE6FF;
    // cat palette
    private static final int FUR_HI = 0xFFFFC553, FUR_LO = 0xFFFF9A1F, FUR_DARK = 0xFFE27A00, CREAM = 0xFFFFF3E0, PINK = 0xFFFFB3C0;
    private static final int INK = 0xFF2A1A12;
    // owl palette
    private static final int OWL_HI = 0xFFB5845F, OWL_LO = 0xFF7B523A, OWL_DARK = 0xFF5E3C29, BELLY = 0xFFF6E7CF,
            DISK = 0xFFFFF4E0, DISK_RING = 0xFFD8B98F, IRIS = 0xFFFFC24D, BEAK = 0xFFFF9F1C;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final Shader robotHead, robotBody, visor, catHead, catBody, owlHead, owlBody;
    private int accent, surface, ink, hint, bg;

    RobotArt(Context c) {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setFakeBoldText(true);
        robotHead = new LinearGradient(0f, -36f, 0f, 12f, SHELL_HI, SHELL_LO, Shader.TileMode.CLAMP);
        robotBody = new LinearGradient(0f, 12f, 0f, 44f, SHELL_HI, SHELL_LO, Shader.TileMode.CLAMP);
        visor = new LinearGradient(0f, -27f, 0f, 3f, VISOR_HI, VISOR_LO, Shader.TileMode.CLAMP);
        catHead = new LinearGradient(0f, -36f, 0f, 14f, FUR_HI, FUR_LO, Shader.TileMode.CLAMP);
        catBody = new LinearGradient(0f, 12f, 0f, 46f, FUR_HI, FUR_LO, Shader.TileMode.CLAMP);
        owlHead = new LinearGradient(0f, -34f, 0f, 14f, OWL_HI, OWL_LO, Shader.TileMode.CLAMP);
        owlBody = new LinearGradient(0f, 10f, 0f, 46f, OWL_HI, OWL_LO, Shader.TileMode.CLAMP);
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

    // ------------------------------------------------------------------ small helpers

    private void oval(Canvas cv, float l, float t, float rr, float b, int color) {
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        r.set(l, t, rr, b);
        cv.drawOval(r, fill);
    }

    private void ovalS(Canvas cv, float l, float t, float rr, float b, Shader s) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFFFFFFF);
        fill.setShader(s);
        r.set(l, t, rr, b);
        cv.drawOval(r, fill);
        fill.setShader(null);
    }

    private void rrect(Canvas cv, float l, float t, float rr, float b, float rad, int color) {
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        r.set(l, t, rr, b);
        cv.drawRoundRect(r, rad, rad, fill);
    }

    private void rrectS(Canvas cv, float l, float t, float rr, float b, float rad, Shader s) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFFFFFFF);
        fill.setShader(s);
        r.set(l, t, rr, b);
        cv.drawRoundRect(r, rad, rad, fill);
        fill.setShader(null);
    }

    private void dot(Canvas cv, float x, float y, float rad, int color) {
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        cv.drawCircle(x, y, rad, fill);
    }

    private void stroke(int color, float w) {
        line.setShader(null);
        line.setColor(color);
        line.setStrokeWidth(w);
    }

    /** Draws the character. size = diameter of the square it fits in (px), t = seconds, react = 0..1 tap pulse. */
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

        float open = 1f;
        if (t % 4f < 0.14f) open = 0.1f; // blink
        if (state == PAUSED || state == DONE || react > 0f) open = 0.15f;

        if (ch == CHAR_ROBOT) drawRobot(cv, t, state, open, lv);
        else if (ch == CHAR_CAT) drawCat(cv, t, state, open, lv, react);
        else drawOwl(cv, t, state, open);
        drawAccessories(cv, state, ch, acc);
        drawExtras(cv, t, state);
        cv.restore();
    }

    /** Arm swing by state: {reach, drop}. Left arm uses -reach. */
    private float armX(int state) {
        return state == FOCUS ? 10f : state == BREAK ? 14f : state == DONE ? 16f : 14f;
    }

    private float armY(float t, int state) {
        float sway = (float) Math.sin(t * 2.0) * 2f;
        if (state == FOCUS) return 8f + (float) Math.sin(t * 14.0) * 2f;
        if (state == BREAK) return -10f - (float) Math.abs(Math.sin(t * 2.0)) * 6f;
        if (state == DONE) return -16f + (float) Math.sin(t * 12.0) * 4f;
        return 10f + sway;
    }

    private void arms(Canvas cv, float t, int state, int armCol, int handCol) {
        float ax = armX(state), ay = armY(t, state);
        float sway = (float) Math.sin(t * 2.0) * 2f;
        float lx = -17f - ax * 0.4f, ly = 20f + ay;
        float rx = 17f + ax * 0.4f, ry = 20f + (state == FOCUS ? ay : state == IDLE ? 10f - sway : ay);
        stroke(armCol, 6.4f);
        cv.drawLine(-16f, 21f, lx, ly, line);
        cv.drawLine(16f, 21f, rx, ry, line);
        dot(cv, lx, ly, 3.6f, handCol);
        dot(cv, rx, ry, 3.6f, handCol);
    }

    // ------------------------------------------------------------------ ROBOT (soft shell + glowing visor)

    private void drawRobot(Canvas cv, float t, int state, float open, int lv) {
        // feet
        rrect(cv, -12f, 41f, -2f, 47f, 3f, SHELL_DARK);
        rrect(cv, 2f, 41f, 12f, 47f, 3f, SHELL_DARK);
        // body
        rrectS(cv, -17f, 12f, 17f, 44f, 13f, robotBody);
        // chest panel with a glowing heart-dot that grows with the streak
        rrect(cv, -9f, 21f, 9f, 35f, 6f, VISOR_LO);
        dot(cv, 0f, 28f, 5.5f + lv * 0.5f, Ui.alpha(accent, 0x44));
        dot(cv, 0f, 28f, 2.8f + lv * 0.45f, accent);
        dot(cv, -0.9f, 27f, 0.9f, 0xCCFFFFFF);
        arms(cv, t, state, SHELL_DARK, 0xFFE3E8F2);

        // antenna with glowing bulb
        stroke(SHELL_DARK, 2.4f);
        cv.drawLine(0f, -34f, 0f, -43f, line);
        boolean pulse = ((int) (t * 2f)) % 2 == 0;
        int bulb = state == OVERDUE ? 0xFFFF6B5E : accent;
        dot(cv, 0f, -45f, 6.4f, Ui.alpha(bulb, pulse ? 0x40 : 0x1C));
        dot(cv, 0f, -45f, 3.4f + lv * 0.4f, bulb);
        dot(cv, -1f, -46.2f, 1f, 0xCCFFFFFF);
        // ear pods
        rrect(cv, -31f, -20f, -25f, -6f, 3f, accent);
        rrect(cv, 25f, -20f, 31f, -6f, 3f, accent);
        // head
        rrectS(cv, -27f, -35f, 27f, 12f, 18f, robotHead);
        stroke(0x33000000, 1.2f);
        r.set(-27f, -35f, 27f, 12f);
        cv.drawRoundRect(r, 18f, 18f, line);
        // top gloss
        rrect(cv, -17f, -32f, -3f, -29.5f, 1.3f, 0x88FFFFFF);
        // cheeks
        dot(cv, -19f, 8f, 2.6f, 0x55FF6B8A);
        dot(cv, 19f, 8f, 2.6f, 0x55FF6B8A);
        // visor
        rrectS(cv, -21f, -27f, 21f, 3f, 12f, visor);
        // eyes
        int eye = state == OVERDUE ? 0xFFFF7A6E : CYAN;
        float ex = 9f, ey = -13f;
        float look = state == FOCUS ? (float) Math.sin(t * 1.6) * 2.2f : 0f;
        if (open > 0.3f) {
            dot(cv, -ex + look, ey, 7f, Ui.alpha(eye, 0x2A));
            dot(cv, ex + look, ey, 7f, Ui.alpha(eye, 0x2A));
            oval(cv, -ex - 4.2f + look, ey - 5.2f * open, -ex + 4.2f + look, ey + 5.2f * open, eye);
            oval(cv, ex - 4.2f + look, ey - 5.2f * open, ex + 4.2f + look, ey + 5.2f * open, eye);
            dot(cv, -ex + 1.3f + look, ey - 1.8f, 1.3f, 0xDDFFFFFF);
            dot(cv, ex + 1.3f + look, ey - 1.8f, 1.3f, 0xDDFFFFFF);
        } else {
            stroke(eye, 2.6f);
            if (state == DONE) {
                r.set(-ex - 4f, ey - 3f, -ex + 4f, ey + 4f);
                cv.drawArc(r, 200f, 140f, false, line);
                r.set(ex - 4f, ey - 3f, ex + 4f, ey + 4f);
                cv.drawArc(r, 200f, 140f, false, line);
            } else {
                cv.drawLine(-ex - 4f, ey, -ex + 4f, ey, line);
                cv.drawLine(ex - 4f, ey, ex + 4f, ey, line);
            }
        }
        // brows + mouth, drawn in the visor light
        stroke(eye, 2.2f);
        if (state == STRICT) {
            cv.drawLine(-14f, ey - 9f, -5f, ey - 6f, line);
            cv.drawLine(14f, ey - 9f, 5f, ey - 6f, line);
        } else if (state == OVERDUE) {
            cv.drawLine(-14f, ey - 6f, -5f, ey - 9f, line);
            cv.drawLine(14f, ey - 6f, 5f, ey - 9f, line);
        }
        mouth(cv, state, 0f, -4f, eye, false);
    }

    // ------------------------------------------------------------------ CAT (fluffy kitten)

    private void drawCat(Canvas cv, float t, int state, float open, int lv, float react) {
        float sway = (float) Math.sin(t * 2.4) * 3f;
        // tail (behind the body, left side so the right hand stays free for the cup)
        stroke(FUR_LO, 6.4f);
        path.reset();
        path.moveTo(-12f, 41f);
        path.quadTo(-40f, 40f + sway * 0.4f, -36f + sway, 20f);
        cv.drawPath(path, line);
        dot(cv, -36f + sway, 20f, 3.4f, CREAM);
        // feet + body
        oval(cv, -14f, 40f, -2f, 47f, CREAM);
        oval(cv, 2f, 40f, 14f, 47f, CREAM);
        ovalS(cv, -18f, 12f, 18f, 46f, catBody);
        oval(cv, -10f, 20f, 10f, 43f, CREAM);
        if (lv >= 2) {
            // collar with a little gold bell
            stroke(0xFFFF5A5F, 3.2f);
            r.set(-12f, 6f, 12f, 20f);
            cv.drawArc(r, 20f, 140f, false, line);
            dot(cv, 0f, 19.6f, 2.4f, 0xFFFFD04B);
        }
        arms(cv, t, state, FUR_LO, CREAM);

        // ears
        for (int s = -1; s <= 1; s += 2) {
            path.reset();
            path.moveTo(s * 27f, -17f);
            path.quadTo(s * 29f, -37f, s * 24f, -45f);
            path.quadTo(s * 16f, -41f, s * 8f, -33f);
            path.close();
            fill.setShader(null);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(FUR_LO);
            cv.drawPath(path, fill);
            path.reset();
            path.moveTo(s * 23f, -23f);
            path.quadTo(s * 24f, -34f, s * 22f, -39f);
            path.quadTo(s * 17f, -36f, s * 13f, -31f);
            path.close();
            fill.setColor(PINK);
            cv.drawPath(path, fill);
        }
        // head
        ovalS(cv, -29f, -36f, 29f, 14f, catHead);
        // forehead stripes
        stroke(FUR_DARK, 2.2f);
        cv.drawLine(0f, -35f, 0f, -28f, line);
        cv.drawLine(-6f, -34.5f, -5f, -29.5f, line);
        cv.drawLine(6f, -34.5f, 5f, -29.5f, line);
        // cheeks + muzzle
        dot(cv, -20f, 2f, 4.4f, 0x66FF7A8C);
        dot(cv, 20f, 2f, 4.4f, 0x66FF7A8C);
        oval(cv, -13f, -5f, 0.5f, 10f, CREAM);
        oval(cv, -0.5f, -5f, 13f, 10f, CREAM);

        // eyes
        float ex = 10.5f, ey = -13f;
        float look = state == FOCUS ? (float) Math.sin(t * 1.6) * 2f : 0f;
        if (open > 0.3f) {
            oval(cv, -ex - 4.6f + look, ey - 5.6f * open, -ex + 4.6f + look, ey + 5.6f * open, INK);
            oval(cv, ex - 4.6f + look, ey - 5.6f * open, ex + 4.6f + look, ey + 5.6f * open, INK);
            dot(cv, -ex + 1.4f + look, ey - 2.1f, 1.6f, 0xFFFFFFFF);
            dot(cv, ex + 1.4f + look, ey - 2.1f, 1.6f, 0xFFFFFFFF);
            dot(cv, -ex - 1.6f + look, ey + 2f, 0.8f, 0x99FFFFFF);
            dot(cv, ex - 1.6f + look, ey + 2f, 0.8f, 0x99FFFFFF);
        } else {
            stroke(INK, 2.4f);
            if (state == DONE) {
                r.set(-ex - 4.5f, ey - 3f, -ex + 4.5f, ey + 4f);
                cv.drawArc(r, 200f, 140f, false, line);
                r.set(ex - 4.5f, ey - 3f, ex + 4.5f, ey + 4f);
                cv.drawArc(r, 200f, 140f, false, line);
            } else {
                r.set(-ex - 4.5f, ey - 3f, -ex + 4.5f, ey + 3f);
                cv.drawArc(r, 20f, 140f, false, line);
                r.set(ex - 4.5f, ey - 3f, ex + 4.5f, ey + 3f);
                cv.drawArc(r, 20f, 140f, false, line);
            }
        }
        stroke(INK, 2.4f);
        if (state == STRICT) {
            cv.drawLine(-16f, ey - 9f, -6f, ey - 6f, line);
            cv.drawLine(16f, ey - 9f, 6f, ey - 6f, line);
        } else if (state == OVERDUE) {
            cv.drawLine(-16f, ey - 6f, -6f, ey - 9f, line);
            cv.drawLine(16f, ey - 6f, 6f, ey - 9f, line);
        }
        // nose
        path.reset();
        path.moveTo(-3.2f, -4.6f);
        path.quadTo(0f, -5.6f, 3.2f, -4.6f);
        path.quadTo(2.4f, -1.6f, 0f, -0.6f);
        path.quadTo(-2.4f, -1.6f, -3.2f, -4.6f);
        path.close();
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFFF6B8A);
        cv.drawPath(path, fill);
        mouth(cv, state, 0f, 1f, INK, true);
        // whiskers
        stroke(0x998A4B00, 1.3f);
        cv.drawLine(-15f, 1f, -30f, -1.5f, line);
        cv.drawLine(-15f, 4f, -30f, 5.5f, line);
        cv.drawLine(15f, 1f, 30f, -1.5f, line);
        cv.drawLine(15f, 4f, 30f, 5.5f, line);
    }

    // ------------------------------------------------------------------ OWL (wise study owl)

    private void drawOwl(Canvas cv, float t, int state, float open) {
        // feet
        rrect(cv, -10f, 44f, -2.5f, 48f, 2f, BEAK);
        rrect(cv, 2.5f, 44f, 10f, 48f, 2f, BEAK);
        // wings behind the body so they look like part of it
        float sway = (float) Math.sin(t * 2.0) * 3f;
        float wing = state == FOCUS ? 18f + (float) Math.sin(t * 14.0) * 4f
                : state == BREAK ? -38f - (float) Math.abs(Math.sin(t * 2.0)) * 10f
                : state == DONE ? -62f + (float) Math.sin(t * 12.0) * 12f
                : 8f + sway;
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(s * wing, s * 18f, 16f);
            ovalS(cv, s > 0 ? 15f : -25f, 12f, s > 0 ? 25f : -15f, 40f, owlBody);
            cv.restore();
        }
        // body + belly with feather scallops
        ovalS(cv, -20f, 8f, 20f, 47f, owlBody);
        oval(cv, -12.5f, 16f, 12.5f, 44f, BELLY);
        stroke(0x66C9A97C, 1.6f);
        for (int row = 0; row < 3; row++) {
            for (int c2 = -1; c2 <= 1; c2++) {
                float x = c2 * 6.5f + (row % 2 == 0 ? 0f : 3.2f);
                float y = 24f + row * 6.5f;
                r.set(x - 3f, y - 2f, x + 3f, y + 3f);
                cv.drawArc(r, 20f, 140f, false, line);
            }
        }
        // ear tufts
        for (int s = -1; s <= 1; s += 2) {
            path.reset();
            path.moveTo(s * 28f, -22f);
            path.quadTo(s * 28f, -38f, s * 22f, -45f);
            path.quadTo(s * 15f, -40f, s * 9f, -33f);
            path.close();
            fill.setShader(null);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(OWL_DARK);
            cv.drawPath(path, fill);
        }
        // head
        ovalS(cv, -29f, -36f, 29f, 14f, owlHead);
        // facial disks
        float ex = 12f, ey = -13f;
        dot(cv, -ex, ey, 13.5f, DISK);
        dot(cv, ex, ey, 13.5f, DISK);
        stroke(DISK_RING, 1.6f);
        cv.drawCircle(-ex, ey, 13.5f, line);
        cv.drawCircle(ex, ey, 13.5f, line);
        float look = state == FOCUS ? (float) Math.sin(t * 1.6) * 2f : 0f;
        if (open > 0.3f) {
            dot(cv, -ex + look * 0.5f, ey, 8f, IRIS);
            dot(cv, ex + look * 0.5f, ey, 8f, IRIS);
            oval(cv, -ex - 4.4f + look, ey - 4.8f * open, -ex + 4.4f + look, ey + 4.8f * open, INK);
            oval(cv, ex - 4.4f + look, ey - 4.8f * open, ex + 4.4f + look, ey + 4.8f * open, INK);
            dot(cv, -ex + 1.5f + look, ey - 1.8f, 1.5f, 0xFFFFFFFF);
            dot(cv, ex + 1.5f + look, ey - 1.8f, 1.5f, 0xFFFFFFFF);
        } else {
            stroke(INK, 2.6f);
            if (state == DONE) {
                r.set(-ex - 5f, ey - 3f, -ex + 5f, ey + 4f);
                cv.drawArc(r, 200f, 140f, false, line);
                r.set(ex - 5f, ey - 3f, ex + 5f, ey + 4f);
                cv.drawArc(r, 200f, 140f, false, line);
            } else {
                r.set(-ex - 5f, ey - 3f, -ex + 5f, ey + 3f);
                cv.drawArc(r, 20f, 140f, false, line);
                r.set(ex - 5f, ey - 3f, ex + 5f, ey + 3f);
                cv.drawArc(r, 20f, 140f, false, line);
            }
        }
        // brows for strict / overdue
        stroke(OWL_DARK, 3f);
        if (state == STRICT) {
            cv.drawLine(-22f, ey - 12f, -6f, ey - 7f, line);
            cv.drawLine(22f, ey - 12f, 6f, ey - 7f, line);
        } else if (state == OVERDUE) {
            cv.drawLine(-22f, ey - 7f, -6f, ey - 12f, line);
            cv.drawLine(22f, ey - 7f, 6f, ey - 12f, line);
        }
        // beak
        path.reset();
        path.moveTo(-3.8f, -8f);
        path.quadTo(0f, -10f, 3.8f, -8f);
        path.quadTo(2.6f, -2.5f, 0f, 1.5f);
        path.quadTo(-2.6f, -2.5f, -3.8f, -8f);
        path.close();
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(BEAK);
        cv.drawPath(path, fill);
        dot(cv, -0.8f, -6.2f, 0.9f, 0x88FFFFFF);
    }

    // ------------------------------------------------------------------ shared pieces

    /** Smile / frown / flat / "o" depending on the state. big = wide cat "w" mouth when calm. */
    private void mouth(Canvas cv, int state, float x, float y, int color, boolean cat) {
        stroke(color, cat ? 2f : 2.4f);
        if (state == DONE || state == BREAK) {
            if (cat) {
                fill.setShader(null);
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(0xFF8A3A3A);
                r.set(-4.5f, y - 1f, 4.5f, y + 8f);
                cv.drawArc(r, 0f, 180f, true, fill);
                fill.setColor(0xFFFF8FA0);
                r.set(-2.4f, y + 4.2f, 2.4f, y + 8f);
                cv.drawArc(r, 0f, 180f, true, fill);
            } else {
                r.set(x - 7f, y - 3f, x + 7f, y + 5f);
                cv.drawArc(r, 20f, 140f, false, line);
            }
        } else if (state == OVERDUE) {
            r.set(x - 4f, y + 3f, x + 4f, y + 9f);
            cv.drawArc(r, 200f, 140f, false, line);
        } else if (state == STRICT) {
            cv.drawLine(x - 4f, y + 4f, x + 4f, y + 4f, line);
        } else if (state == PAUSED) {
            dot(cv, x, y + 4f, 2.2f, color);
        } else if (cat) {
            r.set(-5.2f, y - 1f, 0f, y + 5f);
            cv.drawArc(r, 0f, 180f, false, line);
            r.set(0f, y - 1f, 5.2f, y + 5f);
            cv.drawArc(r, 0f, 180f, false, line);
        } else {
            r.set(x - 5f, y - 2f, x + 5f, y + 4f);
            cv.drawArc(r, 20f, 140f, false, line);
        }
    }

    private void drawAccessories(Canvas cv, int state, int ch, int acc) {
        if (state == FOCUS && ch == CHAR_CAT) {
            // reading glasses
            stroke(0xFFFFFFFF, 1.8f);
            cv.drawCircle(-10.5f, -13f, 8f, line);
            cv.drawCircle(10.5f, -13f, 8f, line);
            cv.drawLine(-2.5f, -13f, 2.5f, -13f, line);
        }
        float top = ch == CHAR_CAT || ch == CHAR_OWL ? -36f : -35f;
        if ((acc & ACC_HAT) != 0) {
            path.reset();
            path.moveTo(-10f, top + 2f);
            path.lineTo(0f, top - 20f);
            path.lineTo(10f, top + 2f);
            path.close();
            fill.setShader(null);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0xFFC79BFF);
            cv.drawPath(path, fill);
            dot(cv, 0f, top - 20f, 3f, 0xFFFFD66B);
        }
        if ((acc & ACC_BOWTIE) != 0) {
            path.reset();
            path.moveTo(0f, 15f);
            path.lineTo(-9f, 10f);
            path.lineTo(-9f, 20f);
            path.close();
            path.moveTo(0f, 15f);
            path.lineTo(9f, 10f);
            path.lineTo(9f, 20f);
            path.close();
            fill.setShader(null);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0xFFFF6B6B);
            cv.drawPath(path, fill);
            dot(cv, 0f, 15f, 2.4f, 0xFFFF6B6B);
        }
        if ((acc & ACC_HEADPHONES) != 0) {
            stroke(ink, 3f);
            r.set(-31f, -42f, 31f, 10f);
            cv.drawArc(r, 180f, 180f, false, line);
            rrect(cv, -35f, -20f, -26f, -4f, 4f, ink);
            rrect(cv, 26f, -20f, 35f, -4f, 4f, ink);
        }
    }

    private void drawExtras(Canvas cv, float t, int state) {
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        if (state == BREAK) {
            // coffee cup with steam
            rrect(cv, 24f, 22f, 36f, 36f, 3f, 0xFFFFFFFF);
            stroke(0xFFFFFFFF, 2f);
            r.set(32f, 25f, 40f, 33f);
            cv.drawArc(r, -90f, 180f, false, line);
            stroke(hint, 1.6f);
            float s = (float) Math.sin(t * 3.0) * 1.5f;
            cv.drawLine(28f + s, 18f, 28f - s, 12f, line);
            cv.drawLine(33f - s, 18f, 33f + s, 12f, line);
        } else if (state == DONE) {
            for (int i = 0; i < 12; i++) {
                float ph = (t * 1.1f + i * 0.083f) % 1f;
                float ang = i * 0.5236f;
                float x = (float) Math.cos(ang) * 46f * ph;
                float y = -32f + (float) Math.sin(ang) * 20f * ph + 58f * ph * ph;
                dot(cv, x, y, 2.2f, CONFETTI[i % CONFETTI.length]);
            }
        } else if (state == OVERDUE) {
            float d = (t * 12f) % 10f;
            dot(cv, 27f, -26f + d, 2.8f, 0xFF6BC8FF);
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
}
