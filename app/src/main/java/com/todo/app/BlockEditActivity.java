package com.todo.app;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.List;

/** Add / edit a lecture or a study block (sheet). */
public class BlockEditActivity extends SheetActivity {
    private Block b;
    private LinearLayout rows;
    private EditText note;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        int id = getIntent().getIntExtra("id", 0);
        Block ex = id == 0 ? null : Block.get(this, id);
        b = ex != null ? ex : new Block();
        if (ex == null) {
            b.type = getIntent().getIntExtra("type", Block.STUDY);
            b.subjectId = Pomo.subject(this);
            if (b.type == Block.LECTURE) {
                b.start = 9 * 60;
                b.end = 10 * 60 + 30;
            }
        }
        build(ex == null ? "إضافة للبرنامج" : "تعديل", "إلغاء", v -> finish(), "حفظ", v -> save());

        LinearLayout g0 = addGroup();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        box.addView(Ui.segmented(this, Block.TYPES, b.type, i -> b.type = i), new LinearLayout.LayoutParams(-1, -2));
        g0.addView(box);

        rows = addGroup();
        buildRows();

        LinearLayout g2 = addGroup();
        note = Forms.field(this, "ملاحظة (اختياري، مثلاً القاعة)", b.note, false);
        g2.addView(note);

        if (ex != null) {
            body.addView(Forms.button(this, "حذف", true, v ->
                    Pick.confirm(this, "حذف من البرنامج", "متأكد؟", "حذف", () -> {
                        Block.delete(this, b.id);
                        finish();
                    })));
            final Subject sub = Subject.get(this, b.subjectId);
            if (sub != null) {
                body.addView(Forms.button(this, "حذف مادة «" + sub.name + "» بكل جلساتها", true, v ->
                        SubjectsActivity.confirmDelete(this, sub, this::finish)));
            }
        }
    }

    private void buildRows() {
        rows.removeAllViews();
        Subject sub = Subject.get(this, b.subjectId);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_tag, R.color.indigo, "المادة", sub == null ? "بدون" : sub.name, true, v -> pickSubject()), true);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_calendar, R.color.warn, "اليوم", Fmt.DAYS[b.day], true, v -> pickDay()), true);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_sun, R.color.ok, "من", Fmt.minOfDay(this, b.start), true, v -> pickTime(true)), true);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_moon, R.color.info, "إلى", Fmt.minOfDay(this, b.end), true, v -> pickTime(false)), true);
    }

    private void pickSubject() {
        final List<Subject> subs = Subject.all(this);
        final String[] labels = new String[subs.size() + 2];
        int cur = subs.size();
        for (int i = 0; i < subs.size(); i++) {
            labels[i] = subs.get(i).name;
            if (subs.get(i).id == b.subjectId) cur = i;
        }
        labels[subs.size()] = "بدون مادة";
        labels[subs.size() + 1] = "＋ مادة جديدة";
        Pick.choose(this, "المادة", labels, cur, w -> {
            if (w < subs.size()) {
                b.subjectId = subs.get(w).id;
                buildRows();
            } else if (w == subs.size()) {
                b.subjectId = 0;
                buildRows();
            } else {
                SubjectsActivity.edit(this, null, id -> {
                    if (id > 0) b.subjectId = id;
                    buildRows();
                });
            }
        });
    }

    private void pickDay() {
        String[] names = new String[7];
        int cur = 0;
        for (int i = 0; i < 7; i++) {
            names[i] = Fmt.DAYS[Fmt.ORDER[i]];
            if (Fmt.ORDER[i] == b.day) cur = i;
        }
        Pick.choose(this, "اليوم", names, cur, w -> {
            b.day = Fmt.ORDER[w];
            buildRows();
        });
    }

    private void pickTime(boolean start) {
        int cur = start ? b.start : b.end;
        new TimePickerDialog(this, (view, h, m) -> {
            int v = h * 60 + m;
            if (start) {
                int len = Math.max(30, b.end - b.start);
                b.start = v;
                if (b.end <= b.start) b.end = Math.min(24 * 60 - 1, b.start + len);
            } else {
                b.end = v;
            }
            buildRows();
        }, cur / 60, cur % 60, Fmt.is24(this)).show();
    }

    private void save() {
        if (b.end <= b.start) {
            Ui.toast(this, "وقت النهاية لازم يكون بعد البداية");
            return;
        }
        b.note = note.getText().toString().trim();
        b.gen = false;
        Block.save(this, b);
        finish();
    }
}
