package com.todo.app;

import android.content.Context;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** StandBy faces for the timer: big digits, ring, tick dial and a dim red night face. */
final class StandByView extends View {
    static final int DIGITAL = 0, RING = 1, DIAL = 2, NIGHT = 3, ROBOT = 4, ANALOG = 5, SAND = 6, PLANT = 7, MINIMAL = 8, IPHONE = 9, COUNT = 10;
    private static final int ORANGE = 0xFFFF9F0A, GREEN = 0xFF30D158, RED = 0xCCFF453A, GREY = 0xFF8E8E93, TRACK = 0x26FFFFFF;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private int style;
    // advanced options (all pushed by StandByActivity from the sb_* keys)
    private int accentColor;          // 0 = the face's own colour
    private Typeface font;            // null = the face's own weight
    private float sizeMul = 1f;
    private int bgMode;               // 0 black, 1 colour, 2 image
    private int bgColor = 0xFF0A84FF;
    private float bgAlpha = 0.35f;
    private Bitmap bgImage;
    private boolean showDate, showRealClock = true;
    private String date = "", taskLine = "";
    private int robotState, robotStreak;
    private RobotArt art;
    private final Path glass = new Path();
    private final Path tmp = new Path();
    private final java.util.TimeZone tz = java.util.TimeZone.getDefault();
    private boolean looping;
    private final long t0 = android.os.SystemClock.uptimeMillis();
    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            looping = false;
            invalidate();
            scheduleLoop();
        }
    };
    private String time = "", label = "", sub = "", clock = "";
    private float progress;
    private float dx, dy;
    private final TextPaint phrasePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint card = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardBox = new RectF();
    private String phrase = "";
    private String target = "";
    private StaticLayout phraseLayout;
    private int phraseLayoutW;
    private float phraseAlpha;
    private ValueAnimator phraseAnim;

    StandByView(Context c) {
        super(c);
        text.setTextAlign(Paint.Align.CENTER);
        small.setTextAlign(Paint.Align.CENTER);
        small.setColor(GREY);
        small.setTextSize(Ui.dpf(c, 17));
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        phrasePaint.setTextSize(Ui.dpf(c, 17));
        phrasePaint.setTypeface(Ui.medium());
    }

    /** The line of the moment shown in a soft card under the face; an empty string hides it. */
    void setPhrase(String p) {
        final String next = p == null ? "" : p;
        if (next.equals(target)) return;
        target = next;
        if (phraseAnim != null) phraseAnim.cancel();
        if (Anim.level(getContext()) == Anim.OFF) {
            phrase = next;
            phraseLayout = null;
            phraseAlpha = next.isEmpty() ? 0f : 1f;
            invalidate();
            return;
        }
        final boolean hadText = !phrase.isEmpty() && phraseAlpha > 0f;
        if (!hadText) {
            phrase = next;
            phraseLayout = null;
            fadePhrase(phraseAlpha, next.isEmpty() ? 0f : 1f, 450, null);
            return;
        }
        fadePhrase(phraseAlpha, 0f, 260, () -> {
            phrase = target;
            phraseLayout = null;
            if (!phrase.isEmpty()) fadePhrase(0f, 1f, 420, null);
        });
    }

    private void fadePhrase(float from, float to, long ms, final Runnable end) {
        phraseAnim = ValueAnimator.ofFloat(from, to);
        phraseAnim.setDuration(ms);
        phraseAnim.addUpdateListener(a -> {
            phraseAlpha = (float) a.getAnimatedValue();
            invalidate();
        });
        if (end != null) {
            phraseAnim.addListener(new android.animation.AnimatorListenerAdapter() {
                private boolean cancelled;

                @Override
                public void onAnimationCancel(android.animation.Animator animation) {
                    cancelled = true;
                }

                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    if (!cancelled) end.run();
                }
            });
        }
        phraseAnim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (phraseAnim != null) phraseAnim.cancel();
        removeCallbacks(loop);
        looping = false;
        super.onDetachedFromWindow();
    }

    private StaticLayout phraseLayout(int width) {
        if (phraseLayout == null || phraseLayoutW != width) {
            phraseLayoutW = width;
            phraseLayout = StaticLayout.Builder.obtain(phrase, 0, phrase.length(), phrasePaint, width)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(2)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .setLineSpacing(0f, 1.1f)
                    .build();
        }
        return phraseLayout;
    }

    int style() {
        return style;
    }

    void setOptions(int accent, Typeface font, float sizeMul, int bgMode, int bgColor, float bgAlpha, boolean showDate, boolean showRealClock) {
        this.accentColor = accent;
        this.font = font;
        this.sizeMul = Math.max(0.5f, Math.min(1.5f, sizeMul));
        this.bgMode = bgMode;
        this.bgColor = bgColor;
        this.bgAlpha = Math.max(0f, Math.min(1f, bgAlpha));
        this.showDate = showDate;
        this.showRealClock = showRealClock;
        invalidate();
    }

    void setBackgroundImage(Bitmap b) {
        bgImage = b;
        invalidate();
    }

    void setExtra(String date, String taskLine) {
        this.date = date == null ? "" : date;
        this.taskLine = taskLine == null ? "" : taskLine;
        invalidate();
    }

    void setRobot(int state, int streak) {
        robotState = state;
        robotStreak = streak;
    }

    private void scheduleLoop() {
        if (looping || style != ROBOT || Anim.level(getContext()) == Anim.OFF || !isAttachedToWindow()) return;
        looping = true;
        postDelayed(loop, robotState == RobotArt.IDLE ? 1000L : (Anim.level(getContext()) == Anim.FULL ? 50L : 120L));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        scheduleLoop();
    }

    private Typeface tf(Typeface d) {
        return font != null ? font : d;
    }

    private int accentOr(int d) {
        return accentColor != 0 ? accentColor : d;
    }

    void setStyle(int s) {
        style = ((s % COUNT) + COUNT) % COUNT;
        invalidate();
        removeCallbacks(loop);
        looping = false;
        scheduleLoop();
    }

    void setData(String time, String label, String sub, String clock, float progress) {
        this.time = time;
        this.label = label;
        this.sub = sub;
        this.clock = clock;
        this.progress = Math.max(0f, Math.min(1f, progress));
        invalidate();
    }

    /** Small drift against screen burn-in. */
    void setShift(float x, float y) {
        dx = x;
        dy = y;
        invalidate();
    }

    private static float baseline(Paint p, float cy) {
        Paint.FontMetrics fm = p.getFontMetrics();
        return cy - (fm.ascent + fm.descent) / 2f;
    }

    private float fit(Canvas c, String s, float cx, float cy, float maxW, float maxSize, int color, Typeface tf) {
        text.setTypeface(tf);
        text.setColor(color);
        text.setTextSize(maxSize * sizeMul);
        float w = text.measureText(s);
        if (w > maxW) text.setTextSize(maxSize * sizeMul * maxW / w);
        c.drawText(s, cx, baseline(text, cy), text);
        return text.getTextSize();
    }

    private int dimC = GREY;

    private int capLines() {
        return (label.isEmpty() ? 0 : 1) + (sub.isEmpty() ? 0 : 1);
    }

    private float capH() {
        return capLines() * Ui.dpf(getContext(), 24) + Ui.dpf(getContext(), 8);
    }

    /** The shared caption under every face: the mode, then the subject, with the same sizes and spacing. */
    private void caption(Canvas c, float cx, float timeY, float timeSize) {
        Context ctx = getContext();
        float y = timeY + timeSize * 0.45f + Ui.dpf(ctx, 16);
        if (!label.isEmpty()) {
            line(c, label, cx, y, dimC, 16);
            y += Ui.dpf(ctx, 24);
        }
        if (!sub.isEmpty()) line(c, sub, cx, y, dimC, 15);
    }

    private void line(Canvas c, String s, float cx, float cy, int color, float sizeDp) {
        small.setColor(color);
        small.setTextSize(Ui.dpf(getContext(), sizeDp));
        c.drawText(s, cx, baseline(small, cy), small);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Context ctx = getContext();
        float cx = w / 2f;
        if (bgMode == 1) {
            card.setStyle(Paint.Style.FILL);
            card.setColor(Ui.alpha(bgColor, Math.round(255 * bgAlpha)));
            c.drawRect(0, 0, w, h, card);
        } else if (bgMode == 2 && bgImage != null) {
            card.setStyle(Paint.Style.FILL);
            card.setAlpha(Math.round(255 * bgAlpha));
            box.set(0, 0, w, h);
            c.drawBitmap(bgImage, null, box, card);
            card.setAlpha(255);
        }
        boolean night = style == NIGHT;
        float padX = Ui.dpf(ctx, 20), padY = Ui.dpf(ctx, 12);
        float cardW = Math.min(w * 0.88f, Ui.dpf(ctx, 560));
        StaticLayout pl = null;
        float reserve = 0f;
        if (!phrase.isEmpty()) {
            pl = phraseLayout((int) (cardW - padX * 2));
            reserve = pl.getHeight() + padY * 2 + Ui.dpf(ctx, 20);
        }
        float k = reserve > 0f ? Math.max(0.6f, (h - reserve) / h) : 1f;
        c.save();
        c.translate(dx, dy);
        c.scale(k, k, cx, 0f);
        int dim = night ? 0x99FF453A : GREY;
        dimC = dim;
        boolean hasDate = showDate && !date.isEmpty();
        if (showRealClock) line(c, clock, cx, h * 0.07f, dim, 18);
        if (hasDate) line(c, date, cx, h * 0.07f + (showRealClock ? Ui.dpf(ctx, 24) : 0f), dim, 14);
        // one content zone shared by every face: below the clock/date, above the task line
        float ctop = (showRealClock || hasDate)
                ? h * 0.07f + (showRealClock && hasDate ? Ui.dpf(ctx, 24) : 0f) + Ui.dpf(ctx, 22) : h * 0.04f;
        float cbot = taskLine.isEmpty() ? h * 0.97f : h * 0.93f - Ui.dpf(ctx, 20);
        float avail = Math.max(Ui.dpf(ctx, 80), cbot - ctop);
        float cyC = (ctop + cbot) / 2f;
        float capH = capH();
        float side = Math.min(w, avail);
        switch (style) {
            case IPHONE: {
                // large bold clock with a rounded widget underneath, like a lock screen
                int tint = accentColor != 0 ? accentColor : 0xFFFFFFFF;
                float sz = fit(c, time, cx, ctop + avail * 0.3f, w * 0.92f, Math.min(h * 0.6f, avail * 0.5f),
                        tint, tf(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)));
                float top = Math.min(ctop + avail * 0.3f + sz * 0.62f, cbot - Ui.dpf(ctx, 64));
                float half = Math.min(w * 0.4f, Ui.dpf(ctx, 170));
                card.setColor(0x1FFFFFFF);
                c.drawRoundRect(cx - half, top, cx + half, top + Ui.dpf(ctx, 60), Ui.dpf(ctx, 22), Ui.dpf(ctx, 22), card);
                line(c, label, cx, top + Ui.dpf(ctx, 22), 0xFFFFFFFF, 15);
                float left = cx - half + Ui.dpf(ctx, 20), span = 2 * half - Ui.dpf(ctx, 40), y = top + Ui.dpf(ctx, 44);
                card.setColor(TRACK);
                c.drawRoundRect(left, y, left + span, y + Ui.dpf(ctx, 5), Ui.dpf(ctx, 3), Ui.dpf(ctx, 3), card);
                card.setColor(accentOr(ORANGE));
                c.drawRoundRect(left, y, left + span * progress, y + Ui.dpf(ctx, 5), Ui.dpf(ctx, 3), Ui.dpf(ctx, 3), card);
                break;
            }
            case ROBOT: {
                float r = Math.min(side * 0.34f, (avail - capH) / 2.8f);
                float cy0 = ctop + (avail - (2.8f * r + capH)) / 2f + 1.1f * r;
                drawRobot(c, cx, cy0, r);
                break;
            }
            case ANALOG: {
                float r = Math.min(side * 0.36f, (avail - capH) / 2.6f);
                float cy0 = ctop + (avail - (2.6f * r + capH)) / 2f + r;
                drawAnalog(c, ctx, cx, cy0, r);
                break;
            }
            case SAND: {
                float r = Math.min(side * 0.34f, (avail - capH) / 2.85f);
                float cy0 = ctop + (avail - (2.85f * r + capH)) / 2f + 1.05f * r;
                drawSand(c, ctx, cx, cy0, r);
                break;
            }
            case PLANT: {
                float r = Math.min(side * 0.34f, (avail - capH) / 2.55f);
                float cy0 = ctop + (avail - (2.55f * r + capH)) / 2f + 1.45f * r;
                drawPlant(c, ctx, cx, cy0, r);
                break;
            }
            case MINIMAL: {
                float ty = cyC - capH / 2f;
                float sz = fit(c, time, cx, ty, w * 0.9f, Math.min(h * 0.6f, avail * 0.55f), accentColor != 0 ? accentColor : 0xFFFFFFFF, tf(Ui.thin()));
                caption(c, cx, ty, sz);
                break;
            }
            case RING: {
                float tail = Ui.dpf(ctx, 44);
                float r = Math.min(side * 0.34f, (avail - tail) / 2.32f);
                float cy0 = ctop + (avail - (2.32f * r + tail)) / 2f + 1.16f * r;
                float sw = r * 0.16f;
                stroke.setStrokeWidth(sw);
                box.set(cx - r, cy0 - r, cx + r, cy0 + r);
                stroke.setColor(TRACK);
                c.drawCircle(cx, cy0, r, stroke);
                stroke.setColor(accentOr(ORANGE));
                float sweep = 360f * (1f - progress);
                if (sweep > 0.5f) c.drawArc(box, -90f, sweep, false, stroke);
                fit(c, time, cx, cy0 - r * 0.06f, r * 1.5f, r * 0.62f, 0xFFFFFFFF, tf(Ui.light()));
                line(c, label, cx, cy0 + r * 0.42f, dim, 16);
                line(c, sub, cx, cy0 + r + sw + Ui.dpf(ctx, 18), dim, 15);
                break;
            }
            case DIAL: {
                float tail = Ui.dpf(ctx, 44);
                float r = Math.min(side * 0.38f, (avail - tail) / 2f);
                float cy0 = ctop + (avail - (2f * r + tail)) / 2f + r;
                int lit = Math.round(60f * (1f - progress));
                stroke.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < 60; i++) {
                    double a = Math.toRadians(i * 6 - 90);
                    boolean big = i % 5 == 0;
                    float len = r * (big ? 0.13f : 0.07f);
                    stroke.setStrokeWidth(Ui.dpf(ctx, big ? 3.2f : 2f));
                    stroke.setColor(i < lit ? accentOr(ORANGE) : TRACK);
                    float x1 = cx + (float) Math.cos(a) * (r - len), y1 = cy0 + (float) Math.sin(a) * (r - len);
                    float x2 = cx + (float) Math.cos(a) * r, y2 = cy0 + (float) Math.sin(a) * r;
                    c.drawLine(x1, y1, x2, y2, stroke);
                }
                fit(c, time, cx, cy0 - r * 0.04f, r * 1.2f, r * 0.5f, 0xFFFFFFFF, tf(Ui.thin()));
                line(c, label, cx, cy0 + r * 0.34f, dim, 16);
                line(c, sub, cx, cy0 + r + Ui.dpf(ctx, 26), dim, 15);
                break;
            }
            default: {
                int color = night ? RED : accentOr(ORANGE);
                fit(c, time, cx, cyC - avail * 0.02f, w * 0.88f, avail * 0.55f, color, tf(night ? Ui.light() : Ui.thin()));
                line(c, label, cx, cyC - avail * 0.27f, dim, 20);
                float bw = Math.min(w * 0.5f, Ui.dpf(ctx, 360));
                float by = cyC + avail * 0.27f;
                stroke.setStrokeWidth(Ui.dpf(ctx, 6));
                stroke.setColor(night ? 0x33FF453A : TRACK);
                c.drawLine(cx - bw / 2, by, cx + bw / 2, by, stroke);
                stroke.setColor(color);
                float len = bw * (1f - progress);
                if (len > 1f) c.drawLine(cx - bw / 2, by, cx - bw / 2 + len, by, stroke);
                line(c, sub, cx, by + Ui.dpf(ctx, 30), dim, 16);
                break;
            }
        }
        if (!taskLine.isEmpty()) line(c, taskLine, cx, h * 0.95f, dim, 15);
        c.restore();
        if (pl != null && phraseAlpha > 0.01f) {
            float cardH = pl.getHeight() + padY * 2;
            float top = h - Ui.dpf(ctx, 14) - cardH;
            cardBox.set(cx - cardW / 2f + dx, top + dy, cx + cardW / 2f + dx, top + cardH + dy);
            int a = Math.round(255 * phraseAlpha);
            card.setStyle(Paint.Style.FILL);
            card.setColor((night ? 0x14FF453A : 0x1AFFFFFF) & 0x00FFFFFF | (Math.round(((night ? 0x14 : 0x1A)) * phraseAlpha) << 24));
            c.drawRoundRect(cardBox, Ui.dpf(ctx, 20), Ui.dpf(ctx, 20), card);
            card.setStyle(Paint.Style.STROKE);
            card.setStrokeWidth(Ui.hairPx(ctx));
            card.setColor((night ? 0x44FF453A : 0x33FFFFFF) & 0x00FFFFFF | (Math.round((night ? 0x44 : 0x33) * phraseAlpha) << 24));
            c.drawRoundRect(cardBox, Ui.dpf(ctx, 20), Ui.dpf(ctx, 20), card);
            card.setStyle(Paint.Style.FILL);
            card.setColor((night ? RED : ORANGE) & 0x00FFFFFF | (a << 24));
            float bw = Ui.dpf(ctx, 22), bh = Ui.dpf(ctx, 3);
            c.drawRoundRect(cx + dx - bw / 2f, cardBox.top + Ui.dpf(ctx, 7), cx + dx + bw / 2f, cardBox.top + Ui.dpf(ctx, 7) + bh, bh, bh, card);
            phrasePaint.setColor((night ? 0xFFFF6A5F : 0xFFFFFFFF) & 0x00FFFFFF | (Math.round(0xE6 * phraseAlpha) << 24));
            c.save();
            c.translate(cardBox.left + padX, cardBox.top + padY + Ui.dpf(ctx, 3));
            pl.draw(c);
            c.restore();
        }
    }

    private void drawRobot(Canvas c, float cx, float cy, float r) {
        if (art == null) art = new RobotArt(getContext());
        float t = Anim.level(getContext()) == Anim.OFF ? 0f : (android.os.SystemClock.uptimeMillis() - t0) / 1000f;
        float sw = r * 0.1f;
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(sw);
        box.set(cx - r, cy - r * 1.1f, cx + r, cy + r * 0.9f);
        stroke.setColor(TRACK);
        c.drawArc(box, 0f, 360f, false, stroke);
        stroke.setColor(accentOr(ORANGE));
        float sweep = 360f * (1f - progress);
        if (sweep > 0.5f) c.drawArc(box, -90f, sweep, false, stroke);
        int ch = RobotArt.clamp(Store.i(getContext(), "robot_char", 0));
        art.draw(c, cx, cy - r * 0.1f, r * 1.3f, t, robotState, ch, robotStreak, Store.i(getContext(), "accessories", 0), 0f);
        float ty = cy + r * 1.3f;
        float sz = fit(c, time, cx, ty, r * 1.6f, r * 0.34f, 0xFFFFFFFF, tf(Ui.light()));
        caption(c, cx, ty, sz);
    }

    private void drawAnalog(Canvas c, Context ctx, float cx, float cy, float r) {
        float sw = r * 0.06f;
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(sw);
        stroke.setColor(TRACK);
        c.drawCircle(cx, cy, r, stroke);
        box.set(cx - r, cy - r, cx + r, cy + r);
        stroke.setColor(accentOr(ORANGE));
        float sweep = 360f * (1f - progress);
        if (sweep > 0.5f) c.drawArc(box, -90f, sweep, false, stroke);
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(i * 30 - 90);
            stroke.setStrokeWidth(Ui.dpf(ctx, i % 3 == 0 ? 3f : 1.8f));
            stroke.setColor(0x88FFFFFF);
            float in = r * (i % 3 == 0 ? 0.80f : 0.86f), out = r * 0.92f;
            c.drawLine(cx + (float) Math.cos(a) * in, cy + (float) Math.sin(a) * in, cx + (float) Math.cos(a) * out, cy + (float) Math.sin(a) * out, stroke);
        }
        long now = System.currentTimeMillis();
        long local = now + tz.getOffset(now);
        float sec = (local / 1000L) % 60L;
        float min = ((local / 60000L) % 60L) + sec / 60f;
        float hr = ((local / 3600000L) % 12L) + min / 60f;
        hand(c, cx, cy, hr * 30f, r * 0.5f, Ui.dpf(ctx, 5f), 0xFFFFFFFF);
        hand(c, cx, cy, min * 6f, r * 0.72f, Ui.dpf(ctx, 3.5f), 0xFFFFFFFF);
        hand(c, cx, cy, sec * 6f, r * 0.8f, Ui.dpf(ctx, 1.8f), accentOr(ORANGE));
        card.setStyle(Paint.Style.FILL);
        card.setColor(accentOr(ORANGE));
        c.drawCircle(cx, cy, r * 0.045f, card);
        float ty = cy + r * 1.28f;
        float sz = fit(c, time, cx, ty, r * 1.2f, r * 0.3f, 0xFFFFFFFF, tf(Ui.light()));
        caption(c, cx, ty, sz);
    }

    private void hand(Canvas c, float cx, float cy, float deg, float len, float width, int color) {
        double a = Math.toRadians(deg - 90f);
        stroke.setStrokeWidth(width);
        stroke.setColor(color);
        c.drawLine(cx, cy, cx + (float) Math.cos(a) * len, cy + (float) Math.sin(a) * len, stroke);
    }

    private void drawSand(Canvas c, Context ctx, float cx, float cy, float r) {
        float half = r * 1.05f, wd = r * 0.7f;
        glass.reset();
        glass.moveTo(cx - wd, cy - half);
        glass.lineTo(cx + wd, cy - half);
        glass.lineTo(cx + r * 0.05f, cy);
        glass.lineTo(cx + wd, cy + half);
        glass.lineTo(cx - wd, cy + half);
        glass.lineTo(cx - r * 0.05f, cy);
        glass.close();
        stroke.setStrokeWidth(Ui.dpf(ctx, 3f));
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setColor(0x66FFFFFF);
        c.drawPath(glass, stroke);
        float remain = 1f - progress;
        card.setStyle(Paint.Style.FILL);
        card.setColor(accentOr(ORANGE));
        c.save();
        c.clipPath(glass);
        c.drawRect(cx - wd, cy - half * remain, cx + wd, cy, card);          // top sand
        c.drawRect(cx - wd, cy + half * (1f - progress), cx + wd, cy + half, card); // bottom pile
        c.restore();
        if (progress > 0f && progress < 1f) {
            stroke.setStrokeWidth(Ui.dpf(ctx, 2f));
            stroke.setColor(accentOr(ORANGE));
            c.drawLine(cx, cy, cx, cy + half * (1f - progress), stroke);
        }
        float ty = cy + half + r * 0.4f;
        float sz = fit(c, time, cx, ty, r * 1.3f, r * 0.34f, 0xFFFFFFFF, tf(Ui.light()));
        caption(c, cx, ty, sz);
    }

    private void drawPlant(Canvas c, Context ctx, float cx, float cy, float r) {
        float potTop = cy + r * 0.7f;
        card.setStyle(Paint.Style.FILL);
        card.setColor(0xFFB5651D);
        tmp.reset();
        tmp.moveTo(cx - r * 0.3f, potTop);
        tmp.lineTo(cx + r * 0.3f, potTop);
        tmp.lineTo(cx + r * 0.22f, potTop + r * 0.34f);
        tmp.lineTo(cx - r * 0.22f, potTop + r * 0.34f);
        tmp.close();
        c.drawPath(tmp, card);
        float grow = Math.max(0.04f, progress);
        float top = potTop - r * 1.5f * grow;
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(Ui.dpf(ctx, 5f));
        stroke.setColor(accentOr(GREEN));
        c.drawLine(cx, potTop, cx, top, stroke);
        int leaves = (int) (progress * 6f);
        card.setColor(accentOr(GREEN));
        for (int i = 0; i < leaves; i++) {
            float y = potTop - (r * 1.5f * grow) * (i + 1f) / (leaves + 1f);
            float side = i % 2 == 0 ? 1f : -1f;
            box.set(cx + (side > 0 ? 0 : -r * 0.34f), y - r * 0.08f, cx + (side > 0 ? r * 0.34f : 0), y + r * 0.08f);
            c.drawOval(box, card);
        }
        if (progress >= 0.98f) {
            card.setColor(0xFFFF2D55);
            c.drawCircle(cx, top - r * 0.05f, r * 0.16f, card);
            card.setColor(0xFFFFD60A);
            c.drawCircle(cx, top - r * 0.05f, r * 0.06f, card);
        }
        float ty = cy - r * 1.25f;
        fit(c, time, cx, ty, r * 1.4f, r * 0.34f, 0xFFFFFFFF, tf(Ui.light()));
        float cy2 = potTop + r * 0.34f + Ui.dpf(ctx, 14);
        if (!label.isEmpty()) {
            line(c, label, cx, cy2, dimC, 16);
            cy2 += Ui.dpf(ctx, 24);
        }
        if (!sub.isEmpty()) line(c, sub, cx, cy2, dimC, 15);
    }
}
