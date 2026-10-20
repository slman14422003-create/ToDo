package com.todo.app;

import android.content.Context;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.json.JSONArray;

/** A parking lot for distracting thoughts: write the idea down, go back to studying, deal with it later. */
public class IdeasActivity extends SheetActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("الأفكار المشتتة", "", null, "تم", v -> finish());
        render();
    }

    static void add(Context c, String text) {
        JSONArray a = Store.array(c, Store.IDEAS);
        a.put(text);
        Store.putArray(c, Store.IDEAS, a);
    }

    /** Small dialog used inside the strict session. */
    static void quickAdd(final Context c) {
        final EditText e = Forms.field(c, "شو اللي عم يشغل بالك؟", "", false);
        new Dlg(c).setTitle("سجّلها وارجع للدرس").setView(e)
                .setPositiveButton("حفظ", (d, w) -> {
                    String t = e.getText().toString().trim();
                    if (!t.isEmpty()) {
                        add(c, t);
                        Ui.toast(c, "انحفظت، هلق ارجع ركّز");
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void render() {
        body.removeAllViews();
        LinearLayout g0 = addGroup();
        final EditText e = Forms.field(this, "فكرة جديدة...", "", false);
        g0.addView(e);
        body.addView(Forms.primary(this, "إضافة", v -> {
            String t = e.getText().toString().trim();
            if (t.isEmpty()) {
                Anim.shake(e);
                return;
            }
            add(this, t);
            render();
            Anim.stagger(body);
        }));
        JSONArray a = Store.array(this, Store.IDEAS);
        if (a.length() == 0) {
            body.addView(Ui.footnote(this, "لما تشتت بالك فكرة وانت عم تدرس، اكتبها هون وكمّل. ارجع لها بعد الجلسة."));
            return;
        }
        body.addView(Ui.sectionTitle(this, "اضغط على الفكرة لحذفها"));
        LinearLayout g = addGroup();
        for (int i = a.length() - 1; i >= 0; i--) {
            final int idx = i;
            Ui.addRow(g, Ui.row(this, 0, R.color.accent, a.optString(i), null, false, v -> {
                JSONArray cur = Store.array(this, Store.IDEAS);
                JSONArray out = new JSONArray();
                for (int k = 0; k < cur.length(); k++) if (k != idx) out.put(cur.opt(k));
                Store.putArray(this, Store.IDEAS, out);
                render();
            }), false);
        }
    }
}
