package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The weekly timetable: one column per visible day (the first day is on the right), hours down the side, one box per
 * block. Everything that depends on data, width or settings is prepared in setBlocks() and onSizeChanged(), so
 * onDraw() only reads arrays and draws.
 */
final class WeekGridView extends View {
    interface Cb {
        void onBlock(Block b);

        void onEmpty(int day, int startMinute);
    }

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Block> blocks = new ArrayList<>();
    private Cb cb;

    private int[] days;
    private int[] dayIndex = new int[8];
    private String[] dayLabel = new String[0];
    private final String[] hourLabel = new String[25];
    private int todayK = -1;
    private int h0 = 8, h1 = 20;
    private int visibleReq = 7;

    private float hourH, headH, axisW, fs, d1, d2, d4, d6, d7, d10, d14, d22, d3;
    private int cAccentSoft, cAccent, cSecondary, cHint, cPrimary, cBad, cStroke;

    private RectF[] rects = new RectF[0];
    private int[] colors = new int[0], lane = new int[0], lanes = new int[0], col = new int[0];
    private boolean[] clash = new boolean[0], showTime = new boolean[0], lecture = new boolean[0];
    private String[] titleFit = new String[0], titleRaw = new String[0], timeRaw = new String[0], timeFit = new String[0];

    WeekGridView(Context c) {
        super(c);
        txt.setTypeface(Ui.medium());
        ring.setStyle(Paint.Style.STROKE);
        loadStatic();
    }

    /** How many day columns fit in the viewport; fewer than the day count means the grid scrolls sideways inside a HorizontalScrollView. */
    void setVisibleDays(int n) {
        n = Math.max(1, Math.min(7, n));
        if (n == visibleReq) return;
        visibleReq = n;
        requestLayout();
        invalidate();
    }

    int visibleDays() {
        return Math.max(1, Math.min(visibleReq, days.length));
    }

    int dayCount() {
        return days.length;
    }

    /** Width of one day column for the current viewport. */
    float columnWidth() {
        return (viewportWidth() - axisW) / visibleDays();
    }

    private float viewportWidth() {
        if (getParent() instanceof View && ((View) getParent()).getWidth() > 0) return ((View) getParent()).getWidth();
        Context c = getContext();
        return c.getResources().getConfiguration().screenWidthDp * c.getResources().getDisplayMetrics().density;
    }

