package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Small canvas illustrations for empty lists (no image assets). 0 tasks, 1 plan, 2 cards, 3 ideas, 4 stats. */
final class EmptyArt extends View {
    private final int type;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int accent, soft, hint;

    EmptyArt(Context c, int type) {
        super(c);
        this.type = type;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        applyColors();
    }

    private void applyColors() {
        Context c = getContext();
        accent = Ui.color(c, R.color.accent);
        soft = Ui.color(c, R.color.neutral_soft);
        hint = Ui.color(c, R.color.text_hint);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float u = Math.min(w / 132f, h / 112f);
        cv.save();
        cv.translate((w - 132f * u) / 2f, (h - 112f * u) / 2f);
        cv.scale(u, u);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Ui.alpha(accent, 0x22));
        cv.drawCircle(66f, 56f, 50f, fill);
        line.setStrokeWidth(4f);
        switch (type) {
            case 1: // calendar
                fill.setColor(soft);
                r.set(28f, 28f, 104f, 90f);
                cv.drawRoundRect(r, 10f, 10f, fill);
                fill.setColor(accent);
                r.set(28f, 28f, 104f, 46f);
                cv.drawRoundRect(r, 10f, 10f, fill);
                fill.setColor(hint);
                for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) cv.drawCircle(46f + i * 20f, 60f + j * 16f, 3.5f, fill);
                break;
            case 2: // cards
                fill.setColor(soft);
                r.set(36f, 34f, 100f, 82f);
                cv.save();
                cv.rotate(-8f, 66f, 58f);
                cv.drawRoundRect(r, 8f, 8f, fill);
                cv.restore();
                fill.setColor(accent);
                r.set(32f, 30f, 96f, 78f);
                cv.drawRoundRect(r, 8f, 8f, fill);
                line.setColor(0xFFFFFFFF);
                cv.drawLine(44f, 46f, 84f, 46f, line);
                cv.drawLine(44f, 60f, 70f, 60f, line);
                break;
            case 3: // bulb
                fill.setColor(0xFFFFD60A);
                cv.drawCircle(66f, 48f, 22f, fill);
                fill.setColor(hint);
                r.set(56f, 68f, 76f, 80f);
                cv.drawRoundRect(r, 4f, 4f, fill);
                line.setColor(0xFFFFD60A);
                cv.drawLine(66f, 14f, 66f, 20f, line);
                cv.drawLine(34f, 48f, 40f, 48f, line);
                cv.drawLine(92f, 48f, 98f, 48f, line);
                break;
            case 4: // bars
                fill.setColor(soft);
                for (int i = 0; i < 4; i++) {
                    float hh = 20f + i * 14f;
                    r.set(34f + i * 18f, 86f - hh, 46f + i * 18f, 86f);
                    cv.drawRoundRect(r, 4f, 4f, i == 3 ? fillAccent() : fill);
                }
                break;
            default: // checklist
                fill.setColor(soft);
                r.set(34f, 24f, 98f, 90f);
                cv.drawRoundRect(r, 10f, 10f, fill);
                for (int i = 0; i < 3; i++) {
                    fill.setColor(i == 0 ? accent : hint);
                    cv.drawCircle(48f, 42f + i * 18f, 4.5f, fill);
                    line.setColor(hint);
                    cv.drawLine(60f, 42f + i * 18f, 86f, 42f + i * 18f, line);
                }
                break;
        }
        cv.restore();
    }

    private Paint fillAccent() {
        fill.setColor(accent);
        return fill;
    }
}
