package com.todo.app;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.LinearLayout;

/** The student's preferences for building the plan, and the button that builds it. */
public class PlanPrefsActivity extends SheetActivity {
    private static final int[] LENGTHS = {25, 30, 40, 45, 50, 60, 90};
    private static final int[] BREAKS = {5, 10, 15, 20};
    private static final int[] GOALS = {60, 90, 120, 180, 240, 300, 360, 480};
    private static final int[] LEADS = {5, 10, 15, 30};
    private static final String[] PREFS = {"الصبح بدري", "بعد الظهر", "المسا", "الليل"};
    private static final String[] STYLES = {"أسبوعي (جدول)", "يومي (قائمة)", "زمني (خط)", "بالمواد (بطاقات)"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("تفضيلات البرنامج", "", null, "تم", v -> finish());
        render();
    }

    private static int indexOf(int[] a, int v) {
        for (int i = 0; i < a.length; i++) if (a[i] == v) return i;
        return -1;
    }

    private void render() {
        body.removeAllViews();
        final int mask = Store.i(this, "p_days", Planner.DEFAULT_DAYS);
        StringBuilder dn = new StringBuilder();
        int count = 0;
        for (int d : Fmt.ORDER) {
            if ((mask & (1 << (d - 1))) != 0) {
                if (count > 0) dn.append("، ");
                dn.append(Fmt.DAYS_SHORT[d]);
                count++;
            }
        }
        LinearLayout g1 = addGroup();
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_calendar, R.color.accent, "أيام الدراسة", dn.length() == 0 ? "ولا يوم" : dn.toString(), true, v -> pickDays()), true);
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_sun, R.color.warn, "أبدأ من الساعة", Fmt.minOfDay(this, Store.i(this, "p_start", 16 * 60)), true, v -> pickTime("p_start", 16 * 60)), true);
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_moon, R.color.indigo, "وأخلّص الساعة", Fmt.minOfDay(this, Store.i(this, "p_end", 22 * 60)), true, v -> pickTime("p_end", 22 * 60)), true);
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_clock, R.color.info, "وقتي المفضل", PREFS[Math.max(0, Math.min(3, Store.i(this, "p_pref", 2)))], true, v ->
                Pick.choose(this, "وقتي المفضل", PREFS, Store.i(this, "p_pref", 2), w -> {
                    Store.putI(this, "p_pref", w);
                    render();
                })), true);

        LinearLayout g2 = addGroup();
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_timer, R.color.ok, "مدة الجلسة", Fmt.n(this, Fmt.dur(Store.i(this, "p_len", 50))), true, v -> pickNumber("مدة الجلسة", "p_len", 50, LENGTHS, false)), true);
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_sound, R.color.lime, "استراحة بين الجلسات", Fmt.n(this, Fmt.dur(Store.i(this, "p_brk", 10))), true, v -> pickNumber("الاستراحة", "p_brk", 10, BREAKS, false)), true);
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_flag, R.color.bad, "هدف الدراسة باليوم", Fmt.n(this, Fmt.dur(Store.i(this, "p_goal", 180))), true, v -> pickNumber("هدف اليوم", "p_goal", 180, GOALS, false)), true);

        LinearLayout g3 = addGroup();
        Ui.addRow(g3, Ui.row(this, R.drawable.ic_palette, R.color.violet, "تصميم العرض", STYLES[Math.max(0, Math.min(3, Store.i(this, "p_style", 1)))], true, v ->
                Pick.choose(this, "تصميم العرض", STYLES, Store.i(this, "p_style", 1), w -> {
                    Store.putI(this, "p_style", w);
                    render();
                })), true);
        Ui.addRow(g3, Ui.switchRow(this, R.drawable.ic_bell, R.color.bad, "نبّهني قبل الجلسة", null, Store.b(this, "p_notify", true), (btn, on) -> {
            Store.putB(this, "p_notify", on);
            Block.scheduleAll(this);
        }), true);
        Ui.addRow(g3, Ui.row(this, R.drawable.ic_alarm, R.color.warn, "قبل بـ", Fmt.n(this, Store.i(this, "p_lead", 10) + " دقيقة"), true, v -> pickNumber("قبل الجلسة", "p_lead", 10, LEADS, true)), true);

        body.addView(Forms.primary(this, "ابنِ البرنامج الآن", v -> {
            PlanTab.build(this);
        }));
        body.addView(Forms.button(this, "ابنِ برنامجي خطوة بخطوة", false, v -> startActivity(new android.content.Intent(this, WizardActivity.class))));
        body.addView(Ui.footnote(this, "البناء بيستبدل الجلسات التلقائية فقط. محاضراتك وجلساتك اليدوية بتبقى متل ما هي. المواد الصعبة والمواد القريب امتحانها بتاخد وقت أكتر."));
    }

    private void pickDays() {
        final String[] names = new String[7];
        final boolean[] on = new boolean[7];
        int mask = Store.i(this, "p_days", Planner.DEFAULT_DAYS);
        for (int i = 0; i < 7; i++) {
            names[i] = Fmt.DAYS[Fmt.ORDER[i]];
            on[i] = (mask & (1 << (Fmt.ORDER[i] - 1))) != 0;
        }
        new Dlg(this).setTitle("أيام الدراسة").setMultiChoiceItems(names, on, (d, i, checked) -> on[i] = checked)
                .setPositiveButton("تم", (d, w) -> {
                    int m = 0;
                    for (int i = 0; i < 7; i++) if (on[i]) m |= 1 << (Fmt.ORDER[i] - 1);
                    Store.putI(this, "p_days", m);
                    render();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void pickTime(final String key, int def) {
        int cur = Store.i(this, key, def);
        new TimePickerDialog(this, (view, h, m) -> {
            Store.putI(this, key, h * 60 + m);
            render();
        }, cur / 60, cur % 60, Fmt.is24(this)).show();
    }

    private void pickNumber(String title, final String key, int def, final int[] values, boolean plain) {
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) labels[i] = Fmt.n(this, plain ? values[i] + " دقيقة" : Fmt.dur(values[i]));
        Pick.choose(this, title, labels, indexOf(values, Store.i(this, key, def)), w -> {
            Store.putI(this, key, values[w]);
            if (key.equals("p_lead")) Block.scheduleAll(this);
            render();
        });
    }
}
