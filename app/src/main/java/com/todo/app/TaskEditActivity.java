package com.todo.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/** Add / edit a task (opens as a sheet). */
public class TaskEditActivity extends SheetActivity {
    private Task t;
    private LinearLayout rows;
    private android.widget.EditText title;
    private android.widget.EditText notes;
    private LinearLayout subBox;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int id = getIntExtra0();
        Task existing = id == 0 ? null : Task.get(this, id);
        t = existing != null ? existing : new Task();
        if (existing == null) {
            t.subjectId = Pomo.subject(this);
        }
        build(existing == null ? "مهمة جديدة" : "تعديل المهمة", "إلغاء", v -> finish(), "حفظ", v -> save());

        LinearLayout g1 = addGroup();
        title = Forms.field(this, "شو المطلوب؟", t.title, false);
        g1.addView(title);
        g1.addView(Ui.hairline(this, 16));
        notes = Forms.field(this, "ملاحظات (اختياري)", t.notes, true);
        g1.addView(notes);

        LinearLayout gs = addGroup();
        TextView subHead = Ui.text(this, "المهام الفرعية", 13, R.color.text_secondary);
        subHead.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 4));
        gs.addView(subHead);
        subBox = new LinearLayout(this);
        subBox.setOrientation(LinearLayout.VERTICAL);
        gs.addView(subBox);
        for (Task.Sub sub : t.subs) addSubRow(sub.t, sub.x);
        gs.addView(Forms.button(this, "＋ أضف مهمة فرعية", false, v -> {
            EditText e = addSubRow("", false);
            e.requestFocus();
        }));

        rows = addGroup();
        buildRows();

        LinearLayout g3 = addGroup();
        LinearLayout prio = new LinearLayout(this);
        prio.setOrientation(LinearLayout.VERTICAL);
        prio.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        prio.addView(Ui.text(this, "الأهمية", 13, R.color.text_secondary));
        LinearLayout seg = Ui.segmented(this, Task.PRIORITY, t.priority, i -> t.priority = i);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = Ui.dp(this, 8);
        prio.addView(seg, sl);
        g3.addView(prio);
        g3.addView(Ui.hairline(this, 16));
        g3.addView(new Forms.Stepper(this, "عدد جلسات التركيز المتوقعة", t.estimate, 0, 20, 1, "", v -> t.estimate = v).view);

        if (existing != null) {
            body.addView(Forms.button(this, "حذف المهمة", true, v ->
                    Pick.confirm(this, "حذف المهمة", "متأكد؟", "حذف", () -> {
                        Task.delete(this, t.id);
                        finish();
                    })));
        }
    }

    private EditText addSubRow(String text, boolean checked) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(Ui.dp(this, 12), 0, Ui.dp(this, 4), 0);
        CheckBox cb = new CheckBox(this);
        cb.setChecked(checked);
        cb.setMinimumWidth(Ui.dp(this, 48));
        cb.setMinimumHeight(Ui.dp(this, 48));
        cb.setContentDescription("منجزة");
        row.addView(cb, new LinearLayout.LayoutParams(-2, Ui.dp(this, 48)));
        EditText e = Forms.field(this, "مهمة فرعية", text, false);
        row.addView(e, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageButton del = Ui.iconButton(this, R.drawable.ic_delete, R.string.cd_delete, false, v -> subBox.removeView(row));
        row.addView(del, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        subBox.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    private void collectSubs() {
        t.subs.clear();
        for (int i = 0; i < subBox.getChildCount(); i++) {
            LinearLayout row = (LinearLayout) subBox.getChildAt(i);
            String txt = ((EditText) row.getChildAt(1)).getText().toString().trim();
            if (!txt.isEmpty()) t.subs.add(new Task.Sub(txt, ((CheckBox) row.getChildAt(0)).isChecked()));
        }
    }

    private int getIntExtra0() {
        return getIntent() == null ? 0 : getIntent().getIntExtra("id", 0);
    }

    private void buildRows() {
        rows.removeAllViews();
        Subject s = Subject.get(this, t.subjectId);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_tag, R.color.indigo, "المادة", s == null ? "بدون" : s.name, true, v -> pickSubject()), true);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_calendar, R.color.warn, "الموعد", t.due == 0 ? "بدون" : Fmt.date(this, t.due), true, v -> pickDate()), true);
        Ui.addRow(rows, Ui.row(this, R.drawable.ic_refresh, R.color.indigo, "التكرار",
                t.repeat == Task.REPEAT_NONE ? "بدون" : t.repeatLabel(), true, v -> pickRepeat()), true);
        if (t.due > 0) {
            String tv = "بدون";
            if (t.hasTime) {
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(t.due);
                tv = Fmt.minOfDay(this, cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE));
            }
            Ui.addRow(rows, Ui.row(this, R.drawable.ic_clock, R.color.info, "الوقت", tv, true, v -> pickTime()), true);
            int ri = 0;
            for (int i = 0; i < Task.REMIND_MIN.length; i++) if (Task.REMIND_MIN[i] == t.remindMin) ri = i;
            Ui.addRow(rows, Ui.row(this, R.drawable.ic_bell, R.color.bad, "التذكير", Task.REMIND[ri], true, v -> pickRemind()), true);
        }
    }

    private void pickSubject() {
        final List<Subject> subs = Subject.all(this);
        final String[] labels = new String[subs.size() + 2];
        int cur = subs.size();
        for (int i = 0; i < subs.size(); i++) {
            labels[i] = subs.get(i).name;
            if (subs.get(i).id == t.subjectId) cur = i;
        }
        labels[subs.size()] = "بدون مادة";
        labels[subs.size() + 1] = "＋ مادة جديدة";
        Pick.choose(this, "المادة", labels, cur, w -> {
            if (w < subs.size()) {
                t.subjectId = subs.get(w).id;
                buildRows();
            } else if (w == subs.size()) {
                t.subjectId = 0;
                buildRows();
            } else {
                SubjectsActivity.edit(this, null, id -> {
                    if (id > 0) t.subjectId = id;
                    buildRows();
                });
            }
        });
    }

    private void pickDate() {
        Calendar cal = Calendar.getInstance();
        if (t.due > 0) cal.setTimeInMillis(t.due);
        DatePickerDialog d = new DatePickerDialog(this, (view, y, m, day) -> {
            Calendar x = Calendar.getInstance();
            if (t.due > 0 && t.hasTime) {
                x.setTimeInMillis(t.due);
            } else {
                x.set(Calendar.HOUR_OF_DAY, 0);
                x.set(Calendar.MINUTE, 0);
            }
            x.set(y, m, day);
            x.set(Calendar.SECOND, 0);
            x.set(Calendar.MILLISECOND, 0);
            t.due = x.getTimeInMillis();
            if (t.remindMin < 0) t.remindMin = 0;
            buildRows();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        d.setButton(DialogInterface.BUTTON_NEUTRAL, "بدون موعد", (dd, w) -> {
            t.due = 0;
            t.hasTime = false;
            t.remindMin = -1;
            buildRows();
        });
        d.show();
    }

    private void pickTime() {
        Calendar cal = Calendar.getInstance();
        if (t.hasTime) cal.setTimeInMillis(t.due);
        TimePickerDialog d = new TimePickerDialog(this, (view, h, m) -> {
            Calendar x = Calendar.getInstance();
            x.setTimeInMillis(t.due);
            x.set(Calendar.HOUR_OF_DAY, h);
            x.set(Calendar.MINUTE, m);
            x.set(Calendar.SECOND, 0);
            x.set(Calendar.MILLISECOND, 0);
            t.due = x.getTimeInMillis();
            t.hasTime = true;
            buildRows();
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), Fmt.is24(this));
        d.setButton(DialogInterface.BUTTON_NEUTRAL, "بدون وقت", (dd, w) -> {
            t.hasTime = false;
            t.due = Fmt.startOfDay(t.due);
            buildRows();
        });
        d.show();
    }

    private void pickRepeat() {
        Pick.choose(this, "التكرار", Task.REPEAT, t.repeat, w -> {
            if (w == Task.REPEAT_DAYS) {
                pickDays();
                return;
            }
            t.repeat = w;
            t.repeatMask = 0;
            if (w != Task.REPEAT_NONE && t.due == 0) t.due = Fmt.startOfDay(System.currentTimeMillis());
            buildRows();
        });
    }

    private void pickDays() {
        final CheckBox[] boxes = new CheckBox[8];
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        for (int d : Fmt.ORDER) {
            CheckBox cb = new CheckBox(this);
            cb.setText(Fmt.DAYS[d]);
            cb.setTextSize(16);
            cb.setMinHeight(Ui.dp(this, 48));
            cb.setChecked((t.repeatMask & (1 << (d - 1))) != 0);
            boxes[d] = cb;
            col.addView(cb);
        }
        new Dlg(this).setTitle("أيام التكرار").setView(col)
                .setPositiveButton("تم", (dd, w) -> {
                    int mask = 0;
                    for (int d : Fmt.ORDER) if (boxes[d].isChecked()) mask |= 1 << (d - 1);
                    if (mask == 0) {
                        t.repeat = Task.REPEAT_NONE;
                    } else {
                        t.repeat = Task.REPEAT_DAYS;
                        if (t.due == 0) t.due = Fmt.startOfDay(System.currentTimeMillis());
                    }
                    t.repeatMask = mask;
                    buildRows();
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void pickRemind() {
        int cur = 0;
        for (int i = 0; i < Task.REMIND_MIN.length; i++) if (Task.REMIND_MIN[i] == t.remindMin) cur = i;
        Pick.choose(this, "التذكير", Task.REMIND, cur, w -> {
            t.remindMin = Task.REMIND_MIN[w];
            buildRows();
        });
    }

    private void save() {
        String name = title.getText().toString().trim();
        if (name.isEmpty()) {
            Ui.toast(this, "اكتب عنوان المهمة");
            Anim.shake(title);
            title.requestFocus();
            return;
        }
        t.title = name;
        t.notes = notes.getText().toString().trim();
        collectSubs();
        Task.save(this, t);
        finish();
    }
}
