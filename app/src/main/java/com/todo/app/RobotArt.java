package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

final class RobotArt {
    static final int CHAR_ROBOT = 0, CHAR_CAT = 1, CHAR_OWL = 2, CHAR_BUNNY = 3, CHAR_PANDA = 4, CHAR_FOX = 5;
    static final int COUNT = 6;
    static final String[] NAMES = {"روبوت", "قطة", "بومة", "أرنب", "باندا", "ثعلب"};
    static final int CHAR_ASTRONAUT = CHAR_OWL;
    static final int IDLE = 0, FOCUS = 1, BREAK = 2, DONE = 3, OVERDUE = 4, PAUSED = 5, STRICT = 6;
    static final int ACC_HAT = 1, ACC_BOWTIE = 2, ACC_HEADPHONES = 4;
    private static final int[] CONFETTI = {0xFFFF6B6B, 0xFFFFD66B, 0xFF6BE3A0, 0xFF6BB8FF, 0xFFC79BFF, 0xFFFFB36B};
    private static final int[] LEVELS = {0, 3, 7, 14, 30};

    private static final int SHELL = 0xFFF3F6FC, SHELL_SHADE = 0xFFD5DCEA, SHELL_DARK = 0xFF9AA6BC, SCREEN = 0xFF182030, CYAN = 0xFF6BE6FF;
    private static final int FUR = 0xFFFFA83A, FUR_DARK = 0xFFE27A00, CREAM = 0xFFFFF3E0, PINK = 0xFFFFB3C0, NOSE = 0xFFFF6B8A;
    private static final int INK = 0xFF2A1A12;
    private static final int OWL = 0xFF9A6C4B, OWL_DARK = 0xFF6B432C, BELLY = 0xFFF6E7CF, DISK = 0xFFFFF4E0, BEAK = 0xFFFF9F1C;
    private static final int BUN = 0xFFFAF4F8, BUN_SHADE = 0xFFE4D8E8;
    private static final int PANDA = 0xFFFFFFFF, PANDA_SHADE = 0xFFDDE1E8, BLACK = 0xFF23252B;
    private static final int FOX = 0xFFFF7F3F, FOX_DARK = 0xFF5B3A29, FOX_WHITE = 0xFFFFF6EC;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private int accent, ink, hint;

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

