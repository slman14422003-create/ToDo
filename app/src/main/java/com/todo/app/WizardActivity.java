package com.todo.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import android.content.res.ColorStateList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Step by step builder of the study plan: study type and goal, subjects, lectures, exams, preferences and a preview
 * of the generated plan that is saved only when the person accepts it. The step is kept in "wiz_step" so reopening
 * the wizard resumes where it stopped.
 */
public class WizardActivity extends BaseActivity {
    private static final int SEGMENTS = 5;
    private static final int LAST = 5;
    private static final int[] KINDS = {Scene.FOCUS, Scene.SUBJECTS, Scene.LECTURES, Scene.EXAMS, Scene.TIME, Scene.WEEK};
    private static final String[] TITLES = {"ما نوع دراستك؟", "موادك", "محاضراتك (اختياري)", "امتحاناتك (اختياري)", "تفضيلات الدراسة", "معاينة"};
    private static final String[] TEXTS = {
            "اختر نوع دراستك وهدفك اليومي ليُبنى البرنامج على قياسك.",
            "اكتب اسم كل مادة ثم اضغط «إضافة». اضغط على المادة لتعديل اسمها أو لونها.",
            "اختر مادة ثم اسحب على الجدول لتلوين أوقات محاضراتك. اضغط على خانة ملوّنة لإزالتها.",
            "حدّد موعد امتحان كل مادة ليظهر أعلى البرنامج وتعرف كم تبقّى.",
            "اختر وقتك المفضل للدراسة وطول الجلسة ويوم الراحة.",
            "هذه خطة مقترحة لم تُحفظ بعد. أعد توليدها أو اقبلها."};
    private static final int[] TINTS = {Ui.ACCENTS[0], Ui.ACCENTS[1], Ui.ACCENTS[2], Ui.ACCENTS[3], Ui.ACCENTS[4], Ui.ACCENTS[5]};

    private static final String[] TYPE_NAMES = {"جامعة", "مدرسة", "دراسة ذاتية"};
    private static final int[] TYPE_ICONS = {R.drawable.ic_flag, R.drawable.ic_book, R.drawable.ic_brain};
    private static final int[] GOALS = {60, 120, 180, 240};
    private static final String[] TIME_NAMES = {"صباحًا", "ظهرًا", "مساءً", "ليلًا"};
    private static final int[] TIME_START = {8 * 60, 13 * 60, 17 * 60, 21 * 60};
    private static final int[] LENS = {45, 60, 90};

    private int step;
    private boolean first;
    private Glow glow;
    private Scene scene;
    private TextView counter, nextName, title, explain, nextBtn, backBtn, skipBtn;
    private LinearLayout controls;
    private LinearLayout dots;
    private ScrollView scroll;

    private LinearLayout chipHost;
    private EditText subjectField;
    private int paintSid;
    private LectureGrid grid;
    private LinearLayout lectureChips;
    private int rot;
    private List<Block> preview;
    private int previewBase;

