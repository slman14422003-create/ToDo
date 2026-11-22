package com.todo.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * First launch welcome: a credits splash (the developer and Claude), then one animated page per feature of the app,
 * then the daily goal and the start buttons. Pages advance by themselves like a story; a tap or a swipe moves on,
 * a long press holds the page, and the skip button is always one tap away. The glow behind the pages changes colour per page.
 */
public class IntroActivity extends BaseActivity {
    private static final long SLIDE_MS = 4400L;
    private static final int CLAUDE = 0xFFD97757;

    private static final int[] SCENES = {Scene.CREDITS, Scene.SUBJECTS, Scene.EXAMS, Scene.WEEK, Scene.FOCUS, Scene.STRICT,
            Scene.TASKS, Scene.ALERTS, Scene.SOUNDS, Scene.CARDS, Scene.STATS, Scene.THEME, Scene.DONE};
    private static final String[] TITLES = {
            "أهلاً بك في ToDo",
            "ابدأ بموادّك",
            "محاضراتك وامتحاناتك",
            "برنامجك ينبني لحاله",
            "ركّز بجلسات قصيرة",
            "بلا تشتت",
            "ما تنسى أي مهمة",
            "تنبيهات بوقتها",
            "جوّ دراسة هادي",
            "راجع وثبّت",
            "شوف تقدّمك",
            "على ذوقك",
            "جاهز؟"};
    private static final String[] BODIES = {
            "من تطوير سلمان، وبمشاركة Claude الذكاء الاصطناعي من Anthropic. رفيقك بالدراسة.",
            "أضف موادّك وحدّد صعوبة كل وحدة. المواد الصعبة بتاخد وقت دراسة أكتر.",
            "ثبّت أوقات محاضراتك وحط مواعيد الامتحانات. بيظهر لك العدّ التنازلي وبيقترح عليك وقت للمراجعة.",
            "اختار أيام ووقت دراستك، وبضغطة وحدة بينبني جدول أسبوعك. وبتعدّل عليه متل ما بدك.",
            "مؤقت بجلسات قصيرة وراحات بينها، وحلقة لهدف اليوم، وويدجت على الشاشة الرئيسية.",
            "الوضع الصارم بيمنعك من التشتت، ووضع الاستعداد بيحوّل شاشتك لساعة دراسة كبيرة.",
            "سجّل مهامك وواجباتك وربطها بالمادة، واشطبها أول بأول.",
            "بيذكّرك قبل كل جلسة وقبل الامتحانات، وبيفعّل عدم الإزعاج لحاله وقت الجلسة.",
            "أصوات تركيز متل المطر والرياح، وتمرين تنفّس بين الجلسات، وصفحة لتفريغ الأفكار المشتتة.",
            "بطاقات بتقلبها وبتقيّم نفسك، ومراجعة يومية موزّعة بذكاء حتى ما تنسى.",
            "إحصائيات بخريطة نشاط وأعمدة، وإنجازات ونقاط ومستويات، وروبوت بيلبس إكسسوارات كل ما تنجز.",
            "ثيم فاتح وداكن وتلقائي، وثمانية ألوان، وحركات بتتأقلم مع جهازك، ونسخ احتياطي لبياناتك.",
            "حدّد هدفك اليومي وابدأ ببناء برنامجك. وبتقدر تغيّر كل شي بعدين."};
    private static final String[][] CHIPS = {
            {"سلمان · المطوّر", "Claude · الذكاء الاصطناعي"},
            {"ألوان لكل مادة", "مستوى الصعوبة", "هدف يومي"},
            {"محاضرات ثابتة", "عدّاد الامتحان", "اقتراح مراجعة"},
            {"جدول أسبوعي", "بدون تعارض", "مشاركة البرنامج"},
            {"بومودورو", "ويدجت المؤقت", "هدف اليوم"},
            {"وضع صارم", "وضع الاستعداد", "فوق شاشة القفل"},
            {"ربط بالمادة", "إدخال صوتي", "سحب للحذف"},
            {"أصوات تنبيه", "عدم الإزعاج", "تقرير أسبوعي"},
            {"أصوات التركيز", "تمرين التنفّس", "الأفكار المشتتة"},
            {"بطاقات المراجعة", "مراجعة يومية"},
            {"خريطة النشاط", "سلسلة الأيام", "إنجازات وروبوت"},
            {"٨ ألوان", "فاتح وداكن", "نسخ احتياطي"},
            {}};

