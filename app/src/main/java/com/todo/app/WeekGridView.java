package com.todo.app;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The weekly timetable: one column per visible day (the first day sits on the leading edge), hours down the side,
 * one box per block. Everything that depends on data, width or settings is prepared in setBlocks() and
 * buildGeometry(), so onDraw() only reads arrays and draws (no allocation there).
 * Long-press a block to move it, drag its bottom handle to change its length.
 */
final class WeekGridView extends View {
    interface Cb {
        void onBlock(Block b);

        void onEmpty(int day, int startMinute);
    }

    private static final int NONE = 0, PRESS = 1, MOVE = 2, RESIZE = 3;
    private static final int SNAP = 15;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stripe = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plus = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nowP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF tmp = new RectF();
    private final RectF bubble = new RectF();
    private final Rect nowDirty = new Rect();
    private final Rect vis = new Rect();
    private final Calendar cal = Calendar.getInstance();
    private final List<Block> blocks = new ArrayList<>();
    private Cb cb;
    private boolean rtl;
    private boolean readOnly;

    private int[] days;
    private int[] dayIndex = new int[8];
    private String[] dayLabel = new String[0];
    private final String[] hourLabel = new String[25];
    private int todayK = -1;
    private int visibleReq = 7;

    private final boolean[] comp = new boolean[24];
    private final float[] hh = new float[24];
    private final float[] hTop = new float[25];

    private float hourH, headH, axisW, fs, d1, d2, d3, d4, d6, d7, d8, d10, d12, d14, d16, d22, d28, d44, d56;
    private float areaL, areaWf, colW;
    private float[] colL = new float[0];
    private int cAccentSoft, cAccent, cSecondary, cHint, cPrimary, cBad, cStroke, cBand, cSurface;
    private float touchSlop;

    private RectF[] rects = new RectF[0];
    private int[] colors = new int[0], lane = new int[0], lanes = new int[0], col = new int[0];
    private boolean[] clash = new boolean[0], lecture = new boolean[0], review = new boolean[0];
    private String[] titleFit = new String[0], titleRaw = new String[0], timeRaw = new String[0], timeFit = new String[0];

    private int[] gapA = new int[0], gapB = new int[0];
    private RectF[] gapRect = new RectF[0];

    private float nowMinF;
    private int lastNowPx = -1;

