package com.todo.app;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Compact sound remote shown over every screen while a sound plays: previous / name / next, volume and stop.
 * Tapping the name opens the full list (or the picker in StandBy). It follows the sound state through the Bus.
 */
final class SoundBar extends LinearLayout {
    private final boolean dark, always;
    private final Runnable onName, onUse;
    private final TextView name, stopBtn;
    private final Runnable bus = this::refresh;

    SoundBar(Context c, boolean dark, boolean always, Runnable onName, Runnable onUse) {
        super(c);
        this.dark = dark;
        this.always = always;
        this.onName = onName;
        this.onUse = onUse;
        setOrientation(HORIZONTAL);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(Ui.rect(dark ? 0x40FFFFFF : Ui.color(c, R.color.surface_high), Ui.dpf(c, 100)));
        if (!dark) setElevation(Ui.dp(c, 6));
        setPadding(Ui.dp(c, 4), Ui.dp(c, 2), Ui.dp(c, 4), Ui.dp(c, 2));
        addView(btn("\u2039", 22, v -> NoiseService.step(c, -1)));
        name = btn("", 14, v -> onName.run());
        name.setSingleLine(true);
        name.setMaxWidth(Ui.dp(c, 150));
        name.setMinWidth(Ui.dp(c, 70));
        addView(name);
        addView(btn("\u203A", 22, v -> NoiseService.step(c, 1)));
        addView(btn("\u2212", 18, v -> NoiseService.bump(c, -10)));
        addView(btn("+", 18, v -> NoiseService.bump(c, 10)));
        stopBtn = btn("\u2715", 15, v -> NoiseService.stop(c));
        addView(stopBtn);
        refresh();
    }

    private TextView btn(String text, int sp, View.OnClickListener l) {
        Context c = getContext();
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sp);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(dark ? 0xFFFFFFFF : Ui.color(c, R.color.text_primary));
        t.setMinWidth(Ui.dp(c, 38));
        t.setMinHeight(Ui.dp(c, 44));
        t.setPadding(Ui.dp(c, 6), 0, Ui.dp(c, 6), 0);
        t.setOnClickListener(v -> {
            if (dark && getAlpha() < 0.5f) {
                if (onUse != null) onUse.run();
                return;
            }
            if (onUse != null) onUse.run();
            l.onClick(v);
        });
        return t;
    }

    void refresh() {
        Context c = getContext();
        boolean on = Store.b(c, "noise_on", false);
        if (!always) setVisibility(on ? VISIBLE : GONE);
        name.setText(on ? "\u266A " + NoiseService.name(c) : "\u266A اختر صوتاً");
        stopBtn.setVisibility(on ? VISIBLE : GONE);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Bus.listen(bus);
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        Bus.unlisten(bus);
        super.onDetachedFromWindow();
    }
}