    private void oval(Canvas cv, float l, float t, float rr, float b, int color) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        r.set(l, t, rr, b);
        cv.drawOval(r, fill);
    }

    private void ovalShade(Canvas cv, float l, float t, float rr, float b, int color, int shade) {
        oval(cv, l - 1.2f, t - 1.2f, rr + 1.2f, b + 1.2f, shade);
        oval(cv, l, t, rr, b, color);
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
        cv.rotate(tilt, 0f, 14f);

        float open = 1f;
        if (t % 4f < 0.14f) open = 0.1f;
        if (state == PAUSED || state == DONE || react > 0f) open = 0.15f;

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

    private void eyes(Canvas cv, float t, int state, float open, float ex, float ey, float rad, int col, int hi) {
        float look = state == FOCUS ? (float) Math.sin(t * 1.6) * 2f : 0f;
        if (open > 0.3f) {
            oval(cv, -ex - rad + look, ey - rad * open, -ex + rad + look, ey + rad * open, col);
            oval(cv, ex - rad + look, ey - rad * open, ex + rad + look, ey + rad * open, col);
            dot(cv, -ex + rad * 0.3f + look, ey - rad * 0.35f, rad * 0.32f, hi);
            dot(cv, ex + rad * 0.3f + look, ey - rad * 0.35f, rad * 0.32f, hi);
        } else {
            stroke(col, 2.4f);
            float a = state == DONE ? 200f : 20f;
            float top = state == DONE ? ey - rad * 0.7f : ey - rad * 0.6f;
            float bot = state == DONE ? ey + rad * 0.9f : ey + rad * 0.6f;
            r.set(-ex - rad, top, -ex + rad, bot);
            cv.drawArc(r, a, 140f, false, line);
            r.set(ex - rad, top, ex + rad, bot);
            cv.drawArc(r, a, 140f, false, line);
        }
    }

    private void brows(Canvas cv, int state, float ex, float ey, int col, float w) {
        if (state != STRICT && state != OVERDUE) return;
        stroke(col, w);
        float outer = state == STRICT ? ey - 10f : ey - 6.5f;
        float inner = state == STRICT ? ey - 6.5f : ey - 10f;
        cv.drawLine(-ex - 5f, outer, -ex + 4f, inner, line);
        cv.drawLine(ex + 5f, outer, ex - 4f, inner, line);
    }

    private void drawRobot(Canvas cv, float t, int state, float open, int lv) {
        rrect(cv, -11f, 42f, -2f, 47f, 2.5f, SHELL_DARK);
        rrect(cv, 2f, 42f, 11f, 47f, 2.5f, SHELL_DARK);
        rrect(cv, -16f, 14f, 16f, 44f, 12f, SHELL_SHADE);
        rrect(cv, -16f, 14f, 16f, 42.5f, 12f, SHELL);
        dot(cv, 0f, 29f, 6f + lv * 0.5f, Ui.alpha(accent, 0x44));
        dot(cv, 0f, 29f, 3.2f + lv * 0.45f, accent);
        arms(cv, t, state, SHELL_DARK, SHELL_SHADE);

        stroke(SHELL_DARK, 2.4f);
        cv.drawLine(0f, -34f, 0f, -42f, line);
        boolean pulse = ((int) (t * 2f)) % 2 == 0;
        int bulb = state == OVERDUE ? 0xFFFF6B5E : accent;
        dot(cv, 0f, -44.5f, 6.2f, Ui.alpha(bulb, pulse ? 0x40 : 0x1C));
        dot(cv, 0f, -44.5f, 3.4f + lv * 0.4f, bulb);
        rrect(cv, -31f, -19f, -26f, -7f, 2.5f, accent);
        rrect(cv, 26f, -19f, 31f, -7f, 2.5f, accent);
        rrect(cv, -27f, -35f, 27f, 11f, 17f, SHELL_SHADE);
        rrect(cv, -27f, -35f, 27f, 9.5f, 17f, SHELL);
        rrect(cv, -20f, -27f, 20f, 2f, 11f, SCREEN);
        int eye = state == OVERDUE ? 0xFFFF7A6E : CYAN;
        eyes(cv, t, state, open, 9f, -13f, 4.4f, eye, 0xDDFFFFFF);
        brows(cv, state, 9f, -13f, eye, 2.2f);
        mouth(cv, state, 0f, -5f, eye, false);
    }

    private void drawCat(Canvas cv, float t, int state, float open, int lv) {
        float sway = (float) Math.sin(t * 2.4) * 3f;
        stroke(FUR, 6.4f);
        path.reset();
        path.moveTo(-12f, 41f);
        path.quadTo(-40f, 40f + sway * 0.4f, -36f + sway, 20f);
        cv.drawPath(path, line);
        dot(cv, -36f + sway, 20f, 3.4f, CREAM);
        oval(cv, -14f, 40f, -2f, 47f, CREAM);
        oval(cv, 2f, 40f, 14f, 47f, CREAM);
        oval(cv, -18f, 12f, 18f, 46f, FUR);
        oval(cv, -9f, 22f, 9f, 43f, CREAM);
        if (lv >= 2) {
            stroke(0xFFFF5A5F, 3.2f);
            r.set(-12f, 6f, 12f, 20f);
            cv.drawArc(r, 20f, 140f, false, line);
            dot(cv, 0f, 19.6f, 2.4f, 0xFFFFD04B);
        }
        arms(cv, t, state, FUR, CREAM);
        for (int s = -1; s <= 1; s += 2) {
            tri(cv, s * 28f, -16f, s * 26f, -45f, s * 8f, -31f, FUR);
            tri(cv, s * 23f, -23f, s * 22.5f, -38f, s * 13f, -30f, PINK);
        }
        oval(cv, -29f, -35f, 29f, 13f, FUR);
        stroke(FUR_DARK, 2.2f);
        cv.drawLine(0f, -34f, 0f, -28f, line);
        cv.drawLine(-6f, -33.5f, -5f, -29f, line);
        cv.drawLine(6f, -33.5f, 5f, -29f, line);
        dot(cv, -20f, 2f, 4.2f, 0x66FF7A8C);
        dot(cv, 20f, 2f, 4.2f, 0x66FF7A8C);
        oval(cv, -12f, -5f, 12f, 10f, CREAM);
        eyes(cv, t, state, open, 11f, -12f, 4.4f, INK, 0xFFFFFFFF);
        brows(cv, state, 11f, -12f, INK, 2.4f);
        tri(cv, -3.2f, -4.6f, 3.2f, -4.6f, 0f, -0.8f, NOSE);
        mouth(cv, state, 0f, 1f, INK, true);
        stroke(0x998A4B00, 1.3f);
        cv.drawLine(-15f, 1f, -30f, -1.5f, line);
        cv.drawLine(-15f, 4f, -30f, 5.5f, line);
        cv.drawLine(15f, 1f, 30f, -1.5f, line);
        cv.drawLine(15f, 4f, 30f, 5.5f, line);
    }

    private void drawOwl(Canvas cv, float t, int state, float open) {
        rrect(cv, -10f, 44f, -2.5f, 48f, 2f, BEAK);
        rrect(cv, 2.5f, 44f, 10f, 48f, 2f, BEAK);
        float sway = (float) Math.sin(t * 2.0) * 3f;
        float wing = state == FOCUS ? 18f + (float) Math.sin(t * 14.0) * 4f
                : state == BREAK ? -38f - (float) Math.abs(Math.sin(t * 2.0)) * 10f
                : state == DONE ? -62f + (float) Math.sin(t * 12.0) * 12f
                : 8f + sway;
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(s * wing, s * 18f, 16f);
            oval(cv, s > 0 ? 15f : -25f, 12f, s > 0 ? 25f : -15f, 40f, OWL_DARK);
            cv.restore();
        }
        oval(cv, -21f, 6f, 21f, 47f, OWL);
        oval(cv, -13f, 18f, 13f, 45f, BELLY);
        stroke(0x55C9A97C, 1.6f);
        for (int i = 0; i < 3; i++) {
            float y = 26f + i * 6.5f;
            r.set(-4f, y - 2f, 4f, y + 3f);
            cv.drawArc(r, 20f, 140f, false, line);
        }
        for (int s = -1; s <= 1; s += 2) tri(cv, s * 28f, -20f, s * 25f, -45f, s * 9f, -32f, OWL_DARK);
        oval(cv, -29f, -36f, 29f, 12f, OWL);
        dot(cv, -11f, -13f, 12.5f, DISK);
        dot(cv, 11f, -13f, 12.5f, DISK);
        eyes(cv, t, state, open, 11f, -13f, 5.4f, INK, 0xFFFFFFFF);
        brows(cv, state, 11f, -13f, OWL_DARK, 3f);
        tri(cv, -4f, -8f, 4f, -8f, 0f, 1.5f, BEAK);
    }

    private void drawBunny(Canvas cv, float t, int state, float open) {
        float sway = (float) Math.sin(t * 2.0) * 3f;
        float droop = state == OVERDUE ? 26f : state == PAUSED ? 18f : 8f + sway;
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(s * droop, s * 15f, -30f);
            ovalShade(cv, s * 17f - 6f, -54f, s * 17f + 6f, -26f, BUN, BUN_SHADE);
            oval(cv, s * 17f - 3f, -50f, s * 17f + 3f, -30f, PINK);
            cv.restore();
        }
        dot(cv, -16f, 42f, 5f, BUN);
        ovalShade(cv, -14f, 41f, -2f, 48f, BUN, BUN_SHADE);
        ovalShade(cv, 2f, 41f, 14f, 48f, BUN, BUN_SHADE);
        ovalShade(cv, -17f, 13f, 17f, 46f, BUN, BUN_SHADE);
        arms(cv, t, state, BUN_SHADE, BUN);
        ovalShade(cv, -27f, -34f, 27f, 12f, BUN, BUN_SHADE);
        dot(cv, -17f, 2f, 4.4f, 0x66FF9AB0);
        dot(cv, 17f, 2f, 4.4f, 0x66FF9AB0);
        eyes(cv, t, state, open, 10f, -12f, 4.2f, INK, 0xFFFFFFFF);
        brows(cv, state, 10f, -12f, INK, 2.2f);
        oval(cv, -3f, -5f, 3f, -1f, NOSE);
        mouth(cv, state, 0f, 0f, INK, true);
    }

    private void drawPanda(Canvas cv, float t, int state, float open) {
        dot(cv, -21f, -30f, 8.5f, BLACK);
        dot(cv, 21f, -30f, 8.5f, BLACK);
        oval(cv, -14f, 40f, -3f, 48f, BLACK);
        oval(cv, 3f, 40f, 14f, 48f, BLACK);
        ovalShade(cv, -18f, 12f, 18f, 46f, PANDA, PANDA_SHADE);
        arms(cv, t, state, BLACK, BLACK);
        ovalShade(cv, -28f, -35f, 28f, 13f, PANDA, PANDA_SHADE);
        for (int s = -1; s <= 1; s += 2) {
            cv.save();
            cv.rotate(s * 22f, s * 11f, -11f);
            oval(cv, s * 11f - 6.2f, -20f, s * 11f + 6.2f, -2f, BLACK);
            cv.restore();
        }
        eyes(cv, t, state, open, 11f, -11f, 3.6f, 0xFFFFFFFF, BLACK);
        brows(cv, state, 11f, -11f, 0xFFFFFFFF, 2.2f);
        oval(cv, -4f, -4f, 4f, 1.2f, BLACK);
        mouth(cv, state, 0f, 1f, BLACK, false);
        dot(cv, -19f, 5f, 3.6f, 0x44FF8AA0);
        dot(cv, 19f, 5f, 3.6f, 0x44FF8AA0);
    }

    private void drawFox(Canvas cv, float t, int state, float open) {
        float sway = (float) Math.sin(t * 2.4) * 4f;
        cv.save();
        cv.rotate(-28f + sway, -14f, 42f);
        oval(cv, -48f, 33f, -12f, 51f, FOX);
        oval(cv, -48f, 33f, -37f, 51f, FOX_WHITE);
        cv.restore();
        oval(cv, -13f, 41f, -2f, 48f, FOX_DARK);
        oval(cv, 2f, 41f, 13f, 48f, FOX_DARK);
        oval(cv, -17f, 13f, 17f, 46f, FOX);
        oval(cv, -9f, 22f, 9f, 44f, FOX_WHITE);
        arms(cv, t, state, FOX, FOX_DARK);
        for (int s = -1; s <= 1; s += 2) {
            tri(cv, s * 27f, -16f, s * 25f, -49f, s * 8f, -31f, FOX);
            tri(cv, s * 25.6f, -34f, s * 25f, -49f, s * 15f, -38f, FOX_DARK);
            tri(cv, s * 22f, -23f, s * 22f, -38f, s * 13f, -29f, FOX_WHITE);
        }
        oval(cv, -29f, -34f, 29f, 13f, FOX);
        oval(cv, -22f, -3f, -1f, 12f, FOX_WHITE);
        oval(cv, 1f, -3f, 22f, 12f, FOX_WHITE);
        eyes(cv, t, state, open, 11f, -13f, 4.2f, INK, 0xFFFFFFFF);
        brows(cv, state, 11f, -13f, FOX_DARK, 2.4f);
        dot(cv, 0f, -1.5f, 2.8f, INK);
        mouth(cv, state, 0f, 2f, INK, true);
    }

    private void mouth(Canvas cv, int state, float x, float y, int color, boolean cat) {
        stroke(color, cat ? 2f : 2.4f);
        if (state == DONE || state == BREAK) {
            if (cat) {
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
            stroke(0xFFFFFFFF, 1.8f);
            cv.drawCircle(-11f, -12f, 8f, line);
            cv.drawCircle(11f, -12f, 8f, line);
            cv.drawLine(-3f, -12f, 3f, -12f, line);
        }
        float top = ch == CHAR_ROBOT || ch == CHAR_PANDA ? -35f : -36f;
        if ((acc & ACC_HAT) != 0) {
            tri(cv, -10f, top + 2f, 0f, top - 20f, 10f, top + 2f, 0xFFC79BFF);
            dot(cv, 0f, top - 20f, 3f, 0xFFFFD66B);
        }
        if ((acc & ACC_BOWTIE) != 0) {
            tri(cv, 0f, 15f, -9f, 10f, -9f, 20f, 0xFFFF6B6B);
            tri(cv, 0f, 15f, 9f, 10f, 9f, 20f, 0xFFFF6B6B);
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
        fill.setStyle(Paint.Style.FILL);
        if (state == BREAK) {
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