    private int mode = NONE;
    private int pressIdx = -1, dragIdx = -1;
    private float downX, downY, fingerX, fingerY, grabDY;
    private int grabMin, oDay, oStart, oEnd, lastFitCol;
    private boolean dragMoved, dragBad;
    private String dragLabel = "";
    private ScrollView scrollParent;

    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (mode == PRESS && pressIdx >= 0) beginDrag(MOVE);
        }
    };

    private final Runnable autoScroll = new Runnable() {
        @Override
        public void run() {
            if ((mode != MOVE && mode != RESIZE) || scrollParent == null) return;
            getLocalVisibleRect(vis);
            int dy = 0;
            if (fingerY < vis.top + d56) dy = -Math.round(d8);
            else if (fingerY > vis.bottom - d56) dy = Math.round(d8);
            if (dy != 0) {
                int before = scrollParent.getScrollY();
                scrollParent.scrollBy(0, dy);
                int moved = scrollParent.getScrollY() - before;
                if (moved != 0) {
                    fingerY += moved;
                    updateDrag();
                    invalidate();
                }
            }
            postOnAnimation(this);
        }
    };

    WeekGridView(Context c) {
        super(c);
        txt.setTypeface(Ui.medium());
        ring.setStyle(Paint.Style.STROKE);
        stripe.setStyle(Paint.Style.STROKE);
        dash.setStyle(Paint.Style.STROKE);
        plus.setStyle(Paint.Style.STROKE);
        plus.setStrokeCap(Paint.Cap.ROUND);
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
        loadStatic();
        readNow();
        computeHours();
        computeGaps();
    }

    /** How many day columns fit in the viewport; fewer than the day count means the grid scrolls sideways inside a HorizontalScrollView. */
    void setVisibleDays(int n) {
        n = Math.max(1, Math.min(7, n));
        if (n == visibleReq) return;
        visibleReq = n;
        requestLayout();
        invalidate();
    }

    /** Read-only grids draw the plan but ignore every touch (used for previews). */
    void setReadOnly(boolean v) {
        readOnly = v;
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

    // ------------------------------------------------------------------ public helpers for the host

    /** Whole minutes of the day at the "now" line. */
    int nowMinutes() {
        return (int) nowMinF;
    }

    /** Y of a minute of the day inside this view (compressed hours included). */
    float yOfMinute(float minute) {
        return yOf(minute);
    }

    /** Moves the "now" line; invalidates only the thin strip it sweeps. Called from the tab's one-second tick. */
    @SuppressWarnings("deprecation")
    void tickNow() {
        int k = dayIndex[readNow()];
        if (colL.length != days.length) {
            todayK = k;
            return;
        }
        if (k != todayK) {
            todayK = k;
            lastNowPx = -1;
            invalidate();
            return;
        }
        if (todayK < 0) return;
        int px = Math.round(yOf(nowMinF));
        if (px == lastNowPx) return;
        int old = lastNowPx < 0 ? px : lastNowPx;
        int pad = Math.round(d6);
        nowDirty.set(Math.round(colL[todayK]) - pad, Math.min(old, px) - pad,
                Math.round(colL[todayK] + colW) + pad, Math.max(old, px) + pad);
        invalidate(nowDirty);
    }

    private int readNow() {
        cal.setTimeInMillis(System.currentTimeMillis());
        nowMinF = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f;
        return cal.get(Calendar.DAY_OF_WEEK);
    }

    // ------------------------------------------------------------------ preparation

    /** Settings, sizes, colours and labels that do not depend on the blocks. */
    private void loadStatic() {
        Context c = getContext();
        rtl = c.getResources().getConfiguration().getLayoutDirection() == LAYOUT_DIRECTION_RTL;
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
        d8 = Ui.dpf(c, 8);
        d10 = Ui.dpf(c, 10);
        d12 = Ui.dpf(c, 12);
        d14 = Ui.dpf(c, 14);
        d16 = Ui.dpf(c, 16);
        d22 = Ui.dpf(c, 22);
        d28 = Ui.dpf(c, 28);
        d44 = Ui.dpf(c, 44);
        d56 = Ui.dpf(c, 56);
        cAccentSoft = Ui.color(c, R.color.accent_soft);
        cAccent = Ui.color(c, R.color.accent);
        cSecondary = Ui.color(c, R.color.text_secondary);
        cHint = Ui.color(c, R.color.text_hint);
        cPrimary = Ui.color(c, R.color.text_primary);
        cBad = Ui.color(c, R.color.bad);
        cStroke = Ui.color(c, R.color.stroke_soft);
        cBand = Ui.alpha(Ui.color(c, R.color.neutral_soft), 0xB0);
        cSurface = Ui.color(c, R.color.surface);
        line.setColor(cStroke);
        line.setStrokeWidth(Ui.hairPx(c));
        ring.setColor(cBad);
        ring.setStrokeWidth(Ui.dpf(c, 1.5f));
        stripe.setStrokeWidth(Ui.dpf(c, 1.5f));
        dash.setColor(Ui.alpha(cHint, 0x99));
        dash.setStrokeWidth(Ui.dpf(c, 1.25f));
        dash.setPathEffect(new DashPathEffect(new float[]{d6, d4}, 0f));
        plus.setColor(Ui.alpha(cHint, 0xB0));
        plus.setStrokeWidth(Ui.dpf(c, 1.75f));
        nowP.setColor(cAccent);
        nowP.setStrokeWidth(d2);
    }

    void setBlocks(List<Block> list, Cb cb) {
        this.cb = cb;
        loadStatic();
        Context c = getContext();
        blocks.clear();
        for (Block b : list) if (b.day >= 1 && b.day <= 7 && dayIndex[b.day] >= 0) blocks.add(b);
        int n = blocks.size();
        rects = new RectF[n];
        colors = new int[n];
        lane = new int[n];
        lanes = new int[n];
        col = new int[n];
        clash = new boolean[n];
        lecture = new boolean[n];
        review = new boolean[n];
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
            review[i] = b.type == Block.REVIEW;
            titleRaw[i] = b.title(c);
            titleFit[i] = titleRaw[i];
            timeRaw[i] = "";
            timeFit[i] = "";
        }
        mode = NONE;
        dragIdx = -1;
        relayout();
    }

    /** Everything derived from the blocks' times: hour heights, lanes, free gaps and rectangles. */
    private void relayout() {
        computeHours();
        layoutLanes();
        for (int i = 0; i < clash.length; i++) clash[i] = lanes[i] > 1;
        computeGaps();
        buildGeometry(getWidth());
        requestLayout();
        invalidate();
    }

    /** Hours that no block touches and that lie outside the shown range collapse into a thin strip. */
    private void computeHours() {
        Context c = getContext();
        int gf = Store.i(c, "grid_from", -1);
        if (gf < 0 || gf > 23) gf = Store.i(c, "p_h_from", -1);
        if (gf < 0 || gf > 23) gf = 7;
        int gt = Store.i(c, "grid_to", -1);
        if (gt <= 0 || gt > 24) gt = Store.i(c, "p_h_to", -1);
        if (gt <= 0 || gt > 24) gt = 23;
        if (gt <= gf) {
            gf = 7;
            gt = 23;
        }
        for (int h = 0; h < 24; h++) {
            boolean occ = false;
            int a = h * 60, z = a + 60;
            for (Block b : blocks) {
                if (b.start < z && b.end > a) {
                    occ = true;
                    break;
                }
            }
            comp[h] = !occ && (h < gf || h >= gt);
        }
        int h = 0;
        while (h < 24) {
            if (!comp[h]) {
                hh[h] = hourH;
                h++;
                continue;
            }
            int e = h;
            while (e < 24 && comp[e]) e++;
            float each = d12 / (e - h);
            for (int q = h; q < e; q++) hh[q] = each;
            h = e;
        }
        hTop[0] = headH;
        for (int q = 0; q < 24; q++) hTop[q + 1] = hTop[q] + hh[q];
    }

    private float yOf(float m) {
        if (m <= 0f) return hTop[0];
        if (m >= 1440f) return hTop[24];
        int h = (int) (m / 60f);
        return hTop[h] + (m - h * 60f) / 60f * hh[h];
    }

    private float minuteAt(float y) {
        if (y <= hTop[0]) return 0f;
        if (y >= hTop[24]) return 1440f;
        for (int h = 0; h < 24; h++) {
            if (y < hTop[h + 1]) return h * 60f + (y - hTop[h]) / hh[h] * 60f;
        }
        return 1440f;
    }

    /** The longest free gap of at least an hour between 08:00 and 22:00 for every day column. */
    private void computeGaps() {
        int nd = days.length;
        gapA = new int[nd];
        gapB = new int[nd];
        gapRect = new RectF[nd];
        final int lo = 8 * 60, hi = 22 * 60;
        for (int k = 0; k < nd; k++) {
            gapRect[k] = new RectF();
            gapA[k] = -1;
            gapB[k] = -1;
            List<int[]> busy = new ArrayList<>();
            for (Block b : blocks) {
                if (b.day != days[k]) continue;
                int a = Math.max(b.start, lo), z = Math.min(b.end, hi);
                if (z > a) busy.add(new int[]{a, z});
            }
            Collections.sort(busy, new Comparator<int[]>() {
                @Override
                public int compare(int[] x, int[] y) {
                    return x[0] - y[0];
                }
            });
            int cur = lo, best = 0;
            for (int[] iv : busy) {
                if (iv[0] > cur && iv[0] - cur > best && iv[0] - cur >= 60) {
                    best = iv[0] - cur;
                    gapA[k] = cur;
                    gapB[k] = iv[0];
                }
                cur = Math.max(cur, iv[1]);
            }
            if (hi > cur && hi - cur > best && hi - cur >= 60) {
                gapA[k] = cur;
                gapB[k] = hi;
            }
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        buildGeometry(w);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        boolean r = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        if (r != rtl) {
            rtl = r;
            buildGeometry(getWidth());
            invalidate();
        }
    }

    @Override
    public void onRtlPropertiesChanged(int layoutDirection) {
        super.onRtlPropertiesChanged(layoutDirection);
        boolean r = layoutDirection == LAYOUT_DIRECTION_RTL;
        if (r != rtl) {
            rtl = r;
            buildGeometry(getWidth());
            invalidate();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(longPress);
        removeCallbacks(autoScroll);
        super.onDetachedFromWindow();
    }

    /** Column positions, block rectangles and fitted texts for the current width. */
    private void buildGeometry(int w) {
        int nd = days.length;
        if (w <= 0 || nd == 0) return;
        areaWf = w - axisW;
        areaL = rtl ? 0f : axisW;
        colW = areaWf / nd;
        if (colL.length != nd) colL = new float[nd];
        for (int k = 0; k < nd; k++) colL[k] = rtl ? areaL + areaWf - (k + 1) * colW : areaL + k * colW;
        int n = blocks.size();
        for (int i = 0; i < n; i++) {
            Block b = blocks.get(i);
            int k = col[i];
            float slot = colW / Math.max(1, lanes[i]);
            float l1 = rtl ? colL[k] + colW - (lane[i] + 1) * slot : colL[k] + lane[i] * slot;
            rects[i].set(l1 + d2, yOf(b.start) + d1, l1 + slot - d2, yOf(b.end) - d1);
            fitTexts(i);
        }
        for (int k = 0; k < nd; k++) {
            if (gapA[k] >= 0) gapRect[k].set(colL[k] + d3, yOf(gapA[k]) + d2, colL[k] + colW - d3, yOf(gapB[k]) - d2);
        }
    }

    private void fitTexts(int i) {
        Context c = getContext();
        Block b = blocks.get(i);
        float inner = rects[i].width() - d4 - d6 - d4;
        txt.setTextSize(d1 * 11f * fs);
        titleFit[i] = fit(titleRaw[i], Math.max(d10, inner - (review[i] ? d22 : 0f)));
        timeRaw[i] = Fmt.n(c, Fmt.hm(c, b.start / 60, b.start % 60));
        timeFit[i] = fit(timeRaw[i], Math.max(d10, inner));
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = visibleDays() >= days.length ? MeasureSpec.getSize(w) : Math.round(axisW + columnWidth() * days.length);
        int height = (int) (hTop[24] + d6 + d2);
        setMeasuredDimension(width, height);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth();
        int nd = days.length;
        if (nd == 0 || colL.length != nd) return;
        float areaR = areaL + areaWf;
        float top = headH;
        float bottom = getHeight();

        if (todayK >= 0) {
            fill.setColor(cAccentSoft);
            cv.drawRect(colL[todayK], 0, colL[todayK] + colW, bottom, fill);
        }
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTextSize(d1 * 13f * fs);
        for (int k = 0; k < nd; k++) {
            txt.setColor(k == todayK ? cAccent : cSecondary);
            cv.drawText(dayLabel[k], colL[k] + colW / 2f, headH * 0.64f, txt);
        }

        fill.setColor(cBand);
        for (int h = 0; h < 24; h++) {
            if (comp[h]) cv.drawRect(areaL, hTop[h], areaR, hTop[h + 1], fill);
        }
        txt.setTextSize(d1 * 11f * fs);
        txt.setColor(cHint);
        float labelX = rtl ? areaR + axisW / 2f : axisW / 2f;
        for (int h = 0; h <= 24; h++) {
            boolean cur = h < 24 && !comp[h];
            boolean prev = h > 0 && !comp[h - 1];
            float y = hTop[h];
            if (cur || prev || h == 0) cv.drawLine(areaL, y, areaR, y, line);
            if (cur) cv.drawText(hourLabel[h], labelX, y + d14, txt);
        }
        for (int k = 0; k <= nd; k++) {
            float x = rtl ? areaR - k * colW : areaL + k * colW;
            cv.drawLine(x, top, x, bottom, line);
        }

        boolean dragging = mode == MOVE || mode == RESIZE;
        if (!dragging) {
            for (int k = 0; k < nd; k++) {
                if (gapA[k] < 0) continue;
                RectF g = gapRect[k];
                if (g.height() < d16 || g.width() < d16) continue;
                cv.drawRoundRect(g, d6, d6, dash);
                if (g.height() >= d28 && g.width() >= d28) {
                    float cx = g.centerX(), cy = g.centerY();
                    cv.drawLine(cx - d7, cy, cx + d7, cy, plus);
                    cv.drawLine(cx, cy - d7, cx, cy + d7, plus);
                }
            }
        }

        int n = rects.length;
        for (int i = 0; i < n; i++) {
            if (dragging && i == dragIdx) continue;
            drawBlock(cv, i, false);
        }

        if (todayK >= 0) {
            float y = yOf(nowMinF);
            lastNowPx = Math.round(y);
            cv.drawLine(colL[todayK], y, colL[todayK] + colW, y, nowP);
            fill.setColor(cAccent);
            cv.drawCircle(rtl ? colL[todayK] + colW : colL[todayK], y, d4, fill);
        }

        if (dragging && dragIdx >= 0) {
            drawBlock(cv, dragIdx, true);
            drawBubble(cv, w);
        }
    }

    private void drawBlock(Canvas cv, int i, boolean dragged) {
        RectF r = rects[i];
        float h = r.height();
        int color = dragged && dragBad ? cBad : colors[i];
        if (lecture[i]) {
            fill.setColor(Ui.alpha(color, dragged ? 0x30 : 0x14));
            cv.drawRoundRect(r, d6, d6, fill);
            clip.rewind();
            clip.addRoundRect(r, d6, d6, Path.Direction.CW);
            cv.save();
            cv.clipPath(clip);
            stripe.setColor(Ui.alpha(color, dragged ? 0x88 : 0x66));
            for (float x = r.left - h; x < r.right; x += d6) cv.drawLine(x, r.bottom, x + h, r.top, stripe);
            cv.restore();
        } else {
            fill.setColor(Ui.alpha(color, dragged ? 0x55 : 0x2E));
            cv.drawRoundRect(r, d6, d6, fill);
        }
        float inset = Math.min(d4, h / 4f);
        float bl = rtl ? r.right - d4 : r.left;
        tmp.set(bl, r.top + inset, bl + d4, r.bottom - inset);
        fill.setColor(color);
        cv.drawRoundRect(tmp, d2, d2, fill);
        if (clash[i] && !dragged) cv.drawRoundRect(r, d6, d6, ring);

        if (h < d28) return;
        txt.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
        float tx = rtl ? r.right - d4 - d6 : r.left + d4 + d6;
        txt.setTextSize(d1 * 11f * fs);
        txt.setColor(cPrimary);
        cv.drawText(titleFit[i], tx, r.top + d4 + txt.getTextSize(), txt);
        if (h >= d44) {
            txt.setColor(cSecondary);
            cv.drawText(timeFit[i], tx, r.top + d6 + txt.getTextSize() * 2.2f, txt);
        }
        if (review[i]) {
            float cx = rtl ? r.left + d4 + d8 : r.right - d4 - d8;
            float cy = r.top + d4 + d8;
            fill.setColor(Ui.alpha(color, 0x40));
            cv.drawCircle(cx, cy, d8, fill);
            ring.setColor(color);
            cv.drawCircle(cx, cy, d8, ring);
            ring.setColor(cBad);
            txt.setTextAlign(Paint.Align.CENTER);
            txt.setColor(cPrimary);
            cv.drawText("\u0645", cx, cy + txt.getTextSize() * 0.35f, txt);
        }
        float hx = r.centerX();
        tmp.set(hx - d10, r.bottom - d6, hx + d10, r.bottom - d3);
        fill.setColor(Ui.alpha(color, 0xAA));
        cv.drawRoundRect(tmp, d2, d2, fill);
    }

    private void drawBubble(Canvas cv, float w) {
        RectF r = rects[dragIdx];
        txt.setTextSize(d1 * 11f * fs);
        txt.setTextAlign(Paint.Align.CENTER);
        float bw = txt.measureText(dragLabel) + d16;
        float cx = r.centerX();
        float by = r.top - d6;
        if (by - d28 < headH) by = r.bottom + d6 + d28;
        bubble.set(cx - bw / 2f, by - d28, cx + bw / 2f, by);
        if (bubble.left < 0) bubble.offset(-bubble.left, 0);
        if (bubble.right > w) bubble.offset(w - bubble.right, 0);
        fill.setColor(cSurface);
        cv.drawRoundRect(bubble, d8, d8, fill);
        ring.setColor(cHint);
        cv.drawRoundRect(bubble, d8, d8, ring);
        ring.setColor(cBad);
        txt.setColor(cPrimary);
        cv.drawText(dragLabel, bubble.centerX(), bubble.centerY() + txt.getTextSize() * 0.35f, txt);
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

    // ------------------------------------------------------------------ touch

    private int hit(float x, float y) {
        for (int i = rects.length - 1; i >= 0; i--) if (rects[i].contains(x, y)) return i;
        return -1;
    }

    private int colAt(float x) {
        if (colW <= 0f) return -1;
        float rel = rtl ? areaL + areaWf - x : x - areaL;
        if (rel < 0f) return -1;
        return (int) (rel / colW);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (readOnly) return false;
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = fingerX = x;
                downY = fingerY = y;
                pressIdx = hit(x, y);
                mode = PRESS;
                if (pressIdx >= 0) {
                    RectF r = rects[pressIdx];
                    float zone = Math.min(d16, r.height() * 0.4f);
                    if (y >= r.bottom - zone) {
                        beginDrag(RESIZE);
                        return true;
                    }
                    postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                fingerX = x;
                fingerY = y;
                if (mode == PRESS) {
                    if (Math.abs(x - downX) > touchSlop || Math.abs(y - downY) > touchSlop) {
                        removeCallbacks(longPress);
                        mode = NONE;
                    }
                } else if (mode == MOVE || mode == RESIZE) {
                    updateDrag();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress);
                if (mode == MOVE || mode == RESIZE) {
                    endDrag(true);
                    return true;
                }
                if (mode == PRESS) tap(x, y);
                mode = NONE;
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress);
                if (mode == MOVE || mode == RESIZE) endDrag(false);
                mode = NONE;
                return true;
            default:
                return true;
        }
    }

    private void tap(float x, float y) {
        if (cb == null) return;
        if (pressIdx >= 0 && rects[pressIdx].contains(x, y)) {
            performClick();
            cb.onBlock(blocks.get(pressIdx));
            return;
        }
        if (y < headH) return;
        int k = colAt(x);
        if (k < 0 || k >= days.length) return;
        if (gapA[k] >= 0 && gapRect[k].contains(x, y)) {
            performClick();
            cb.onEmpty(days[k], (gapA[k] + SNAP - 1) / SNAP * SNAP);
            return;
        }
        int m = Math.min(24 * 60 - SNAP, (int) minuteAt(y) / SNAP * SNAP);
        performClick();
        cb.onEmpty(days[k], m);
    }

    private void beginDrag(int m) {
        mode = m;
        dragIdx = pressIdx;
        Block b = blocks.get(dragIdx);
        oDay = b.day;
        oStart = b.start;
        oEnd = b.end;
        grabMin = (int) minuteAt(downY) - oStart;
        grabDY = rects[dragIdx].bottom - downY;
        lastFitCol = -1;
        dragMoved = false;
        dragBad = false;
        dragLabel = Fmt.n(getContext(), b.range(getContext()));
        scrollParent = findScroll();
        ViewParent p = getParent();
        if (p != null) p.requestDisallowInterceptTouchEvent(true);
        if (m == MOVE) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        postOnAnimation(autoScroll);
        invalidate();
    }

    private ScrollView findScroll() {
        ViewParent p = getParent();
        while (p != null) {
            if (p instanceof ScrollView) return (ScrollView) p;
            p = p.getParent();
        }
        return null;
    }

    private void updateDrag() {
        if (dragIdx < 0) return;
        if (!dragMoved) {
            if (Math.abs(fingerX - downX) <= touchSlop && Math.abs(fingerY - downY) <= touchSlop) return;
            dragMoved = true;
        }
        Block b = blocks.get(dragIdx);
        RectF r = rects[dragIdx];
        if (mode == MOVE) {
            int k = Math.max(0, Math.min(days.length - 1, colAt(fingerX)));
            int len = oEnd - oStart;
            int s = Math.round((minuteAt(fingerY) - grabMin) / (float) SNAP) * SNAP;
            s = Math.max(0, Math.min(24 * 60 - len, s));
            b.day = days[k];
            b.start = s;
            b.end = s + len;
            r.set(colL[k] + d2, yOf(s) + d1, colL[k] + colW - d2, yOf(s + len) - d1);
        } else {
            int end = Math.round(minuteAt(fingerY + grabDY) / (float) SNAP) * SNAP;
            end = Math.max(oStart + SNAP, Math.min(24 * 60, end));
            b.end = end;
            r.bottom = yOf(end) - d1;
        }
        fitTexts(dragIdx);
        dragBad = overlapsOther(b);
        dragLabel = Fmt.n(getContext(), b.range(getContext()));
    }

    private boolean overlapsOther(Block b) {
        for (Block o : blocks) {
            if (o != b && Block.overlaps(o, b)) return true;
        }
        return false;
    }

    private void endDrag(boolean commit) {
        removeCallbacks(autoScroll);
        final Context c = getContext();
        int i = dragIdx;
        int m = mode;
        mode = NONE;
        dragIdx = -1;
        if (i < 0) return;
        Block b = blocks.get(i);
        boolean changed = b.day != oDay || b.start != oStart || b.end != oEnd;
        if (commit && changed) {
            Block restore = new Block();
            restore.id = b.id;
            restore.day = oDay;
            restore.start = oStart;
            restore.end = oEnd;
            restore.subjectId = b.subjectId;
            restore.type = b.type;
            restore.note = b.note;
            Block.save(c, b);
            Ui.tick(this);
            col[i] = dayIndex[b.day] >= 0 ? dayIndex[b.day] : col[i];
            Activity a = activity();
            if (a != null) {
                final Block back = restore;
                Ui.undoToast(a, m == RESIZE ? "تغيّرت مدة الجلسة" : "نُقلت الجلسة", () -> Block.save(c, back));
            }
        } else {
            b.day = oDay;
            b.start = oStart;
            b.end = oEnd;
            if (commit && m == RESIZE && !dragMoved && cb != null) {
                relayout();
                performClick();
                cb.onBlock(b);
                return;
            }
        }
        relayout();
    }

    private Activity activity() {
        Context c = getContext();
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
