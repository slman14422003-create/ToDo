package com.todo.app;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** Display and reminder options of the weekly plan. The plan itself is always built by hand. */
public class PlanPrefsActivity extends SheetActivity {
    private static final int[] LENS = {30, 45, 60, 90, 120};
    private static final int[] BREAKS = {0, 5, 10, 15, 20, 30};
    private static final String[] STYLES = {"أسبوعي (جدول)", "يومي (قائمة)", "زمني (خط)", "بالمواد (بطاقات)"};
    private static final String[] DENSITY = {"مضغوط", "عادي", "مريح"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("إعدادات البرنامج", "", null, "تم", v -> finish());
        render();
    }

    private static int indexOf(int[] a, int v) {
        for (int i = 0; i < a.length; i++) if (a[i] == v) return i;
        return -1;
    }

    private void render() {
        body.removeAllViews();

        LinearLayout g1 = addGroup();
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_palette, R.color.violet, "تصميم العرض", STYLES[Math.max(0, Math.min(3, Store.i(this, "p_style", 1)))], true, v ->
                Pick.choose(this, "تصميم العرض", STYLES, Store.i(this, "p_style", 1), w -> {
                    Store.putI(this, "p_style", w);
                    Bus.changed();
                    render();
                })), true);
        Ui.addRow(g1, Ui.switchRow(this, R.drawable.ic_clock, R.color.warn, "نظام 24 ساعة", "الافتراضي 12 ساعة (ص / م)", Fmt.is24(this), (btn, on) -> {
            Store.putB(this, "time24", on);
            Bus.changed();
        }), true);
        Ui.addRow(g1, Ui.switchRow(this, R.drawable.ic_palette, R.color.accent, "تلوين الجلسات حسب المادة", "بدونه: حسب النوع (محاضرة، دراسة، مراجعة)", Store.b(this, "p_color_subject", true), (btn, on) -> {
            Store.putB(this, "p_color_subject", on);
            Bus.changed();
        }), true);

        LinearLayout g2 = addGroup();
        final int[] ord = Fmt.ORDER;
        int firstCur = indexOf(ord, Store.i(this, "p_first_day", 7));
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_calendar, R.color.ok, "أول يوم بالأسبوع", Fmt.DAYS[ord[Math.max(0, firstCur)]], true, v -> {
            String[] names = new String[7];
            for (int i = 0; i < 7; i++) names[i] = Fmt.DAYS[ord[i]];
            Pick.choose(this, "أول يوم بالأسبوع", names, Math.max(0, indexOf(ord, Store.i(this, "p_first_day", 7))), w -> {
                Store.putI(this, "p_first_day", ord[w]);
                Bus.changed();
                render();
            });
        }), true);
        Ui.addRow(g2, Ui.switchRow(this, R.drawable.ic_sun, R.color.warn, "إظهار الجمعة والسبت", "عند الإيقاف بيختفوا من الجدول الأسبوعي", Store.b(this, "p_weekends", true), (btn, on) -> {
            Store.putB(this, "p_weekends", on);
            Bus.changed();
        }), true);
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_sun, R.color.info, "بداية الجدول", hourText("p_h_from", false), true, v -> pickHour("بداية الجدول", "p_h_from", false)), true);
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_moon, R.color.indigo, "نهاية الجدول", hourText("p_h_to", true), true, v -> pickHour("نهاية الجدول", "p_h_to", true)), true);
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_layers, R.color.violet, "حجم الخانات", DENSITY[Math.max(0, Math.min(2, Store.i(this, "p_density", 1)))], true, v ->
                Pick.choose(this, "حجم الخانات", DENSITY, Math.max(0, Math.min(2, Store.i(this, "p_density", 1))), w -> {
                    Store.putI(this, "p_density", w);
                    Bus.changed();
                    render();
                })), true);

        LinearLayout g3 = addGroup();
        Ui.addRow(g3, Ui.row(this, R.drawable.ic_timer, R.color.accent, "مدة الجلسة الجديدة", Fmt.n(this, Store.i(this, "p_len", 60) + " دقيقة"), true,
                v -> pickMinutes("مدة الجلسة الجديدة", "p_len", LENS, 60, 10, 360)), true);
        Ui.addRow(g3, Ui.row(this, R.drawable.ic_repeat, R.color.lime, "فراغ بين الجلسات", Fmt.n(this, Store.i(this, "p_break", 0) + " دقيقة"), true,
                v -> pickMinutes("فراغ بين الجلسات", "p_break", BREAKS, 0, 0, 120)), true);

        LinearLayout g4 = addGroup();
        Ui.addRow(g4, Ui.switchRow(this, R.drawable.ic_bell, R.color.bad, "نبّهني قبل الجلسة", null, Store.b(this, "p_notify", true), (btn, on) -> {
            Store.putB(this, "p_notify", on);
            Block.scheduleAll(this);
        }), true);
        Ui.addRow(g4, Ui.row(this, R.drawable.ic_alarm, R.color.warn, "قبل بـ", Fmt.n(this, Store.i(this, "p_lead", 10) + " دقيقة"), true,
                v -> pickMinutes("قبل الجلسة", "p_lead", Block.LEADS, 10, 1, 240)), true);
        Ui.addRow(g4, Ui.switchRow(this, R.drawable.ic_sound, R.color.info, "صوت تنبيه الجلسات", "بدونه: إشعار صامت", Store.b(this, "p_sound", true), (btn, on) -> {
            Store.putB(this, "p_sound", on);
            Bus.changed();
        }), true);
        int sum = Store.i(this, "p_summary_time", -1);
        Ui.addRow(g4, Ui.row(this, R.drawable.ic_list, R.color.accent, "ملخص اليوم الصباحي", sum < 0 ? "مطفأ" : Fmt.minOfDay(this, sum), true, v -> pickSummary()), true);
        Ui.addRow(g4, Ui.switchRow(this, R.drawable.ic_moon, R.color.violet, "عدم الإزعاج أثناء جلسات الدراسة", "بيشتغل من بداية جلسة الدراسة أو المراجعة لنهايتها",
                Store.b(this, Dnd.K_BLOCK, false), (btn, on) -> {
                    Store.putB(this, Dnd.K_BLOCK, on);
                    if (on && !Dnd.granted(this)) {
                        Pick.confirm(this, "صلاحية عدم الإزعاج", "لازم تسمح للتطبيق بالتحكم بوضع عدم الإزعاج.", "فتح الإعدادات", () -> Perms.open(this, Perms.DND));
                    }
                    Block.scheduleAll(this);
                }), true);

        LinearLayout g5 = addGroup();
        Ui.addRow(g5, Ui.switchRow(this, R.drawable.ic_chart, R.color.ok, "تقرير أسبوعي", "كل جمعة مساءً: وقت دراستك ومستواك وسلسلتك", Store.b(this, "n_weekly", true), (btn, on) -> {
            Store.putB(this, "n_weekly", on);
            Sched.scheduleWeekly(this);
        }), true);
        Ui.addRow(g5, Ui.switchRow(this, R.drawable.ic_flag, R.color.warn, "تنبيه السلسلة", "المسا، لو عندك سلسلة وما درست اليوم", Store.b(this, "n_streak", true), (btn, on) -> {
            Store.putB(this, "n_streak", on);
            Sched.scheduleStreak(this);
        }), true);

        body.addView(Forms.button(this, "موادي (إضافة وحذف)", false, v -> startActivity(new android.content.Intent(this, SubjectsActivity.class))));
        body.addView(Ui.footnote(this, "البرنامج كله يدوي: أنت بتحدد المادة واليوم والساعة. اضغط على خانة فاضية بالجدول الأسبوعي لإضافة جلسة بسرعة."));
    }

    private String hourText(String key, boolean end) {
        int h = Store.i(this, key, -1);
        if (h < 0) return "تلقائي";
        if (end && h >= 24) return "نهاية اليوم";
        return Fmt.hourLabel(this, h % 24);
    }

    private void pickHour(String title, final String key, final boolean end) {
        final int first = end ? 1 : 0, last = end ? 24 : 23;
        int cur = Store.i(this, key, -1);
        String[] labels = new String[last - first + 2];
        labels[0] = "تلقائي";
        for (int h = first; h <= last; h++) labels[h - first + 1] = end && h == 24 ? "نهاية اليوم" : Fmt.hourLabel(this, h % 24);
        int sel = cur >= first && cur <= last ? cur - first + 1 : 0;
        Pick.choose(this, title, labels, sel, w -> {
            Store.putI(this, key, w == 0 ? -1 : first + w - 1);
            Bus.changed();
            render();
        });
    }

    private void pickMinutes(final String title, final String key, final int[] values, final int def, final int min, final int max) {
        final int cur = Store.i(this, key, def);
        String[] labels = new String[values.length + 1];
        int sel = values.length;
        for (int i = 0; i < values.length; i++) {
            labels[i] = Fmt.n(this, values[i] + " دقيقة");
            if (values[i] == cur) sel = i;
        }
        labels[values.length] = "مخصص...";
        Pick.choose(this, title, labels, sel, w -> {
            if (w < values.length) apply(key, values[w]);
            else askNumber(title, key, cur, min, max);
        });
    }

    private void askNumber(String title, final String key, int cur, final int min, final int max) {
        final EditText e = Forms.field(this, "بالدقائق", String.valueOf(cur), false);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), 0);
        box.addView(e, new FrameLayout.LayoutParams(-1, -2));
        new Dlg(this).setTitle(title).setView(box)
                .setPositiveButton("تم", (d, w) -> {
                    int v = Fmt.parseInt(e.getText().toString(), -1);
                    if (v < min || v > max) {
                        Ui.toast(this, Fmt.n(this, "اكتب رقم بين " + min + " و" + max));
                        return;
                    }
                    apply(key, v);
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void apply(String key, int value) {
        Store.putI(this, key, value);
        if (key.equals("p_lead")) Block.scheduleAll(this);
        Bus.changed();
        render();
    }

    private void pickSummary() {
        final int cur = Store.i(this, "p_summary_time", -1);
        String[] labels = {"مطفأ", "اختيار الوقت"};
        Pick.choose(this, "ملخص اليوم الصباحي", labels, cur < 0 ? 0 : 1, w -> {
            if (w == 0) {
                Store.putI(this, "p_summary_time", -1);
                Sched.scheduleSummary(this);
                render();
                return;
            }
            int at = cur < 0 ? 7 * 60 : cur;
            new TimePickerDialog(this, (view, h, m) -> {
                Store.putI(this, "p_summary_time", h * 60 + m);
                Sched.scheduleSummary(this);
                render();
            }, at / 60, at % 60, Fmt.is24(this)).show();
        });
    }
}
