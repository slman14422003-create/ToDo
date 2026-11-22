package com.todo.app;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Base of the screens that rise from the bottom like an iOS sheet: a title bar and a scrolling grouped body. */
abstract class SheetActivity extends BaseActivity {
    protected LinearLayout body;
    protected ScrollView scroll;

    @Override
    protected int transition() {
        return SHEET;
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
        setContentView(Ui.centerColumn(this, root));
        // the first frame draws whatever onCreate put into the body; later rebuilds (render()) stay still
        Anim.stagger(body, 90L);
    }

    protected LinearLayout addGroup() {
        LinearLayout g = Ui.group(this);
        body.addView(g);
        return g;
    }
}
