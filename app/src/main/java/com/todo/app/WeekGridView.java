package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** The weekly timetable: seven columns (Saturday on the right), hours down the side, one box per block. */
final class WeekGridView extends View {
    interface Cb {
        void onBlock(Block b);

        void onEmpty(int day, int startMinute);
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
    }

    void setBlocks(List<Block> list, Cb cb) {
        this.cb = cb;
        blocks.clear();
        blocks.addAll(list);
        int lo = 24, hi = 0;
        for (Block b : list) {
            lo = Math.min(lo, b.start / 60);
            hi = Math.max(hi, (b.end + 59) / 60);
        }
        if (list.isEmpty()) {
            lo = 8;
            hi = 20;
        }
        lo = Math.max(0, lo - 1);
        hi = Math.min(24, hi + 1);
        while (hi - lo < 8) {
            if (hi < 24) hi++;
            else if (lo > 0) lo--;
            else break;
        }
        h0 = lo;
        h1 = hi;
        requestLayout();
        invalidate();
    }

    private float hourH() {
        return Ui.dpf(getContext(), 60);
    }

    private float head() {
        return Ui.dpf(getContext(), 36);
    }

    private float axis() {
        return Ui.dpf(getContext(), 42);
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
        float axis = axis();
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
            txt.setTextSize(Ui.dpf(c, 13));
            txt.setColor(Fmt.ORDER[k] == today ? Ui.color(c, R.color.accent) : Ui.color(c, R.color.text_secondary));
            cv.drawText(Fmt.DAYS_SHORT[Fmt.ORDER[k]], (left + right) / 2f, Ui.dpf(c, 23), txt);
        }
        line.setColor(Ui.color(c, R.color.stroke_soft));
        line.setStrokeWidth(Ui.hairPx(c));
        for (int h = h0; h <= h1; h++) {
            float y = top + (h - h0) * hh;
            cv.drawLine(0, y, w - axis, y, line);
            if (h < h1) {
                txt.setTextAlign(Paint.Align.CENTER);
                txt.setTextSize(Ui.dpf(c, 11));
                txt.setColor(Ui.color(c, R.color.text_hint));
                cv.drawText(Fmt.hourLabel(c, h), w - axis / 2f, y + Ui.dpf(c, 14), txt);
            }
        }
        for (int k = 0; k <= 7; k++) {
            float x = (w - axis) - k * colW;
            cv.drawLine(x, top, x, getHeight(), line);
        }

        rects.clear();
        List<Block> order = new ArrayList<>(blocks);
        float[] lane = new float[order.size()];
        float[] lanes = new float[order.size()];
        layoutLanes(order, lane, lanes);
        for (int i = 0; i < order.size(); i++) {
            Block b = order.get(i);
            int k = Block.order(b.day);
            float right = (w - axis) - k * colW;
            float left = right - colW;
            float slot = colW / lanes[i];
            float r1 = right - lane[i] * slot;
            float l1 = r1 - slot;
            float y0 = top + (b.start - h0 * 60) / 60f * hh;
            float y1 = top + (b.end - h0 * 60) / 60f * hh;
            RectF r = new RectF(l1 + Ui.dpf(c, 2), y0 + Ui.dpf(c, 1), r1 - Ui.dpf(c, 2), y1 - Ui.dpf(c, 1));
            rects.add(r);
            int col = b.subjectId > 0 ? Subject.color(c, b.subjectId) : Ui.color(c, R.color.text_hint);
            fill.setColor(Ui.alpha(col, b.type == Block.LECTURE ? 0x66 : 0x38));
            cv.drawRoundRect(r, Ui.dpf(c, 6), Ui.dpf(c, 6), fill);
            fill.setColor(col);
            cv.drawRect(r.right - Ui.dpf(c, 3), r.top + Ui.dpf(c, 4), r.right, r.bottom - Ui.dpf(c, 4), fill);
            txt.setTextAlign(Paint.Align.RIGHT);
            txt.setColor(Ui.color(c, R.color.text_primary));
            txt.setTextSize(Ui.dpf(c, 11));
            float maxW = r.width() - Ui.dpf(c, 10);
            cv.drawText(fit(b.title(c), maxW), r.right - Ui.dpf(c, 7), r.top + Ui.dpf(c, 15), txt);
            if (r.height() > Ui.dpf(c, 34)) {
                txt.setColor(Ui.color(c, R.color.text_secondary));
                txt.setTextSize(Ui.dpf(c, 10));
                cv.drawText(fit(Fmt.n(c, Fmt.hm(c, b.start / 60, b.start % 60)), maxW), r.right - Ui.dpf(c, 7), r.top + Ui.dpf(c, 29), txt);
            }
        }
    }

    /** Blocks that overlap on the same day are drawn side by side instead of on top of each other. */
    private void layoutLanes(List<Block> order, float[] lane, float[] lanes) {
        final List<Block> src = order;
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < src.size(); i++) idx.add(i);
        Collections.sort(idx, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                Block x = src.get(a), y = src.get(b);
                if (x.day != y.day) return x.day - y.day;
                return x.start - y.start;
            }
        });
        int i = 0;
        while (i < idx.size()) {
            int day = src.get(idx.get(i)).day;
            int j = i;
            while (j < idx.size() && src.get(idx.get(j)).day == day) j++;
            int p = i;
            while (p < j) {
                List<Integer> cluster = new ArrayList<>();
                List<Integer> laneEnd = new ArrayList<>();
                int clusterEnd = src.get(idx.get(p)).end;
                while (p < j && src.get(idx.get(p)).start < clusterEnd) {
                    int bi = idx.get(p);
                    Block b = src.get(bi);
                    int ln = -1;
                    for (int q = 0; q < laneEnd.size(); q++) {
                        if (laneEnd.get(q) <= b.start) {
                            ln = q;
                            break;
                        }
                    }
                    if (ln < 0) {
                        laneEnd.add(b.end);
                        ln = laneEnd.size() - 1;
                    } else {
                        laneEnd.set(ln, b.end);
                    }
                    lane[bi] = ln;
                    cluster.add(bi);
                    clusterEnd = Math.max(clusterEnd, b.end);
                    p++;
                }
                for (int bi : cluster) lanes[bi] = laneEnd.size();
            }
            i = j;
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
            float w = getWidth();
            float areaW = w - axis();
            float colW = areaW / 7f;
            if (e.getX() >= 0 && e.getX() <= areaW && e.getY() >= head()) {
                int k = (int) ((areaW - e.getX()) / colW);
                int hour = h0 + (int) ((e.getY() - head()) / hourH());
                if (k >= 0 && k < 7 && hour >= h0 && hour < h1) {
                    performClick();
                    cb.onEmpty(Fmt.ORDER[k], hour * 60);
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