    /** After a fling or drag the scroller settles on a whole day column. */
    static void attachSnap(final HorizontalScrollView hs, final WeekGridView g) {
        final Runnable settle = new Runnable() {
            @Override
            public void run() {
                if (g.visibleDays() >= g.dayCount()) return;
                float cw = g.columnWidth();
                if (cw <= 0) return;
                int target = Math.round(Math.round(hs.getScrollX() / cw) * cw);
                if (Math.abs(target - hs.getScrollX()) > 1) hs.smoothScrollTo(target, 0);
            }
        };
        hs.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            hs.removeCallbacks(settle);
            hs.postDelayed(settle, 90L);
        });
        hs.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                hs.removeCallbacks(settle);
                hs.postDelayed(settle, 120L);
            }
            return false;
        });
    }

    /** Settings, sizes, colours and labels that do not depend on the blocks. */
    private void loadStatic() {
        Context c = getContext();
        days = Fmt.order(c);
        for (int i = 0; i < dayIndex.length; i++) dayIndex[i] = -1;
        for (int k = 0; k < days.length; k++) dayIndex[days[k]] = k;
        dayLabel = new String[days.length];
        int today = Fmt.dow(System.currentTimeMillis());
        todayK = dayIndex[today];
        for (int k = 0; k < days.length; k++) dayLabel[k] = Fmt.DAYS_SHORT[days[k]];
        for (int h = 0; h <= 24; h++) hourLabel[h] = Fmt.hourLabel(c, h % 24);
        fs = Screen.fontScale(c);
        int density = Math.max(0, Math.min(2, Store.i(c, "p_density", 1)));
        hourH = Ui.dpf(c, density == 0 ? 48 : density == 2 ? 76 : 60);
        headH = Ui.dpf(c, 36) * fs;
        axisW = Ui.dpf(c, 42) * Math.max(1f, fs * 0.9f);
        d1 = Ui.dpf(c, 1);
        d2 = Ui.dpf(c, 2);
        d3 = Ui.dpf(c, 3);
        d4 = Ui.dpf(c, 4);
        d6 = Ui.dpf(c, 6);
        d7 = Ui.dpf(c, 7);
        d10 = Ui.dpf(c, 10);
        d14 = Ui.dpf(c, 14);
        d22 = Ui.dpf(c, 22);
        cAccentSoft = Ui.color(c, R.color.accent_soft);
        cAccent = Ui.color(c, R.color.accent);
        cSecondary = Ui.color(c, R.color.text_secondary);
        cHint = Ui.color(c, R.color.text_hint);
        cPrimary = Ui.color(c, R.color.text_primary);
        cBad = Ui.color(c, R.color.bad);
        cStroke = Ui.color(c, R.color.stroke_soft);
        line.setColor(cStroke);
        line.setStrokeWidth(Ui.hairPx(c));
        ring.setColor(cBad);
        ring.setStrokeWidth(Ui.dpf(c, 1.5f));
    }

    void setBlocks(List<Block> list, Cb cb) {
        this.cb = cb;
        loadStatic();
        Context c = getContext();
        blocks.clear();
        for (Block b : list) if (b.day >= 1 && b.day <= 7 && dayIndex[b.day] >= 0) blocks.add(b);
        int n = blocks.size();

        int lo = 24, hi = 0;
        for (Block b : blocks) {
            lo = Math.min(lo, b.start / 60);
            hi = Math.max(hi, Math.min(24, (b.end + 59) / 60));
        }
        int autoLo, autoHi;
        if (n == 0) {
            autoLo = 8;
            autoHi = 20;
        } else {
            autoLo = Math.max(0, lo - 1);
            autoHi = Math.min(24, hi + 1);
        }
        while (autoHi - autoLo < 8) {
            if (autoHi < 24) autoHi++;
            else if (autoLo > 0) autoLo--;
            else break;
        }
        int from = Store.i(c, "p_h_from", -1), to = Store.i(c, "p_h_to", -1);
        int a = from >= 0 && from < 24 ? from : autoLo;
        int z = to > 0 && to <= 24 ? to : autoHi;
        if (z <= a) {
            z = Math.min(24, a + 8);
            if (z <= a) a = Math.max(0, z - 8);
        }
        if (n > 0) {
            a = Math.min(a, lo);
            z = Math.max(z, hi);
        }
        h0 = Math.max(0, a);
        h1 = Math.min(24, Math.max(z, h0 + 1));

        rects = new RectF[n];
        colors = new int[n];
        lane = new int[n];
        lanes = new int[n];
        col = new int[n];
        clash = new boolean[n];
        showTime = new boolean[n];
        lecture = new boolean[n];
        titleRaw = new String[n];
        titleFit = new String[n];
        timeRaw = new String[n];
        timeFit = new String[n];
        for (int i = 0; i < n; i++) {
            Block b = blocks.get(i);
            rects[i] = new RectF();
            colors[i] = b.color(c);
            col[i] = dayIndex[b.day];
            lecture[i] = b.type == Block.LECTURE;
            titleRaw[i] = b.title(c);
            timeRaw[i] = Fmt.n(c, Fmt.hm(c, b.start / 60, b.start % 60));
            titleFit[i] = titleRaw[i];
            timeFit[i] = timeRaw[i];
        }
        layoutLanes();
        for (int i = 0; i < n; i++) clash[i] = lanes[i] > 1;
        buildGeometry(getWidth());
        requestLayout();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        buildGeometry(w);
    }

    /** Rectangles and fitted texts for the current width. */
    private void buildGeometry(int w) {
        if (w <= 0 || days.length == 0) return;
        int n = blocks.size();
        float areaW = w - axisW;
        float colW = areaW / days.length;
        for (int i = 0; i < n; i++) {
            Block b = blocks.get(i);
            float right = areaW - col[i] * colW;
            float slot = colW / Math.max(1, lanes[i]);
            float r1 = right - lane[i] * slot;
            float l1 = r1 - slot;
            float y0 = headH + (b.start - h0 * 60) / 60f * hourH;
            float y1 = headH + (b.end - h0 * 60) / 60f * hourH;
            rects[i].set(l1 + d2, y0 + d1, r1 - d2, y1 - d1);
            float maxW = rects[i].width() - d10;
            txt.setTextSize(d1 * 11f * fs);
            titleFit[i] = fit(titleRaw[i], maxW);
            showTime[i] = rects[i].height() > d22 + txt.getTextSize() * 2f;
            if (showTime[i]) {
                txt.setTextSize(d1 * 10f * fs);
                timeFit[i] = fit(timeRaw[i], maxW);
            }
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = visibleDays() >= days.length ? MeasureSpec.getSize(w) : Math.round(axisW + columnWidth() * days.length);
        int height = (int) (headH + (h1 - h0) * hourH + d6 + d2);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth();
        float areaW = w - axisW;
        int nd = days.length;
        if (nd == 0) return;
        float colW = areaW / nd;
        float top = headH;
        float bottom = getHeight();

        if (todayK >= 0) {
            float right = areaW - todayK * colW;
            fill.setColor(cAccentSoft);
            cv.drawRect(right - colW, 0, right, bottom, fill);
        }
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTextSize(d1 * 13f * fs);
        for (int k = 0; k < nd; k++) {
            float right = areaW - k * colW;
            txt.setColor(k == todayK ? cAccent : cSecondary);
            cv.drawText(dayLabel[k], right - colW / 2f, headH * 0.64f, txt);
        }
        txt.setTextSize(d1 * 11f * fs);
        txt.setColor(cHint);
        for (int h = h0; h <= h1; h++) {
            float y = top + (h - h0) * hourH;
            cv.drawLine(0, y, areaW, y, line);
            if (h < h1) cv.drawText(hourLabel[h], w - axisW / 2f, y + d14, txt);
        }
        for (int k = 0; k <= nd; k++) {
            float x = areaW - k * colW;
            cv.drawLine(x, top, x, bottom, line);
        }

        int n = rects.length;
        for (int i = 0; i < n; i++) {
            RectF r = rects[i];
            int color = colors[i];
            fill.setColor((color & 0x00FFFFFF) | ((lecture[i] ? 0x66 : 0x38) << 24));
            cv.drawRoundRect(r, d6, d6, fill);
            fill.setColor(color);
            cv.drawRect(r.right - d3, r.top + d4, r.right, r.bottom - d4, fill);
            if (clash[i]) cv.drawRoundRect(r, d6, d6, ring);
            txt.setTextAlign(Paint.Align.RIGHT);
            txt.setColor(cPrimary);
            txt.setTextSize(d1 * 11f * fs);
            cv.drawText(titleFit[i], r.right - d7, r.top + d4 + txt.getTextSize(), txt);
            if (showTime[i]) {
                txt.setColor(cSecondary);
                txt.setTextSize(d1 * 10f * fs);
                cv.drawText(timeFit[i], r.right - d7, r.top + d6 + txt.getTextSize() * 2.2f, txt);
            }
        }
    }

    /** Blocks that overlap on the same day are drawn side by side instead of on top of each other. */
    private void layoutLanes() {
        final List<Block> src = blocks;
        int n = src.size();
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < n; i++) idx.add(i);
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
            for (int i = rects.length - 1; i >= 0; i--) {
                if (rects[i].contains(e.getX(), e.getY())) {
                    performClick();
                    cb.onBlock(blocks.get(i));
                    return true;
                }
            }
            float areaW = getWidth() - axisW;
            float colW = areaW / Math.max(1, days.length);
            if (e.getX() >= 0 && e.getX() <= areaW && e.getY() >= headH) {
                int k = (int) ((areaW - e.getX()) / colW);
                int hour = h0 + (int) ((e.getY() - headH) / hourH);
                if (k >= 0 && k < days.length && hour >= h0 && hour < h1) {
                    performClick();
                    cb.onEmpty(days[k], hour * 60);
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
