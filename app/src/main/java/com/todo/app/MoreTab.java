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
import android.widget.TextView;

final class MoreTab extends TabView {
    static final int TIMER = 0, FOCUS = 1, APPEARANCE = 2, SOUND = 3, BACKUP = 4, STATS = 5, ABOUT = 6, PAGES = 7;
    static final String[] TITLES = {"المؤقّت", "التركيز", "المظهر", "الصوت والتنبيهات", "النسخ والتحديث", "الإحصائيات والإنجازات", "حول التطبيق"};
    private static final int[] ICONS = {R.drawable.ic_timer, R.drawable.ic_brain, R.drawable.ic_palette, R.drawable.ic_volume,
            R.drawable.ic_refresh, R.drawable.ic_chart, R.drawable.ic_info};
    private static final int[] COLORS = {R.color.accent, R.color.violet, R.color.info, R.color.bad, R.color.ok, R.color.indigo, R.color.warn};

    private static final String[] THEME_MODES = {Appearance.AUTO, Appearance.LIGHT, Appearance.DARK};
    private static final int[] FOCUS_MIN = {15, 20, 25, 30, 35, 40, 45, 50, 60, 90};
    private static final int[] SHORT = {3, 5, 10, 15};
    private static final int[] LONG = {10, 15, 20, 25, 30};
    private static final int[] GOAL = {30, 60, 90, 120, 180, 240, 300, 360};

    private final ScrollView sv;
    private final LinearLayout content;
    private final Header header;

