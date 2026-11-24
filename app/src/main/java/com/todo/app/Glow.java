package com.todo.app;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Soft colour glow used behind the welcome and setup screens. The tint cross-fades when the page changes and the
 * light drifts slowly. Drawn with stacked translucent circles, so there is no shader or allocation while drawing.
 */
final class Glow extends View {
    private static final int LAYERS = 12;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArgbEvaluator evaluator = new ArgbEvaluator();
    private final ValueAnimator drift = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
    private ValueAnimator fade;
    private final int layerAlpha;
    private final boolean animated;
    private int tint;
    private float phase;

    Glow(Context c, int initialTint) {
        super(c);
        tint = initialTint;
        layerAlpha = Appearance.isNight(c) ? 7 : 5;
        animated = Anim.level(c) == Anim.FULL;
        drift.setDuration(9000L);
        drift.setRepeatCount(ValueAnimator.INFINITE);
        drift.setInterpolator(new LinearInterpolator());
        drift.addUpdateListener(a -> {
            phase = (Float) a.getAnimatedValue();
            if (isShown()) invalidate();
        });
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setTint(int color) {
        if (fade != null) fade.cancel();
        if (Anim.level(getContext()) == Anim.OFF) {
            tint = color;
            invalidate();
            return;
        }
        fade = ValueAnimator.ofObject(evaluator, tint, color);
        fade.setDuration(Anim.D_LONG);
        fade.addUpdateListener(a -> {
            tint = (Integer) a.getAnimatedValue();
            if (isShown()) invalidate();
        });
        fade.start();
    }

    /** Drifts only while attached, visible and focused; paused otherwise. */
    private void sync() {
        if (!animated) return;
        boolean on = isAttachedToWindow() && isShown() && hasWindowFocus();
        if (on) {
            if (!drift.isStarted()) drift.start();
            else if (drift.isPaused()) drift.resume();
        } else if (drift.isRunning()) {
            drift.pause();
        }
    }

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        sync();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        sync();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        sync();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        sync();
    }

    @Override
    protected void onDetachedFromWindow() {
        drift.cancel();
        if (fade != null) fade.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float cx = w * 0.5f + (float) Math.sin(phase) * w * 0.06f;
        float cy = h * 0.30f + (float) Math.cos(phase) * h * 0.02f;
        float max = Math.max(w, h) * 0.62f;
        paint.setColor(Ui.alpha(tint, layerAlpha));
        for (int i = 0; i < LAYERS; i++) {
            float r = max * (1f - i / (float) LAYERS);
            c.drawCircle(cx, cy, r, paint);
        }
        float bx = w * 0.5f - (float) Math.sin(phase) * w * 0.05f;
        float by = h * 1.0f;
        float bmax = w * 0.7f;
        for (int i = 0; i < LAYERS / 2; i++) {
            float r = bmax * (1f - i / (float) (LAYERS / 2));
            c.drawCircle(bx, by, r, paint);
        }
    }
}
