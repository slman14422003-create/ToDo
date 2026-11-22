package com.todo.app;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Builders for form controls used by the sheets and dialogs. */
final class Forms {
    private Forms() {
    }

    static EditText field(Context c, CharSequence hint, CharSequence text, boolean multi) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(text);
        e.setTextSize(17);
        e.setTextColor(Ui.color(c, R.color.text_primary));
        e.setHintTextColor(Ui.color(c, R.color.text_hint));
        e.setBackground(null);
        e.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        e.setPaddingRelative(Ui.dp(c, 16), Ui.dp(c, 13), Ui.dp(c, 16), Ui.dp(c, 13));
        if (multi) {
            e.setMinLines(3);
            e.setGravity(Gravity.START | Gravity.TOP);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        } else {
            e.setSingleLine(true);
            e.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            e.setInputType(InputType.TYPE_CLASS_TEXT);
        }
        return e;
    }

    /** Full width rounded button (used for "delete" and "build"). */
    static TextView button(Context c, CharSequence label, boolean danger, View.OnClickListener l) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(17);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Ui.medium());
        t.setTextColor(danger ? Ui.color(c, R.color.bad) : Ui.color(c, R.color.accent));
        t.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, 12)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 52));
        lp.setMargins(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), 0);
        t.setLayoutParams(lp);
        t.setOnClickListener(l);
        Ui.press(c, t);
        return t;
    }

    /** Solid accent button. */
    static TextView primary(Context c, CharSequence label, View.OnClickListener l) {
        TextView t = button(c, label, false, l);
        t.setTextColor(Ui.color(c, R.color.on_accent));
        t.setBackground(Ui.rect(Ui.color(c, R.color.accent), Ui.dpf(c, 12)));
        return t;
    }

    /** A "title  [-] value [+]" row. */
    static final class Stepper {
        final LinearLayout view;
        private final TextView valueView;
        private final int min, max, step;
        private final String unit;
        int value;
        private final Ui.IntCb cb;

        Stepper(Context c, CharSequence title, int value, int min, int max, int step, String unit, Ui.IntCb cb) {
            this.value = value;
            this.min = min;
            this.max = max;
            this.step = step;
            this.unit = unit;
            this.cb = cb;
            view = new LinearLayout(c);
            view.setOrientation(LinearLayout.HORIZONTAL);
            view.setGravity(Gravity.CENTER_VERTICAL);
            view.setMinimumHeight(Ui.dp(c, 52));
            view.setPaddingRelative(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 12), Ui.dp(c, 6));
            TextView t = Ui.text(c, title, 17, R.color.text_primary);
            view.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            view.addView(round(c, "\u2212", -1));
            valueView = Ui.text(c, "", 17, R.color.text_primary);
            valueView.setGravity(Gravity.CENTER);
            valueView.setMinWidth(Ui.dp(c, 64));
            valueView.setTypeface(Ui.medium());
            view.addView(valueView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            view.addView(round(c, "+", 1));
            show(c);
        }

        private TextView round(Context c, String label, int dir) {
            TextView b = new TextView(c);
            b.setText(label);
            b.setTextSize(20);
            b.setGravity(Gravity.CENTER);
            b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            b.setTextColor(Ui.color(c, R.color.accent));
            int inset = Ui.dp(c, 6);
            b.setBackground(new android.graphics.drawable.InsetDrawable(Ui.oval(Ui.color(c, R.color.neutral_soft)), inset));
            b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 48), Ui.dp(c, 48)));
            b.setContentDescription(label.equals("+") ? c.getString(R.string.cd_plus) : c.getString(R.string.cd_minus));
            Ui.press(c, b);
            b.setOnClickListener(v -> {
                int nv = Math.max(min, Math.min(max, value + dir * step));
                if (nv != value) {
                    value = nv;
                    Ui.tick(v);
                    show(c);
                    if (cb != null) cb.on(value);
                }
            });
            return b;
        }

        private void show(Context c) {
            valueView.setText(Fmt.n(c, value + (unit.isEmpty() ? "" : " " + unit)));
        }
    }
}
