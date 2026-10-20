package com.todo.app;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Focus tools, progress, timer settings, appearance and permissions. */
final class MoreTab extends TabView {
    private static final String[] THEME_MODES = {Appearance.AUTO, Appearance.LIGHT, Appearance.DARK};
    private static final int[] FOCUS = {15, 20, 25, 30, 35, 40, 45, 50, 60, 90};
    private static final int[] SHORT = {3, 5, 10, 15};
    private static final int[] LONG = {10, 15, 20, 25, 30};
    private static final int[] GOAL = {30, 60, 90, 120, 180, 240, 300, 360};

    private final ScrollView sv;
    private final LinearLayout content;
    private final Header header;

    MoreTab(Context c, Host h) {
        super(c, h);
        header = new Header(c, "المزيد");
        addView(header, new LayoutParams(-1, -2));
        sv = new ScrollView(c);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        content = new LinearLayout(c);
        content.setOrientation(VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(c, 24));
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

    private void open(Class<?> cls) {
        Context c = getContext();
        c.startActivity(new Intent(c, cls));
    }

    @Override
    void refresh() {
        final Context c = getContext();
        content.removeAllViews();

        content.addView(Ui.sectionTitle(c, "التركيز"));
        LinearLayout g1 = Ui.group(c);
        Ui.addRow(g1, Ui.switchRow(c, R.drawable.ic_lock, R.color.indigo, "الوضع الصارم", "الجلسة بتقفل عليك، وبتنبّهك لو طلعت من التطبيق",
                Store.b(c, "strict", false), (b, on) -> Store.putB(c, "strict", on)), true);
        String noise = Store.b(c, "noise_on", false) ? NoiseService.NAMES[Math.max(0, Math.min(NoiseService.NAMES.length - 1, Store.i(c, "noise_type", 0)))] : "مطفي";
        Ui.addRow(g1, Ui.row(c, R.drawable.ic_headphones, R.color.info, "أصوات التركيز", noise, true, v -> open(NoiseActivity.class)), true);
        Ui.addRow(g1, Ui.row(c, R.drawable.ic_wind, R.color.ok, "تمرين التنفّس", null, true, v -> open(BreathActivity.class)), true);
        Ui.addRow(g1, Ui.row(c, R.drawable.ic_bulb, R.color.warn, "الأفكار المشتتة", Fmt.n(c, String.valueOf(Store.array(c, Store.IDEAS).length())), true, v -> open(IdeasActivity.class)), true);
        content.addView(g1);

        content.addView(Ui.sectionTitle(c, "تقدّمي"));
        LinearLayout g2 = Ui.group(c);
        Ui.addRow(g2, Ui.row(c, R.drawable.ic_chart, R.color.accent, "إحصائياتي", null, true, v -> open(StatsActivity.class)), true);
        Ui.addRow(g2, Ui.row(c, R.drawable.ic_book, R.color.violet, "موادي", Fmt.n(c, String.valueOf(Subject.all(c).size())), true, v -> open(SubjectsActivity.class)), true);
        Ui.addRow(g2, Ui.row(c, R.drawable.ic_flag, R.color.bad, "هدف الدراسة اليومي", Fmt.n(c, Fmt.dur(Store.i(c, "goal_min", 120))), true,
                v -> pick(c, "هدف اليوم", "goal_min", 120, GOAL, false)), true);
        content.addView(g2);

        content.addView(Ui.sectionTitle(c, "المؤقت"));
        LinearLayout g3 = Ui.group(c);
        Ui.addRow(g3, Ui.row(c, R.drawable.ic_brain, R.color.accent, "مدة التركيز", Fmt.n(c, Store.i(c, "focus_min", 25) + " د"), true,
                v -> pick(c, "مدة التركيز", "focus_min", 25, FOCUS, true)), true);
        Ui.addRow(g3, Ui.row(c, R.drawable.ic_sound, R.color.lime, "الاستراحة القصيرة", Fmt.n(c, Store.i(c, "short_min", 5) + " د"), true,
                v -> pick(c, "الاستراحة القصيرة", "short_min", 5, SHORT, true)), true);
        Ui.addRow(g3, Ui.row(c, R.drawable.ic_moon, R.color.info, "الاستراحة الطويلة", Fmt.n(c, Store.i(c, "long_min", 15) + " د"), true,
                v -> pick(c, "الاستراحة الطويلة", "long_min", 15, LONG, true)), true);
        Ui.addRow(g3, Ui.switchRow(c, R.drawable.ic_repeat, R.color.ok, "دورة تلقائية", "تركيز ثم استراحة، وكل ٤ جلسات استراحة طويلة",
                Store.b(c, "auto_cycle", true), (b, on) -> Store.putB(c, "auto_cycle", on)), true);
        Ui.addRow(g3, Ui.switchRow(c, R.drawable.ic_play_fill, R.color.accent, "ابدأ الجلسة التالية لحالها", null,
                Store.b(c, "auto_start", false), (b, on) -> Store.putB(c, "auto_start", on)), true);
        Ui.addRow(g3, Ui.switchRow(c, R.drawable.ic_sun, R.color.warn, "إبقاء الشاشة مفتوحة", "أثناء الجلسة",
                Store.b(c, "keep_on", true), (b, on) -> Store.putB(c, "keep_on", on)), true);
        Ui.addRow(g3, Ui.switchRow(c, R.drawable.ic_volume, R.color.bad, "صوت نهاية الجلسة", "بالإغلاق بتصير اهتزاز فقط",
                Store.b(c, "sound", true), (b, on) -> Store.putB(c, "sound", on)), true);
        content.addView(g3);

        content.addView(Ui.sectionTitle(c, "المساعدة"));
        LinearLayout gh = Ui.group(c);
        Ui.addRow(gh, Ui.row(c, R.drawable.ic_calendar, R.color.accent, "ابنِ برنامجي خطوة بخطوة", null, true, v -> open(WizardActivity.class)), true);
        Ui.addRow(gh, Ui.row(c, R.drawable.ic_play_fill, R.color.ok, "جولة تعريفية (٣٠ ثانية)", null, true, v -> open(IntroActivity.class)), true);
        content.addView(gh);

        content.addView(Ui.sectionTitle(c, "المظهر"));
        LinearLayout g4 = Ui.group(c);
        int cur = 0;
        for (int i = 0; i < THEME_MODES.length; i++) if (THEME_MODES[i].equals(Store.themeMode(c))) cur = i;
        final int curF = cur;
        Ui.addRow(g4, Ui.row(c, R.drawable.ic_palette, R.color.violet, "الثيم", c.getString(Appearance.modeName(THEME_MODES[cur])), true, v -> {
            String[] labels = {c.getString(R.string.theme_auto), c.getString(R.string.theme_light), c.getString(R.string.theme_dark)};
            Pick.choose(c, "الثيم", labels, curF, w -> {
                Store.setThemeMode(c, THEME_MODES[w]);
                Appearance.applyMode(c);
            });
        }), true);
        Ui.addRow(g4, Ui.switchRow(c, R.drawable.ic_list, R.color.accent, "الأرقام الهندية (٠١٢٣)", null,
                Store.b(c, "hindi", false), (b, on) -> {
                    Store.putB(c, "hindi", on);
                    Bus.changed();
                }), true);
        Ui.addRow(g4, Ui.switchRow(c, R.drawable.ic_vibrate, R.color.ok, "اهتزاز لمسي", null,
                Store.haptics(c), (b, on) -> Store.setHaptics(c, on)), true);
        final String[] motionNames = {"تلقائي", "كاملة", "خفيفة", "بدون"};
        final int motionCur = Math.max(0, Math.min(3, Store.i(c, "motion", Anim.MOTION_AUTO)));
        Ui.addRow(g4, Ui.row(c, R.drawable.ic_sliders, R.color.info, "الحركات", motionNames[motionCur], true,
                v -> Pick.choose(c, "الحركات", motionNames, motionCur, w -> {
                    Store.putI(c, "motion", w);
                    Anim.resetLevel();
                    Bus.changed();
                })), true);
        content.addView(g4);
        content.addView(Ui.footnote(c, "التلقائي بيخفّف الحركات لحاله على الأجهزة الضعيفة ولما تشغّل توفير الطاقة. اختار «خفيفة» أو «بدون» إذا الجهاز بطيء."));

        content.addView(Ui.sectionTitle(c, "الأذونات"));
        LinearLayout g5 = Ui.group(c);
        Ui.addRow(g5, Ui.row(c, R.drawable.ic_bell, R.color.bad, "إعدادات الإشعارات", null, true, v -> {
            try {
                c.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName()));
            } catch (Throwable t) {
                Ui.toast(c, "ما قدرت أفتح الإعدادات");
            }
        }), true);
        Ui.addRow(g5, Ui.row(c, R.drawable.ic_alarm, R.color.warn, "المنبّهات الدقيقة", null, true, v -> {
            try {
                if (Build.VERSION.SDK_INT >= 31) {
                    c.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + c.getPackageName())));
                } else {
                    Ui.toast(c, "مفعّلة تلقائياً على جهازك");
                }
            } catch (Throwable t) {
                Ui.toast(c, "ما قدرت أفتح الإعدادات");
            }
        }), true);
        content.addView(g5);
        content.addView(Ui.footnote(c, "ToDo · رفيقك بالدراسة · ١.٠"));
    }

    private void pick(final Context c, String title, final String key, int def, final int[] values, final boolean plainMin) {
        String[] labels = new String[values.length];
        int cur = -1;
        for (int i = 0; i < values.length; i++) {
            labels[i] = Fmt.n(c, plainMin ? values[i] + " دقيقة" : Fmt.dur(values[i]));
            if (values[i] == Store.i(c, key, def)) cur = i;
        }
        Pick.choose(c, title, labels, cur, w -> {
            Store.putI(c, key, values[w]);
            if (key.endsWith("_min") && !key.equals("goal_min") && Pomo.state(c) == Pomo.IDLE) Pomo.restoreDefault(c);
            Bus.changed();
        });
    }
}
