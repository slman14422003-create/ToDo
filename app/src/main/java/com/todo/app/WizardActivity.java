package com.todo.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import android.content.res.ColorStateList;

import java.util.List;

/**
 * Step by step builder of the study plan. Every step has a small looping animation that shows what the step
 * means, one sentence that explains it in plain words, and only the few controls that belong to the step.
 */
public class WizardActivity extends BaseActivity {
    private static final int STEPS = 4;
    private static final int[] KINDS = {Scene.SUBJECTS, Scene.LECTURES, Scene.EXAMS, Scene.WEEK};
    private static final String[] TITLES = {"موادّك", "محاضراتك (اختياري)", "امتحاناتك (اختياري)", "جاهز"};
    private static final String[] TEXTS = {
            "أضف كل مقرّر بتدرسه واختار لونه. بعدين بتحط جلساته بنفسك بالجدول.",
            "أضف أوقات محاضراتك الثابتة. تقدر تتخطى هالخطوة وترجع لها بعدين.",
            "حدّد موعد الامتحان حتى يظهر لك بأعلى البرنامج وبتعرف قديش باقي.",
            "كمّل من تبويب البرنامج: أضف الجلسات بنفسك، أو اضغط على خانة فاضية بالجدول الأسبوعي."};

    private int step;
    private boolean built;
    private Scene scene;
    private TextView counter, title, explain, nextBtn, backBtn;
    private LinearLayout controls;
    private LinearLayout dots;
    private ScrollView scroll;
    private final Runnable onBus = this::buildControls;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.bg_group));
        useGroupedBackground();

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPaddingRelative(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 6), 0);
        counter = Ui.text(this, "", 14, R.color.text_secondary);
        top.addView(counter, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = Ui.text(this, "إغلاق", 16, R.color.accent);
        close.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        close.setOnClickListener(v -> finish());
        top.addView(close);
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < STEPS; i++) {
            View d = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 4), 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(this, 5));
            dots.addView(d, lp);
        }
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
        dl.setMargins(Ui.dp(this, 20), Ui.dp(this, 6), Ui.dp(this, 20), 0);
        root.addView(dots, dl);

        scene = new Scene(this, KINDS[0]);
        root.addView(scene, new LinearLayout.LayoutParams(-1, Ui.dp(this, 160)));

        title = Ui.text(this, "", 24, R.color.text_primary);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setPaddingRelative(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        explain = Ui.text(this, "", 16, R.color.text_secondary);
        explain.setLineSpacing(0f, 1.15f);
        explain.setPaddingRelative(Ui.dp(this, 20), Ui.dp(this, 6), Ui.dp(this, 20), Ui.dp(this, 10));
        root.addView(explain, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClipToPadding(false);
        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 16));
        scroll.addView(controls, new ViewGroup.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 14));
        backBtn = Forms.button(this, "رجوع", false, v -> {
            if (step > 0 && !built) show(step - 1, true);
        });
        nextBtn = Forms.primary(this, "التالي", v -> onNext());
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f);
        bl.setMarginEnd(Ui.dp(this, 10));
        bottom.addView(backBtn, bl);
        bottom.addView(nextBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 2f));
        root.addView(bottom, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
        show(0, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bus.listen(onBus);
        if (controls != null && !built) buildControls();
    }

    @Override
    protected void onPause() {
        Bus.unlisten(onBus);
        super.onPause();
    }

    // ------------------------------------------------------------------ navigation

    private void show(int s, boolean animate) {
        step = s;
        scene.setKind(KINDS[s]);
        counter.setText(Fmt.n(this, "الخطوة " + (s + 1) + " من " + STEPS));
        title.setText(TITLES[s]);
        explain.setText(TEXTS[s]);
        for (int i = 0; i < dots.getChildCount(); i++) {
            dots.getChildAt(i).setBackground(Ui.rect(i <= s ? Ui.color(this, R.color.accent) : Ui.color(this, R.color.neutral_soft), Ui.dpf(this, 2)));
        }
        backBtn.setVisibility(s == 0 ? View.INVISIBLE : View.VISIBLE);
        nextBtn.setText(s == STEPS - 1 ? "افتح البرنامج" : "التالي");
        buildControls();
        scroll.scrollTo(0, 0);
        if (animate) {
            Ui.enter(scene, 0);
            Ui.enter(title, 1);
            Ui.enter(explain, 2);
            Ui.enter(controls, 3);
        }
    }

    private void onNext() {
        if (built) {
            toPlan();
            return;
        }
        if (step == 0 && Subject.all(this).isEmpty()) {
            Ui.toast(this, "أضف مادة وحدة على الأقل");
            return;
        }
        if (step < STEPS - 1) {
            show(step + 1, true);
            return;
        }
        toPlan();
    }

    private void toPlan() {
        startActivity(new Intent(this, MainActivity.class).putExtra("tab", NavBar.PLAN)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }

    // ------------------------------------------------------------------ controls of every step

    private void buildControls() {
        if (controls == null || built) return;
        controls.removeAllViews();
        switch (step) {
            case 0:
                stepSubjects();
                break;
            case 1:
                stepLectures();
                break;
            case 2:
                stepExams();
                break;
            default:
                stepSummary();
                break;
        }
    }

    private LinearLayout group() {
        LinearLayout g = Ui.group(this);
        controls.addView(g);
        return g;
    }

    private void stepSubjects() {
        LinearLayout g = group();
        SubjectsActivity.addRows(this, g);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_add, R.color.accent, "إضافة مادة", null, false,
                v -> SubjectsActivity.edit(this, null, id -> { })), true);
    }

    private void stepLectures() {
        LinearLayout g = group();
        for (Block bl : Block.sorted(this)) {
            if (bl.type != Block.LECTURE) continue;
            final Block lec = bl;
            LinearLayout r = Ui.row(this, 0, R.color.accent, bl.title(this), Fmt.n(this, Fmt.DAYS_SHORT[bl.day] + " " + Fmt.minOfDay(this, bl.start)),
                    false, v -> startActivity(new Intent(this, BlockEditActivity.class).putExtra("id", lec.id).putExtra("type", Block.LECTURE)));
            ImageButton del = trash(v -> {
                Block.delete(this, lec.id);
                Ui.toast(this, "انحذفت المحاضرة");
            });
            r.addView(del, trashParams());
            Ui.addRow(g, r, false);
        }
        Ui.addRow(g, Ui.row(this, R.drawable.ic_add, R.color.indigo, "إضافة محاضرة", null, false,
                v -> startActivity(new Intent(this, BlockEditActivity.class).putExtra("id", 0).putExtra("type", Block.LECTURE))), true);
    }

    private void stepExams() {
        LinearLayout g = group();
        for (Exam e : Exam.upcoming(this)) {
            final Exam ex = e;
            LinearLayout r = Ui.row(this, 0, R.color.accent, Subject.name(this, e.subjectId), Fmt.dayWord(this, Fmt.daysFromToday(e.date)), false, null);
            ImageButton del = trash(v -> Pick.confirm(this, "الامتحان", "بدك تحذف هالامتحان؟", "حذف", () -> Exam.delete(this, ex.id)));
            r.addView(del, trashParams());
            Ui.addRow(g, r, false);
        }
        Ui.addRow(g, Ui.row(this, R.drawable.ic_flag, R.color.bad, "إضافة موعد امتحان", null, false, v -> PlanTab.addExam(this)), true);
    }

    private void stepSummary() {
        LinearLayout g = group();
        List<Subject> subs = Subject.all(this);
        int lectures = 0, sessions = 0;
        for (Block bl : Block.all(this)) {
            if (bl.type == Block.LECTURE) lectures++;
            else sessions++;
        }
        Ui.addRow(g, Ui.row(this, R.drawable.ic_book, R.color.violet, "المواد", Fmt.n(this, String.valueOf(subs.size())), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_tag, R.color.indigo, "المحاضرات", Fmt.n(this, String.valueOf(lectures)), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_flag, R.color.bad, "امتحانات قادمة", Fmt.n(this, String.valueOf(Exam.upcoming(this).size())), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_calendar, R.color.warn, "الجلسات", Fmt.n(this, String.valueOf(sessions)), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_add, R.color.accent, "إضافة جلسة دراسة", null, false,
                v -> startActivity(new Intent(this, BlockEditActivity.class).putExtra("id", 0).putExtra("type", Block.STUDY))), true);
        controls.addView(Ui.footnote(this, "التطبيق ما بيرتّب شي لحاله. أنت بتحدد المادة والساعة."));
    }

    // ------------------------------------------------------------------ small helpers

    private ImageButton trash(View.OnClickListener l) {
        ImageButton del = Ui.iconButton(this, R.drawable.ic_delete, R.string.cd_delete, false, l);
        del.setImageTintList(ColorStateList.valueOf(Ui.color(this, R.color.bad)));
        return del;
    }

    private LinearLayout.LayoutParams trashParams() {
        Context c = this;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40));
        lp.setMarginStart(Ui.dp(c, 6));
        return lp;
    }
}
