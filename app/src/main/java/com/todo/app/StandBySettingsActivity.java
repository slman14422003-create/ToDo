package com.todo.app;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

/** Advanced StandBy options with a live preview on top. Every value is a Store key read by StandByActivity. */
public class StandBySettingsActivity extends SheetActivity {
    private static final String[] FONTS = {"افتراضي", "رفيع", "خفيف", "متوسط", "عريض", "أحادي", "سيريف"};
    private static final String[] BGS = {"أسود", "لون", "صورة"};
    private static final String[] TASKS = {"بدون", "المهمة الحالية", "المهمة القادمة", "جلسة الخطة القادمة"};
    private static final String[] HIDE = {"بدون إخفاء", "٢ ثانية", "٤ ثواني", "٨ ثواني", "١٥ ثانية"};
    private static final int[] HIDE_SEC = {0, 2, 4, 8, 15};
    private static final int[] COLORS = {0, 0xFFFF9F0A, 0xFF30D158, 0xFF0A84FF, 0xFFFF453A, 0xFFBF5AF2, 0xFF64D2FF, 0xFFFFFFFF};
    private static final String[] COLOR_NAMES = {"تلقائي", "برتقالي", "أخضر", "أزرق", "أحمر", "بنفسجي", "سماوي", "أبيض"};

