package com.todo.app;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Base of the screens that rise from the bottom like an iOS sheet: a title bar and a scrolling grouped body. */
abstract class SheetActivity extends BaseActivity {
    protected LinearLayout body;
    protected ScrollView scroll;
    /** Pinned under the scrolling body (empty and invisible unless a screen adds views to it). */
    protected LinearLayout footerBar;

    @Override
    protected int transition() {
        return SHEET;
    }

    /** The floating sound remote shows on every sheet screen; the sound screen itself turns it off. */
    protected boolean showSoundBar() {
        return true;
    }

    /** Screens that animate their own entry return false to skip the default stagger of the body's children. */
    protected boolean staggerBody() {
        return true;
    }

    protected void build(CharSequence title, CharSequence left, View.OnClickListener onLeft,
                         CharSequence right, View.OnClickListener onRight) {
        useGroupedBackground();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        if (right == null) {
            root.addView(Ui.sheetBar(this, title, left, onLeft, "", null), new LinearLayout.LayoutParams(-1, -2));
        } else {
            root.addView(Ui.sheetBar(this, title, left, onLeft, right, onRight), new LinearLayout.LayoutParams(-1, -2));
        }
        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 40));
        scroll.addView(body, new ViewGroup.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        footerBar = new LinearLayout(this);
        footerBar.setOrientation(LinearLayout.VERTICAL);
        root.addView(footerBar, new LinearLayout.LayoutParams(-1, -2));
        android.widget.FrameLayout outer = Ui.centerColumn(this, root);
        if (showSoundBar()) {
            SoundBar bar = new SoundBar(this, false, false,
                    () -> Ui.openSheet(this, new android.content.Intent(this, NoiseActivity.class)), null);
            android.widget.FrameLayout.LayoutParams bl = new android.widget.FrameLayout.LayoutParams(-2, -2,
                    android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL);
            bl.bottomMargin = Ui.dp(this, 14);
            outer.addView(bar, bl);
            body.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 96));
        }
        setContentView(outer);
        // the first frame draws whatever onCreate put into the body; later rebuilds (render()) stay still
        if (staggerBody()) Anim.stagger(body, 90L);
    }

    protected LinearLayout addGroup() {
        LinearLayout g = Ui.group(this);
        body.addView(g);
        return g;
    }
}
