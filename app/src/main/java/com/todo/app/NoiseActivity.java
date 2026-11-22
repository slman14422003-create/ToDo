package com.todo.app;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.SeekBar;

/** Choose a background sound for studying; it keeps playing while you use other screens. */
public class NoiseActivity extends SheetActivity {
    @Override
    protected boolean showSoundBar() {
        return false;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build("أصوات التركيز", "", null, "تم", v -> finish());
        render();
    }

    private void render() {
        body.removeAllViews();
        final boolean on = Store.b(this, "noise_on", false);
        final int cur = Store.i(this, "noise_type", 0);
        for (int k = 0; k < NoiseService.CATS.length; k++) {
            int lo = NoiseService.CAT_START[k];
            int hi = k + 1 < NoiseService.CATS.length ? NoiseService.CAT_START[k + 1] : NoiseService.COUNT;
            body.addView(Ui.sectionTitle(this, NoiseService.CATS[k]));
            LinearLayout g = addGroup();
            for (int i = lo; i < hi; i++) {
                final int type = i;
                final boolean sel = on && cur == i;
                LinearLayout row = Ui.row(this, sel ? R.drawable.ic_pause_fill : R.drawable.ic_play_fill, sel ? R.color.ok : R.color.accent,
                        NoiseService.NAMES[i], sel ? "شغّال" : NoiseService.desc(i), false, v -> {
                            if (sel) NoiseService.stop(this);
                            else NoiseService.play(this, type);
                            render();
                        });
                Ui.addRow(g, row, true);
            }
        }
        LinearLayout g2 = addGroup();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        box.addView(Ui.text(this, "مستوى الصوت", 13, R.color.text_secondary));
        SeekBar sb = new SeekBar(this);
        sb.setMax(100);
        sb.setProgress(Store.i(this, "noise_vol", 60));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (user) NoiseService.setVolume(NoiseActivity.this, p);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        box.addView(sb, new LinearLayout.LayoutParams(-1, -2));
        g2.addView(box);
        LinearLayout g3 = addGroup();
        Ui.addRow(g3, Ui.switchRow(this, R.drawable.ic_timer, R.color.info, "إيقاف الصوت لما تخلص الجلسة", null,
                Store.b(this, "noise_stop", true), (btn, v) -> Store.putB(this, "noise_stop", v)), true);
        body.addView(Ui.footnote(this, "أصوات هادئة ومريحة مولّدة داخل التطبيق، ما بتحتاج إنترنت. بتبدأ بنعومة وبتضل شغالة حتى لو انتقلت لشاشة ثانية، وبتقدر تشغّلها كمان من شاشة الاستعداد. الأصوات المسجّلة من مكتبة Moodist (رخصة MIT، وبعضها Pixabay/CC0)."));
    }
}
