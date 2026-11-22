package com.todo.app;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** One review round: question, tap to reveal, then "knew it" or "missed it". Missed cards come back in the same round. */
public class ReviewActivity extends SheetActivity {
    private final List<Cards.Card> queue = new ArrayList<>();
    private int total, answered, right;
    private boolean revealed;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("مراجعة", "إغلاق", v -> finish(), null, null);
        queue.addAll(Cards.due(this, getIntent().getIntExtra("s", -1)));
        total = queue.size();
        render();
    }

    private void render() {
        body.removeAllViews();
        if (queue.isEmpty()) {
            body.addView(Ui.empty(this, R.drawable.ic_check_circle, total == 0 ? "ما في بطاقات اليوم" : "خلّصت المراجعة!",
                    total == 0 ? "ارجع بكرة أو أضف بطاقات جديدة" : Fmt.n(this, "عرفت " + right + " من " + answered + " إجابة")));
            body.addView(Forms.primary(this, "تم", v -> finish()));
            return;
        }
        final Cards.Card k = queue.get(0);
        String sub = Subject.name(this, k.subject);
        body.addView(Ui.footnote(this, Fmt.n(this, "المتبقي " + queue.size() + (sub.isEmpty() ? "" : " · " + sub))));

        LinearLayout card = Ui.group(this);
        card.setPadding(Ui.dp(this, 22), Ui.dp(this, 30), Ui.dp(this, 22), Ui.dp(this, 30));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView q = Ui.text(this, k.q, 24, R.color.text_primary);
        q.setGravity(Gravity.CENTER);
        q.setTypeface(Ui.medium());
        card.addView(q);
        if (revealed) {
            card.addView(Ui.hairline(this, 0), hl());
            TextView a = Ui.text(this, k.a, 20, R.color.accent);
            a.setGravity(Gravity.CENTER);
            card.addView(a);
        }
        body.addView(card);

        if (!revealed) {
            body.addView(Forms.primary(this, "اعرض الجواب", v -> {
                revealed = true;
                render();
            }));
            return;
        }
        body.addView(Forms.primary(this, "عرفتها", v -> next(k, true)));
        body.addView(Forms.button(this, "ما عرفتها", true, v -> next(k, false)));
    }

    private LinearLayout.LayoutParams hl() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.hairPx(this));
        lp.topMargin = Ui.dp(this, 18);
        lp.bottomMargin = Ui.dp(this, 18);
        return lp;
    }

    private void next(Cards.Card k, boolean known) {
        Cards.answer(this, k.id, known);
        queue.remove(0);
        answered++;
        if (known) right++;
        else queue.add(k);
        revealed = false;
        render();
    }
}
