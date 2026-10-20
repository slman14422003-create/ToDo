package com.todo.app;

import android.os.Bundle;
import android.widget.LinearLayout;

/** Display and reminder options of the weekly plan. The plan itself is always built by hand. */
public class PlanPrefsActivity extends SheetActivity {
    private static final int[] LEADS = {5, 10, 15, 30};
    private static final String[] STYLES = {"أسبوعي (جدول)", "يومي (قائمة)", "زمني (خط)", "بالمواد (بطاقات)"};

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
                    render();
                })), true);
        Ui.addRow(g1, Ui.switchRow(this, R.drawable.ic_clock, R.color.warn, "نظام 24 ساعة", "الافتراضي 12 ساعة (ص / م)", Fmt.is24(this), (btn, on) -> {
            Store.putB(this, "time24", on);
            Bus.changed();
        }), true);

        LinearLayout g2 = addGroup();
        Ui.addRow(g2, Ui.switchRow(this, R.drawable.ic_bell, R.color.bad, "نبّهني قبل الجلسة", null, Store.b(this, "p_notify", true), (btn, on) -> {
            Store.putB(this, "p_notify", on);
            Block.scheduleAll(this);
        }), true);
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_alarm, R.color.warn, "قبل بـ", Fmt.n(this, Store.i(this, "p_lead", 10) + " دقيقة"), true, v -> pickLead()), true);

        body.addView(Forms.button(this, "موادي (إضافة وحذف)", false, v -> startActivity(new android.content.Intent(this, SubjectsActivity.class))));
        body.addView(Ui.footnote(this, "البرنامج كله يدوي: أنت بتحدد المادة واليوم والساعة. اضغط على خانة فاضية بالجدول الأسبوعي لإضافة جلسة بسرعة."));
    }

    private void pickLead() {
        String[] labels = new String[LEADS.length];
        for (int i = 0; i < LEADS.length; i++) labels[i] = Fmt.n(this, LEADS[i] + " دقيقة");
        Pick.choose(this, "قبل الجلسة", labels, indexOf(LEADS, Store.i(this, "p_lead", 10)), w -> {
            Store.putI(this, "p_lead", LEADS[w]);
            Block.scheduleAll(this);
            render();
        });
    }
}
