package com.todo.app;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Map;

/** Study statistics: today against the goal, streak, a seven day chart and minutes per subject. */
public class StatsActivity extends SheetActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("إحصائياتي", "", null, "تم", v -> finish());
        render();
    }

    private void render() {
        int today = StudyLog.todayMinutes(this);
        int goal = Store.i(this, "goal_min", 120);

        LinearLayout hero = Ui.group(this);
        hero.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        TextView big = Ui.text(this, "", 34, R.color.text_primary);
        big.setTypeface(Ui.light());
        Anim.countUp(big, today, m -> Fmt.n(this, Fmt.dur(m)));
        hero.addView(big);
        hero.addView(Ui.text(this, Fmt.n(this, "من هدفك اليومي " + Fmt.dur(goal)), 14, R.color.text_secondary));
        hero.addView(progress(Math.min(1f, today / (float) Math.max(1, goal)), today >= goal));
        if (today >= goal) {
            TextView t = Ui.text(this, "حققت هدف اليوم! برافو", 14, R.color.ok);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = Ui.dp(this, 8);
            hero.addView(t, lp);
        }
        body.addView(hero);

        LinearLayout g = addGroup();
        Ui.addRow(g, Ui.row(this, R.drawable.ic_flag, R.color.warn, "أيام متتالية", Fmt.n(this, StudyLog.streak(this) + " يوم"), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_timer, R.color.accent, "مجموع وقت الدراسة", Fmt.n(this, Fmt.dur(StudyLog.totalMinutes(this))), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_check_circle, R.color.ok, "الجلسات المكتملة", Fmt.n(this, String.valueOf(StudyLog.totalSessions(this))), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_lock, R.color.indigo, "جلسات صارمة", Fmt.n(this, String.valueOf(StudyLog.strictSessions(this))), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_bell, R.color.bad, "مرات التشتّت", Fmt.n(this, String.valueOf(StudyLog.totalDistractions(this))), false, null), true);

        body.addView(Ui.sectionTitle(this, "آخر ٧ أيام (بالدقائق)"));
        LinearLayout chart = Ui.group(this);
        BarsView bars = new BarsView(this);
        int[] v = StudyLog.lastDays(this, 7);
        String[] labels = new String[7];
        for (int i = 0; i < 7; i++) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_MONTH, -(6 - i));
            labels[i] = Fmt.DAYS_SHORT[cal.get(Calendar.DAY_OF_WEEK)];
        }
        bars.set(v, labels, goal);
        chart.addView(bars);
        bars.animateIn();
        body.addView(chart);

        Map<Integer, Integer> by = StudyLog.bySubject(this, 7);
        if (!by.isEmpty()) {
            body.addView(Ui.sectionTitle(this, "حسب المادة (آخر ٧ أيام)"));
            LinearLayout sg = Ui.group(this);
            int max = 1;
            for (int m : by.values()) max = Math.max(max, m);
            for (Map.Entry<Integer, Integer> e : by.entrySet()) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
                LinearLayout top = new LinearLayout(this);
                top.setGravity(Gravity.CENTER_VERTICAL);
                String name = e.getKey() > 0 ? Subject.name(this, e.getKey()) : "بدون مادة";
                if (name.isEmpty()) name = "مادة محذوفة";
                top.addView(Ui.text(this, name, 16, R.color.text_primary), new LinearLayout.LayoutParams(0, -2, 1f));
                top.addView(Ui.text(this, Fmt.n(this, Fmt.dur(e.getValue())), 14, R.color.text_secondary));
                row.addView(top);
                int col = e.getKey() > 0 ? Subject.color(this, e.getKey()) : Ui.color(this, R.color.text_hint);
                row.addView(bar(e.getValue() / (float) max, col));
                Ui.addRow(sg, row, false);
            }
        }
    }

    private View progress(float f, boolean done) {
        return bar(f, Ui.color(this, done ? R.color.ok : R.color.accent));
    }

    private View bar(final float f, final int color) {
        LinearLayout track = new LinearLayout(this);
        track.setBackground(Ui.rect(Ui.color(this, R.color.neutral_soft), Ui.dpf(this, 4)));
        View fill = new View(this);
        fill.setBackground(Ui.rect(color, Ui.dpf(this, 4)));
        Anim.fillX(fill);
        track.addView(fill, new LinearLayout.LayoutParams(0, -1, Math.max(0.02f, f)));
        View rest = new View(this);
        track.addView(rest, new LinearLayout.LayoutParams(0, -1, Math.max(0.0001f, 1f - f)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 8));
        lp.topMargin = Ui.dp(this, 10);
        track.setLayoutParams(lp);
        track.setWeightSum(Math.max(0.02f, f) + Math.max(0.0001f, 1f - f));
        return track;
    }
}
