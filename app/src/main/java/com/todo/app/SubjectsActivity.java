package com.todo.app;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.util.List;

/** The list of subjects (courses); each one has a colour and a difficulty used by the plan builder. */
public class SubjectsActivity extends SheetActivity {
    private final Runnable onBus = this::render;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("موادي", "", null, "تم", v -> finish());
        render();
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

    private void render() {
        body.removeAllViews();
        List<Subject> subs = Subject.all(this);
        LinearLayout g = addGroup();
        for (Subject s : subs) {
            final Subject sub = s;
            LinearLayout r = Ui.row(this, 0, R.color.accent, s.name, new String[]{"سهلة", "متوسطة", "صعبة"}[Math.max(0, Math.min(2, s.weight - 1))], true,
                    v -> edit(this, sub, id -> { }));
            Ui.addRow(g, r, false);
            TextView name = r.findViewById(R.id.row_title);
            if (name != null) name.setCompoundDrawablePadding(Ui.dp(this, 10));
            GradientDrawable dot = Ui.oval(s.color);
            dot.setSize(Ui.dp(this, 14), Ui.dp(this, 14));
            if (name != null) name.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
        }
        LinearLayout add = Ui.row(this, R.drawable.ic_add, R.color.accent, "إضافة مادة", null, false, v -> edit(this, null, id -> { }));
        LinearLayout g2 = addGroup();
        Ui.addRow(g2, add, true);
        if (subs.isEmpty()) body.addView(Ui.footnote(this, "أضف موادك حتى تقدر تربط الجلسات والمهام والبرنامج فيها."));
    }

    /** Dialog to add or edit a subject; {@code done} gets the saved id, or -1 when it was deleted. */
    static void edit(Context c, Subject existing, Ui.IntCb done) {
        final Subject s = existing != null ? existing : new Subject();
        if (existing == null) s.color = Subject.PALETTE[Subject.all(c).size() % Subject.PALETTE.length];
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(c, 20), Ui.dp(c, 6), Ui.dp(c, 20), Ui.dp(c, 6));

        final EditText name = Forms.field(c, "اسم المادة", s.name, false);
        name.setBackground(Ui.rect(Ui.color(c, R.color.field), Ui.dpf(c, 10)));
        box.addView(name, new LinearLayout.LayoutParams(-1, -2));

        final int[] col = {s.color};
        final LinearLayout colors = new LinearLayout(c);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        colors.setGravity(Gravity.CENTER_VERTICAL);
        for (int p : Subject.PALETTE) {
            View dot = new View(c);
            dot.setTag(p);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 32), Ui.dp(c, 32));
            lp.setMarginEnd(Ui.dp(c, 10));
            dot.setOnClickListener(v -> {
                col[0] = (Integer) v.getTag();
                markColors(c, colors, col[0]);
            });
            colors.addView(dot, lp);
        }
        markColors(c, colors, col[0]);
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(colors);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = Ui.dp(c, 16);
        box.addView(hs, hl);

        box.addView(Ui.text(c, "الصعوبة (تأثر على وقت المراجعة بالبرنامج)", 13, R.color.text_secondary),
                new LinearLayout.LayoutParams(-2, -2));
        final int[] weight = {s.weight};
        LinearLayout seg = Ui.segmented(c, new CharSequence[]{"سهلة", "متوسطة", "صعبة"}, Math.max(0, Math.min(2, s.weight - 1)), i -> weight[0] = i + 1);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = Ui.dp(c, 8);
        box.addView(seg, sl);

        AlertDialog.Builder b = new Dlg(c).setTitle(existing == null ? "مادة جديدة" : "تعديل المادة").setView(box)
                .setPositiveButton("حفظ", null).setNegativeButton(R.string.cancel, null);
        if (existing != null) {
            b.setNeutralButton("حذف", (d, w) -> Pick.confirm(c, "حذف المادة", "بتنحذف المادة من القائمة (المهام والبرنامج بتبقى).", "حذف", () -> {
                Subject.delete(c, s.id);
                if (done != null) done.on(-1);
            }));
        }
        final AlertDialog d = b.create();
        d.show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) {
                Ui.toast(c, "اكتب اسم المادة");
                return;
            }
            s.name = n;
            s.color = col[0];
            s.weight = weight[0];
            Subject.save(c, s);
            d.dismiss();
            if (done != null) done.on(s.id);
        });
    }

    private static void markColors(Context c, LinearLayout row, int selected) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            int color = (Integer) v.getTag();
            GradientDrawable g = Ui.oval(color);
            if (color == selected) g.setStroke(Ui.dp(c, 3), Ui.color(c, R.color.text_primary));
            v.setBackground(g);
        }
    }
}
