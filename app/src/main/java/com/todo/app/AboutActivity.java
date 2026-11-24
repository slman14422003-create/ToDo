package com.todo.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

/** About screen: app name, version and the developer. */
public class AboutActivity extends SheetActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("حول التطبيق", "", null, "تم", v -> finish());
        LinearLayout g = addGroup();
        Ui.addRow(g, Ui.row(this, R.drawable.ic_clock, R.color.accent, "ToDo", "رفيقك بالدراسة", false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_flag, R.color.ok, "الإصدار", Fmt.n(this, BuildConfig.VERSION_NAME), false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_brain, R.color.violet, "تطوير", "المعالج الفيزيائي سلمان", false, null), true);
        Ui.addRow(g, Ui.row(this, R.drawable.ic_bulb, R.color.warn, "بمشاركة", "Claude · Anthropic", false, null), true);
        LinearLayout gu = addGroup();
        Ui.addRow(gu, Ui.row(this, R.drawable.ic_download, R.color.info, "التحديثات", Updater.hasNew(this) ? "تحديث جديد" : null, true,
                v -> startActivity(new Intent(this, UpdateActivity.class))), true);
        body.addView(Ui.footnote(this, "تطوير بواسطة المعالج الفيزيائي سلمان"));
    }
}