    private final Runnable onBus = this::onDataChanged;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        first = getIntent().getBooleanExtra("first", false);
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        });
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        useGroupedBackground();

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPaddingRelative(Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S3), Ui.dp(this, Ui.T.S2), 0);
        counter = Ui.text(this, "", Ui.T.NOTE, R.color.text_secondary);
        top.addView(counter, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(this, first ? "تخطي الإعداد" : "إغلاق", Ui.T.BODY, R.color.accent);
        close.setPadding(Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S3), Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S3));
        close.setOnClickListener(v -> {
            resetStep();
            if (first) MainActivity.finishSetup(this, -1);
            else finish();
        });
        top.addView(close);
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < SEGMENTS; i++) {
            View d = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, Ui.T.S1), 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(this, Ui.T.S1));
            dots.addView(d, lp);
        }
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
        dl.setMargins(Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S2), Ui.dp(this, Ui.T.S4), 0);
        root.addView(dots, dl);

        nextName = Ui.text(this, "", Ui.T.NOTE, R.color.text_secondary);
        nextName.setPaddingRelative(Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S2), Ui.dp(this, Ui.T.S4), 0);
        root.addView(nextName, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClipToPadding(false);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);

        scene = new Scene(this, KINDS[0]);
        page.addView(scene, new LinearLayout.LayoutParams(-1, Ui.dp(this, 112)));

        title = Ui.text(this, "", Ui.T.TITLE, R.color.text_primary);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setPaddingRelative(Ui.dp(this, Ui.T.S4), 0, Ui.dp(this, Ui.T.S4), 0);
        page.addView(title, new LinearLayout.LayoutParams(-1, -2));

        explain = Ui.text(this, "", Ui.T.BODY, R.color.text_secondary);
        explain.setLineSpacing(0f, 1.15f);
        explain.setPaddingRelative(Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S2), Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S3));
        page.addView(explain, new LinearLayout.LayoutParams(-1, -2));

        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(0, Ui.dp(this, Ui.T.S1), 0, Ui.dp(this, Ui.T.S4));
        page.addView(controls, new LinearLayout.LayoutParams(-1, -2));
        scroll.addView(page, new ViewGroup.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S2), Ui.dp(this, Ui.T.S4), Ui.dp(this, Ui.T.S4));
        backBtn = Forms.button(this, "رجوع", false, v -> {
            if (step > 0) show(step - 1, true);
        });
        skipBtn = Forms.button(this, "تخطي", false, v -> show(step + 1, true));
        nextBtn = Forms.primary(this, "التالي", v -> onNext());
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f);
        bl.setMarginEnd(Ui.dp(this, Ui.T.S3));
        bottom.addView(backBtn, bl);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f);
        sl.setMarginEnd(Ui.dp(this, Ui.T.S3));
        bottom.addView(skipBtn, sl);
        bottom.addView(nextBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 2f));
        root.addView(bottom, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.color(this, R.color.bg_group));
        glow = new Glow(this, TINTS[0]);
        frame.addView(glow, new FrameLayout.LayoutParams(-1, -1));
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));
        setContentView(frame);

        int s = Math.max(0, Math.min(LAST, Store.i(this, "wiz_step", 0)));
        if (s > 1 && Subject.all(this).isEmpty()) s = 1;
        show(s, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bus.listen(onBus);
    }

    @Override
    protected void onPause() {
        Bus.unlisten(onBus);
        super.onPause();
    }

    // ------------------------------------------------------------------ navigation

    private void goBack() {
        if (step > 0) {
            show(step - 1, true);
            return;
        }
        resetStep();
        if (first) MainActivity.finishSetup(this, -1);
        else finish();
    }

    private void resetStep() {
        Store.putI(this, "wiz_step", 0);
    }

    private void show(int s, boolean animate) {
        hideKeyboard();
        step = Math.max(0, Math.min(LAST, s));
        Store.putI(this, "wiz_step", step);
        scene.setKind(KINDS[step]);
        counter.setText(step < LAST ? Fmt.n(this, "الخطوة " + (step + 1) + " من " + SEGMENTS) : "المعاينة");
        nextName.setText(step < LAST ? "التالي: " + TITLES[step + 1] : "الخطوة الأخيرة");
        title.setText(TITLES[step]);
        explain.setText(TEXTS[step]);
        int tint = TINTS[step];
        glow.setTint(tint);
        int filled = Math.min(step, SEGMENTS - 1);
        for (int i = 0; i < dots.getChildCount(); i++) {
            dots.getChildAt(i).setBackground(Ui.rect(i <= filled ? tint : Ui.color(this, R.color.neutral_soft), Ui.dpf(this, 2)));
        }
        nextBtn.setBackground(Ui.rect(tint, Ui.dpf(this, Ui.T.R_BTN)));
        backBtn.setVisibility(step == 0 ? View.INVISIBLE : View.VISIBLE);
        skipBtn.setVisibility(step == 2 || step == 3 ? View.VISIBLE : View.GONE);
        nextBtn.setText(step == LAST ? "قبول" : "التالي");
        if (step == LAST) {
            rot = 0;
            preview = null;
        }
        buildControls();
        updateNext();
        scroll.scrollTo(0, 0);
        if (animate) {
            Ui.enter(scene, 0);
            Ui.enter(title, 1);
            Ui.enter(explain, 2);
            Ui.enter(controls, 3);
        }
    }

    private void onNext() {
        if (step == 1 && Subject.all(this).isEmpty()) {
            Ui.toast(this, "أضف مادة واحدة على الأقل");
            return;
        }
        if (step < LAST) {
            show(step + 1, true);
            return;
        }
        confirmAccept();
    }

    private void updateNext() {
        boolean ok = step != 1 || !Subject.all(this).isEmpty();
        nextBtn.setEnabled(ok);
        nextBtn.setAlpha(ok ? 1f : 0.4f);
    }

    private void confirmAccept() {
        if (preview == null) return;
        boolean has = false;
        for (Block b : Block.all(this)) if (b.type == Block.STUDY || b.type == Block.REVIEW) has = true;
        if (has) {
            Pick.confirm(this, "قبول الخطة", "ستُستبدل جلسات الدراسة والمراجعة الحالية بالخطة المقترحة.", "استبدال", this::accept);
        } else {
            accept();
        }
    }

    private void accept() {
        if (preview != null) Block.replaceAll(this, new ArrayList<>(preview));
        finishWizard();
    }

    private void finishWizard() {
        resetStep();
        toPlan();
    }

    private void toPlan() {
        if (first) {
            MainActivity.finishSetup(this, NavBar.PLAN);
            return;
        }
        startActivity(new Intent(this, MainActivity.class).putExtra("tab", NavBar.PLAN)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }

    private void hideKeyboard() {
        View f = getCurrentFocus();
        if (f == null) return;
        InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(f.getWindowToken(), 0);
        f.clearFocus();
    }

    /** Stored data changed: refresh only the parts of the current step that show it, so typing is never interrupted. */
    private void onDataChanged() {
        switch (step) {
            case 1:
                renderSubjectChips();
                updateNext();
                break;
            case 2:
                renderLectureChips();
                if (grid != null) grid.reload();
                break;
            case 3:
                buildControls();
                break;
            default:
                break;
        }
    }

    private void buildControls() {
        controls.removeAllViews();
        chipHost = null;
        subjectField = null;
        grid = null;
        lectureChips = null;
        switch (step) {
            case 0:
                stepType();
                break;
            case 1:
                stepSubjects();
                break;
            case 2:
                stepLectures();
                break;
            case 3:
                stepExams();
                break;
            case 4:
                stepPrefs();
                break;
            default:
                stepPreview();
                break;
        }
    }

    private int tint() {
        return TINTS[step];
    }

    private int dp(int v) {
        return Ui.dp(this, v);
    }

    // ------------------------------------------------------------------ step 1: type and goal

    private void stepType() {
        final int tint = tint();
        final int cur = Math.max(0, Math.min(2, Store.i(this, "study_type", 0)));
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final LinearLayout[] cards = new LinearLayout[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(Ui.T.S2), dp(Ui.T.S3), dp(Ui.T.S2), dp(Ui.T.S3));
            card.addView(Ui.iconBadge(this, TYPE_ICONS[i], tint), new LinearLayout.LayoutParams(dp(48), dp(48)));
            TextView t = Ui.text(this, TYPE_NAMES[i], Ui.T.BODY, R.color.text_primary);
            t.setTypeface(Ui.medium());
            t.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.topMargin = dp(Ui.T.S2);
            card.addView(t, tl);
            card.setOnClickListener(v -> {
                Ui.tick(v);
                Store.putI(this, "study_type", idx);
                for (int j = 0; j < 3; j++) styleCard(cards[j], j == idx, tint);
            });
            Ui.press(this, card);
            cards[i] = card;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(116), 1f);
            if (i > 0) lp.setMarginStart(dp(Ui.T.S2));
            row.addView(card, lp);
            styleCard(card, i == cur, tint);
        }
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.setMargins(dp(Ui.T.S4), dp(Ui.T.S1), dp(Ui.T.S4), 0);
        controls.addView(row, rl);

        controls.addView(Ui.sectionTitle(this, "هدف الدراسة اليومي"));
        String[] labels = new String[GOALS.length];
        int sel = -1;
        int goal = Store.i(this, "goal_min", 120);
        for (int i = 0; i < GOALS.length; i++) {
            labels[i] = Fmt.n(this, (GOALS[i] / 60) + " س");
            if (GOALS[i] == goal) sel = i;
        }
        controls.addView(chipGroup(labels, sel, tint, i -> Store.putI(this, "goal_min", GOALS[i])));
    }

    private void styleCard(LinearLayout card, boolean on, int tint) {
        GradientDrawable g = Ui.rect(on ? Ui.alpha(tint, 0x26) : Ui.color(this, R.color.surface), Ui.dpf(this, Ui.T.R_CARD));
        g.setStroke(dp(2), on ? tint : Ui.color(this, R.color.stroke_soft));
        card.setBackground(g);
    }

    // ------------------------------------------------------------------ step 2: subjects

    private void stepSubjects() {
        final int tint = tint();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        subjectField = Forms.field(this, "اسم المادة", "", false);
        subjectField.setBackground(Ui.rect(Ui.color(this, R.color.field), Ui.dpf(this, Ui.T.R_BTN)));
        subjectField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        subjectField.setOnEditorActionListener((v, action, ev) -> {
            boolean enter = action == EditorInfo.IME_ACTION_DONE
                    || (ev != null && ev.getKeyCode() == KeyEvent.KEYCODE_ENTER);
            if (!enter) return false;
            if (ev == null || ev.getAction() == KeyEvent.ACTION_DOWN) addSubject();
            return true;
        });
        row.addView(subjectField, new LinearLayout.LayoutParams(0, dp(Ui.T.MIN_TOUCH), 1f));
        TextView add = Forms.primary(this, "إضافة", v -> addSubject());
        add.setBackground(Ui.rect(tint, Ui.dpf(this, Ui.T.R_BTN)));
        add.setPadding(dp(Ui.T.S5), 0, dp(Ui.T.S5), 0);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-2, dp(Ui.T.MIN_TOUCH));
        al.setMarginStart(dp(Ui.T.S2));
        row.addView(add, al);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.setMargins(dp(Ui.T.S4), dp(Ui.T.S1), dp(Ui.T.S4), dp(Ui.T.S3));
        controls.addView(row, rl);

        chipHost = new LinearLayout(this);
        chipHost.setOrientation(LinearLayout.VERTICAL);
        controls.addView(chipHost, new LinearLayout.LayoutParams(-1, -2));
        renderSubjectChips();
    }

    private void renderSubjectChips() {
        if (chipHost == null) return;
        chipHost.removeAllViews();
        List<Subject> subs = Subject.all(this);
        if (subs.isEmpty()) {
            chipHost.addView(Ui.footnote(this, "لم تضف أي مادة بعد."));
            return;
        }
        Flow f = new Flow(this, dp(Ui.T.S2), dp(Ui.T.S2));
        f.setPadding(dp(Ui.T.S4), 0, dp(Ui.T.S4), 0);
        for (Subject s : subs) f.addView(subjectChip(s));
        chipHost.addView(f, new LinearLayout.LayoutParams(-1, -2));
    }

    private View subjectChip(final Subject s) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(Ui.rect(Ui.alpha(s.color, 0x2E), Ui.dpf(this, 100)));
        r.setMinimumHeight(dp(44));
        r.setPaddingRelative(dp(14), 0, dp(2), 0);
        View dot = new View(this);
        dot.setBackground(Ui.oval(s.color));
        r.addView(dot, new LinearLayout.LayoutParams(dp(12), dp(12)));
        TextView n = Ui.text(this, s.name, Ui.T.BODY, R.color.text_primary);
        n.setTypeface(Ui.medium());
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        n.setMaxWidth(dp(180));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.setMarginStart(dp(Ui.T.S2));
        nl.setMarginEnd(dp(Ui.T.S1));
        r.addView(n, nl);
        ImageView x = new ImageView(this);
        x.setImageResource(R.drawable.ic_x);
        x.setImageTintList(ColorStateList.valueOf(Ui.color(this, R.color.text_secondary)));
        x.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        x.setPadding(dp(14), dp(14), dp(14), dp(14));
        x.setContentDescription(getString(R.string.cd_delete));
        x.setOnClickListener(v -> removeSubject(s));
        r.addView(x, new LinearLayout.LayoutParams(dp(44), dp(44)));
        r.setOnClickListener(v -> SubjectsActivity.edit(this, s, id -> { }));
        Ui.press(this, r);
        return r;
    }

    private void addSubject() {
        if (subjectField == null) return;
        String n = subjectField.getText().toString().trim();
        if (n.isEmpty()) {
            Anim.shake(subjectField);
            return;
        }
        for (Subject o : Subject.all(this)) {
            if (o.name.equalsIgnoreCase(n)) {
                Ui.toast(this, "هذه المادة مضافة مسبقًا");
                Anim.shake(subjectField);
                return;
            }
        }
        Subject s = new Subject();
        s.name = n;
        s.color = nextColor();
        Subject.save(this, s);
        subjectField.setText("");
        subjectField.requestFocus();
        Ui.tick(subjectField);
        renderSubjectChips();
        updateNext();
    }

    private int nextColor() {
        List<Subject> subs = Subject.all(this);
        for (int col : Ui.ACCENTS) {
            boolean used = false;
            for (Subject s : subs) if ((s.color & 0xFFFFFF) == (col & 0xFFFFFF)) used = true;
            if (!used) return col;
        }
        return Ui.ACCENTS[subs.size() % Ui.ACCENTS.length];
    }

    private void removeSubject(Subject s) {
        boolean dep = Subject.blockCount(this, s.id) > 0;
        for (Exam e : Exam.all(this)) if (e.subjectId == s.id) dep = true;
        for (Task t : Task.all(this)) if (t.subjectId == s.id) dep = true;
        if (dep) SubjectsActivity.confirmDelete(this, s, null);
        else Subject.deleteCascade(this, s.id);
    }

    // ------------------------------------------------------------------ step 3: lectures

    private void stepLectures() {
        List<Subject> subs = Subject.all(this);
        boolean ok = false;
        for (Subject s : subs) if (s.id == paintSid) ok = true;
        if (!ok) paintSid = subs.isEmpty() ? 0 : subs.get(0).id;

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        lectureChips = new LinearLayout(this);
        lectureChips.setOrientation(LinearLayout.HORIZONTAL);
        lectureChips.setPaddingRelative(dp(Ui.T.S4), 0, dp(Ui.T.S4), 0);
        hs.addView(lectureChips, new ViewGroup.LayoutParams(-2, -2));
        controls.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        renderLectureChips();

        int availPx = Math.round(getResources().getConfiguration().screenWidthDp * getResources().getDisplayMetrics().density) - 2 * dp(Ui.T.S2);
        grid = new LectureGrid(this, availPx, new LectureGrid.Cb() {
            @Override
            public void onPaint(List<int[]> cells) {
                paintCells(cells, paintSid);
            }

            @Override
            public void onErase(int day, int hour) {
                eraseCell(day, hour);
            }

            @Override
            public int paintColor() {
                return paintSid > 0 ? Subject.color(WizardActivity.this, paintSid) : Ui.color(WizardActivity.this, R.color.text_hint);
            }
        });
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
        gl.setMargins(dp(Ui.T.S2), dp(Ui.T.S3), dp(Ui.T.S2), 0);
        if (grid.needsScroll()) {
            HorizontalScrollView gh = new HorizontalScrollView(this);
            gh.setHorizontalScrollBarEnabled(false);
            gh.setOverScrollMode(View.OVER_SCROLL_NEVER);
            gh.addView(grid, new ViewGroup.LayoutParams(-2, -2));
            controls.addView(gh, gl);
        } else {
            controls.addView(grid, gl);
        }
        controls.addView(Ui.footnote(this, "يمكنك تخطي هذه الخطوة والعودة إليها لاحقًا من تبويب البرنامج."));
    }

    private void renderLectureChips() {
        if (lectureChips == null) return;
        lectureChips.removeAllViews();
        List<Subject> subs = Subject.all(this);
        boolean ok = false;
        for (Subject s : subs) if (s.id == paintSid) ok = true;
        if (!ok) paintSid = subs.isEmpty() ? 0 : subs.get(0).id;
        for (final Subject s : subs) {
            final boolean on = s.id == paintSid;
            TextView t = new TextView(this);
            t.setText(s.name);
            t.setTextSize(Ui.T.BODY);
            t.setSingleLine(true);
            t.setTypeface(Ui.medium());
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(44));
            t.setPadding(dp(Ui.T.S4), 0, dp(Ui.T.S4), 0);
            t.setTextColor(on ? Ui.color(this, R.color.on_accent) : Ui.color(this, R.color.text_primary));
            t.setBackground(Ui.rect(on ? s.color : Ui.alpha(s.color, 0x2E), Ui.dpf(this, 100)));
            t.setOnClickListener(v -> {
                Ui.tick(v);
                paintSid = s.id;
                renderLectureChips();
            });
            Ui.press(this, t);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginEnd(dp(Ui.T.S2));
            lectureChips.addView(t, lp);
        }
    }

    /** Adds one-hour cells to the plan, joining each with the neighbouring lecture of the same subject and day. */
    private void paintCells(List<int[]> cells, int sid) {
        if (sid == 0 || cells.isEmpty()) return;
        List<Block> all = Block.all(this);
        Collections.sort(cells, new Comparator<int[]>() {
            @Override
            public int compare(int[] a, int[] b) {
                return a[0] != b[0] ? a[0] - b[0] : a[1] - b[1];
            }
        });
        for (int[] c : cells) {
            int a = c[1] * 60, z = a + 60;
            Block left = null, right = null;
            for (Block b : all) {
                if (b.type != Block.LECTURE || b.day != c[0] || b.subjectId != sid) continue;
                if (b.end == a) left = b;
                if (b.start == z) right = b;
            }
            if (left != null && right != null) {
                left.end = right.end;
                all.remove(right);
            } else if (left != null) {
                left.end = z;
            } else if (right != null) {
                right.start = a;
            } else {
                Block nb = new Block();
                nb.day = c[0];
                nb.start = a;
                nb.end = z;
                nb.subjectId = sid;
                nb.type = Block.LECTURE;
                all.add(nb);
            }
        }
        Block.replaceAll(this, all);
    }

    /** Removes one hour from the lecture that covers it; the rest of that lecture stays as it was. */
    private void eraseCell(int day, int hour) {
        int a = hour * 60, z = a + 60;
        List<Block> out = new ArrayList<>();
        for (Block b : Block.all(this)) {
            if (b.type == Block.LECTURE && b.day == day && b.start < z && b.end > a) {
                Block r = null;
                if (b.end > z) {
                    r = b.copy();
                    r.start = z;
                }
                if (b.start < a) {
                    b.end = a;
                    out.add(b);
                }
                if (r != null) out.add(r);
            } else {
                out.add(b);
            }
        }
        Block.replaceAll(this, out);
    }

    // ------------------------------------------------------------------ step 4: exams

    private void stepExams() {
        final int tint = tint();
        LinearLayout g = Ui.group(this);
        controls.addView(g);
        for (final Subject s : Subject.all(this)) {
            final Exam ex = Exam.nextFor(this, s.id);
            LinearLayout r = Ui.row(this, 0, R.color.accent, s.name, null, false, null);
            TextView name = r.findViewById(R.id.row_title);
            if (name != null) {
                name.setCompoundDrawablePadding(dp(10));
                GradientDrawable dot = Ui.oval(s.color);
                dot.setSize(dp(14), dp(14));
                name.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
            }
            TextView date = new TextView(this);
            date.setText(ex == null ? "اختر التاريخ" : Fmt.date(this, ex.date));
            date.setTextSize(Ui.T.NOTE);
            date.setSingleLine(true);
            date.setTypeface(Ui.medium());
            date.setGravity(Gravity.CENTER);
            date.setMinHeight(dp(40));
            date.setPadding(dp(14), 0, dp(14), 0);
            date.setTextColor(ex == null ? Ui.color(this, R.color.text_secondary) : tint);
            date.setBackground(Ui.rect(ex == null ? Ui.color(this, R.color.neutral_soft) : Ui.alpha(tint, 0x26), Ui.dpf(this, 100)));
            date.setOnClickListener(v -> PlanTab.pickExamDate(this, s, ex == null ? 0 : ex.id, null));
            Ui.press(this, date);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
            dlp.setMarginStart(dp(Ui.T.S2));
            r.addView(date, dlp);
            ImageView clear = new ImageView(this);
            clear.setImageResource(R.drawable.ic_x);
            clear.setImageTintList(ColorStateList.valueOf(Ui.color(this, R.color.text_secondary)));
            clear.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            clear.setPadding(dp(14), dp(14), dp(14), dp(14));
            clear.setContentDescription(getString(R.string.cd_delete));
            clear.setVisibility(ex == null ? View.INVISIBLE : View.VISIBLE);
            clear.setOnClickListener(v -> {
                for (Exam e : Exam.all(this)) if (e.subjectId == s.id) Exam.delete(this, e.id);
            });
            r.addView(clear, new LinearLayout.LayoutParams(dp(44), dp(44)));
            Ui.addRow(g, r, false);
        }
    }

    // ------------------------------------------------------------------ step 5: preferences

    private void stepPrefs() {
        final int tint = tint();
        controls.addView(Ui.sectionTitle(this, "أفضل وقت للدراسة"));
        int ps = Store.i(this, "p_start", -1);
        int timeSel = -1;
        for (int i = 0; i < TIME_START.length; i++) if (TIME_START[i] == ps) timeSel = i;
        controls.addView(chipGroup(TIME_NAMES, timeSel, tint, i -> Store.putI(this, "p_start", TIME_START[i])));

        controls.addView(Ui.sectionTitle(this, "مدة الجلسة"));
        String[] lens = new String[LENS.length];
        int len = Store.i(this, "p_len", 60);
        int lenSel = -1;
        for (int i = 0; i < LENS.length; i++) {
            lens[i] = Fmt.n(this, LENS[i] + " دقيقة");
            if (LENS[i] == len) lenSel = i;
        }
        controls.addView(chipGroup(lens, lenSel, tint, i -> Store.putI(this, "p_len", LENS[i])));

        controls.addView(Ui.sectionTitle(this, "يوم الراحة"));
        final int[] ord = Fmt.orderAll(this);
        String[] days = new String[ord.length + 1];
        days[0] = "بدون";
        int rest = Store.i(this, "rest_day", 0);
        int daySel = 0;
        for (int i = 0; i < ord.length; i++) {
            days[i + 1] = Fmt.DAYS[ord[i]];
            if (ord[i] == rest) daySel = i + 1;
        }
        controls.addView(chipGroup(days, daySel, tint, i -> Store.putI(this, "rest_day", i == 0 ? 0 : ord[i - 1])));
    }

    // ------------------------------------------------------------------ step 6: preview

    private void stepPreview() {
        if (preview == null) generate();
        renderPreview();
    }

    private void generate() {
        List<Block> base = new ArrayList<>();
        for (Block b : Block.all(this)) if (b.type == Block.LECTURE || b.type == Block.OTHER) base.add(b);
        previewBase = base.size();
        preview = buildPlan(this, base, rot);
    }

    private void renderPreview() {
        controls.removeAllViews();
        final WeekGridView g = new WeekGridView(this);
        g.setReadOnly(true);
        boolean scrolling = Screen.sizeClass(this) == Screen.COMPACT && !Screen.isLandscape(this);
        g.setVisibleDays(scrolling ? 4 : 7);
        g.setBlocks(preview, null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(Ui.T.S2), 0, dp(Ui.T.S2), 0);
        if (scrolling) {
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
            hs.addView(g, new ViewGroup.LayoutParams(-2, -2));
            WeekGridView.attachSnap(hs, g);
            controls.addView(hs, lp);
        } else {
            controls.addView(g, lp);
        }
        int added = preview.size() - previewBase;
        Set<Integer> daysUsed = new HashSet<>();
        for (int i = previewBase; i < preview.size(); i++) daysUsed.add(preview.get(i).day);
        String msg = added <= 0
                ? "لا توجد أوقات فارغة كافية لإنشاء جلسات."
                : Fmt.n(this, "تتضمن الخطة " + added + " جلسة دراسة ومراجعة موزعة على " + daysUsed.size() + " أيام. لم يُحفظ شيء بعد.");
        controls.addView(Ui.footnote(this, msg));

        TextView again = Forms.button(this, "أعد التوليد", false, v -> {
            Ui.tick(v);
            rot++;
            generate();
            renderPreview();
            Ui.enter(controls, 0);
        });
        controls.addView(again);
        TextView later = Ui.navText(this, "تعديل لاحقًا", false);
        later.setOnClickListener(v -> finishWizard());
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, dp(Ui.T.MIN_TOUCH));
        ll.topMargin = dp(Ui.T.S2);
        controls.addView(later, ll);
    }

    // ------------------------------------------------------------------ plan generation

    /**
     * Adds STUDY and REVIEW blocks that fit the daily goal, spread over the study days, never overlapping an
     * existing block. Returns the number of added blocks, or -1 when there are no subjects.
     */
    static int starterPlan(Context c) {
        if (Subject.all(c).isEmpty()) return -1;
        List<Block> old = Block.all(c);
        lastBefore = new ArrayList<>(old);
        List<Block> out = buildPlan(c, old, 0);
        int added = out.size() - old.size();
        if (added <= 0) return 0;
        Block.replaceAll(c, out);
        return added;
    }

    private static List<Block> lastBefore = new ArrayList<>();

    /**
     * The starter plan computed in memory: {@code base} plus new STUDY and REVIEW blocks, nothing is saved.
     * {@code rotation} starts the subject rotation from a different subject.
     */
    static List<Block> buildPlan(Context c, List<Block> base, int rotation) {
        List<Block> all = new ArrayList<>(base);
        List<Subject> subs = Subject.all(c);
        if (subs.isEmpty()) return all;
        int n = subs.size();
        int shift = ((rotation % n) + n) % n;
        List<Subject> ordered = new ArrayList<>(subs.subList(shift, n));
        ordered.addAll(subs.subList(0, shift));
        int len = Math.max(15, Store.i(c, "p_len", 60));
        int margin = Math.max(0, Store.i(c, "p_break", 0));
        int goal = Math.max(15, Store.i(c, "goal_min", 120));
        int perDay = Math.max(1, Math.min(4, goal / len));
        int restDay = Store.i(c, "rest_day", 0);
        int startMin = 17 * 60;
        int chosen = Store.i(c, "p_start", -1);
        if (chosen >= 0) {
            startMin = chosen;
        } else {
            List<int[]> best = StudyLog.bestSlots(c);
            if (!best.isEmpty()) startMin = best.get(0)[1] * 60;
        }
        List<Integer> ring = new ArrayList<>();
        for (Subject s : ordered) for (int k = 0; k < Math.max(1, Math.min(3, s.weight)); k++) ring.add(s.id);
        int[] days = Fmt.order(c);
        int cursor = 0;
        Set<Integer> seen = new HashSet<>();
        for (int day : days) {
            if (day == restDay) continue;
            int from = startMin;
            Set<Integer> today = new HashSet<>();
            for (int k = 0; k < perDay; k++) {
                int sid = -1;
                for (int tries = 0; tries < ring.size(); tries++) {
                    int cand = ring.get(cursor % ring.size());
                    cursor++;
                    if (!today.contains(cand) || today.size() >= subs.size()) {
                        sid = cand;
                        break;
                    }
                }
                if (sid < 0) break;
                int at = Block.findFree(c, all, 0, day, len, from, margin);
                if (at < 0) break;
                Block b = new Block();
                b.day = day;
                b.start = at;
                b.end = at + len;
                b.subjectId = sid;
                b.type = seen.add(sid) ? Block.STUDY : Block.REVIEW;
                all.add(b);
                today.add(sid);
                from = b.end + margin;
            }
        }
        return all;
    }

    // ------------------------------------------------------------------ chips

    private TextView chip(CharSequence label, boolean on, int tint) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(Ui.T.BODY);
        t.setSingleLine(true);
        t.setTypeface(Ui.medium());
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(44));
        t.setMinWidth(dp(56));
        t.setPadding(dp(Ui.T.S4), 0, dp(Ui.T.S4), 0);
        styleChip(t, on, tint);
        Ui.press(this, t);
        return t;
    }

    private void styleChip(TextView t, boolean on, int tint) {
        t.setTextColor(on ? Ui.color(this, R.color.on_accent) : Ui.color(this, R.color.text_primary));
        t.setBackground(Ui.rect(on ? tint : Ui.color(this, R.color.neutral_soft), Ui.dpf(this, 100)));
    }

    /** Wrapping row of single-choice chips; {@code selected} may be -1 when nothing is chosen yet. */
    private Flow chipGroup(String[] labels, int selected, final int tint, final Ui.IntCb cb) {
        Flow f = new Flow(this, dp(Ui.T.S2), dp(Ui.T.S2));
        f.setPadding(dp(Ui.T.S4), 0, dp(Ui.T.S4), 0);
        final TextView[] cs = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            cs[i] = chip(labels[i], i == selected, tint);
            cs[i].setOnClickListener(v -> {
                Ui.tick(v);
                for (int j = 0; j < cs.length; j++) styleChip(cs[j], j == idx, tint);
                cb.on(idx);
            });
            f.addView(cs[i]);
        }
        return f;
    }

    /** Lays children out in wrapping lines from the start edge (right in Arabic). */
    private static final class Flow extends ViewGroup {
        private final int hGap, vGap;
        private int[] xs = new int[0], ys = new int[0];

        Flow(Context c, int hGap, int vGap) {
            super(c);
            this.hGap = hGap;
            this.vGap = vGap;
        }

        @Override
        protected LayoutParams generateDefaultLayoutParams() {
            return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        }

        @Override
        protected void onMeasure(int ws, int hs) {
            int maxW = MeasureSpec.getSize(ws);
            int avail = Math.max(0, maxW - getPaddingLeft() - getPaddingRight());
            int n = getChildCount();
            xs = new int[n];
            ys = new int[n];
            int x = 0, y = 0, rowH = 0;
            for (int i = 0; i < n; i++) {
                View ch = getChildAt(i);
                if (ch.getVisibility() == GONE) continue;
                ch.measure(MeasureSpec.makeMeasureSpec(avail, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int w = ch.getMeasuredWidth(), h = ch.getMeasuredHeight();
                if (x > 0 && x + w > avail) {
                    x = 0;
                    y += rowH + vGap;
                    rowH = 0;
                }
                xs[i] = x;
                ys[i] = y;
                x += w + hGap;
                rowH = Math.max(rowH, h);
            }
            setMeasuredDimension(maxW, y + rowH + getPaddingTop() + getPaddingBottom());
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            int width = r - l;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                if (ch.getVisibility() == GONE) continue;
                int w = ch.getMeasuredWidth(), h = ch.getMeasuredHeight();
                int left = rtl ? width - getPaddingRight() - xs[i] - w : getPaddingLeft() + xs[i];
                int top = getPaddingTop() + ys[i];
                ch.layout(left, top, left + w, top + h);
            }
        }
    }

    // ------------------------------------------------------------------ weekly painting grid

    /**
     * Seven day columns by the hours 8 to 18, every cell at least 44dp. Drag over empty cells to paint them with the
     * chosen subject (committed on release), tap a painted cell to remove it.
     */
    private static final class LectureGrid extends View {
        interface Cb {
            void onPaint(List<int[]> cells);

            void onErase(int day, int hour);

            int paintColor();
        }

        private static final int FROM = 8, ROWS = 11, COLS = 7;

        private final Cb cb;
        private final int availPx;
        private final int[] days;
        private final float minCell, rowH, axisW, headH, gap, slop;
        private final boolean rtl, is24;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final boolean[][] taken = new boolean[COLS][ROWS];
        private final boolean[][] temp = new boolean[COLS][ROWS];
        private final int[][] sub = new int[COLS][ROWS];
        private final List<int[]> painted = new ArrayList<>();
        private final int cEmpty, cHint, cSecondary;
        private float colW;
        private boolean painting, onTaken, moved, pending;
        private int downD = -1, downR = -1;
        private float downX, downY, lastX, lastY;
        private int paintColor;

        private final Runnable armPaint = new Runnable() {
            @Override
            public void run() {
                if (!pending) return;
                pending = false;
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                begin(downX, downY);
            }
        };

        LectureGrid(Context c, int availPx, Cb cb) {
            super(c);
            this.cb = cb;
            this.availPx = availPx;
            days = Fmt.orderAll(c);
            minCell = Ui.dpf(c, 44);
            rowH = Ui.dpf(c, 44);
            axisW = Ui.dpf(c, 32);
            headH = Ui.dpf(c, 32);
            gap = Ui.dpf(c, 2);
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            rtl = c.getResources().getConfiguration().getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            is24 = Fmt.is24(c);
            txt.setTypeface(Ui.medium());
            txt.setTextAlign(Paint.Align.CENTER);
            cEmpty = Ui.alpha(Ui.color(c, R.color.neutral_soft), 0xB0);
            cHint = Ui.color(c, R.color.text_hint);
            cSecondary = Ui.color(c, R.color.text_secondary);
            reload();
        }

        boolean needsScroll() {
            return axisW + COLS * minCell > availPx;
        }

        private float sp(float v) {
            return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
        }

        /** Reads the lectures of the plan again. */
        void reload() {
            for (int d = 0; d < COLS; d++) {
                for (int r = 0; r < ROWS; r++) {
                    taken[d][r] = false;
                    temp[d][r] = false;
                    sub[d][r] = 0;
                }
            }
            for (Block b : Block.all(getContext())) {
                if (b.type != Block.LECTURE) continue;
                for (int d = 0; d < COLS; d++) {
                    if (days[d] != b.day) continue;
                    for (int r = 0; r < ROWS; r++) {
                        int a = (FROM + r) * 60;
                        if (b.start < a + 60 && b.end > a) {
                            taken[d][r] = true;
                            sub[d][r] = b.subjectId;
                        }
                    }
                }
            }
            painted.clear();
            painting = false;
            invalidate();
        }

        @Override
        protected void onMeasure(int ws, int hs) {
            int avail = MeasureSpec.getMode(ws) == MeasureSpec.UNSPECIFIED ? availPx : MeasureSpec.getSize(ws);
            colW = Math.max(minCell, (avail - axisW) / COLS);
            setMeasuredDimension(Math.round(axisW + COLS * colW), Math.round(headH + ROWS * rowH));
        }

        private float colLeft(int d) {
            return rtl ? getWidth() - axisW - (d + 1) * colW : axisW + d * colW;
        }

        private int dayAt(float x) {
            float rel = rtl ? getWidth() - axisW - x : x - axisW;
            if (rel < 0f) return -1;
            int d = (int) (rel / colW);
            return d < COLS ? d : -1;
        }

        private int rowAt(float y) {
            if (y < headH) return -1;
            int r = (int) ((y - headH) / rowH);
            return r < ROWS ? r : -1;
        }

        @Override
        protected void onDraw(Canvas cv) {
            Context c = getContext();
            txt.setColor(cSecondary);
            txt.setTextSize(sp(11));
            for (int d = 0; d < COLS; d++) {
                cv.drawText(Fmt.DAYS_SHORT[days[d]], colLeft(d) + colW / 2f, headH * 0.65f, txt);
            }
            float axisCx = rtl ? getWidth() - axisW / 2f : axisW / 2f;
            txt.setColor(cHint);
            txt.setTextSize(sp(11));
            for (int r = 0; r < ROWS; r++) {
                int h = FROM + r;
                String s = is24 ? Fmt.two(h) : String.valueOf(h % 12 == 0 ? 12 : h % 12);
                cv.drawText(Fmt.n(c, s), axisCx, headH + r * rowH + rowH / 2f + sp(4), txt);
            }
            float rad = Ui.dpf(c, 8);
            for (int d = 0; d < COLS; d++) {
                float x = colLeft(d);
                for (int r = 0; r < ROWS; r++) {
                    float y = headH + r * rowH;
                    rf.set(x + gap, y + gap, x + colW - gap, y + rowH - gap);
                    if (taken[d][r]) {
                        int col = sub[d][r] > 0 ? Subject.color(c, sub[d][r]) : cHint;
                        fill.setColor(col);
                        cv.drawRoundRect(rf, rad, rad, fill);
                        boolean top = r == 0 || !taken[d][r - 1] || sub[d][r - 1] != sub[d][r];
                        if (top && sub[d][r] > 0) {
                            String name = Subject.name(c, sub[d][r]);
                            txt.setColor(0xFFFFFFFF);
                            txt.setTextSize(sp(11));
                            int n = txt.breakText(name, true, colW - 2 * gap - Ui.dpf(c, 6), null);
                            cv.drawText(name, 0, n, rf.centerX(), rf.top + Ui.dpf(c, 18), txt);
                        }
                    } else if (temp[d][r]) {
                        fill.setColor(Ui.alpha(paintColor, 0xB0));
                        cv.drawRoundRect(rf, rad, rad, fill);
                    } else {
                        fill.setColor(cEmpty);
                        cv.drawRoundRect(rf, rad, rad, fill);
                    }
                }
            }
        }

        private void begin(float x, float y) {
            painting = true;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            paintColor = cb.paintColor();
            stroke(x, y);
            lastX = x;
            lastY = y;
        }

        private void stroke(float x, float y) {
            int d = dayAt(x), r = rowAt(y);
            if (d < 0 || r < 0 || taken[d][r] || temp[d][r]) return;
            temp[d][r] = true;
            painted.add(new int[]{days[d], FROM + r});
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX(), y = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = lastX = x;
                    downY = lastY = y;
                    downD = dayAt(x);
                    downR = rowAt(y);
                    if (downD < 0 || downR < 0) return false;
                    moved = false;
                    onTaken = taken[downD][downR];
                    if (!onTaken) {
                        if (needsScroll()) {
                            pending = true;
                            postDelayed(armPaint, ViewConfiguration.getLongPressTimeout());
                        } else {
                            begin(x, y);
                        }
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (painting) {
                        float dist = (float) Math.hypot(x - lastX, y - lastY);
                        int steps = Math.max(1, (int) (dist / (Math.min(colW, rowH) / 3f)));
                        for (int i = 1; i <= steps; i++) stroke(lastX + (x - lastX) * i / steps, lastY + (y - lastY) * i / steps);
                        lastX = x;
                        lastY = y;
                    } else if (Math.abs(x - downX) > slop || Math.abs(y - downY) > slop) {
                        moved = true;
                        if (pending) {
                            pending = false;
                            removeCallbacks(armPaint);
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    removeCallbacks(armPaint);
                    pending = false;
                    if (painting) {
                        commit();
                    } else if (onTaken && !moved && dayAt(x) == downD && rowAt(y) == downR) {
                        performClick();
                        cb.onErase(days[downD], FROM + downR);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(armPaint);
                    pending = false;
                    if (painting) {
                        for (int[] p : painted) for (int d = 0; d < COLS; d++) if (days[d] == p[0]) temp[d][p[1] - FROM] = false;
                        painted.clear();
                        painting = false;
                        invalidate();
                    }
                    return true;
                default:
                    return true;
            }
        }

        private void commit() {
            painting = false;
            List<int[]> cells = new ArrayList<>(painted);
            painted.clear();
            if (!cells.isEmpty()) cb.onPaint(cells);
            reload();
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }
    }
}
