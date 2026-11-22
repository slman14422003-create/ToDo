package com.todo.app;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Add / edit a reminder (sheet). */
public class AlertEditActivity extends SheetActivity {
    private AlertItem a;
    private EditText title;
    private LinearLayout dyn;
    private TimeWheels wheels;
    private LinearLayout daysRow;
    private LinearLayout soundBox;
    private boolean soundTouched;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int id = getIntent() == null ? 0 : getIntent().getIntExtra("id", 0);
        AlertItem ex = id == 0 ? null : AlertItem.get(this, id);
        a = ex != null ? ex : new AlertItem();
        if (ex == null) {
            // smarter defaults: the next full hour, and the sound used last time for this kind of alert
            java.util.Calendar now = java.util.Calendar.getInstance();
            a.hour = (now.get(java.util.Calendar.HOUR_OF_DAY) + 1) % 24;
            a.minute = 0;
            a.sound = AlertItem.defaultSound(this, a.type);
        } else {
            soundTouched = true;
        }
        build(ex == null ? "تنبيه جديد" : "تعديل التنبيه", "إلغاء", v -> finish(), "حفظ", v -> save());

        LinearLayout g1 = addGroup();
        title = Forms.field(this, "نص التنبيه", a.title, false);
        g1.addView(title);

        LinearLayout g2 = addGroup();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        box.addView(Ui.segmented(this, new CharSequence[]{"بوقت محدد", "يتكرر كل فترة"}, a.type, i -> {
            captureWheels();
            a.type = i;
            if (!soundTouched) {
                a.sound = AlertItem.defaultSound(this, i);
                buildSound();
            }
            buildDyn();
        }), new LinearLayout.LayoutParams(-1, -2));
        g2.addView(box);

        dyn = addGroup();
        buildDyn();

        soundBox = addGroup();
        buildSound();

        body.addView(Ui.sectionTitle(this, "الأيام"));
        daysRow = new LinearLayout(this);
        daysRow.setOrientation(LinearLayout.HORIZONTAL);
        daysRow.setGravity(Gravity.CENTER);
        daysRow.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        for (int d : Fmt.ORDER) {
            final int dow = d;
            TextView t = new TextView(this);
            t.setText(Fmt.DAYS_SHORT[d]);
            t.setTextSize(11);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setOnClickListener(v -> {
                a.days ^= 1 << (dow - 1);
                paintDays();
            });
            daysRow.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        }
        paintDays();
        body.addView(daysRow);
        body.addView(Ui.footnote(this, "بدون أيام مختارة: التنبيه بوقت محدد بيرن مرة وحدة، والمتكرر بيشتغل كل يوم."));

        if (ex != null) {
            body.addView(Forms.button(this, "حذف التنبيه", true, v ->
                    Pick.confirm(this, "حذف التنبيه", "متأكد؟", "حذف", () -> {
                        AlertItem.delete(this, a.id);
                        finish();
                    })));
        }
    }

    private void buildSound() {
        soundBox.removeAllViews();
        Ui.addRow(soundBox, Ui.row(this, R.drawable.ic_sound, R.color.info, "الصوت", AlertItem.SOUNDS[a.sound], true, v ->
                Pick.choose(this, "الصوت", AlertItem.SOUNDS, a.sound, w -> {
                    a.sound = w;
                    soundTouched = true;
                    buildSound();
                })), true);
    }

    private void paintDays() {
        for (int i = 0; i < daysRow.getChildCount(); i++) {
            TextView t = (TextView) daysRow.getChildAt(i);
            boolean on = (a.days & (1 << (Fmt.ORDER[i] - 1))) != 0;
            t.setBackground(Ui.rect(on ? Ui.color(this, R.color.accent) : Ui.color(this, R.color.neutral_soft), Ui.dpf(this, 12)));
            t.setTextColor(on ? Ui.color(this, R.color.on_accent) : Ui.color(this, R.color.text_primary));
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) t.getLayoutParams();
            lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        }
    }

    private void captureWheels() {
        if (wheels != null) {
            a.hour = wheels.hour();
            a.minute = wheels.minute();
        }
    }

    private void buildDyn() {
        dyn.removeAllViews();
        wheels = null;
        if (a.type == AlertItem.AT_TIME) {
            wheels = new TimeWheels(this, a.hour, a.minute);
            dyn.addView(wheels.view);
        } else {
            dyn.addView(new Forms.Stepper(this, "كل", a.interval, 5, 240, 5, "دقيقة", v -> a.interval = v).view);
            Ui.addRow(dyn, Ui.row(this, R.drawable.ic_sun, R.color.warn, "من الساعة", Fmt.minOfDay(this, a.from), true,
                    v -> pickTime(true)), true);
            Ui.addRow(dyn, Ui.row(this, R.drawable.ic_moon, R.color.indigo, "إلى الساعة", Fmt.minOfDay(this, a.to), true,
                    v -> pickTime(false)), true);
        }
    }

    private void pickTime(boolean from) {
        int cur = from ? a.from : a.to;
        new TimePickerDialog(this, (view, h, m) -> {
            if (from) a.from = h * 60 + m;
            else a.to = h * 60 + m;
            buildDyn();
        }, cur / 60, cur % 60, Fmt.is24(this)).show();
    }

    private void save() {
        captureWheels();
        if (a.type == AlertItem.INTERVAL && a.to <= a.from) {
            Ui.toast(this, "وقت النهاية لازم يكون بعد البداية");
            return;
        }
        a.title = title.getText().toString().trim();
        a.enabled = true;
        Store.putI(this, "al_snd_" + a.type, a.sound);
        AlertItem.save(this, a);
        finish();
    }
}
