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
    private static final int STEPS = 7;
    private static final int[] KINDS = {Scene.SUBJECTS, Scene.LECTURES, Scene.EXAMS, Scene.DAYS, Scene.TIME, Scene.SESSION, Scene.WEEK};
    private static final String[] TITLES = {"موادّك", "محاضراتك (اختياري)", "امتحاناتك (اختياري)", "أيام الدراسة",
            "وقت الدراسة", "الجلسات والراحة", "جاهز نبني؟"};
    private static final String[] TEXTS = {
            "المادة هي كل مقرّر بتدرسه. أضفها واختار لونها وصعوبتها، لأن المواد الصعبة بتاخد وقت دراسة أكتر بالبرنامج.",
            "أضف أوقات محاضراتك الثابتة حتى ما تنحط جلسات الدراسة فوقها. تقدر تتخطى هالخطوة وترجع لها بعدين.",
            "إذا حدّدت موعد الامتحان، التطبيق بيزيد وقت مراجعة المادة كل ما قرب الموعد (بآخر ٣ أسابيع).",
            "اختار الأيام اللي بتقدر تدرس فيها. الأيام اللي ما بتختارها بتبقى فاضية تماماً.",
            "من أي ساعة لأي ساعة بتقدر تدرس؟ الجلسات بتنوزّع ضمن هالفترة بس. والوقت المفضّل بيحدد وين تتجمّع.",
            "مدة الجلسة الواحدة والاستراحة بينها، وكم بدك تدرس باليوم. التطبيق بيقسّم هدفك لجلسات.",
            "هاد ملخّص اختياراتك. اضغط بناء والتطبيق بيوزّع الجلسات على أسبوعك، وبتعدّل عليها بعدين متل ما بدك."};
    private static final String[] PREFS = {"الصبح بدري", "بعد الظهر", "المسا", "الليل"};

    private int step;
    private boolean built;
    private Scene scene;
    private TextView counter, title, explain, nextBtn, backBtn;
    private LinearLayout controls;
    private LinearLayout dots;
    private ScrollView scroll;
    private TextView sessionSummary;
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
        nextBtn.setText(s == STEPS - 1 ? "ابنِ البرنامج" : "التالي");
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
        if (step == 3 && Store.i(this, "p_days", Planner.DEFAULT_DAYS) == 0) {
            Ui.toast(this, "اختار يوم دراسة واحد على الأقل");
            return;
        }
        if (step < STEPS - 1) {
            show(step + 1, true);
            return;
        }
        int n = Planner.generate(this);
        if (n < 0) {
            Ui.toast(this, "أضف مادة وحدة على الأقل");
            show(0, true);
        } else if (n == 0) {
            Ui.toast(this, "ما لقيت أوقات فاضية، وسّع وقت الدراسة أو قصّر الجلسة");
            show(4, true);
        } else {
            built = true;
            scene.setKind(Scene.DONE);
            counter.setText("");
            title.setText("انبنى برنامجك");
            explain.setText(Fmt.n(this, "حطّينا لك " + n + " جلسة دراسة بالأسبوع حسب موادّك ووقتك. فيك تعدّل أو تحذف أي جلسة من تبويب البرنامج."));
            controls.removeAllViews();
            backBtn.setVisibility(View.INVISIBLE);
            nextBtn.setText("عرض البرنامج");
            for (int i = 0; i < dots.getChildCount(); i++) {
                dots.getChildAt(i).setBackground(Ui.rect(Ui.color(this, R.color.ok), Ui.dpf(this, 2)));
            }
            Ui.enter(title, 0);
            Ui.enter(explain, 1);
        }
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
            case 3:
                stepDays();
                break;
            case 4:
                stepTime();
                break;
            case 5:
                stepSession();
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

    private void stepDays() {
        final int[] mask = {Store.i(this, "p_days", Planner.DEFAULT_DAYS)};
        final TextView count = Ui.text(this, "", 14, R.color.text_secondary);
        count.setPaddingRelative(Ui.dp(this, 32), Ui.dp(this, 10), Ui.dp(this, 32), 0);
        int[][] rows = {{0, 1, 2, 3}, {4, 5, 6}};
        for (int[] row : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2);
            ll.setMargins(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4));
            for (int i : row) {
                final int dow = Fmt.ORDER[i];
                final TextView chip = new TextView(this);
                chip.setText(Fmt.DAYS[dow]);
                chip.setTextSize(16);
                chip.setGravity(Gravity.CENTER);
                chip.setTypeface(Ui.medium());
                paintDay(chip, (mask[0] & (1 << (dow - 1))) != 0);
                chip.setOnClickListener(v -> {
                    mask[0] ^= 1 << (dow - 1);
                    Store.putI(this, "p_days", mask[0]);
                    paintDay(chip, (mask[0] & (1 << (dow - 1))) != 0);
                    Ui.tick(v);
                    count.setText(daysText(mask[0]));
                });
                Ui.press(this, chip);
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f);
                cl.setMarginStart(Ui.dp(this, 8));
                line.addView(chip, cl);
            }
            controls.addView(line, ll);
        }
        count.setText(daysText(mask[0]));
        controls.addView(count);
    }

    private String daysText(int mask) {
        int n = 0;
        for (int d = 0; d < 7; d++) if ((mask & (1 << d)) != 0) n++;
        return n == 0 ? "ما اخترت أي يوم" : Fmt.n(this, "اخترت " + n + (n <= 2 ? " يوم" : n <= 10 ? " أيام" : " يوم"));
    }

    private void paintDay(TextView chip, boolean on) {
        chip.setBackground(Ui.rect(on ? Ui.color(this, R.color.accent) : Ui.color(this, R.color.surface), Ui.dpf(this, 12)));
        chip.setTextColor(on ? Ui.color(this, R.color.on_accent) : Ui.color(this, R.color.text_primary));
    }

    private void stepTime() {
        LinearLayout g = group();
        g.addView(timeRow("من الساعة", "p_start", 16 * 60, true));
        g.addView(Ui.hairline(this, 16));
        g.addView(timeRow("إلى الساعة", "p_end", 22 * 60, false));

        controls.addView(Ui.sectionTitle(this, "وقتك المفضّل للدراسة"));
        int cur = Math.max(0, Math.min(3, Store.i(this, "p_pref", 2)));
        final TextView[] chips = new TextView[4];
        int[][] rows = {{0, 1}, {2, 3}};
        for (int[] row : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2);
            ll.setMargins(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4));
            for (int i : row) {
                final int idx = i;
                TextView chip = new TextView(this);
                chip.setText(PREFS[i]);
                chip.setTextSize(16);
                chip.setGravity(Gravity.CENTER);
                chip.setTypeface(Ui.medium());
                chips[i] = chip;
                paintDay(chip, i == cur);
                chip.setOnClickListener(v -> {
                    Store.putI(this, "p_pref", idx);
                    for (int k = 0; k < 4; k++) paintDay(chips[k], k == idx);
                    Ui.tick(v);
                });
                Ui.press(this, chip);
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f);
                cl.setMarginStart(Ui.dp(this, 8));
                line.addView(chip, cl);
            }
            controls.addView(line, ll);
        }
    }

    /** A "title   [-]  16:00  [+]" row that moves the time by half an hour. */
    private View timeRow(String label, final String key, final int def, final boolean isStart) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(this, 56));
        r.setPaddingRelative(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        r.addView(Ui.text(this, label, 17, R.color.text_primary), new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView value = Ui.text(this, Fmt.minOfDay(this, Store.i(this, key, def)), 17, R.color.text_primary);
        value.setTypeface(Ui.medium());
        value.setGravity(Gravity.CENTER);
        value.setMinWidth(Ui.dp(this, 96));
        r.addView(roundBtn("\u2212", v -> moveTime(key, def, isStart, -30, value)));
        r.addView(value);
        r.addView(roundBtn("+", v -> moveTime(key, def, isStart, 30, value)));
        return r;
    }

    private void moveTime(String key, int def, boolean isStart, int delta, TextView value) {
        int start = Store.i(this, "p_start", 16 * 60);
        int end = Store.i(this, "p_end", 22 * 60);
        int cur = isStart ? start : end;
        int nv = cur + delta;
        if (isStart) nv = Math.max(4 * 60, Math.min(end - 60, nv));
        else nv = Math.max(start + 60, Math.min(24 * 60 - 30, nv));
        if (nv == cur) return;
        Store.putI(this, key, nv);
        value.setText(Fmt.minOfDay(this, nv));
        Ui.tick(value);
    }

    private TextView roundBtn(String label, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(20);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setTextColor(Ui.color(this, R.color.accent));
        b.setBackground(Ui.oval(Ui.color(this, R.color.neutral_soft)));
        b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        Ui.press(this, b);
        b.setOnClickListener(l);
        return b;
    }

    private void stepSession() {
        LinearLayout g = group();
        sessionSummary = Ui.footnote(this, "");
        g.addView(new Forms.Stepper(this, "مدة الجلسة", Store.i(this, "p_len", 50), 20, 120, 5, "د", v -> {
            Store.putI(this, "p_len", v);
            updateSessionSummary();
        }).view);
        g.addView(Ui.hairline(this, 16));
        g.addView(new Forms.Stepper(this, "الاستراحة بين الجلسات", Store.i(this, "p_brk", 10), 0, 30, 5, "د", v -> {
            Store.putI(this, "p_brk", v);
            updateSessionSummary();
        }).view);
        g.addView(Ui.hairline(this, 16));
        g.addView(new Forms.Stepper(this, "هدف الدراسة باليوم", Store.i(this, "p_goal", 180), 30, 600, 30, "د", v -> {
            Store.putI(this, "p_goal", v);
            updateSessionSummary();
        }).view);
        controls.addView(sessionSummary);
        updateSessionSummary();
    }

    private void updateSessionSummary() {
        if (sessionSummary == null) return;
        int len = Math.max(1, Store.i(this, "p_len", 50));
        int goal = Store.i(this, "p_goal", 180);
        int perDay = Math.max(1, goal / len);
        sessionSummary.setText(Fmt.n(this, "يعني تقريباً " + perDay + (perDay <= 2 ? " جلسة" : perDay <= 10 ? " جلسات" : " جلسة") + " باليوم، كل وحدة " + Fmt.dur(len) + "."));
    }

    private void stepSummary() {
        LinearLayout g = group();
        List<Subject> subs = Subject.all(this);
        int lectures = 0;
        for (Block bl : Block.all(this)) if (bl.type == Block.LECTURE) lectures++;
        int mask = Store.i(this, "p_days", Planner.DEFAULT_DAYS);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_book, R.color.violet, "المواد", Fmt.n(this, String.valueOf(subs.size())), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_tag, R.color.indigo, "المحاضرات", Fmt.n(this, String.valueOf(lectures)), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_flag, R.color.bad, "امتحانات قادمة", Fmt.n(this, String.valueOf(Exam.upcoming(this).size())), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_calendar, R.color.warn, "أيام الدراسة", daysText(mask), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_clock, R.color.info, "الوقت",
                Fmt.minOfDay(this, Store.i(this, "p_start", 16 * 60)) + " - " + Fmt.minOfDay(this, Store.i(this, "p_end", 22 * 60)), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_timer, R.color.ok, "الجلسة / الهدف",
                Fmt.n(this, Fmt.dur(Store.i(this, "p_len", 50)) + " / " + Fmt.dur(Store.i(this, "p_goal", 180))), false, null), true);
        controls.addView(Ui.footnote(this, "البناء بيستبدل الجلسات التلقائية القديمة بس. محاضراتك وجلساتك اللي أضفتها بإيدك بتبقى."));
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