    private Glow glow;
    private Scene scene;
    private TextView title, body, next, skip;
    private LinearLayout cta, chipBox;
    private final Bar[] bars = new Bar[SCENES.length];
    private ValueAnimator timer;
    private GestureDetector gestures;
    private boolean holding;
    private int index = -1;
    private boolean first;

    @Override
    protected int transition() {
        return first ? PUSH : ZOOM;
    }

    private void toWizard() {
        Intent w = new Intent(this, WizardActivity.class);
        if (first) {
            w.putExtra("first", true);
            startActivity(w);
            finish();
            overridePendingTransition(R.anim.setup_enter, R.anim.setup_exit);
        } else {
            finish();
            startActivity(w);
        }
    }

    private static int tintOf(int page) {
        return Ui.ACCENTS[page % 7];
    }

    private boolean rtl() {
        return getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        first = getIntent().getBooleanExtra("first", false);
        Store.putB(this, "intro_done", true);
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (first) {
                    if (index > 0) go(index - 1);
                    else MainActivity.finishSetup(IntroActivity.this, -1);
                } else {
                    finish();
                }
            }
        });

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.color(this, R.color.bg));
        glow = new Glow(this, tintOf(0));
        frame.addView(glow, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 20));
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout barRow = new LinearLayout(this);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < bars.length; i++) {
            bars[i] = new Bar(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 4), 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(this, 3));
            barRow.addView(bars[i], lp);
        }
        top.addView(barRow, new LinearLayout.LayoutParams(0, -2, 1f));
        skip = Ui.text(this, "تخطي", 16, R.color.accent);
        skip.setTypeface(Ui.medium());
        skip.setMinimumHeight(Ui.dp(this, 48));
        skip.setGravity(Gravity.CENTER_VERTICAL);
        skip.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), 0, Ui.dp(this, 10));
        skip.setOnClickListener(v -> {
            if (first) MainActivity.finishSetup(this, -1);
            else finish();
        });
        top.addView(skip);
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        scene = new Scene(this, SCENES[0]);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1f);
        sl.topMargin = Ui.dp(this, 6);
        root.addView(scene, sl);

        title = Ui.text(this, "", 28, R.color.text_primary);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        body = Ui.text(this, "", 17, R.color.text_secondary);
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(0f, 1.15f);
        body.setMinLines(3);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = Ui.dp(this, 10);
        bl.setMarginStart(Ui.dp(this, 8));
        bl.setMarginEnd(Ui.dp(this, 8));
        root.addView(body, bl);

        chipBox = new LinearLayout(this);
        chipBox.setOrientation(LinearLayout.VERTICAL);
        chipBox.setGravity(Gravity.CENTER_HORIZONTAL);
        chipBox.setMinimumHeight(Ui.dp(this, 84));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
        cl.topMargin = Ui.dp(this, 8);
        cl.bottomMargin = Ui.dp(this, 12);
        root.addView(chipBox, cl);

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
        TextView build = Forms.primary(this, "ابدأ ببرنامجك", v -> toWizard());
        ((LinearLayout.LayoutParams) build.getLayoutParams()).setMargins(0, 0, 0, 0);
        cta.addView(build);
        TextView enter = Forms.button(this, "ادخل التطبيق", false, v -> {
            if (first) MainActivity.finishSetup(this, -1);
            else finish();
        });
        ((LinearLayout.LayoutParams) enter.getLayoutParams()).setMargins(0, Ui.dp(this, 10), 0, 0);
        cta.addView(enter);
        cta.setVisibility(View.GONE);
        root.addView(cta, new LinearLayout.LayoutParams(-1, -2));

        scene.setOnClickListener(v -> go(index + 1));
        scene.setOnLongClickListener(v -> true);

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (Math.abs(vx) < 700f || Math.abs(vx) < Math.abs(vy) * 1.5f) return false;
                boolean forward = rtl() ? vx > 0f : vx < 0f;
                go(index + (forward ? 1 : -1));
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                holding = true;
                if (timer != null && timer.isRunning()) timer.pause();
            }
        });

        setContentView(frame);
        go(0);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (gestures != null) gestures.onTouchEvent(e);
        int a = e.getActionMasked();
        if (holding && (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)) {
            holding = false;
            if (timer != null && timer.isPaused()) timer.resume();
        }
        return super.dispatchTouchEvent(e);
    }

    private void slideIn(View v, float dx, int order) {
        if (Anim.level(this) == Anim.OFF) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationX(dx);
        v.setTranslationY(0f);
        v.animate().alpha(1f).translationX(0f).setStartDelay(order * 45L).setDuration(Anim.D_MED).setInterpolator(Anim.OUT).start();
    }

    private void buildChips(int page, int tint) {
        chipBox.removeAllViews();
        String[] items = CHIPS[page];
        LinearLayout row = null;
        for (int k = 0; k < items.length; k++) {
            if (k % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
                if (k > 0) rl.topMargin = Ui.dp(this, 8);
                chipBox.addView(row, rl);
            }
            int cc = page == 0 && k == 1 ? CLAUDE : tint;
            TextView chip = Ui.text(this, items[k], 14, R.color.text_primary);
            chip.setTypeface(Ui.medium());
            chip.setTextColor(cc);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
            chip.setBackground(Ui.rect(Ui.alpha(cc, 0x26), Ui.dpf(this, 18)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginStart(Ui.dp(this, 4));
            lp.setMarginEnd(Ui.dp(this, 4));
            row.addView(chip, lp);
            if (Anim.level(this) != Anim.OFF) {
                chip.setAlpha(0f);
                chip.setScaleX(0.85f);
                chip.setScaleY(0.85f);
                chip.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(220L + k * 90L).setDuration(Anim.D_MED)
                        .setInterpolator(Anim.SPRING).start();
            }
        }
    }

    private void go(int i) {
        if (i < 0) i = 0;
        if (i >= SCENES.length) return;
        if (timer != null) timer.cancel();
        boolean forward = i >= index;
        index = i;
        int tint = tintOf(i);
        for (int k = 0; k < bars.length; k++) {
            bars[k].setColor(tintOf(k));
            bars[k].set(k < i ? 1f : 0f);
        }
        glow.setTint(tint);
        scene.setKind(SCENES[i]);
        title.setText(TITLES[i]);
        body.setText(BODIES[i]);
        next.setBackground(Ui.rect(tint, Ui.dpf(this, 12)));
        buildChips(i, tint);
        float dx = Ui.dp(this, 56) * (forward ? 1f : -1f) * (rtl() ? -1f : 1f);
        slideIn(scene, dx, 0);
        slideIn(title, dx, 1);
        slideIn(body, dx, 2);
        boolean last = i == SCENES.length - 1;
        next.setVisibility(last ? View.GONE : View.VISIBLE);
        cta.setVisibility(last ? View.VISIBLE : View.GONE);
        chipBox.setVisibility(last ? View.GONE : View.VISIBLE);
        skip.setVisibility(last ? View.INVISIBLE : View.VISIBLE);
        if (last) {
            bars[i].set(1f);
            Ui.enter(cta, 3);
            return;
        }

        final int slide = i;
        timer = ValueAnimator.ofFloat(0f, 1f);
        timer.setDuration(SLIDE_MS);
        timer.setInterpolator(new LinearInterpolator());
        timer.addUpdateListener(a -> bars[slide].set((Float) a.getAnimatedValue()));
        timer.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!cancelled && slide == index) go(slide + 1);
            }
        });
        timer.start();
    }

    @Override
    protected void onPause() {
        if (timer != null && timer.isRunning()) timer.pause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (timer != null && timer.isPaused() && !holding) timer.resume();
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
        private int color = 0xFF007AFF;

        Bar(Context c) {
            super(c);
        }

        void setColor(int c) {
            color = c;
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
            p.setColor(color);
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            if (rtl) r.set(w * (1f - frac), 0, w, h);
            else r.set(0, 0, w * frac, h);
            c.drawRoundRect(r, h / 2f, h / 2f, p);
        }
    }
}
