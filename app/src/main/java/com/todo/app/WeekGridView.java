package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** The weekly timetable: seven columns (Saturday on the right), hours down the side, one coloured box per block. */
final class WeekGridView extends View {
    interface Cb {
        void onBlock(Block b);
    }

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Block> blocks = new ArrayList<>();
    private final List<RectF> rects = new ArrayList<>();
    private int h0 = 8, h1 = 20;
    private Cb cb;

    WeekGridView(Context c) {
        super(c);
        txt.setTypeface(Ui.medium());
        txt.setTextAlign(Paint.Align.RIGHT);
    }

    void setBlocks(List<Block> list, Cb cb) {
        this.cb = cb;
        blocks.clear();
        blocks.addAll(list);
        int lo = 8, hi = 20;
        for (Block b : list) {
            lo = Math.min(lo, b.start / 60);
            hi = Math.max(hi, (b.end + 59) / 60);
        }
        h0 = lo;
        h1 = Math.min(24, hi);
        requestLayout();
        invalidate();
    }

    private float hourH() {
        return Ui.dpf(getContext(), 46);
    }

    private float head() {
        return Ui.dpf(getContext(), 30);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        int height = (int) (head() + (h1 - h0) * hourH() + Ui.dpf(getContext(), 8));
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas cv) {
        Context c = getContext();
        float w = getWidth();
        float axis = Ui.dpf(c, 30);
        float colW = (w - axis) / 7f;
        float hh = hourH();
        float top = head();
        int today = Fmt.dow(System.currentTimeMillis());

        for (int k = 0; k < 7; k++) {
            float right = (w - axis) - k * colW;
            float left = right - colW;
            if (Fmt.ORDER[k] == today) {
                fill.setColor(Ui.color(c, R.color.accent_soft));
                cv.drawRect(left, 0, right, getHeight(), fill);
            }
            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTextSize(Ui.dpf(c, 11));
            txt.setColor(Fmt.ORDER[k] == today ? Ui.color(c, R.color.accent) : Ui.color(c, R.color.text_secondary));
            cv.drawText(Fmt.DAYS_SHORT[Fmt.ORDER[k]], (left + right) / 2f, Ui.dpf(c, 19), txt);
        }
        line.setColor(Ui.color(c, R.color.stroke_soft));
        line.setStrokeWidth(Ui.hairPx(c));
        for (int h = h0; h <= h1; h++) {
            float y = top + (h - h0) * hh;
            cv.drawLine(0, y, w - axis, y, line);
            if (h < h1) {
                txt.setTextAlign(Paint.Align.CENTER);
                txt.setTextSize(Ui.dpf(c, 10));
                txt.setColor(Ui.color(c, R.color.text_hint));
                cv.drawText(Fmt.n(c, String.valueOf(h)), w - axis / 2f, y + Ui.dpf(c, 12), txt);
            }
        }
        for (int k = 0; k <= 7; k++) {
            float x = (w - axis) - k * colW;
            cv.drawLine(x, top, x, getHeight(), line);
        }

        rects.clear();
        for (Block b : blocks) {
            int k = Block.order(b.day);
            float right = (w - axis) - k * colW;
            float left = right - colW;
            float y0 = top + (b.start - h0 * 60) / 60f * hh;
            float y1 = top + (b.end - h0 * 60) / 60f * hh;
            RectF r = new RectF(left + Ui.dpf(c, 2), y0 + Ui.dpf(c, 1), right - Ui.dpf(c, 2), y1 - Ui.dpf(c, 1));
            rects.add(r);
            int col = b.subjectId > 0 ? Subject.color(c, b.subjectId) : Ui.color(c, R.color.text_hint);
            fill.setColor(Ui.alpha(col, b.type == Block.LECTURE ? 0x55 : 0x30));
            cv.drawRoundRect(r, Ui.dpf(c, 5), Ui.dpf(c, 5), fill);
            fill.setColor(col);
            cv.drawRect(r.right - Ui.dpf(c, 3), r.top + Ui.dpf(c, 3), r.right, r.bottom - Ui.dpf(c, 3), fill);
            txt.setTextAlign(Paint.Align.RIGHT);
            txt.setColor(Ui.color(c, R.color.text_primary));
            txt.setTextSize(Ui.dpf(c, 9.5f));
            float maxW = r.width() - Ui.dpf(c, 8);
            cv.drawText(fit(b.title(c), maxW), r.right - Ui.dpf(c, 6), r.top + Ui.dpf(c, 13), txt);
            if (r.height() > Ui.dpf(c, 30)) {
                txt.setColor(Ui.color(c, R.color.text_secondary));
                txt.setTextSize(Ui.dpf(c, 9));
                cv.drawText(fit(Fmt.n(c, Fmt.hm(c, b.start / 60, b.start % 60)), maxW), r.right - Ui.dpf(c, 6), r.top + Ui.dpf(c, 25), txt);
            }
        }
    }

    private String fit(String s, float maxW) {
        if (txt.measureText(s) <= maxW) return s;
        while (s.length() > 1 && txt.measureText(s + "\u2026") > maxW) s = s.substring(0, s.length() - 1);
        return s + "\u2026";
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP && cb != null) {
            for (int i = rects.size() - 1; i >= 0; i--) {
                if (rects.get(i).contains(e.getX(), e.getY())) {
                    performClick();
                    cb.onBlock(blocks.get(i));
                    return true;
                }
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
