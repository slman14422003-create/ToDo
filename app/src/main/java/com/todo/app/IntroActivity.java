package com.todo.app;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A 30 second welcome: six slides of five seconds, each with a looping animated scene. The thin bars on top fill
 * like a story, a tap goes to the next slide, and "تخطي" is always one tap away.
 */
public class IntroActivity extends BaseActivity {
    private static final long SLIDE_MS = 5000L;

    private static final int[] SCENES = {Scene.LOGO, Scene.SUBJECTS, Scene.WEEK, Scene.FOCUS, Scene.TASKS, Scene.ALERTS};
    private static final String[] TITLES = {
            "أهلاً فيك بـ ToDo",
            "ابدأ بموادّك",
            "برنامجك ينبني لحاله",
            "ركّز بجلسات قصيرة",
            "ما تنسى أي مهمة",
            "تنبيهات بوقتها"};
    private static final String[] BODIES = {
            "رفيقك بالدراسة: بينظّم وقتك، وبيذكّرك، وبيساعدك تركّز.",
            "أضف موادّك وحدّد صعوبة كل وحدة. المواد الصعبة بتاخد وقت دراسة أكتر.",
            "اختار أيام ووقت دراستك، وبضغطة وحدة بينبني جدول أسبوعك. وبتعدّل عليه متل ما بدك.",
            "مؤقت بجلسات قصيرة وراحات بينها، ووضع صارم بيمنعك من التشتت.",
            "سجّل مهامك وواجباتك وربطها بالمادة، واشطبها أول بأول.",
            "بيذكّرك قبل كل جلسة وقبل الامتحانات، حتى ما يفوتك شي."};

    private Scene scene;
    private TextView title, body, next, skip;
    private LinearLayout cta;
    private final Bar[] bars = new Bar[SCENES.length];
    private ValueAnimator timer;
    private int index = -1;

    @Override
    protected int transition() {
        return ZOOM;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // marked as seen right away, so a crash or a back press never traps the student in the intro
        Store.putB(this, "intro_done", true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.bg));
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 20));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout barRow = new LinearLayout(this);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < bars.length; i++) {
            bars[i] = new Bar(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 4), 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(this, 5));
            barRow.addView(bars[i], lp);
        }
        top.addView(barRow, new LinearLayout.LayoutParams(0, -2, 1f));
        skip = Ui.text(this, "تخطي", 16, R.color.accent);
        skip.setTypeface(Ui.medium());
        skip.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), 0, Ui.dp(this, 10));
        skip.setOnClickListener(v -> finish());
        top.addView(skip);
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        scene = new Scene(this, SCENES[0]);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1f);
        sl.topMargin = Ui.dp(this, 10);
        root.addView(scene, sl);

        title = Ui.text(this, "", 28, R.color.text_primary);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        body = Ui.text(this, "", 17, R.color.text_secondary);
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(0f, 1.15f);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = Ui.dp(this, 10);
        bl.bottomMargin = Ui.dp(this, 20);
        bl.setMarginStart(Ui.dp(this, 8));
        bl.setMarginEnd(Ui.dp(this, 8));
        body.setMinLines(3);
        root.addView(body, bl);

        next = Forms.primary(this, "التالي", v -> go(index + 1));
        ((LinearLayout.LayoutParams) next.getLayoutParams()).setMargins(0, 0, 0, 0);
        root.addView(next);

        cta = new LinearLayout(this);
        cta.setOrientation(LinearLayout.VERTICAL);
        LinearLayout goalGroup = Ui.group(this);
        goalGroup.addView(new Forms.Stepper(this, "هدف الدراسة اليومي", Store.i(this, "goal_min", 120), 15, 600, 15, "دقيقة",
                v -> Store.putI(this, "goal_min", v)).view);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
        gl.bottomMargin = Ui.dp(this, 12);
        cta.addView(goalGroup, gl);
        TextView build = Forms.primary(this, "ابدأ ببرنامجك", v -> {
            finish();
            startActivity(new Intent(this, WizardActivity.class));
        });
        ((LinearLayout.LayoutParams) build.getLayoutParams()).setMargins(0, 0, 0, 0);
        cta.addView(build);
        TextView enter = Forms.button(this, "ادخل التطبيق", false, v -> finish());
        ((LinearLayout.LayoutParams) enter.getLayoutParams()).setMargins(0, Ui.dp(this, 10), 0, 0);
        cta.addView(enter);
        cta.setVisibility(View.GONE);
        root.addView(cta, new LinearLayout.LayoutParams(-1, -2));

        // tapping the scene moves on, like a story
        scene.setOnClickListener(v -> go(index + 1));

        setContentView(root);
        go(0);
    }

    private void go(int i) {
        if (i < 0) i = 0;
        if (i >= SCENES.length) {
            // the last slide stays until the student chooses
            return;
        }
        if (timer != null) timer.cancel();
        index = i;
        for (int k = 0; k < bars.length; k++) bars[k].set(k < i ? 1f : 0f);
        scene.setKind(SCENES[i]);
        title.setText(TITLES[i]);
        body.setText(BODIES[i]);
        Ui.enter(scene, 0);
        Ui.enter(title, 1);
        Ui.enter(body, 2);
        boolean last = i == SCENES.length - 1;
        next.setVisibility(last ? View.GONE : View.VISIBLE);
        cta.setVisibility(last ? View.VISIBLE : View.GONE);
        skip.setVisibility(last ? View.INVISIBLE : View.VISIBLE);

        final int slide = i;
        timer = ValueAnimator.ofFloat(0f, 1f);
        timer.setDuration(SLIDE_MS);
        timer.setInterpolator(new LinearInterpolator());
        timer.addUpdateListener(a -> bars[slide].set((Float) a.getAnimatedValue()));
        timer.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!cancelled && slide == index) go(slide + 1);
            }
        });
        timer.start();
    }

    @Override
    protected void onPause() {
        if (timer != null) timer.pause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (timer != null && timer.isPaused()) timer.resume();
    }

    @Override
    protected void onDestroy() {
        if (timer != null) timer.cancel();
        super.onDestroy();
    }

    /** One thin story bar. */
    private static final class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float frac;

        Bar(android.content.Context c) {
            super(c);
        }

        void set(float f) {
            frac = f;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setColor(Ui.color(getContext(), R.color.neutral_soft));
            r.set(0, 0, w, h);
            c.drawRoundRect(r, h / 2f, h / 2f, p);
            if (frac <= 0f) return;
            p.setColor(Ui.color(getContext(), R.color.accent));
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            if (rtl) r.set(w * (1f - frac), 0, w, h);
            else r.set(0, 0, w * frac, h);
            c.drawRoundRect(r, h / 2f, h / 2f, p);
        }
    }
}
