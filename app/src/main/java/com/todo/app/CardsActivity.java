package com.todo.app;

import android.os.Bundle;
import android.content.Intent;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.List;

/** Flashcards: add cards per subject and start the daily spaced-repetition review. */
public class CardsActivity extends SheetActivity {
    private int filter = -1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("بطاقات المراجعة", "", null, "تم", v -> finish());
        render();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        render();
    }

    private String filterName() {
        if (filter < 0) return "كل المواد";
        if (filter == 0) return "بدون مادة";
        String n = Subject.name(this, filter);
        return n.isEmpty() ? "كل المواد" : n;
    }

    private void pickFilter() {
        final List<Subject> subs = Subject.all(this);
        String[] labels = new String[subs.size() + 2];
        labels[0] = "كل المواد";
        labels[1] = "بدون مادة";
        int cur = filter < 0 ? 0 : filter == 0 ? 1 : -1;
        for (int i = 0; i < subs.size(); i++) {
            labels[i + 2] = subs.get(i).name;
            if (subs.get(i).id == filter) cur = i + 2;
        }
        Pick.choose(this, "المادة", labels, cur, w -> {
            filter = w == 0 ? -1 : w == 1 ? 0 : subs.get(w - 2).id;
            render();
        });
    }

    private void render() {
        body.removeAllViews();
        int due = Cards.due(this, filter).size();
        List<Cards.Card> list = Cards.forSubject(this, filter);

        LinearLayout g0 = addGroup();
        Ui.addRow(g0, Ui.row(this, R.drawable.ic_book, R.color.violet, "المادة", filterName(), true, v -> pickFilter()), true);
        Ui.addRow(g0, Ui.row(this, R.drawable.ic_check_circle, R.color.ok, "اتقنتها", Fmt.n(this, Cards.mastered(this) + " / " + Cards.all(this).size()), false, null), true);

        if (due > 0) {
            body.addView(Forms.primary(this, Fmt.n(this, "ابدأ المراجعة (" + due + ")"),
                    v -> startActivity(new Intent(this, ReviewActivity.class).putExtra("s", filter))));
        } else if (!list.isEmpty()) {
            body.addView(Ui.footnote(this, "خلّصت مراجعة اليوم. البطاقات بترجع بمواعيدها: كل ما عرفتها أكتر بتتباعد أكتر."));
        }
        body.addView(Forms.button(this, "إضافة بطاقة", false, v -> add()));

        if (list.isEmpty()) {
            body.addView(Ui.footnote(this, "اكتب سؤال أو مصطلح وجوابه، والتطبيق بيذكّرك فيه بالوقت المناسب قبل ما تنساه."));
            return;
        }
        body.addView(Ui.sectionTitle(this, "البطاقات (اضغط للعرض أو الحذف)"));
        LinearLayout g = addGroup();
        for (final Cards.Card k : list) {
            String sub = Subject.name(this, k.subject);
            String val = Fmt.n(this, "صندوق " + k.box) + (sub.isEmpty() ? "" : " · " + sub);
            Ui.addRow(g, Ui.row(this, 0, R.color.accent, k.q, val, false, v -> show(k)), false);
        }
    }

    private void show(final Cards.Card k) {
        new Dlg(this).setTitle(k.q).setMessage(k.a)
                .setPositiveButton("حذف", (d, w) -> Pick.confirm(this, "حذف البطاقة", "رح تنحذف نهائياً.", "حذف", () -> {
                    Cards.delete(this, k.id);
                    render();
                }))
                .setNegativeButton("إغلاق", null).show();
    }

    private void add() {
        final EditText q = Forms.field(this, "السؤال أو المصطلح", "", false);
        final EditText a = Forms.field(this, "الجواب", "", true);
        q.setBackground(Ui.rect(Ui.color(this, R.color.field), Ui.dpf(this, 10)));
        a.setBackground(Ui.rect(Ui.color(this, R.color.field), Ui.dpf(this, 10)));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        box.addView(q, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, 10);
        box.addView(a, lp);
        new Dlg(this).setTitle("بطاقة جديدة").setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String qs = q.getText().toString().trim(), as = a.getText().toString().trim();
                    if (qs.isEmpty() || as.isEmpty()) {
                        Ui.toast(this, "اكتب السؤال والجواب");
                        return;
                    }
                    Cards.add(this, Math.max(0, filter), qs, as);
                    render();
                }).setNegativeButton(R.string.cancel, null).show();
    }
}
