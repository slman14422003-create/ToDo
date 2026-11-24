package com.todo.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

/** The motion language of the app: iOS ease curves and a soft damped spring (about 7% overshoot, settles quickly). */
final class Anim {
    private Anim() {
    }

    /** Navigation / sheet curve: fast start, long soft landing. */
    static final PathInterpolator OUT = new PathInterpolator(0.32f, 0.72f, 0f, 1f);
    /** Leaving curve. */
    static final PathInterpolator IN = new PathInterpolator(0.42f, 0f, 1f, 1f);
    /** Damped spring: 1 - e^(-7.5t) * cos(9t). */
    static final TimeInterpolator SPRING = t -> t >= 1f ? 1f : (float) (1.0 - Math.exp(-7.5 * t) * Math.cos(9.0 * t));

    /** One duration scale for the whole app. */
    static final long D_TAP = 120, D_SHORT = 220, D_MED = 420, D_LONG = 600;

    /** Tap effect of an icon, chosen by what the icon shows: refresh spins, bells wiggle, bookmarks pop, share lifts... */
    static void icon(View v, int res) {
        if (v == null || res == 0) return;
        String n;
        try {
            n = v.getResources().getResourceEntryName(res);
        } catch (Exception e) {
            n = "";
        }
        final float d = Ui.dpf(v.getContext(), 1);
        v.animate().cancel();
        v.setRotation(0f);
        v.setTranslationX(0f);
        v.setTranslationY(0f);
        if (n.contains("refresh") || n.contains("repeat") || n.contains("sync")) {
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ROTATION, 0f, 360f);
            a.setDuration(D_LONG + 140);
            a.setInterpolator(OUT);
            a.start();
        } else if (n.contains("bell") || n.contains("alarm") || n.contains("timer") || n.contains("clock") || n.contains("bedtime") || n.contains("moon")) {
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ROTATION, 0f, 16f, -14f, 10f, -6f, 0f);
            a.setDuration(D_LONG + 100);
            a.start();
        } else if (n.contains("sliders") || n.contains("settings") || n.contains("gear") || n.contains("palette") || n.contains("more")) {
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ROTATION, 0f, 90f, 0f);
            a.setDuration(D_LONG);
            a.setInterpolator(OUT);
            a.start();
        } else if (n.contains("plus") || n.equals("ic_x") || n.contains("close") || n.contains("add")) {
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ROTATION, 0f, 90f);
            a.setDuration(D_MED);
            a.setInterpolator(OUT);
            a.start();
        } else if (n.contains("share") || n.contains("upload") || n.contains("download")) {
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, 0f, -5f * d, 0f);
            a.setDuration(D_MED);
            a.setInterpolator(SPRING);
            a.start();
        } else if (n.contains("play") || n.contains("sound") || n.contains("volume") || n.contains("mic") || n.contains("vibrate")) {
            v.setScaleX(1f);
            v.setScaleY(1f);
            v.animate().scaleX(1.22f).scaleY(1.22f).setDuration(D_TAP).withEndAction(
                    () -> v.animate().scaleX(1f).scaleY(1f).setDuration(D_MED).setInterpolator(SPRING).start()).start();
        } else {
            bounce(v);
        }
    }

    /** Quick scale pulse for a value that just changed (counters). */
    static void pulse(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(1f);
        v.setTranslationY(0f);
        v.setScaleX(1.08f);
        v.setScaleY(1.08f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(D_MED).setInterpolator(SPRING).start();
    }

    /** Icon "pop" when a tab becomes selected. */
    static void bounce(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setScaleX(0.78f);
        v.setScaleY(0.78f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(D_LONG).setInterpolator(SPRING).start();
    }

    /** A view appears with a small spring zoom. */
    static void popIn(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setScaleX(0.9f);
        v.setScaleY(0.9f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(D_MED).setInterpolator(SPRING).withLayer().start();
    }

    /** A view rises from below and settles. */
    static void riseIn(View v, float fromDp, long delay) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(Ui.dpf(v.getContext(), fromDp));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(D_LONG).setInterpolator(SPRING).withLayer().start();
    }

    // ------------------------------------------------------------------ motion level (weak devices)

    /** Settings values stored under the "motion" key. */
    static final int MOTION_AUTO = 0, MOTION_FULL = 1, MOTION_LITE = 2, MOTION_OFF = 3;
    /** What the helpers actually do: nothing, short and cheap, or the complete language. */
    static final int OFF = 0, LITE = 1, FULL = 2;

    private static int hardware = -1;

    /** Current motion level: the user's choice, or (auto) decided by the device, the battery saver and the system scale. */
    static int level(Context c) {
        int pref = Store.i(c, "motion", MOTION_AUTO);
        if (pref == MOTION_OFF) return OFF;
        if (pref == MOTION_FULL) return FULL;
        if (pref == MOTION_LITE) return LITE;
        try {
            if (Settings.Global.getFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) return OFF;
        } catch (Throwable ignored) {
        }
        if (hardware < 0) hardware = weakHardware(c) ? LITE : FULL;
        if (hardware == FULL) {
            try {
                PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
                if (pm != null && pm.isPowerSaveMode()) return LITE;
            } catch (Throwable ignored) {
            }
        }
        return hardware;
    }

    /** Call after the motion setting changed. */
    static void resetLevel() {
        hardware = -1;
    }

    private static boolean weakHardware(Context c) {
        if (Build.VERSION.SDK_INT < 26) return true;
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null && (am.isLowRamDevice() || am.getMemoryClass() <= 128)) return true;
        } catch (Throwable ignored) {
        }
        return Runtime.getRuntime().availableProcessors() <= 4 && Build.VERSION.SDK_INT < 29;
    }

    /** A duration shortened on weak devices. */
    static long dur(Context c, long d) {
        return level(c) == FULL ? d : Math.round(d * 0.6);
    }

    // ------------------------------------------------------------------ screen entrance helpers

    /** Runs r right before the next frame, after layout, so views can be prepared without a visible flash. */
    static void beforeDraw(final View v, final Runnable r) {
        if (v == null || r == null) return;
        final ViewTreeObserver o = v.getViewTreeObserver();
        if (!o.isAlive()) {
            r.run();
            return;
        }
        o.addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                ViewTreeObserver cur = v.getViewTreeObserver();
                if (cur.isAlive()) cur.removeOnPreDrawListener(this);
                r.run();
                return true;
            }
        });
    }

    /**
     * Children of a container rise and fade in one after another. Only alpha and translation move (no layout, no
     * allocation per frame) and only the first few visible children take part, so long lists cost nothing extra.
     */
    static void stagger(final ViewGroup parent) {
        stagger(parent, 0L);
    }

    static void stagger(final ViewGroup parent, final long baseDelay) {
        if (parent == null) return;
        final Context c = parent.getContext();
        final int lv = level(c);
        if (lv == OFF) return;
        beforeDraw(parent, () -> {
            int max = lv == FULL ? 9 : 4;
            long step = lv == FULL ? 36L : 22L;
            long dur = lv == FULL ? D_MED : D_SHORT;
            float rise = Ui.dpf(c, lv == FULL ? 16f : 8f);
            int n = 0;
            for (int i = 0; i < parent.getChildCount() && n <= max; i++) {
                View ch = parent.getChildAt(i);
                if (ch.getVisibility() != View.VISIBLE) continue;
                ch.animate().cancel();
                ch.setAlpha(0f);
                ch.setTranslationY(rise);
                ch.animate().alpha(1f).translationY(0f).setStartDelay(baseDelay + n * step)
                        .setDuration(dur).setInterpolator(OUT).withLayer().start();
                n++;
            }
        });
    }

    /** A progress fill grows from its start edge (works in both text directions). */
    static void fillX(final View fill) {
        if (fill == null || level(fill.getContext()) == OFF) return;
        beforeDraw(fill, () -> {
            boolean rtl = fill.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            fill.setPivotX(rtl ? fill.getWidth() : 0f);
            fill.setScaleX(0f);
            fill.animate().cancel();
            fill.animate().scaleX(1f).setStartDelay(160).setDuration(dur(fill.getContext(), D_LONG + 200)).setInterpolator(OUT).start();
        });
    }

    interface IntText {
        CharSequence of(int value);
    }

    /** Shows a number counting up to its value; weak devices and "off" show the final text at once. */
    static void countUp(final TextView tv, final int to, final IntText fmt) {
        if (tv == null) return;
        if (to <= 0 || level(tv.getContext()) != FULL) {
            tv.setText(fmt.of(to));
            return;
        }
        tv.setText(fmt.of(0));
        ValueAnimator a = ValueAnimator.ofInt(0, to);
        a.setStartDelay(160);
        a.setDuration(D_LONG + 400);
        a.setInterpolator(OUT);
        a.addUpdateListener(x -> tv.setText(fmt.of((Integer) x.getAnimatedValue())));
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator an) {
                tv.setText(fmt.of(to));
            }
        });
        a.start();
    }

    /** The tick of a task that was just finished pops like a spring. */
    static void checkPop(View v) {
        if (v == null || level(v.getContext()) == OFF) return;
        v.animate().cancel();
        v.setScaleX(0.55f);
        v.setScaleY(0.55f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(D_LONG).setInterpolator(SPRING).start();
    }

    /** A quick horizontal shake for a field that cannot be saved as it is. */
    static void shake(View v) {
        if (v == null || level(v.getContext()) == OFF) return;
        float d = Ui.dpf(v.getContext(), 7);
        v.animate().cancel();
        ObjectAnimator a = ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0f, -d, d, -d * 0.7f, d * 0.5f, 0f);
        a.setDuration(D_MED);
        a.start();
    }
}
