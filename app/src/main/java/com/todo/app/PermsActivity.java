package com.todo.app;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

/** All permissions in one place, each with its live state; a tap opens the system screen that grants it. */
public class PermsActivity extends SheetActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("الأذونات", "", null, "تم", v -> finish());
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void row(LinearLayout g, int k, int icon, int color, String title) {
        boolean on = Perms.ok(this, k);
        LinearLayout r = Ui.row(this, icon, color, title, on ? "مفعّل" : "غير مفعّل", true, v -> Perms.open(this, k));
        TextView val = r.findViewById(R.id.row_value);
        if (val != null) val.setTextColor(Ui.color(this, on ? R.color.ok : R.color.bad));
        Ui.addRow(g, r, true);
    }

    private void render() {
        body.removeAllViews();
        body.addView(Ui.sectionTitle(this, "الأساسية"));
        LinearLayout g1 = addGroup();
        row(g1, Perms.NOTIF, R.drawable.ic_bell, R.color.bad, "الإشعارات");
        row(g1, Perms.EXACT, R.drawable.ic_alarm, R.color.warn, "المنبّهات الدقيقة");
        row(g1, Perms.LOCK, R.drawable.ic_lock, R.color.indigo, "الظهور فوق شاشة القفل");
        body.addView(Ui.footnote(this, "لازمة حتى توصلك تنبيهات المهام والجلسات بوقتها، وحتى تنفتح شاشة الوضع الصارم وهالجهاز مقفول."));

        body.addView(Ui.sectionTitle(this, "للتركيز"));
        LinearLayout g2 = addGroup();
        row(g2, Perms.OVERLAY, R.drawable.ic_layers, R.color.accent, "العرض فوق التطبيقات الأخرى");
        row(g2, Perms.DND, R.drawable.ic_moon, R.color.violet, "عدم الإزعاج");
        row(g2, Perms.BATTERY, R.drawable.ic_battery, R.color.ok, "تجاهل توفير البطارية");
        body.addView(Ui.footnote(this, "العرض فوق التطبيقات: زر «ارجع للدراسة» لما تطلع من الجلسة الصارمة. عدم الإزعاج: بيكتم الإشعارات أثناء التركيز. البطارية: حتى ما يقتل النظام المؤقت والتنبيهات."));

        body.addView(Ui.sectionTitle(this, "التحديثات"));
        LinearLayout g3 = addGroup();
        row(g3, Perms.INSTALL, R.drawable.ic_download, R.color.info, "تثبيت التحديثات من التطبيق");
        body.addView(Ui.footnote(this, "بتسمح للتطبيق يثبّت نسخته الجديدة بعد ما تنزّلها من شاشة التحديثات."));
    }
}
