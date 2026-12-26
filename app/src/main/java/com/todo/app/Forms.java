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
        e.setTextSize(Ui.T.BODY);
        e.setTextColor(Ui.color(c, R.color.text_primary));
        e.setHintTextColor(Ui.color(c, R.color.text_hint));
        e.setBackground(null);
        e.setMinimumHeight(Ui.dp(c, Ui.T.MIN_TOUCH));
        e.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        e.setPaddingRelative(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S3));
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
        t.setTextSize(Ui.T.BODY);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Ui.medium());
        t.setTextColor(danger ? Ui.color(c, R.color.bad) : Ui.color(c, R.color.accent));
        t.setBackground(Ui.rect(Ui.color(c, R.color.surface), Ui.dpf(c, Ui.T.R_BTN)));
        t.setMinimumHeight(Ui.dp(c, Ui.T.MIN_TOUCH));
        t.setMinimumWidth(Ui.dp(c, Ui.T.MIN_TOUCH));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 52));
        lp.setMargins(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S4), 0);
        t.setLayoutParams(lp);
        t.setOnClickListener(l);
        Ui.press(c, t);
        return t;
    }

    /** Solid accent button. */
    static TextView primary(Context c, CharSequence label, View.OnClickListener l) {
        TextView t = button(c, label, false, l);
        t.setTextColor(Ui.color(c, R.color.on_accent));
        t.setBackground(Ui.rect(Ui.color(c, R.color.accent), Ui.dpf(c, Ui.T.R_BTN)));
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
            view.setPaddingRelative(Ui.dp(c, Ui.T.S4), Ui.dp(c, Ui.T.S2), Ui.dp(c, Ui.T.S3), Ui.dp(c, Ui.T.S2));
            TextView t = Ui.text(c, title, Ui.T.BODY, R.color.text_primary);
            view.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            view.addView(round(c, "\u2212", -1));
            valueView = Ui.text(c, "", Ui.T.BODY, R.color.text_primary);
            valueView.setGravity(Gravity.CENTER);
            valueView.setMinWidth(Ui.dp(c, 64));
            valueView.setTypeface(Ui.medium());
            view.addView(valueView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            view.addView(round(c, "+", 1));
            show(c);
        }

        /** Sets the value from code (clamped to the range) without calling the callback. */
        void set(int v) {
            value = Math.max(min, Math.min(max, v));
            show(view.getContext());
        }

        private TextView round(Context c, String label, int dir) {
            TextView b = new TextView(c);
            b.setText(label);
            b.setTextSize(Ui.T.TITLE);
            b.setGravity(Gravity.CENTER);
            b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            b.setTextColor(Ui.color(c, R.color.accent));
            int inset = Ui.dp(c, Ui.T.S2);
            b.setBackground(new android.graphics.drawable.InsetDrawable(Ui.oval(Ui.color(c, R.color.neutral_soft)), inset));
            b.setMinimumWidth(Ui.dp(c, Ui.T.MIN_TOUCH));
            b.setMinimumHeight(Ui.dp(c, Ui.T.MIN_TOUCH));
            b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, Ui.T.MIN_TOUCH), Ui.dp(c, Ui.T.MIN_TOUCH)));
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
            String s = value + (unit.isEmpty() ? "" : " " + unit);
            if (unit.equals("ساعة")) {
                int h = value / 60, m = value % 60;
                s = h == 0 ? m + " د" : h + " س" + (m == 0 ? "" : " و" + m + " د");
            }
            valueView.setText(Fmt.n(c, s));
        }
    }
}
