package com.todo.app;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Guided breathing between study sessions. */
public class BreathActivity extends SheetActivity {
    private BreathView view;
    private TextView btn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("تنفّس", "", null, "تم", v -> finish());
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        view = new BreathView(this);
        int size = Math.min(getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 64), Ui.dp(this, 320));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.topMargin = Ui.dp(this, 16);
        body.addView(view, lp);

        LinearLayout seg = Ui.segmented(this, new CharSequence[]{"هادئ 4-4-6", "4-7-8", "متوازن 4-4-4-4"}, 0, i -> {
            if (i == 0) view.setPattern(4, 4, 6, 0);
            else if (i == 1) view.setPattern(4, 7, 8, 0);
            else view.setPattern(4, 4, 4, 4);
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.setMargins(Ui.dp(this, 16), Ui.dp(this, 24), Ui.dp(this, 16), 0);
        body.addView(seg, sl);

        btn = Forms.primary(this, "ابدأ", v -> toggle());
        body.addView(btn);
        body.addView(Ui.footnote(this, "خمس دقايق من التنفّس العميق بين الجلسات بتهدّي أعصابك وبترجّع تركيزك."));
    }

    private void toggle() {
        if (view.isRunning()) {
            view.stop();
            btn.setText("ابدأ");
        } else {
            view.start();
            btn.setText("إيقاف");
        }
    }

    @Override
    protected void onPause() {
        view.stop();
        btn.setText("ابدأ");
        super.onPause();
    }
}