    private StandByView preview;
    private ActivityResultLauncher<String[]> pickImage;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pickImage = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) return;
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {
            }
            Store.putS(this, "sb_bg_img", uri.toString());
            Store.putI(this, "sb_bg", 2);
            render();
        });
        build("إعدادات الاستعداد", "", null, "تم", v -> finish());
        render();
    }

    private void render() {
        body.removeAllViews();

        FrameLayout box = new FrameLayout(this);
        box.setBackground(Ui.rect(Color.BLACK, Ui.dpf(this, 20)));
        box.setClipToOutline(true);
        preview = new StandByView(this);
        box.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, Screen.s(this, 200));
        pl.setMargins(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 10));
        body.addView(box, pl);
        refreshPreview();

        // ---- style and look
        body.addView(Ui.sectionTitle(this, "الشكل"));
        LinearLayout g1 = addGroup();
        final int style = Math.max(0, Math.min(StandByActivity.STYLE_NAMES.length - 1, Store.i(this, StandByActivity.KEY_STYLE, 0)));
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_palette, R.color.violet, "شكل الساعة", StandByActivity.STYLE_NAMES[style], true,
                v -> Pick.choose(this, "شكل الساعة", StandByActivity.STYLE_NAMES, style, w -> {
                    Store.putI(this, StandByActivity.KEY_STYLE, w);
                    render();
                })), true);
        final int colCur = indexOf(COLORS, Store.i(this, "sb_color", 0));
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_palette, R.color.accent, "اللون", COLOR_NAMES[colCur], true,
                v -> Pick.choose(this, "اللون", COLOR_NAMES, colCur, w -> {
                    Store.putI(this, "sb_color", COLORS[w]);
                    render();
                })), true);
        final int[] levels = {100, 75, 50, 30};
        final String[] levelNames = {"100%", "75%", "50%", "30%"};
        int found = 0;
        for (int k = 0; k < levels.length; k++) if (levels[k] == Store.i(this, "sb_bright", 100)) found = k;
        final int brightCur = found;
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_clock, R.color.warn, "سطوع العرض", levelNames[brightCur], true,
                v -> Pick.choose(this, "سطوع العرض", levelNames, brightCur, w -> {
                    Store.putI(this, "sb_bright", levels[w]);
                    render();
                })), true);
        final int fontCur = Math.max(0, Math.min(FONTS.length - 1, Store.i(this, "sb_font", 0)));
        Ui.addRow(g1, Ui.row(this, R.drawable.ic_edit, R.color.info, "الخط", FONTS[fontCur], true,
                v -> Pick.choose(this, "الخط", FONTS, fontCur, w -> {
                    Store.putI(this, "sb_font", w);
                    render();
                })), true);
        addSlider(g1, "حجم الأرقام", "sb_size", 50, 150, 100, "٪");

        // ---- background
        body.addView(Ui.sectionTitle(this, "الخلفية"));
        LinearLayout g2 = addGroup();
        final int bgCur = Math.max(0, Math.min(2, Store.i(this, "sb_bg", 0)));
        Ui.addRow(g2, Ui.row(this, R.drawable.ic_layers, R.color.indigo, "نوع الخلفية", BGS[bgCur], true,
                v -> Pick.choose(this, "الخلفية", BGS, bgCur, w -> {
                    if (w == 2 && Store.s(this, "sb_bg_img", "").isEmpty()) {
                        pickImage.launch(new String[]{"image/*"});
                        return;
                    }
                    Store.putI(this, "sb_bg", w);
                    render();
                })), true);
        if (bgCur == 1) {
            final int bc = indexOf(COLORS, Store.i(this, "sb_bg_color", 0xFF0A84FF));
            Ui.addRow(g2, Ui.row(this, R.drawable.ic_palette, R.color.accent, "لون الخلفية", COLOR_NAMES[Math.max(1, bc)], true,
                    v -> Pick.choose(this, "لون الخلفية", COLOR_NAMES, Math.max(1, bc), w -> {
                        Store.putI(this, "sb_bg_color", w == 0 ? 0xFF0A84FF : COLORS[w]);
                        render();
                    })), true);
        }
        if (bgCur == 2) {
            Ui.addRow(g2, Ui.row(this, R.drawable.ic_download, R.color.info, "تغيير الصورة", null, true,
                    v -> pickImage.launch(new String[]{"image/*"})), true);
        }
        if (bgCur != 0) addSlider(g2, "شفافية الخلفية", "sb_bg_alpha", 0, 100, 35, "٪");

        // ---- content
        body.addView(Ui.sectionTitle(this, "المحتوى"));
        LinearLayout g3 = addGroup();
        Ui.addRow(g3, Ui.switchRow(this, R.drawable.ic_calendar, R.color.accent, "إظهار التاريخ", null,
                Store.b(this, "sb_date", false), (b, on) -> {
                    Store.putB(this, "sb_date", on);
                    refreshPreview();
                }), true);
        Ui.addRow(g3, Ui.switchRow(this, R.drawable.ic_clock, R.color.warn, "إظهار الساعة الحقيقية", null,
                Store.b(this, "sb_real_clock", true), (b, on) -> {
                    Store.putB(this, "sb_real_clock", on);
                    refreshPreview();
                }), true);
        final int taskCur = Math.max(0, Math.min(3, Store.i(this, "sb_task", 0)));
        Ui.addRow(g3, Ui.row(this, R.drawable.ic_check_circle, R.color.ok, "إظهار مهمة", TASKS[taskCur], true,
                v -> Pick.choose(this, "إظهار مهمة", TASKS, taskCur, w -> {
                    Store.putI(this, "sb_task", w);
                    render();
                })), true);

        // ---- calm sound
        body.addView(Ui.sectionTitle(this, "الصوت"));
        LinearLayout gs = addGroup();
        final int soundCur = Store.i(this, "sb_sound", -1);
        Ui.addRow(gs, Ui.row(this, R.drawable.ic_headphones, R.color.info, "صوت هادئ مع الاستعداد",
                soundCur >= 0 && soundCur < NoiseService.COUNT ? NoiseService.NAMES[soundCur] : "بدون", true,
                v -> NoiseService.choose(this, true, "بدون", soundCur, w -> {
                    Store.putI(this, "sb_sound", w);
                    render();
                })), true);
        Ui.addRow(gs, Ui.switchRow(this, R.drawable.ic_sound, R.color.accent, "إيقاف الصوت عند إغلاق الاستعداد", null,
                Store.i(this, "sb_sound_stop", 1) == 1, (b, on) -> Store.putI(this, "sb_sound_stop", on ? 1 : 0)), true);
        body.addView(Ui.footnote(this, "بتقدر كمان تغيّر الصوت من شريط الصوت أسفل شاشة الاستعداد."));

        // ---- screen care
        body.addView(Ui.sectionTitle(this, "حماية الشاشة"));
        LinearLayout g4 = addGroup();
        Ui.addRow(g4, Ui.switchRow(this, R.drawable.ic_shield, R.color.indigo, "إزاحة بطيئة للصورة", "كل دقيقة، لتجنّب حرق الشاشة",
                Store.b(this, "sb_burnin", true), (b, on) -> Store.putB(this, "sb_burnin", on)), true);
        int hideCur = 2;
        for (int i = 0; i < HIDE_SEC.length; i++) if (HIDE_SEC[i] == Store.i(this, "sb_autohide_sec", 4)) hideCur = i;
        final int hc = hideCur;
        Ui.addRow(g4, Ui.row(this, R.drawable.ic_vibrate, R.color.info, "إخفاء الأزرار", HIDE[hc], true,
                v -> Pick.choose(this, "إخفاء الأزرار", HIDE, hc, w -> {
                    Store.putI(this, "sb_autohide_sec", HIDE_SEC[w]);
                    render();
                })), true);
        Ui.addRow(g4, Ui.switchRow(this, R.drawable.ic_moon, R.color.violet, "تعتيم ليلي", "سطوع منخفض بين ١٠ مساءً و٦ صباحاً",
                Store.b(this, "sb_night_dim", false), (b, on) -> Store.putB(this, "sb_night_dim", on)), true);

        // ---- schedule
        body.addView(Ui.sectionTitle(this, "الفتح التلقائي"));
        LinearLayout g5 = addGroup();
        Ui.addRow(g5, Ui.switchRow(this, R.drawable.ic_alarm, R.color.warn, "حصره بنافذة زمنية", "يفتح الاستعداد تلقائياً داخل الفترة فقط",
                Store.b(this, "sb_schedule_on", false), (b, on) -> {
                    Store.putB(this, "sb_schedule_on", on);
                    render();
                }), true);
        if (Store.b(this, "sb_schedule_on", false)) {
            Ui.addRow(g5, Ui.row(this, R.drawable.ic_clock, R.color.accent, "من", hourLabel(Store.i(this, "sb_from", 20 * 60)), true,
                    v -> pickHour("sb_from", 20 * 60)), true);
            Ui.addRow(g5, Ui.row(this, R.drawable.ic_clock, R.color.accent, "إلى", hourLabel(Store.i(this, "sb_to", 6 * 60)), true,
                    v -> pickHour("sb_to", 6 * 60)), true);
        }
    }

    private String hourLabel(int minutes) {
        return Fmt.n(this, String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60));
    }

    private void pickHour(final String key, int def) {
        String[] labels = new String[24];
        for (int i = 0; i < 24; i++) labels[i] = hourLabel(i * 60);
        int cur = Math.max(0, Math.min(23, Store.i(this, key, def) / 60));
        Pick.choose(this, "الساعة", labels, cur, w -> {
            Store.putI(this, key, w * 60);
            render();
        });
    }

    private static int indexOf(int[] arr, int v) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return 0;
    }

    private void addSlider(LinearLayout group, String title, final String key, final int min, final int max, int def, final String unit) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        final int cur = Store.i(this, key, def);
        LinearLayout top = new LinearLayout(this);
        top.addView(Ui.text(this, title, Ui.T_BODY, R.color.text_primary), new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView val = Ui.text(this, Fmt.n(this, cur + unit), Ui.T_CAPTION, R.color.text_secondary);
        top.addView(val);
        row.addView(top);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(cur - min);
        sb.setContentDescription(title);
        sb.setMinimumHeight(Ui.dp(this, 48));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                val.setText(Fmt.n(StandBySettingsActivity.this, (p + min) + unit));
                if (user) {
                    Store.putI(StandBySettingsActivity.this, key, p + min);
                    refreshPreview();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        row.addView(sb, new LinearLayout.LayoutParams(-1, -2));
        Ui.addRow(group, row, false);
    }

    private void refreshPreview() {
        if (preview == null) return;
        int style = Store.i(this, StandByActivity.KEY_STYLE, 0);
        preview.setStyle(style);
        int idx = Store.i(this, "sb_font", 0);
        Typeface tf = idx == 1 ? Ui.thin() : idx == 2 ? Ui.light() : idx == 3 ? Ui.medium() : idx == 4 ? Typeface.DEFAULT_BOLD
                : idx == 5 ? Typeface.MONOSPACE : idx == 6 ? Typeface.SERIF : null;
        preview.setOptions(Store.i(this, "sb_color", 0), tf, Store.i(this, "sb_size", 100) / 100f,
                Store.i(this, "sb_bg", 0), Store.i(this, "sb_bg_color", 0xFF0A84FF), Store.i(this, "sb_bg_alpha", 35) / 100f,
                Store.b(this, "sb_date", false), Store.b(this, "sb_real_clock", true));
        preview.setData(Fmt.n(this, "25:00"), "تركيز", Fmt.n(this, "مثال"), Fmt.n(this, "10:30"), 0.35f);
        preview.setExtra(Store.b(this, "sb_date", false) ? "الأحد ٢٢ نوفمبر" : "", Store.i(this, "sb_task", 0) > 0 ? "مثال: مراجعة الفصل ٣" : "");
        preview.setRobot(RobotArt.FOCUS, 5);
        if (Store.i(this, "sb_bg", 0) == 2) {
            try (java.io.InputStream in = getContentResolver().openInputStream(Uri.parse(Store.s(this, "sb_bg_img", "")))) {
                if (in != null) {
                    android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                    o.inSampleSize = 4;
                    preview.setBackgroundImage(android.graphics.BitmapFactory.decodeStream(in, null, o));
                }
            } catch (Throwable ignored) {
            }
        } else {
            preview.setBackgroundImage(null);
        }
    }
}
