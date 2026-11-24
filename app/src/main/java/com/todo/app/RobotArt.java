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
        int panel = 0x22000000;
        // feet with soles
        rrect(cv, -13f, 41f, -1.5f, 48.5f, 3.5f, SHELL_DARK);
        rrect(cv, 1.5f, 41f, 13f, 48.5f, 3.5f, SHELL_DARK);
        rrect(cv, -13f, 45.5f, -1.5f, 48.5f, 2f, dk(SHELL_DARK, 0.25f));
        rrect(cv, 1.5f, 45.5f, 13f, 48.5f, 2f, dk(SHELL_DARK, 0.25f));
        // body
        rrect(cv, -17f, 13f, 17f, 44f, 13f, dk(SHELL, 0.14f));
        rrect(cv, -17f, 13f, 17f, 41.6f, 13f, SHELL);
        // belly panel, seams and bolts
        rrect(cv, -11f, 20f, 11f, 38f, 7f, panel);
        stroke(0x26000000, 1.1f);
        cv.drawLine(-17f, 40f, 17f, 40f, line);
        dot(cv, -13f, 18f, 1.1f, SHELL_DARK);
        dot(cv, 13f, 18f, 1.1f, SHELL_DARK);
        // core light
        dot(cv, 0f, 29f, 6.8f + lv * 0.5f, Ui.alpha(accent, 0x44));
        dot(cv, 0f, 29f, 4.4f + lv * 0.45f, accent);
        dot(cv, 0f, 29f, 2f + lv * 0.2f, 0xCCFFFFFF);
        // small status leds
        boolean blink = ((int) (t * 3f)) % 2 == 0;
        dot(cv, -7f, 35f, 1.2f, blink ? CYAN : dk(CYAN, 0.55f));
        dot(cv, 0f, 35f, 1.2f, dk(CYAN, 0.55f));
        dot(cv, 7f, 35f, 1.2f, blink ? dk(CYAN, 0.55f) : CYAN);
        // arms with shoulder joints
        arms(cv, t, state, SHELL_DARK, SHELL);
        dot(cv, -16f, 21f, 3.3f, SHELL_DARK);
        dot(cv, 16f, 21f, 3.3f, SHELL_DARK);
        dot(cv, -16f, 21f, 1.3f, dk(SHELL_DARK, 0.3f));
        dot(cv, 16f, 21f, 1.3f, dk(SHELL_DARK, 0.3f));
        neckShadow(cv, 15f);
        // neck ring
        rrect(cv, -7f, 9f, 7f, 14f, 2.5f, SHELL_DARK);
        rrect(cv, -7f, 9f, 7f, 10.6f, 1f, 0x33FFFFFF);

        // antenna with a ball joint
        stroke(SHELL_DARK, 2.6f);
        cv.drawLine(0f, -33f, 0f, -42f, line);
        dot(cv, 0f, -34f, 2.6f, SHELL_DARK);
        boolean pulse = ((int) (t * 2f)) % 2 == 0;
        int bulb = state == OVERDUE ? 0xFFFF6B5E : accent;
        dot(cv, 0f, -45f, 7.4f, Ui.alpha(bulb, pulse ? 0x40 : 0x1C));
        dot(cv, 0f, -45f, 4f + lv * 0.4f, bulb);
        dot(cv, -1.1f, -46.2f, 1.2f, 0xAAFFFFFF);

        // ear pods with a lit ring
        rrect(cv, -33f, -22f, -26f, -4f, 3.5f, accent);
        rrect(cv, 26f, -22f, 33f, -4f, 3.5f, accent);
        rrect(cv, -31.5f, -19f, -28f, -7f, 1.6f, 0x55FFFFFF);
        rrect(cv, 28f, -19f, 31.5f, -7f, 1.6f, 0x55FFFFFF);
        // head: rounded square, rim, dark screen
        rrect(cv, -29f, -35f, 29f, 12f, 19f, dk(SHELL, 0.14f));
        rrect(cv, -29f, -35f, 29f, 9.6f, 19f, SHELL);
        rrect(cv, -26.5f, -32.5f, 26.5f, 6.5f, 16.5f, dk(SHELL_DARK, 0.1f));
        rrect(cv, -24f, -30f, 24f, 4f, 14.5f, SCREEN);
        // top highlight on the shell
        rrect(cv, -15f, -33.5f, 6f, -31.5f, 1f, 0x66FFFFFF);
        // faint scan lines and glass glare
        stroke(0x14FFFFFF, 0.8f);
        for (int i = 0; i < 5; i++) cv.drawLine(-19f, -24f + i * 6f, 19f, -24f + i * 6f, line);
        path.reset();
        path.moveTo(-21f, -24f);
        path.quadTo(-12f, -29f, 2f, -29f);
        path.lineTo(-4f, -26f);
        path.quadTo(-14f, -25f, -21f, -20f);
        path.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x1AFFFFFF);
        cv.drawPath(path, fill);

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
        int stripe = dk(FUR, 0.2f);
        // tail with rings and a cream tip
        stroke(dk(FUR, 0.1f), 7.5f);
        path.reset();
        path.moveTo(-12f, 41f);
        path.quadTo(-42f, 41f + sway * 0.4f, -37f + sway, 19f);
        cv.drawPath(path, line);
        stroke(stripe, 7.5f);
        for (int i = 1; i <= 2; i++) {
            float k = 0.3f + i * 0.2f;
            float px = (1 - k) * (1 - k) * -12f + 2 * (1 - k) * k * -42f + k * k * (-37f + sway);
            float py = (1 - k) * (1 - k) * 41f + 2 * (1 - k) * k * (41f + sway * 0.4f) + k * k * 19f;
            cv.drawCircle(px, py, 0.4f, line);
        }
        dot(cv, -37f + sway, 19f, 3.9f, CREAM);
        // feet with toe lines
        oval(cv, -15f, 40f, -2f, 48f, CREAM);
        oval(cv, 2f, 40f, 15f, 48f, CREAM);
        stroke(0x33A8641A, 0.9f);
        cv.drawLine(-8.5f, 44f, -8.5f, 47f, line);
        cv.drawLine(8.5f, 44f, 8.5f, 47f, line);
        // body, back stripes, cream chest
        blob(cv, -18f, 12f, 18f, 46f, FUR);
        stroke(stripe, 1.8f);
        cv.drawLine(-17.5f, 24f, -12f, 25f, line);
        cv.drawLine(-17.8f, 30f, -12.5f, 30.5f, line);
        cv.drawLine(-17f, 36f, -12.5f, 36f, line);
        cv.drawLine(17.5f, 24f, 12f, 25f, line);
        cv.drawLine(17.8f, 30f, 12.5f, 30.5f, line);
        cv.drawLine(17f, 36f, 12.5f, 36f, line);
        oval(cv, -9f, 23f, 9f, 43f, CREAM);
        if (lv >= 2) {
            stroke(0xFFFF5A5F, 3.4f);
            r.set(-12f, 6f, 12f, 20f);
            cv.drawArc(r, 20f, 140f, false, line);
            dot(cv, 0f, 19.6f, 2.5f, 0xFFFFD04B);
        }
        arms(cv, t, state, dk(FUR, 0.1f), CREAM);
        // paw pads on the mittens
        for (int sg = -1; sg <= 1; sg += 2) {
            float ax = armX(state), ay = armY(t, state);
            float hx = sg * (17f + ax * 0.4f);
            float hy = 20f + (sg > 0 && state != FOCUS && state == IDLE ? 10f - (float) Math.sin(t * 2.0) * 2f : ay);
            dot(cv, hx, hy + 0.8f, 1.5f, 0x66FF8FA8);
        }
        neckShadow(cv, 17f);
        // ears with inner fur
        for (int s = -1; s <= 1; s += 2) {
            softTri(cv, s * 27f, -17f, s * 25.5f, -45f, s * 7.5f, -31f, FUR, 4f);
            softTri(cv, s * 22.5f, -24f, s * 22.5f, -38f, s * 13f, -30.5f, PINK, 2f);
            stroke(0x88FFE4EC, 0.9f);
            cv.drawLine(s * 20.5f, -27f, s * 21.5f, -34f, line);
            cv.drawLine(s * 17.5f, -28f, s * 18f, -33.5f, line);
        }
        // head
        blob(cv, -30f, -36f, 30f, 13f, FUR);
        // cheek fluff
        for (int s = -1; s <= 1; s += 2) {
            softTri(cv, s * 29.2f, -3f, s * 33.5f, 2f, s * 28f, 5f, FUR, 2f);
            softTri(cv, s * 28.5f, 4f, s * 32.5f, 9f, s * 26f, 10f, FUR, 2f);
        }
        // forehead stripes, longer centre one
        stroke(stripe, 2.2f);
        cv.drawLine(0f, -34f, 0f, -26f, line);
        cv.drawLine(-6.5f, -33f, -5.2f, -27.5f, line);
        cv.drawLine(6.5f, -33f, 5.2f, -27.5f, line);
        cv.drawLine(-12f, -30.5f, -10.5f, -26.5f, line);
        cv.drawLine(12f, -30.5f, 10.5f, -26.5f, line);
        // muzzle and chin
        oval(cv, -11.5f, -6f, 0.4f, 9f, CREAM);
        oval(cv, -0.4f, -6f, 11.5f, 9f, CREAM);
        // whiskers and whisker dots
        stroke(0xAA8A5516, 1.3f);
        cv.drawLine(-20.5f, -1f, -33f, -3.5f, line);
        cv.drawLine(-20.5f, 3f, -33f, 5.5f, line);
        cv.drawLine(-20f, 6.5f, -31f, 9.5f, line);
        cv.drawLine(20.5f, -1f, 33f, -3.5f, line);
        cv.drawLine(20.5f, 3f, 33f, 5.5f, line);
        cv.drawLine(20f, 6.5f, 31f, 9.5f, line);
        dot(cv, -7f, 1.6f, 0.7f, 0x55A8641A);
        dot(cv, -4.6f, 3.2f, 0.7f, 0x55A8641A);
        dot(cv, 7f, 1.6f, 0.7f, 0x55A8641A);
        dot(cv, 4.6f, 3.2f, 0.7f, 0x55A8641A);
        face(cv, t, open, -9f, 0.55f, 14.3f, 16.5f, 1f, true);
        // nose with a small highlight
        softTri(cv, -2.8f, -5.6f, 2.8f, -5.6f, 0f, -2.8f, NOSE, 1.2f);
        dot(cv, -0.7f, -5f, 0.6f, 0x88FFFFFF);
    }

    private void drawOwl(Canvas cv, float t, int state, float open) {
        int dark = dk(OWL, 0.2f);
        int deep = dk(OWL, 0.32f);
        // feet with three toes each
        for (int s = -1; s <= 1; s += 2) {
            oval(cv, s * 6.5f - 4.8f, 43f, s * 6.5f + 4.8f, 49.5f, BEAK);
            stroke(dk(BEAK, 0.3f), 0.9f);
            cv.drawLine(s * 6.5f - 1.6f, 45.5f, s * 6.5f - 1.6f, 49f, line);
            cv.drawLine(s * 6.5f + 1.6f, 45.5f, s * 6.5f + 1.6f, 49f, line);
        }
        float sway = (float) Math.sin(t * 2.0) * 3f;
        float wing = state == FOCUS ? 18f + (float) Math.sin(t * 14.0) * 4f
                : state == BREAK ? -38f - (float) Math.abs(Math.sin(t * 2.0)) * 10f
                : state == DONE ? -62f + (float) Math.sin(t * 12.0) * 12f
                : 8f + sway;
        // wings with feather lines and a darker tip
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(s * wing, s * 18f, 16f);
            float l = s > 0 ? 15f : -26f, rr = s > 0 ? 26f : -15f;
            oval(cv, l, 12f, rr, 41f, dark);
            oval(cv, l + 2f, 30f, rr - 2f, 41f, deep);
            stroke(0x44000000, 1f);
            float mid = (l + rr) / 2f;
            cv.drawLine(mid - 2f, 20f, mid - 2.5f, 38f, line);
            cv.drawLine(mid + 2f, 20f, mid + 2.5f, 38f, line);
            cv.restore();
        }
        // body with a scalloped belly
        blob(cv, -22f, 5f, 22f, 48f, OWL);
        oval(cv, -14f, 19f, 14f, 45f, BELLY);
        for (int row = 0; row < 4; row++) {
            float y = 24f + row * 5.6f;
            int cols = row % 2 == 0 ? 3 : 2;
            for (int c2 = 0; c2 < cols; c2++) {
                float x = (c2 - (cols - 1) / 2f) * 7.2f;
                stroke(0x88C9A97C, 1.4f);
                r.set(x - 3.2f, y - 2.4f, x + 3.2f, y + 2.6f);
                cv.drawArc(r, 20f, 140f, false, line);
            }
        }
        // speckles on the sides of the chest
        dot(cv, -17.5f, 24f, 0.9f, dark);
        dot(cv, -18.5f, 31f, 0.9f, dark);
        dot(cv, 17.5f, 24f, 0.9f, dark);
        dot(cv, 18.5f, 31f, 0.9f, dark);
        neckShadow(cv, 18f);
        // ear tufts with inner feather lines
        for (int s = -1; s <= 1; s += 2) {
            softTri(cv, s * 27f, -20f, s * 25f, -46f, s * 8.5f, -33f, dark, 4f);
            stroke(deep, 1.2f);
            cv.drawLine(s * 23f, -26f, s * 22f, -40f, line);
            cv.drawLine(s * 18f, -29f, s * 17f, -38f, line);
        }
        blob(cv, -30f, -37f, 30f, 12f, OWL);
        // forehead feather marks and a "V" brow
        stroke(dk(OWL, 0.2f), 2f);
        cv.drawLine(-3.4f, -34f, -3.4f, -28f, line);
        cv.drawLine(3.4f, -34f, 3.4f, -28f, line);
        cv.drawLine(0f, -35f, 0f, -29.5f, line);
        stroke(0x55FFFFFF, 1.1f);
        r.set(-27f, -33f, 27f, 8f);
        cv.drawArc(r, 200f, 140f, false, line);
        // facial discs with a darker rim and tiny feather lines
        for (int s = -1; s <= 1; s += 2) {
            float cx = s * 11.5f;
            oval(cv, cx - 12.4f, -22.2f, cx + 12.4f, 4.2f, dk(OWL, 0.14f));
            oval(cv, cx - 11.4f, -21f, cx + 11.4f, 3f, DISK);
            stroke(0x33B98558, 0.9f);
            for (int k = 0; k < 6; k++) {
                double a = Math.toRadians(-30 + k * 12 + (s > 0 ? 0 : 0));
                float ex2 = (float) Math.cos(a) * 10.4f, ey2 = (float) Math.sin(a) * 11.6f;
                cv.drawLine(cx + s * ex2 * 0.82f, -9f + ey2 * 0.82f, cx + s * ex2, -9f + ey2, line);
            }
            // ring around each eye
            stroke(0x44B98558, 1.3f);
            cv.drawCircle(cx, -9f, 7.4f, line);
        }
        blushCol = 0x66FF7A8C;
        face(cv, t, open, -9f, 0.55f, 11.5f, 17f, 1.45f, false);
        // beak with a darker lower half and highlight
        tri(cv, -3.6f, -6.5f, 3.6f, -6.5f, 0f, 1f, BEAK);
        stroke(BEAK, 1.6f);
        cv.drawPath(path, line);
        tri(cv, -2.2f, -3.2f, 2.2f, -3.2f, 0f, 1f, dk(BEAK, 0.15f));
        dot(cv, -0.9f, -5.2f, 0.7f, 0x99FFFFFF);
    }

    private void drawBunny(Canvas cv, float t, int state, float open) {
        float sway = (float) Math.sin(t * 2.0) * 3f;
        float droop = state == OVERDUE ? 28f : state == PAUSED ? 20f : state == DONE ? 4f + (float) Math.sin(t * 10.0) * 7f
                : state == FOCUS ? 3f : 7f + sway;
        // fluffy tail behind the body
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3.0;
            dot(cv, 13f + (float) Math.cos(a) * 3.2f, 41f + (float) Math.sin(a) * 3.2f, 3.4f, 0xFFFFFFFF);
        }
        dot(cv, 13f, 41f, 3.4f, 0xFFFFF4F8);
        // long ears with a folded tip and inner fur
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(s * droop, s * 14f, -29f);
            blob(cv, s * 16f - 6.8f, -56f, s * 16f + 6.8f, -24f, BUN);
            oval(cv, s * 16f - 4f, -52f, s * 16f + 4f, -28f, BUN_IN);
            oval(cv, s * 16f - 2.4f, -48f, s * 16f + 2.4f, -31f, dk(BUN_IN, 0.1f));
            stroke(0x66FFFFFF, 1f);
            cv.drawLine(s * 16f - 1.2f, -49f, s * 16f - 1.2f, -35f, line);
            // soft fold shadow near the tip
            oval(cv, s * 16f - 5.6f, -56f, s * 16f + 5.6f, -51.5f, 0x14000000);
            cv.restore();
        }
        // feet with toes and pads
        for (int s = -1; s <= 1; s += 2) {
            oval(cv, s > 0 ? 1.5f : -16f, 41f, s > 0 ? 16f : -1.5f, 49f, BUN);
            oval(cv, s > 0 ? 1.5f : -16f, 45f, s > 0 ? 16f : -1.5f, 49f, dk(BUN, 0.12f));
            oval(cv, s * 8.7f - 2.8f, 44.2f, s * 8.7f + 2.8f, 47.6f, BUN_IN);
            dot(cv, s * 8.7f - 2.6f, 43.6f, 0.9f, BUN_IN);
            dot(cv, s * 8.7f, 43f, 0.9f, BUN_IN);
            dot(cv, s * 8.7f + 2.6f, 43.6f, 0.9f, BUN_IN);
        }
        blob(cv, -17f, 13f, 17f, 46f, BUN);
        oval(cv, -8.5f, 25f, 8.5f, 42f, 0xFFFFD3E0);
        // soft fur tufts on the chest
        stroke(0x55FFFFFF, 1.1f);
        cv.drawLine(-3f, 28f, -2f, 31f, line);
        cv.drawLine(0f, 27f, 0f, 31f, line);
        cv.drawLine(3f, 28f, 2f, 31f, line);
        arms(cv, t, state, dk(BUN, 0.1f), BUN);
        neckShadow(cv, 17f);
        blob(cv, -29f, -35f, 29f, 13f, BUN);
        // head tuft between the ears
        softTri(cv, -3f, -34.5f, 0f, -40f, 3f, -34.5f, BUN, 1.6f);
        // cheeks puff and muzzle
        oval(cv, -22f, -2f, -8f, 11f, 0xFFFFF4F7);
        oval(cv, 8f, -2f, 22f, 11f, 0xFFFFF4F7);
        oval(cv, -7.5f, -6f, 7.5f, 7f, 0xFFFFF8FA);
        // whisker dots and thin whiskers
        stroke(0x66C48BA0, 1f);
        cv.drawLine(-22f, 2f, -31f, 0.5f, line);
        cv.drawLine(-22f, 5f, -31f, 6f, line);
        cv.drawLine(22f, 2f, 31f, 0.5f, line);
        cv.drawLine(22f, 5f, 31f, 6f, line);
        face(cv, t, open, -9f, 0.55f, 14.3f, 16.5f, 1f, true);
        // two front teeth for the happy / love mouths
        if (mood == M_HAPPY || mood == M_BLISS || mood == M_LOVE) {
            float ty = -9f + 10.5f * 0.55f + 9f * 0.55f;
            if (mood == M_HAPPY) {
                rrect(cv, -1.9f, ty - 0.2f, -0.15f, ty + 2.4f, 0.8f, 0xFFFFFFFF);
                rrect(cv, 0.15f, ty - 0.2f, 1.9f, ty + 2.4f, 0.8f, 0xFFFFFFFF);
            }
        }
        // heart-shaped nose with a highlight
        oval(cv, -2.4f, -5.7f, 2.4f, -3f, NOSE);
        dot(cv, -0.8f, -5f, 0.5f, 0xAAFFFFFF);
    }

    private void drawPanda(Canvas cv, float t, int state, float open) {
        // ears with inner grey
        for (int s = -1; s <= 1; s += 2) {
            dot(cv, s * 21.5f, -29.5f, 9f, BLACK);
            dot(cv, s * 21.5f, -28.5f, 4.6f, 0xFF565A68);
        }
        // feet with pads
        for (int s = -1; s <= 1; s += 2) {
            oval(cv, s > 0 ? 2.5f : -15f, 40f, s > 0 ? 15f : -2.5f, 48.5f, BLACK);
            oval(cv, s * 8.7f - 3.6f, 43.4f, s * 8.7f + 3.6f, 47.4f, 0xFF565A68);
            dot(cv, s * 8.7f - 2.6f, 42.6f, 0.9f, 0xFF565A68);
            dot(cv, s * 8.7f, 42f, 0.9f, 0xFF565A68);
            dot(cv, s * 8.7f + 2.6f, 42.6f, 0.9f, 0xFF565A68);
        }
        blob(cv, -18f, 12f, 18f, 46f, PANDA);
        // black shoulder band across the upper chest, like a real panda
        cv.save();
        r.set(-18f, 12f, 18f, 46f);
        path.reset();
        path.addOval(r, Path.Direction.CW);
        cv.clipPath(path);
        rrect(cv, -20f, 14f, 20f, 22f, 4f, BLACK);
        cv.restore();
        oval(cv, -10f, 24f, 10f, 43f, 0xFFF3F4F8);
        stroke(0x22000000, 1f);
        cv.drawLine(-4f, 32f, -3f, 35f, line);
        cv.drawLine(0f, 31f, 0f, 35f, line);
        cv.drawLine(4f, 32f, 3f, 35f, line);
        arms(cv, t, state, BLACK, BLACK);
        // paw pads on the hands
        for (int sg = -1; sg <= 1; sg += 2) {
            float ax = armX(state), ay = armY(t, state);
            float hx = sg * (17f + ax * 0.4f);
            float hy = 20f + (sg > 0 && state == IDLE ? 10f - (float) Math.sin(t * 2.0) * 2f : ay);
            dot(cv, hx, hy + 0.7f, 1.6f, 0xFF565A68);
        }
        neckShadow(cv, 17f);
        blob(cv, -30f, -36f, 30f, 13f, PANDA);
        // fur tuft on the forehead and cheek fluff
        softTri(cv, -3f, -35f, 0f, -39f, 3f, -35f, PANDA, 1.4f);
        for (int s = -1; s <= 1; s += 2) {
            softTri(cv, s * 29.2f, -2f, s * 33f, 3f, s * 28f, 5.5f, PANDA, 2f);
            softTri(cv, s * 28.5f, 5f, s * 32f, 10f, s * 26f, 10.5f, PANDA, 2f);
        }
        // tilted eye patches, with a soft inner shine
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(-s * 20f, s * 14.5f, -9f);
            oval(cv, s * 14.5f - 6.6f, -18f, s * 14.5f + 6.6f, -0.2f, BLACK);
            oval(cv, s * 14.5f - 4.6f, -15.5f, s * 14.5f + 1.5f, -9.5f, 0x14FFFFFF);
            cv.restore();
        }
        eyeCol = 0xFFFFFFFF;
        eyeHi = 0;
        browCol = 0xFFFFFFFF;
        heartCol = 0xFFFF8FB0;
        // grey muzzle behind the nose and mouth
        oval(cv, -8f, -6.5f, 8f, 8f, 0xFFF1F2F6);
        face(cv, t, open, -9f, 0.55f, 14.5f, 20f, 1f, true);
        // rounded nose with a highlight
        softTri(cv, -3.2f, -6.4f, 3.2f, -6.4f, 0f, -2.8f, BLACK, 2f);
        dot(cv, -1f, -5.6f, 0.6f, 0x88FFFFFF);
    }

    private void drawFox(Canvas cv, float t, int state, float open) {
        float sway = (float) Math.sin(t * 2.4) * 4f;
        // bushy tail: orange base, lighter inner fur, white tip, curved fur marks
        cv.save();
        cv.rotate(-28f + sway, -14f, 42f);
        blob(cv, -50f, 31f, -11f, 52f, FOX);
        oval(cv, -44f, 36f, -17f, 49f, 0x44FFD9B8);
        oval(cv, -50f, 31f, -38f, 52f, FOX_WHITE);
        oval(cv, -50f, 47f, -38f, 52f, dk(FOX_WHITE, 0.08f));
        stroke(dk(FOX, 0.2f), 1.1f);
        r.set(-39f, 35f, -26f, 47f);
        cv.drawArc(r, 200f, 120f, false, line);
        r.set(-34f, 38f, -18f, 50f);
        cv.drawArc(r, 200f, 120f, false, line);
        // zig-zag edge between orange and white tip
        softTri(cv, -39f, 33f, -36f, 40f, -42f, 40f, FOX_WHITE, 1.2f);
        softTri(cv, -39f, 42f, -36f, 48f, -42f, 48f, FOX_WHITE, 1.2f);
        cv.restore();
        // dark stockings on the feet
        oval(cv, -14f, 40f, -2f, 48.5f, FOX_DARK);
        oval(cv, 2f, 40f, 14f, 48.5f, FOX_DARK);
        blob(cv, -17f, 13f, 17f, 46f, FOX);
        // cream chest with a pointed top
        oval(cv, -9f, 23f, 9f, 44f, FOX_WHITE);
        softTri(cv, -8f, 22f, 8f, 22f, 0f, 29f, FOX_WHITE, 2f);
        // little dark leg stripes above the feet
        stroke(dk(FOX, 0.25f), 1.6f);
        cv.drawLine(-14f, 38f, -9f, 39f, line);
        cv.drawLine(14f, 38f, 9f, 39f, line);
        arms(cv, t, state, dk(FOX, 0.1f), FOX_DARK);
        neckShadow(cv, 17f);
        // ears: orange shell, dark outer tips, cream inner with fur lines
        for (int s = -1; s <= 1; s += 2) {
            softTri(cv, s * 27.5f, -17f, s * 26f, -50f, s * 7.5f, -31f, FOX, 4f);
            softTri(cv, s * 25.5f, -35f, s * 26f, -50f, s * 15.5f, -39f, FOX_DARK, 3f);
            softTri(cv, s * 22.5f, -24f, s * 22.5f, -39f, s * 13f, -30f, FOX_WHITE, 2f);
            stroke(0x33C98A5E, 0.9f);
            cv.drawLine(s * 20.5f, -27f, s * 21.5f, -35f, line);
            cv.drawLine(s * 17f, -28f, s * 18f, -34f, line);
        }
        blob(cv, -30f, -35f, 30f, 13f, FOX);
        // forehead shading and tiny brow dots
        oval(cv, -8f, -33f, 8f, -26f, dk(FOX, 0.1f));
        dot(cv, -9f, -22f, 1f, 0xFFFFE2CC);
        dot(cv, 9f, -22f, 1f, 0xFFFFE2CC);
        // white cheek tufts: pointy fur on both sides of the face
        for (int s = -1; s <= 1; s += 2) {
            softTri(cv, s * 29f, -4f, s * 36f, 4f, s * 25f, 8f, FOX_WHITE, 2.2f);
            softTri(cv, s * 27f, 4f, s * 34f, 12f, s * 22f, 12.5f, FOX_WHITE, 2.2f);
            softTri(cv, s * 24f, 9f, s * 28f, 16f, s * 18f, 14f, FOX_WHITE, 2f);
        }
        // white muzzle and chin
        oval(cv, -22.5f, -4f, 0f, 12.5f, FOX_WHITE);
        oval(cv, 0f, -4f, 22.5f, 12.5f, FOX_WHITE);
        oval(cv, -7f, 8f, 7f, 14f, FOX_WHITE);
        // whisker dots and thin whiskers
        dot(cv, -9f, 1.2f, 0.7f, 0x44B07A5A);
        dot(cv, -6.6f, 2.8f, 0.7f, 0x44B07A5A);
        dot(cv, 9f, 1.2f, 0.7f, 0x44B07A5A);
        dot(cv, 6.6f, 2.8f, 0.7f, 0x44B07A5A);
        stroke(0x55B07A5A, 1f);
        cv.drawLine(-22f, 0f, -29f, -1.5f, line);
        cv.drawLine(22f, 0f, 29f, -1.5f, line);
        face(cv, t, open, -9f, 0.55f, 14.3f, 16.5f, 1f, true);
        // rounded dark nose with a highlight
        softTri(cv, -3f, -5.9f, 3f, -5.9f, 0f, -2.6f, INK, 1.8f);
        dot(cv, -0.9f, -5.3f, 0.6f, 0x88FFFFFF);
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
