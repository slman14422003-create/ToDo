package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * The study buddy, drawn in the "kawaii" style (after react-kawaii): soft round blobs, flat pastel colours,
 * no outlines, a gentle shadow under the head and a tiny face with blush cheeks. One shared face is used by
 * every character; each state of the timer maps to a mood of that face.
 */
final class RobotArt {
    static final int CHAR_ROBOT = 0, CHAR_CAT = 1, CHAR_OWL = 2, CHAR_BUNNY = 3, CHAR_PANDA = 4, CHAR_FOX = 5;
    static final int COUNT = 6;
    static final String[] NAMES = {"روبوت", "قطة", "بومة", "أرنب", "باندا", "ثعلب"};
    static final int CHAR_ASTRONAUT = CHAR_OWL;
    static final int IDLE = 0, FOCUS = 1, BREAK = 2, DONE = 3, OVERDUE = 4, PAUSED = 5, STRICT = 6;
    static final int ACC_HAT = 1, ACC_BOWTIE = 2, ACC_HEADPHONES = 4;
    private static final int[] CONFETTI = {0xFFFF6B6B, 0xFFFFD66B, 0xFF6BE3A0, 0xFF6BB8FF, 0xFFC79BFF, 0xFFFFB36B};
    private static final int[] LEVELS = {0, 3, 7, 14, 30};

    // face moods (react-kawaii: happy, blissful, lovestruck, sad, ...)
    private static final int M_HAPPY = 0, M_FOCUS = 1, M_BLISS = 2, M_LOVE = 3, M_SAD = 4, M_SLEEP = 5, M_STRICT = 6;

    private static final int SHELL = 0xFFF3F6FC, SHELL_DARK = 0xFFA9B4CB, SCREEN = 0xFF1B2336, CYAN = 0xFF6BE6FF;
    private static final int FUR = 0xFFFFAE4D, CREAM = 0xFFFFF1DC, PINK = 0xFFFFB3C6, NOSE = 0xFFFF7A95;
    private static final int INK = 0xFF2A1A12, TONGUE = 0xFFFF6F7F, BLUSH = 0x66FF6B8A, HEART = 0xFFFF5C7C;
    private static final int OWL = 0xFFB98558, BELLY = 0xFFFBEBD2, DISK = 0xFFFFF4E0, BEAK = 0xFFFFA726;
    private static final int BUN = 0xFFFFE6EE, BUN_IN = 0xFFFFA9C2;
    private static final int PANDA = 0xFFFFFFFF, BLACK = 0xFF3B3E49;
    private static final int FOX = 0xFFFF8A4C, FOX_DARK = 0xFF6B4332, FOX_WHITE = 0xFFFFF6EC;
    private static final int GROUND = 0x1F121212;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final Path mp = new Path();
    private int accent, ink, hint;