    MoreTab(Context c, Host h) {
        super(c, h);
        header = new Header(c, "المزيد").tab(4);
        addView(header, new LayoutParams(-1, -2));
        sv = new ScrollView(c);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        content = new LinearLayout(c);
        content.setOrientation(VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(c, Ui.T.S5));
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

    @Override
    void refresh() {
        final Context c = getContext();
        content.removeAllViews();
        LinearLayout g = Ui.group(c);
        for (int i = 0; i < PAGES; i++) {
            final int page = i;
            Ui.addRow(g, Ui.navRow(c, ICONS[i], COLORS[i], TITLES[i], subtitle(c, i), v -> openPage(c, page)), true);
        }
        content.addView(g);
        content.addView(Ui.footnote(c, "ToDo · رفيقك بالدراسة · تطوير المعالج الفيزيائي سلمان"));
    }

    private static CharSequence subtitle(Context c, int page) {
        switch (page) {
            case TIMER:
                return Fmt.n(c, "تركيز " + Store.i(c, "focus_min", 25) + " د · استراحة " + Store.i(c, "short_min", 5) + " د");
            case FOCUS:
                return "الوضع الصارم والتنفّس والأفكار المشتتة";
            case APPEARANCE:
                return "الثيم واللون والأرقام والحركات";
            case SOUND:
                return "أصوات التركيز وعدم الإزعاج والأذونات";
            case BACKUP:
                return Updater.hasNew(c) ? "تحديث جديد متاح" : "حفظ واستعادة النسخ وتحديث التطبيق";
            case STATS:
                return "الإحصائيات والمواد والبطاقات والإنجازات";
            default:
                return "الإصدار والمساعدة والجولة التعريفية";
        }
    }

    private static void openPage(Context c, int page) {
        c.startActivity(new Intent(c, MoreSubActivity.class).putExtra(MoreSubActivity.EXTRA_PAGE, page));
    }

    static void build(int page, Context c, LinearLayout content) {
        switch (page) {
            case TIMER:
                buildTimer(c, content);
                break;
            case FOCUS:
                buildFocus(c, content);
                break;
            case APPEARANCE:
                buildAppearance(c, content);
                break;
            case SOUND:
                buildSound(c, content);
                break;
            case BACKUP:
                buildBackup(c, content);
                break;
            case STATS:
                buildStats(c, content);
                break;
            default:
                buildAbout(c, content);
                break;
        }
    }

    private static void open(Context c, Class<?> cls) {
        Ui.go(c, new Intent(c, cls));
    }

    private static LinearLayout danger(LinearLayout row) {
        TextView t = row.findViewById(R.id.row_title);
        if (t != null) t.setTextColor(Ui.color(row.getContext(), R.color.bad));
        return row;
    }

    static void buildTimer(final Context c, LinearLayout content) {
        content.addView(Ui.sectionTitle(c, "الشكل الرئيسي"));
        LinearLayout gf = Ui.group(c);
        final String[] faceNames = {"روبوت", "قرص كلاسيكي"};
        final int faceCur = Store.i(c, "main_face", 0) == 1 ? 1 : 0;
        Ui.addRow(gf, Ui.row(c, R.drawable.ic_timer, R.color.accent, "الشكل الرئيسي", faceNames[faceCur], true,
                v -> Pick.choose(c, "الشكل الرئيسي", faceNames, faceCur, w -> {
                    Store.putI(c, "main_face", w);
                    Bus.changed();
                })), true);
        final String[] charNames = RobotArt.NAMES;
        final int charCur = RobotArt.clamp(Store.i(c, "robot_char", 0));
        Ui.addRow(gf, Ui.row(c, R.drawable.ic_brain, R.color.violet, "الشخصية", charNames[charCur], true,
                v -> Pick.choose(c, "الشخصية", charNames, charCur, w -> {
                    Store.putI(c, "robot_char", w);
                    Bus.changed();
                })), true);
        content.addView(gf);
        content.addView(Ui.footnote(c, "اسحب الروبوت يمين أو يسار لتبديل الشخصية، واضغط مطولاً لخيارات الجلسة."));

        content.addView(Ui.sectionTitle(c, "المؤقت"));
        LinearLayout g3 = Ui.group(c);
        Ui.addRow(g3, Ui.row(c, R.drawable.ic_brain, R.color.accent, "مدة التركيز", Fmt.n(c, Store.i(c, "focus_min", 25) + " د"), true,
                v -> pick(c, "مدة التركيز", "focus_min", 25, FOCUS_MIN, true)), true);
        Ui.addRow(g3, Ui.row(c, R.drawable.ic_sound, R.color.lime, "الاستراحة القصيرة", Fmt.n(c, Store.i(c, "short_min", 5) + " د"), true,
                v -> pick(c, "الاستراحة القصيرة", "short_min", 5, SHORT, true)), true);
        Ui.addRow(g3, Ui.row(c, R.drawable.ic_moon, R.color.info, "الاستراحة الطويلة", Fmt.n(c, Store.i(c, "long_min", 15) + " د"), true,
                v -> pick(c, "الاستراحة الطويلة", "long_min", 15, LONG, true)), true);
        Ui.addRow(g3, Ui.switchRow(c, R.drawable.ic_repeat, R.color.ok, "دورة تلقائية", "تركيز ثم استراحة، وكل ٤ جلسات استراحة طويلة",
                Store.b(c, "auto_cycle", true), (b, on) -> Store.putB(c, "auto_cycle", on)), true);
        Ui.addRow(g3, Ui.switchRow(c, R.drawable.ic_play_fill, R.color.accent, "ابدأ الجلسة التالية تلقائيًا", null,
                Store.b(c, "auto_start", false), (b, on) -> Store.putB(c, "auto_start", on)), true);
        Ui.addRow(g3, Ui.switchRow(c, R.drawable.ic_sun, R.color.warn, "إبقاء الشاشة مفتوحة", "أثناء الجلسة",
                Store.b(c, "keep_on", true), (b, on) -> Store.putB(c, "keep_on", on)), true);
        Ui.addRow(g3, Ui.switchRow(c, R.drawable.ic_bulb, R.color.warn, "العبارات الساخرة", "جملة ساخرة بإيموجي تتغيّر كل ٥ دقائق أثناء التركيز",
                Phrases.sarcasmOn(c), (b, on) -> {
                    Store.putB(c, "sarcasm", on);
                    Bus.changed();
                }), true);
        content.addView(g3);

        content.addView(Ui.sectionTitle(c, "وضع الاستعداد"));
        LinearLayout gs = Ui.group(c);
        Ui.addRow(gs, Ui.row(c, R.drawable.ic_clock, R.color.warn, "افتح وضع الاستعداد", null, true, v -> open(c, StandByActivity.class)), true);
        final int sbCur = Math.max(0, Math.min(StandByActivity.STYLE_NAMES.length - 1, Store.i(c, StandByActivity.KEY_STYLE, 0)));
        Ui.addRow(gs, Ui.row(c, R.drawable.ic_sliders, R.color.accent, "إعدادات متقدمة", null, true, v -> open(c, StandBySettingsActivity.class)), true);
        Ui.addRow(gs, Ui.row(c, R.drawable.ic_palette, R.color.violet, "الشكل", StandByActivity.STYLE_NAMES[sbCur], true,
                v -> Pick.choose(c, "شكل وضع الاستعداد", StandByActivity.STYLE_NAMES, sbCur, w -> {
                    Store.putI(c, StandByActivity.KEY_STYLE, w);
                    Bus.changed();
                })), true);
        Ui.addRow(gs, Ui.switchRow(c, R.drawable.ic_sun, R.color.ok, "فتح تلقائي", "لما تشحن الجهاز وتقلبه أفقي أثناء الجلسة",
                Store.b(c, StandByActivity.KEY_AUTO, false), (b, on) -> Store.putB(c, StandByActivity.KEY_AUTO, on)), true);
        Ui.addRow(gs, Ui.row(c, R.drawable.ic_lock, R.color.indigo, "الظهور فوق شاشة القفل", null, true, v -> {
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    c.startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + c.getPackageName())));
                } else {
                    Ui.toast(c, "مفعّل تلقائياً على جهازك");
                }
            } catch (Throwable t) {
                Ui.toast(c, "تعذّر فتح الإعدادات");
            }
        }), true);
        content.addView(gs);
        content.addView(Ui.footnote(c, "اسحب يمين أو يسار لتغيير الشكل، واضغط على الشاشة لإظهار الأزرار."));
    }

    static void buildFocus(final Context c, LinearLayout content) {
        content.addView(Ui.sectionTitle(c, "التركيز"));
        LinearLayout g1 = Ui.group(c);
        Ui.addRow(g1, Ui.switchRow(c, R.drawable.ic_lock, R.color.indigo, "الوضع الصارم", "تُقفل الجلسة عليك، ويُنبّهك التطبيق إذا خرجت منه",
                Store.b(c, "strict", false), (b, on) -> Store.putB(c, "strict", on)), true);
        Ui.addRow(g1, Ui.row(c, R.drawable.ic_wind, R.color.ok, "تمرين التنفّس", null, true, v -> open(c, BreathActivity.class)), true);
        Ui.addRow(g1, Ui.row(c, R.drawable.ic_bulb, R.color.warn, "الأفكار المشتتة", Fmt.n(c, String.valueOf(Store.array(c, Store.IDEAS).length())), true, v -> open(c, IdeasActivity.class)), true);
        content.addView(g1);
    }

    static void buildAppearance(final Context c, LinearLayout content) {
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
        final int accCur = Math.max(0, Math.min(Ui.ACCENTS.length - 1, Store.i(c, "accent_idx", 0)));
        Ui.addRow(g4, Ui.row(c, R.drawable.ic_palette, R.color.accent, "اللون الأساسي", Ui.ACCENT_NAMES[accCur], true,
                v -> Pick.choose(c, "اللون الأساسي", Ui.ACCENT_NAMES, accCur, w -> {
                    Store.putI(c, "accent_idx", w);
                    Appearance.recreateAll();
                })), true);
        Ui.addRow(g4, Ui.switchRow(c, R.drawable.ic_sun, R.color.info, "تباين عالٍ", "نصوص أوضح على الخلفية",
                Store.b(c, "hc", false), (b, on) -> {
                    Store.putB(c, "hc", on);
                    Appearance.recreateAll();
                }), true);
        Ui.addRow(g4, Ui.switchRow(c, R.drawable.ic_list, R.color.accent, "الأرقام الهندية (٠١٢٣)", null,
                Store.b(c, "hindi", false), (b, on) -> {
                    Store.putB(c, "hindi", on);
                    Bus.changed();
                }), true);
        Ui.addRow(g4, Ui.switchRow(c, R.drawable.ic_clock, R.color.warn, "نظام 24 ساعة", "الافتراضي 12 ساعة (ص / م)",
                Fmt.is24(c), (b, on) -> {
                    Store.putB(c, "time24", on);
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
        content.addView(Ui.footnote(c, "الوضع التلقائي يخفّف الحركات من تلقاء نفسه على الأجهزة الضعيفة وعند تشغيل توفير الطاقة. اختر «خفيفة» أو «بدون» إذا كان الجهاز بطيئًا."));
    }

    static void buildSound(final Context c, LinearLayout content) {
        content.addView(Ui.sectionTitle(c, "الصوت"));
        LinearLayout g1 = Ui.group(c);
        String noise = Store.b(c, "noise_on", false) ? NoiseService.NAMES[Math.max(0, Math.min(NoiseService.NAMES.length - 1, Store.i(c, "noise_type", 0)))] : "مطفي";
        Ui.addRow(g1, Ui.row(c, R.drawable.ic_headphones, R.color.info, "أصوات التركيز", noise, true, v -> open(c, NoiseActivity.class)), true);
        Ui.addRow(g1, Ui.switchRow(c, R.drawable.ic_volume, R.color.bad, "صوت نهاية الجلسة", "عند الإغلاق يصبح الإشعار اهتزازًا فقط",
                Store.b(c, "sound", true), (b, on) -> Store.putB(c, "sound", on)), true);
        content.addView(g1);

        content.addView(Ui.sectionTitle(c, "أثناء التركيز"));
        LinearLayout g2 = Ui.group(c);
        Ui.addRow(g2, Ui.switchRow(c, R.drawable.ic_moon, R.color.violet, "عدم الإزعاج أثناء التركيز", "يكتم الإشعارات والمكالمات حتى تنتهي الجلسة، وتبقى المنبّهات تعمل",
                Store.b(c, Dnd.K_ON, false), (b, on) -> {
                    Store.putB(c, Dnd.K_ON, on);
                    if (on && !Dnd.granted(c)) {
                        Pick.confirm(c, "صلاحية عدم الإزعاج", "يجب أن تسمح للتطبيق بالتحكم في وضع عدم الإزعاج.", "فتح الإعدادات", () -> Perms.open(c, Perms.DND));
                    }
                }), true);
        Ui.addRow(g2, Ui.switchRow(c, R.drawable.ic_layers, R.color.accent, "زر العودة فوق التطبيقات", "في الوضع الصارم: يظهر زر عائم عند الخروج من الجلسة",
                Store.b(c, Overlay.K_ON, true), (b, on) -> {
                    Store.putB(c, Overlay.K_ON, on);
                    if (on && !Perms.ok(c, Perms.OVERLAY)) {
                        Pick.confirm(c, "العرض فوق التطبيقات", "لازم تسمح للتطبيق يعرض فوق التطبيقات الأخرى.", "فتح الإعدادات", () -> Perms.open(c, Perms.OVERLAY));
                    }
                }), true);
        content.addView(g2);

        content.addView(Ui.sectionTitle(c, "الأذونات"));
        LinearLayout g5 = Ui.group(c);
        Ui.addRow(g5, Ui.row(c, R.drawable.ic_shield, R.color.accent, "مركز الأذونات", Fmt.n(c, Perms.granted(c) + " / " + Perms.COUNT), true, v -> open(c, PermsActivity.class)), true);
        content.addView(g5);
    }

    static void buildBackup(final Context c, LinearLayout content) {
        content.addView(Ui.sectionTitle(c, "النسخ الاحتياطي"));
        LinearLayout gb = Ui.group(c);
        Ui.addRow(gb, Ui.row(c, R.drawable.ic_refresh, R.color.accent, "حفظ نسخة احتياطية", "ملف", true,
                v -> c.startActivity(new Intent(c, BackupActivity.class).putExtra(BackupActivity.EXTRA_MODE, BackupActivity.EXPORT))), true);
        Ui.addRow(gb, Ui.row(c, R.drawable.ic_download, R.color.info, "نسخ تلقائي لمجلد", Backup.autoOn(c) ? Fmt.n(c, "كل " + Store.i(c, Backup.K_EVERY, 1) + " يوم") : "مطفأ", true,
                v -> autoBackupMenu(c)), true);
        Ui.addRow(gb, Ui.row(c, R.drawable.ic_share, R.color.violet, "مشاركة ملف البرنامج", null, true,
                v -> c.startActivity(new Intent(c, BackupActivity.class).putExtra(BackupActivity.EXTRA_MODE, BackupActivity.SHARE_PLAN))), true);
        content.addView(gb);

        content.addView(Ui.sectionTitle(c, "التحديثات"));
        LinearLayout gu = Ui.group(c);
        Ui.addRow(gu, Ui.row(c, R.drawable.ic_download, R.color.info, "التحديثات", Updater.hasNew(c) ? "تحديث جديد" : null, true,
                v -> c.startActivity(new Intent(c, UpdateActivity.class))), true);
        content.addView(gu);

        TextView dt = Ui.sectionTitle(c, "منطقة الخطر");
        dt.setTextColor(Ui.color(c, R.color.bad));
        content.addView(dt);
        LinearLayout gd = Ui.group(c);
        Ui.addRow(gd, danger(Ui.row(c, R.drawable.ic_repeat, R.color.bad, "استعادة من ملف", null, true,
                v -> Pick.confirm(c, "استعادة من ملف", "ستُستبدل بيانات التطبيق الحالية بالنسخة التي تختارها.", "اختيار ملف",
                        () -> c.startActivity(new Intent(c, BackupActivity.class).putExtra(BackupActivity.EXTRA_MODE, BackupActivity.IMPORT))))), true);
        if (Backup.has(c, Backup.CRASH)) {
            Ui.addRow(gd, danger(Ui.row(c, R.drawable.ic_bell, R.color.bad, "استعادة نسخة آخر انهيار", null, true,
                    v -> Pick.confirm(c, "استعادة نسخة الانهيار", "ستعود البيانات إلى لحظة توقف التطبيق.", "استعادة", () -> {
                        boolean ok = Backup.restore(c, Backup.readFile(c, Backup.CRASH));
                        Ui.toast(c, ok ? "انستعادت البيانات" : "النسخة تالفة");
                    }))), true);
        }
        Ui.addRow(gd, danger(Ui.row(c, R.drawable.ic_refresh, R.color.bad, "إعادة إعداد البرنامج", null, true,
                v -> Pick.confirm(c, "إعادة إعداد البرنامج", "سيبدأ معالج الإعداد من جديد، وإذا قبلت الخطة الجديدة ستحل محل برنامجك الحالي.", "متابعة", () -> {
                    Store.putI(c, "wiz_step", 0);
                    Ui.go(c, new Intent(c, WizardActivity.class).putExtra("first", false));
                }))), true);
        content.addView(gd);
        content.addView(Ui.footnote(c, "إذا توقف التطبيق فجأة نحفظ نسخة منفصلة ونعرض عليك استعادتها."));
    }

    static void buildStats(final Context c, LinearLayout content) {
        content.addView(Ui.sectionTitle(c, "تقدّمي"));
        LinearLayout g2 = Ui.group(c);
        Ui.addRow(g2, Ui.row(c, R.drawable.ic_chart, R.color.accent, "إحصائياتي", null, true, v -> open(c, StatsActivity.class)), true);
        Ui.addRow(g2, Ui.row(c, R.drawable.ic_book, R.color.violet, "موادي", Fmt.n(c, String.valueOf(Subject.all(c).size())), true, v -> open(c, SubjectsActivity.class)), true);
        Ui.addRow(g2, Ui.row(c, R.drawable.ic_flag, R.color.bad, "هدف الدراسة اليومي", Fmt.n(c, Fmt.dur(Store.i(c, "goal_min", 120))), true,
                v -> pick(c, "هدف اليوم", "goal_min", 120, GOAL, false)), true);
        content.addView(g2);

        content.addView(Ui.sectionTitle(c, "أدوات الدراسة"));
        LinearLayout gt = Ui.group(c);
        int dueCards = Cards.dueCount(c);
        Ui.addRow(gt, Ui.row(c, R.drawable.ic_cards, R.color.indigo, "بطاقات المراجعة", dueCards > 0 ? Fmt.n(c, dueCards + " اليوم") : null, true, v -> open(c, CardsActivity.class)), true);
        Ui.addRow(gt, Ui.row(c, R.drawable.ic_trophy, R.color.warn, "إنجازاتي", null, true, v -> open(c, AchievementsActivity.class)), true);
        content.addView(gt);
    }

    static void buildAbout(final Context c, LinearLayout content) {
        content.addView(Ui.sectionTitle(c, "المساعدة"));
        LinearLayout gh = Ui.group(c);
        Ui.addRow(gh, Ui.row(c, R.drawable.ic_calendar, R.color.accent, "إعداد المواد والمحاضرات", null, true, v -> open(c, WizardActivity.class)), true);
        Ui.addRow(gh, Ui.row(c, R.drawable.ic_play_fill, R.color.ok, "جولة تعريفية", null, true, v -> open(c, IntroActivity.class)), true);
        content.addView(gh);

        LinearLayout ga = Ui.group(c);
        Ui.addRow(ga, Ui.row(c, R.drawable.ic_flag, R.color.accent, "الإصدار والمطوّر", Updater.hasNew(c) ? "تحديث جديد" : null, true, v -> open(c, AboutActivity.class)), true);
        content.addView(Ui.sectionTitle(c, "عن التطبيق"));
        content.addView(ga);
        content.addView(Ui.footnote(c, "ToDo · رفيقك بالدراسة · تطوير المعالج الفيزيائي سلمان"));
    }

    private static void pick(final Context c, String title, final String key, int def, final int[] values, final boolean plainMin) {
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

    private static void autoBackupMenu(final Context c) {
        String[] labels = {"اختيار مجلد", "كل يوم", "كل ٣ أيام", "كل أسبوع", "إيقاف"};
        Pick.choose(c, "نسخ تلقائي لمجلد", labels, -1, w -> {
            if (w == 0) {
                c.startActivity(new Intent(c, BackupActivity.class).putExtra(BackupActivity.EXTRA_MODE, BackupActivity.FOLDER));
            } else if (w == 4) {
                Backup.autoOff(c);
                Bus.changed();
            } else {
                Store.putI(c, Backup.K_EVERY, Backup.EVERY_DAYS[w - 1]);
                if (!Backup.autoOn(c)) {
                    Ui.toast(c, "اختر مجلدًا أولًا");
                    c.startActivity(new Intent(c, BackupActivity.class).putExtra(BackupActivity.EXTRA_MODE, BackupActivity.FOLDER));
                } else {
                    Bus.changed();
                }
            }
        });
    }
}
