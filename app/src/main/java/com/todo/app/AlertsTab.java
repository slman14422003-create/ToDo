package com.todo.app;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;

import androidx.appcompat.widget.SwitchCompat;

import java.util.List;

/** Reminders: a time of day, or a repeat every N minutes (water, eyes rest, stand up...). */
final class AlertsTab extends TabView {
    private final Header header;
    private final ScrollView sv;
    private final LinearLayout content;
    private long keepUntil;

    AlertsTab(Context c, Host h) {
        super(c, h);
        header = new Header(c, "التنبيهات").tab(3);
        header.addButton(R.drawable.ic_add, R.string.cd_add, true, v -> host.editAlert(0));
        addView(header, new LayoutParams(-1, -2));
        sv = new ScrollView(c);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        content = new LinearLayout(c);
        content.setOrientation(VERTICAL);
        content.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 24));
        sv.addView(content, new ViewGroup.LayoutParams(-1, -2));
        addView(sv, new LayoutParams(-1, 0, 1f));
        header.bindScroll(sv);
    }

    @Override
    void scrollToTop() {
        sv.smoothScrollTo(0, 0);
    }

    @Override
    ViewGroup enterTarget() {
        return content;
    }

    private void subtitle(Context c, List<AlertItem> list) {
        int on = 0;
        for (AlertItem a : list) if (a.enabled) on++;
        header.setSubtitle(list.isEmpty() ? "ما في تنبيهات" : Fmt.n(c, on + " شغّالة من " + list.size()));
    }

    @Override
    void refresh() {
        final Context c = getContext();
        List<AlertItem> list = AlertItem.all(c);
        subtitle(c, list);
        // a switch the user just flipped is already right; rebuilding would cut its sliding animation
        if (SystemClock.uptimeMillis() < keepUntil) return;
        content.removeAllViews();

        content.addView(Ui.sectionTitle(c, "قوالب سريعة (اضغط للإضافة)"));
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(c);
        chips.setOrientation(HORIZONTAL);
        chips.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 8), Ui.dp(c, 4));
        chips.addView(Ui.chipView(c, "عيونك: 20-20-20", v -> template(c, "ريّح عيونك: طلّ بعيد 20 ثانية", 20, 8 * 60, 23 * 60, -1, -1, AlertItem.SOUND_VIBRATE)));
        chips.addView(Ui.chipView(c, "اشرب مي", v -> template(c, "اشرب كاسة مي", 90, 8 * 60, 22 * 60, -1, -1, AlertItem.SOUND_NOTIF)));
        chips.addView(Ui.chipView(c, "قوم تحرّك", v -> template(c, "قوم تمطّى وامشي دقيقتين", 60, 9 * 60, 22 * 60, -1, -1, AlertItem.SOUND_VIBRATE)));
        chips.addView(Ui.chipView(c, "مراجعة المسا", v -> template(c, "وقت المراجعة المسائية", 0, 0, 0, 20, 0, AlertItem.SOUND_ALARM)));
        chips.addView(Ui.chipView(c, "نام بكير", v -> template(c, "وقت النوم.. سكّر الموبايل", 0, 0, 0, 23, 0, AlertItem.SOUND_RING)));
        hs.addView(chips);
        content.addView(hs, new LinearLayout.LayoutParams(-1, -2));

        content.addView(Ui.sectionTitle(c, "تنبيهاتي"));
        if (list.isEmpty()) {
            content.addView(Ui.footnote(c, "اضغط + لإضافة تنبيه بوقت محدد أو تنبيه بيتكرر كل فترة."));
            return;
        }
        LinearLayout g = Ui.group(c);
        for (AlertItem a : list) {
            final AlertItem item = a;
            LinearLayout row = Ui.switchRow(c, a.type == AlertItem.AT_TIME ? R.drawable.ic_bell : R.drawable.ic_repeat,
                    a.type == AlertItem.AT_TIME ? R.color.bad : R.color.info,
                    a.title.isEmpty() ? "تنبيه" : a.title, a.when(c) + " · " + AlertItem.SOUNDS[a.sound], a.enabled, (btn, isOn) -> {
                        item.enabled = isOn;
                        keepUntil = SystemClock.uptimeMillis() + 450;
                        AlertItem.save(c, item);
                    });
            row.setOnClickListener(v -> host.editAlert(item.id));
            Ui.addRow(g, row, true);
        }
        content.addView(g);
    }

    private void template(Context c, String title, int interval, int from, int to, int hour, int minute, int sound) {
        AlertItem a = new AlertItem();
        a.title = title;
        a.sound = sound;
        if (interval > 0) {
            a.type = AlertItem.INTERVAL;
            a.interval = interval;
            a.from = from;
            a.to = to;
        } else {
            a.type = AlertItem.AT_TIME;
            a.hour = hour;
            a.minute = minute;
            a.days = 127;
        }
        AlertItem.save(c, a);
        Ui.toast(c, "انضاف التنبيه");
    }
}