    // the face being drawn right now
    private int mood, eyeCol = INK, eyeHi = 0xFFFFFFFF, mouthCol = INK, tongueCol = TONGUE, heartCol = HEART, blushCol = BLUSH, browCol = INK;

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
        ink = Ui.color(c, R.color.text_primary);
        hint = Ui.color(c, R.color.text_hint);
    }

    static int level(int streak) {
        int l = 0;
        for (int i = 0; i < LEVELS.length; i++) if (streak >= LEVELS[i]) l = i;
        return l;
    }

    static int clamp(int ch) {
        return Math.max(0, Math.min(COUNT - 1, ch));
    }

    static boolean onFace(float x, float y) {
        return x >= -30 && x <= 30 && y >= -40 && y <= 14;
    }

    /** A colour a little darker, for the soft shade at the bottom of a shape. */
    private static int dk(int c, float a) {
        int rr = (int) (((c >> 16) & 255) * (1f - a));
        int gg = (int) (((c >> 8) & 255) * (1f - a));
        int bb = (int) ((c & 255) * (1f - a));
        return (c & 0xFF000000) | (rr << 16) | (gg << 8) | bb;
    }

    private void oval(Canvas cv, float l, float t, float rr, float b, int color) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        r.set(l, t, rr, b);
        cv.drawOval(r, fill);
    }

    /** A kawaii blob: flat colour with a soft darker crescent along the bottom. */
    private void blob(Canvas cv, float l, float t, float rr, float b, int color) {
        oval(cv, l, t, rr, b, dk(color, 0.14f));
        oval(cv, l + 0.5f, t, rr - 0.5f, b - 2.4f, color);
    }

    private void rrect(Canvas cv, float l, float t, float rr, float b, float rad, int color) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        r.set(l, t, rr, b);
        cv.drawRoundRect(r, rad, rad, fill);
    }

    private void dot(Canvas cv, float x, float y, float rad, int color) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        cv.drawCircle(x, y, rad, fill);
    }

    private void stroke(int color, float w) {
        line.setColor(color);
        line.setStrokeWidth(w);
    }

    private void tri(Canvas cv, float x1, float y1, float x2, float y2, float x3, float y3, int color) {
        path.reset();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        path.lineTo(x3, y3);
        path.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        cv.drawPath(path, fill);
    }

    /** A triangle with rounded corners (fill plus a round-joined stroke of the same colour). */
    private void softTri(Canvas cv, float x1, float y1, float x2, float y2, float x3, float y3, int color, float round) {
        tri(cv, x1, y1, x2, y2, x3, y3, color);
        stroke(color, round);
        cv.drawPath(path, line);
    }

    /** The shadow a head casts on the body just below it. */
    private void neckShadow(Canvas cv, float half) {
        float h = Math.min(half, 11.5f);
        oval(cv, -h, 8f, h, 18.5f, 0x2A121212);
    }

    void draw(Canvas cv, float cx, float cy, float size, float t, int state, int ch, int streak, int acc, float react) {
        ch = clamp(ch);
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
        // soft contact shadow on the ground (stays put while the character bounces)
        oval(cv, -25f, 44.5f, 25f, 51f, GROUND);
        cv.rotate(tilt, 0f, 14f);

        float open = 1f;
        if (t % 4f < 0.14f) open = 0.1f;
        mood = moodOf(state, react);
        faceReset();

        switch (ch) {
            case CHAR_ROBOT:
                drawRobot(cv, t, state, open, lv);
                break;
            case CHAR_CAT:
                drawCat(cv, t, state, open, lv);
                break;
            case CHAR_OWL:
                drawOwl(cv, t, state, open);
                break;
            case CHAR_BUNNY:
                drawBunny(cv, t, state, open);
                break;
            case CHAR_PANDA:
                drawPanda(cv, t, state, open);
                break;
            default:
                drawFox(cv, t, state, open);
                break;
        }
        drawAccessories(cv, state, ch, acc);
        drawExtras(cv, t, state);
        cv.restore();
    }

    private static int moodOf(int state, float react) {
        if (state == DONE) return M_LOVE;
        if (state == BREAK || react > 0f) return M_BLISS;
        if (state == PAUSED) return M_SLEEP;
        if (state == OVERDUE) return M_SAD;
        if (state == STRICT) return M_STRICT;
        if (state == FOCUS) return M_FOCUS;
        return M_HAPPY;
    }

    private void faceReset() {
        eyeCol = INK;
        eyeHi = 0xFFFFFFFF;
        mouthCol = INK;
        tongueCol = TONGUE;
        heartCol = HEART;
        blushCol = BLUSH;
        browCol = INK;
    }

    private float armY(float t, int state) {
        float sway = (float) Math.sin(t * 2.0) * 2f;
        if (state == FOCUS) return 8f + (float) Math.sin(t * 14.0) * 2f;
        if (state == BREAK) return -10f - (float) Math.abs(Math.sin(t * 2.0)) * 6f;
        if (state == DONE) return -16f + (float) Math.sin(t * 12.0) * 4f;
        return 10f + sway;
    }

    private float armX(int state) {
        return state == FOCUS ? 10f : state == BREAK ? 14f : state == DONE ? 16f : 14f;
    }

    /** Stubby kawaii arms with round mittens. */
    private void arms(Canvas cv, float t, int state, int armCol, int handCol) {
        float ax = armX(state), ay = armY(t, state);
        float sway = (float) Math.sin(t * 2.0) * 2f;
        float lx = -17f - ax * 0.4f, ly = 20f + ay;
        float rx = 17f + ax * 0.4f, ry = 20f + (state == FOCUS ? ay : state == IDLE ? 10f - sway : ay);
        stroke(armCol, 7f);
        cv.drawLine(-16f, 21f, lx, ly, line);
        cv.drawLine(16f, 21f, rx, ry, line);
        dot(cv, lx, ly, 4f, handCol);
        dot(cv, rx, ry, 4f, handCol);
    }

    /**
     * The shared kawaii face. ey is the eye line, s the scale (1 = react-kawaii's 66-unit face), ex the half
     * distance between the eyes, bx the cheek position and es an extra scale for the eyes.
     */
    private void face(Canvas cv, float t, float open, float ey, float s, float ex, float bx, float es, boolean withMouth) {
        float er = 4.8f * s * es;
        float look = mood == M_FOCUS ? (float) Math.sin(t * 1.6) * 1.6f : 0f;

        // cheeks
        oval(cv, -bx - 5f * s, ey + 11.5f * s - 3.4f * s, -bx + 5f * s, ey + 11.5f * s + 3.4f * s, blushCol);
        oval(cv, bx - 5f * s, ey + 11.5f * s - 3.4f * s, bx + 5f * s, ey + 11.5f * s + 3.4f * s, blushCol);

        // eyes
        for (int sg = -1; sg <= 1; sg += 2) {
            float x = sg * ex;
            switch (mood) {
                case M_BLISS:
                    stroke(eyeCol, 3.2f * s * Math.max(1f, es * 0.8f));
                    r.set(x - er * 1.2f, ey - er * 0.9f, x + er * 1.2f, ey + er * 1.4f);
                    cv.drawArc(r, 200f, 140f, false, line);
                    break;
                case M_SLEEP:
                    stroke(eyeCol, 3.0f * s * Math.max(1f, es * 0.8f));
                    r.set(x - er * 1.2f, ey - er * 1.1f, x + er * 1.2f, ey + er * 0.9f);
                    cv.drawArc(r, 20f, 140f, false, line);
                    break;
                case M_LOVE:
                    heart(cv, x, ey, er * 1.4f);
                    break;
                default:
                    float oh = Math.max(open, 0.18f);
                    oval(cv, x - er + look, ey - er * oh, x + er + look, ey + er * oh, eyeCol);
                    if (eyeHi != 0 && oh > 0.6f) dot(cv, x + look + er * 0.32f, ey - er * 0.34f, er * 0.34f, eyeHi);
                    break;
            }
        }

        // brows
        if (mood == M_STRICT || mood == M_SAD) {
            stroke(browCol, 1.5f);
            float by = ey - er * 2.3f - 0.5f;
            float o = mood == M_STRICT ? -1.3f : 1.3f;
            for (int sg = -1; sg <= 1; sg += 2) {
                float x = sg * ex;
                cv.drawLine(x + sg * er * 1.5f, by + o, x - sg * er * 1.5f, by - o, line);
            }
        }

        if (!withMouth) return;
        float my = ey + 10.5f * s;
        switch (mood) {
            case M_BLISS:
            case M_LOVE:
                dMouth(cv, my, s);
                break;
            case M_SAD:
                stroke(mouthCol, 4f * s);
                mp.reset();
                mp.moveTo(-6f * s, my + 8f * s);
                mp.cubicTo(-5f * s, my + 4f * s, -2.5f * s, my + 3f * s, 0f, my + 3f * s);
                mp.cubicTo(2.5f * s, my + 3f * s, 5f * s, my + 4f * s, 6f * s, my + 8f * s);
                cv.drawPath(mp, line);
                break;
            case M_STRICT:
                stroke(mouthCol, 4f * s);
                cv.drawLine(-4f * s, my + 6f * s, 4f * s, my + 6f * s, line);
                break;
            case M_SLEEP:
                oval(cv, -2.3f * s, my + 3f * s, 2.3f * s, my + 8.5f * s, mouthCol);
                break;
            default:
                float k = mood == M_FOCUS ? 0.75f : 1f;
                stroke(mouthCol, 4f * s);
                mp.reset();
                mp.moveTo(-7f * s * k, my + 2f * s);
                mp.cubicTo(-6f * s * k, my + 7.5f * s, -2.5f * s * k, my + 9f * s, 0f, my + 9f * s);
                mp.cubicTo(2.5f * s * k, my + 9f * s, 6f * s * k, my + 7.5f * s, 7f * s * k, my + 2f * s);
                cv.drawPath(mp, line);
                break;
        }
    }

    /** The open "D" mouth with a little tongue, as in react-kawaii's blissful face. */
    private void dMouth(Canvas cv, float my, float s) {
        float w = 14.6f * s, h = 17.3f * s;
        mp.reset();
        mp.moveTo(-w, my);
        mp.lineTo(w, my);
        mp.cubicTo(w, my + h * 0.55f, w * 0.55f, my + h, 0f, my + h);
        mp.cubicTo(-w * 0.55f, my + h, -w, my + h * 0.55f, -w, my);
        mp.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(mouthCol);
        cv.drawPath(mp, fill);
        stroke(mouthCol, 1.4f);
        cv.drawPath(mp, line);
        if (tongueCol != 0) {
            cv.save();
            cv.clipPath(mp);
            oval(cv, -w * 0.55f, my + h * 0.6f, w * 0.55f, my + h * 1.3f, tongueCol);
            cv.restore();
        }
    }

    private void heart(Canvas cv, float x, float y, float k) {
        mp.reset();
        mp.moveTo(x, y + 0.95f * k);
        mp.cubicTo(x - 1.25f * k, y + 0.05f * k, x - 1.05f * k, y - 0.95f * k, x - 0.5f * k, y - 0.95f * k);
        mp.cubicTo(x - 0.2f * k, y - 0.95f * k, x, y - 0.7f * k, x, y - 0.5f * k);
        mp.cubicTo(x, y - 0.7f * k, x + 0.2f * k, y - 0.95f * k, x + 0.5f * k, y - 0.95f * k);
        mp.cubicTo(x + 1.05f * k, y - 0.95f * k, x + 1.25f * k, y + 0.05f * k, x, y + 0.95f * k);
        mp.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(heartCol);
        cv.drawPath(mp, fill);
    }

    // ---------------------------------------------------------------- characters

    private void drawRobot(Canvas cv, float t, int state, float open, int lv) {
        // feet and body
        rrect(cv, -12f, 41f, -1.5f, 48f, 3.5f, SHELL_DARK);
        rrect(cv, 1.5f, 41f, 12f, 48f, 3.5f, SHELL_DARK);
        rrect(cv, -17f, 13f, 17f, 44f, 13f, dk(SHELL, 0.14f));
        rrect(cv, -17f, 13f, 17f, 41.6f, 13f, SHELL);
        dot(cv, 0f, 29f, 6.4f + lv * 0.5f, Ui.alpha(accent, 0x44));
        dot(cv, 0f, 29f, 3.6f + lv * 0.45f, accent);
        arms(cv, t, state, SHELL_DARK, SHELL);
        neckShadow(cv, 15f);

        // antenna
        stroke(SHELL_DARK, 2.6f);
        cv.drawLine(0f, -33f, 0f, -42f, line);
        boolean pulse = ((int) (t * 2f)) % 2 == 0;
        int bulb = state == OVERDUE ? 0xFFFF6B5E : accent;
        dot(cv, 0f, -45f, 6.6f, Ui.alpha(bulb, pulse ? 0x40 : 0x1C));
        dot(cv, 0f, -45f, 3.7f + lv * 0.4f, bulb);

        // head: rounded square with a dark screen
        rrect(cv, -32f, -21f, -26f, -5f, 3f, accent);
        rrect(cv, 26f, -21f, 32f, -5f, 3f, accent);
        rrect(cv, -29f, -35f, 29f, 12f, 19f, dk(SHELL, 0.14f));
        rrect(cv, -29f, -35f, 29f, 9.6f, 19f, SHELL);
        rrect(cv, -23f, -29f, 23f, 3.5f, 14f, SCREEN);

        int glow = state == OVERDUE ? 0xFFFF8A7E : CYAN;
        eyeCol = glow;
        eyeHi = 0;
        mouthCol = glow;
        tongueCol = 0;
        heartCol = 0xFFFF8FB0;
        blushCol = 0x55FF8AA0;
        browCol = glow;
        face(cv, t, open, -18.5f, 0.5f, 12f, 16.5f, 1.05f, true);
    }

    private void drawCat(Canvas cv, float t, int state, float open, int lv) {
        float sway = (float) Math.sin(t * 2.4) * 3f;
        // tail
        stroke(dk(FUR, 0.1f), 7.5f);
        path.reset();
        path.moveTo(-12f, 41f);
        path.quadTo(-42f, 41f + sway * 0.4f, -37f + sway, 19f);
        cv.drawPath(path, line);
        dot(cv, -37f + sway, 19f, 3.9f, CREAM);
        // feet and body
        oval(cv, -15f, 40f, -2f, 48f, CREAM);
        oval(cv, 2f, 40f, 15f, 48f, CREAM);
        blob(cv, -18f, 12f, 18f, 46f, FUR);
        oval(cv, -9f, 23f, 9f, 43f, CREAM);
        if (lv >= 2) {
            stroke(0xFFFF5A5F, 3.4f);
            r.set(-12f, 6f, 12f, 20f);
            cv.drawArc(r, 20f, 140f, false, line);
            dot(cv, 0f, 19.6f, 2.5f, 0xFFFFD04B);
        }
        arms(cv, t, state, dk(FUR, 0.1f), CREAM);
        neckShadow(cv, 17f);
        // ears
        for (int s = -1; s <= 1; s += 2) {
            softTri(cv, s * 27f, -17f, s * 25.5f, -45f, s * 7.5f, -31f, FUR, 4f);
            softTri(cv, s * 22.5f, -24f, s * 22.5f, -38f, s * 13f, -30.5f, PINK, 2f);
        }
        // head
        blob(cv, -30f, -36f, 30f, 13f, FUR);
        stroke(dk(FUR, 0.22f), 2.2f);
        cv.drawLine(0f, -33f, 0f, -27.5f, line);
        cv.drawLine(-6f, -32.5f, -5f, -28.5f, line);
        cv.drawLine(6f, -32.5f, 5f, -28.5f, line);
        oval(cv, -11.5f, -6f, 11.5f, 9f, CREAM);
        // whiskers
        stroke(0x99A8641A, 1.4f);
        cv.drawLine(-20.5f, -0.5f, -32f, -2.5f, line);
        cv.drawLine(-20.5f, 3f, -32f, 5.5f, line);
        cv.drawLine(20.5f, -0.5f, 32f, -2.5f, line);
        cv.drawLine(20.5f, 3f, 32f, 5.5f, line);
        face(cv, t, open, -9f, 0.55f, 14.3f, 16.5f, 1f, true);
        tri(cv, -2.3f, -5.4f, 2.3f, -5.4f, 0f, -3.1f, NOSE);
    }

    private void drawOwl(Canvas cv, float t, int state, float open) {
        // feet
        oval(cv, -11f, 43f, -2f, 49f, BEAK);
        oval(cv, 2f, 43f, 11f, 49f, BEAK);
        float sway = (float) Math.sin(t * 2.0) * 3f;
        float wing = state == FOCUS ? 18f + (float) Math.sin(t * 14.0) * 4f
                : state == BREAK ? -38f - (float) Math.abs(Math.sin(t * 2.0)) * 10f
                : state == DONE ? -62f + (float) Math.sin(t * 12.0) * 12f
                : 8f + sway;
        int wingCol = dk(OWL, 0.2f);
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(s * wing, s * 18f, 16f);
            oval(cv, s > 0 ? 15f : -26f, 12f, s > 0 ? 26f : -15f, 41f, wingCol);
            cv.restore();
        }
        blob(cv, -22f, 5f, 22f, 48f, OWL);
        oval(cv, -14f, 19f, 14f, 45f, BELLY);
        stroke(0x66C9A97C, 1.8f);
        for (int i = 0; i < 3; i++) {
            float y = 26f + i * 6.5f;
            r.set(-4.5f, y - 2f, 4.5f, y + 3f);
            cv.drawArc(r, 20f, 140f, false, line);
        }
        neckShadow(cv, 18f);
        for (int s = -1; s <= 1; s += 2) softTri(cv, s * 27f, -20f, s * 25f, -46f, s * 8.5f, -33f, wingCol, 4f);
        blob(cv, -30f, -37f, 30f, 12f, OWL);
        oval(cv, -22.5f, -21f, -0.5f, 3f, DISK);
        oval(cv, 0.5f, -21f, 22.5f, 3f, DISK);
        // brown "eyebrow" feathers on the forehead
        stroke(dk(OWL, 0.18f), 2f);
        cv.drawLine(-3f, -33f, -3f, -28f, line);
        cv.drawLine(3f, -33f, 3f, -28f, line);
        blushCol = 0x66FF7A8C;
        face(cv, t, open, -9f, 0.55f, 11.5f, 17f, 1.45f, false);
        tri(cv, -3.4f, -6f, 3.4f, -6f, 0f, 0.5f, BEAK);
        stroke(BEAK, 1.6f);
        cv.drawPath(path, line);
    }

    private void drawBunny(Canvas cv, float t, int state, float open) {
        float sway = (float) Math.sin(t * 2.0) * 3f;
        float droop = state == OVERDUE ? 28f : state == PAUSED ? 20f : state == DONE ? 4f + (float) Math.sin(t * 10.0) * 7f
                : state == FOCUS ? 3f : 7f + sway;
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(s * droop, s * 14f, -29f);
            blob(cv, s * 16f - 6.8f, -56f, s * 16f + 6.8f, -24f, BUN);
            oval(cv, s * 16f - 3.7f, -51f, s * 16f + 3.7f, -29f, BUN_IN);
            cv.restore();
        }
        oval(cv, -15f, 41f, -2f, 48.5f, BUN);
        oval(cv, 2f, 41f, 15f, 48.5f, BUN);
        oval(cv, -15f, 45f, -2f, 48.5f, dk(BUN, 0.12f));
        oval(cv, 2f, 45f, 15f, 48.5f, dk(BUN, 0.12f));
        blob(cv, -17f, 13f, 17f, 46f, BUN);
        oval(cv, -8.5f, 25f, 8.5f, 42f, 0xFFFFD3E0);
        arms(cv, t, state, dk(BUN, 0.1f), BUN);
        neckShadow(cv, 17f);
        blob(cv, -29f, -35f, 29f, 13f, BUN);
        face(cv, t, open, -9f, 0.55f, 14.3f, 16.5f, 1f, true);
        oval(cv, -2.1f, -5.6f, 2.1f, -3.3f, NOSE);
    }

    private void drawPanda(Canvas cv, float t, int state, float open) {
        dot(cv, -21.5f, -29.5f, 9f, BLACK);
        dot(cv, 21.5f, -29.5f, 9f, BLACK);
        oval(cv, -15f, 40f, -2.5f, 48.5f, BLACK);
        oval(cv, 2.5f, 40f, 15f, 48.5f, BLACK);
        blob(cv, -18f, 12f, 18f, 46f, PANDA);
        oval(cv, -10f, 24f, 10f, 43f, 0xFFF3F4F8);
        arms(cv, t, state, BLACK, BLACK);
        neckShadow(cv, 17f);
        blob(cv, -30f, -36f, 30f, 13f, PANDA);
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(-s * 20f, s * 14.5f, -9f);
            oval(cv, s * 14.5f - 6.3f, -17.5f, s * 14.5f + 6.3f, -0.5f, BLACK);
            cv.restore();
        }
        eyeCol = 0xFFFFFFFF;
        eyeHi = 0;
        browCol = 0xFFFFFFFF;
        heartCol = 0xFFFF8FB0;
        face(cv, t, open, -9f, 0.55f, 14.5f, 20f, 1f, true);
        oval(cv, -2.8f, -6.2f, 2.8f, -3.4f, BLACK);
    }

    private void drawFox(Canvas cv, float t, int state, float open) {
        float sway = (float) Math.sin(t * 2.4) * 4f;
        cv.save();
        cv.rotate(-28f + sway, -14f, 42f);
        blob(cv, -50f, 31f, -11f, 52f, FOX);
        oval(cv, -50f, 31f, -38f, 52f, FOX_WHITE);
        oval(cv, -50f, 47f, -38f, 52f, dk(FOX_WHITE, 0.08f));
        cv.restore();
        oval(cv, -14f, 41f, -2f, 48.5f, FOX_DARK);
        oval(cv, 2f, 41f, 14f, 48.5f, FOX_DARK);
        blob(cv, -17f, 13f, 17f, 46f, FOX);
        oval(cv, -9f, 23f, 9f, 44f, FOX_WHITE);
        arms(cv, t, state, dk(FOX, 0.1f), FOX_DARK);
        neckShadow(cv, 17f);
        for (int s = -1; s <= 1; s += 2) {
            softTri(cv, s * 27.5f, -17f, s * 26f, -50f, s * 7.5f, -31f, FOX, 4f);
            softTri(cv, s * 25.5f, -35f, s * 26f, -50f, s * 15.5f, -39f, FOX_DARK, 3f);
            softTri(cv, s * 22.5f, -24f, s * 22.5f, -39f, s * 13f, -30f, FOX_WHITE, 2f);
        }
        blob(cv, -30f, -35f, 30f, 13f, FOX);
        oval(cv, -22.5f, -4f, 0f, 12.5f, FOX_WHITE);
        oval(cv, 0f, -4f, 22.5f, 12.5f, FOX_WHITE);
        face(cv, t, open, -9f, 0.55f, 14.3f, 16.5f, 1f, true);
        oval(cv, -2.6f, -5.7f, 2.6f, -3.3f, INK);
    }

    private void drawAccessories(Canvas cv, int state, int ch, int acc) {
        if (state == FOCUS && ch == CHAR_CAT) {
            stroke(0xFFFFFFFF, 1.8f);
            cv.drawCircle(-14.3f, -9f, 7.4f, line);
            cv.drawCircle(14.3f, -9f, 7.4f, line);
            cv.drawLine(-6.9f, -9f, 6.9f, -9f, line);
        }
        float top = ch == CHAR_ROBOT ? -35f : -36f;
        if ((acc & ACC_HAT) != 0) {
            softTri(cv, -10f, top + 2f, 0f, top - 20f, 10f, top + 2f, 0xFFC79BFF, 3f);
            dot(cv, 0f, top - 20f, 3.2f, 0xFFFFD66B);
        }
        if ((acc & ACC_BOWTIE) != 0) {
            softTri(cv, 0f, 15.5f, -9f, 10.5f, -9f, 20.5f, 0xFFFF6B6B, 1.6f);
            softTri(cv, 0f, 15.5f, 9f, 10.5f, 9f, 20.5f, 0xFFFF6B6B, 1.6f);
            dot(cv, 0f, 15.5f, 2.6f, 0xFFE24A4A);
        }
        if ((acc & ACC_HEADPHONES) != 0) {
            stroke(ink, 3.2f);
            r.set(-31f, -42f, 31f, 10f);
            cv.drawArc(r, 180f, 180f, false, line);
            rrect(cv, -35.5f, -21f, -26f, -3f, 5f, ink);
            rrect(cv, 26f, -21f, 35.5f, -3f, 5f, ink);
        }
    }

    private void drawExtras(Canvas cv, float t, int state) {
        fill.setStyle(Paint.Style.FILL);
        if (state == BREAK) {
            rrect(cv, 24f, 22f, 36f, 36f, 3.5f, 0xFFFFFFFF);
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
            dot(cv, 28f, -26f + d, 2.8f, 0xFF6BC8FF);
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
