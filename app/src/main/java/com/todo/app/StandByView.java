package com.todo.app;

import android.content.Context;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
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
    static final int DIGITAL = 0, RING = 1, DIAL = 2, NIGHT = 3, COUNT = 4;
    private static final int ORANGE = 0xFFFF9F0A, GREEN = 0xFF30D158, RED = 0xCCFF453A, GREY = 0xFF8E8E93, TRACK = 0x26FFFFFF;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private int style;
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

    void setStyle(int s) {
        style = ((s % COUNT) + COUNT) % COUNT;
        invalidate();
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

    private void fit(Canvas c, String s, float cx, float cy, float maxW, float maxSize, int color, Typeface tf) {
        text.setTypeface(tf);
        text.setColor(color);
        text.setTextSize(maxSize);
        float w = text.measureText(s);
        if (w > maxW) text.setTextSize(maxSize * maxW / w);
        c.drawText(s, cx, baseline(text, cy), text);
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
        float cx = w / 2f, cy = h / 2f;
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
        line(c, clock, cx, h * 0.07f, dim, 18);
        switch (style) {
            case RING: {
                float r = Math.min(w, h) * 0.34f;
                float sw = r * 0.16f;
                stroke.setStrokeWidth(sw);
                box.set(cx - r, cy - r, cx + r, cy + r);
                stroke.setColor(TRACK);
                c.drawCircle(cx, cy, r, stroke);
                stroke.setColor(GREEN);
                float sweep = 360f * (1f - progress);
                if (sweep > 0.5f) c.drawArc(box, -90f, sweep, false, stroke);
                fit(c, time, cx, cy - r * 0.06f, r * 1.5f, r * 0.62f, 0xFFFFFFFF, Ui.light());
                line(c, label, cx, cy + r * 0.42f, GREY, 16);
                line(c, sub, cx, cy + r + sw + Ui.dpf(ctx, 26), GREY, 15);
                break;
            }
            case DIAL: {
                float r = Math.min(w, h) * 0.38f;
                int lit = Math.round(60f * (1f - progress));
                stroke.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < 60; i++) {
                    double a = Math.toRadians(i * 6 - 90);
                    boolean big = i % 5 == 0;
                    float len = r * (big ? 0.13f : 0.07f);
                    stroke.setStrokeWidth(Ui.dpf(ctx, big ? 3.2f : 2f));
                    stroke.setColor(i < lit ? ORANGE : TRACK);
                    float x1 = cx + (float) Math.cos(a) * (r - len), y1 = cy + (float) Math.sin(a) * (r - len);
                    float x2 = cx + (float) Math.cos(a) * r, y2 = cy + (float) Math.sin(a) * r;
                    c.drawLine(x1, y1, x2, y2, stroke);
                }
                fit(c, time, cx, cy - r * 0.04f, r * 1.2f, r * 0.5f, 0xFFFFFFFF, Ui.thin());
                line(c, label, cx, cy + r * 0.34f, GREY, 16);
                line(c, sub, cx, cy + r + Ui.dpf(ctx, 34), GREY, 15);
                break;
            }
            default: {
                int color = night ? RED : ORANGE;
                fit(c, time, cx, cy - h * 0.02f, w * 0.88f, h * 0.55f, color, night ? Ui.light() : Ui.thin());
                line(c, label, cx, cy - h * 0.24f, dim, 20);
                float bw = Math.min(w * 0.5f, Ui.dpf(ctx, 360));
                float by = cy + h * 0.24f;
                stroke.setStrokeWidth(Ui.dpf(ctx, 6));
                stroke.setColor(night ? 0x33FF453A : TRACK);
                c.drawLine(cx - bw / 2, by, cx + bw / 2, by, stroke);
                stroke.setColor(color);
                float len = bw * (1f - progress);
                if (len > 1f) c.drawLine(cx - bw / 2, by, cx - bw / 2 + len, by, stroke);
                line(c, sub, cx, by + Ui.dpf(ctx, 34), dim, 16);
                break;
            }
        }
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
}
