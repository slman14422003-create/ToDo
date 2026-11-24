package com.todo.app;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

public class MoreSubActivity extends BaseActivity {
    static final String EXTRA_PAGE = "page";

    private LinearLayout content;
    private int page;
    private boolean shown;
    private final Runnable onBus = this::render;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        page = Math.max(0, Math.min(MoreTab.PAGES - 1, getIntent().getIntExtra(EXTRA_PAGE, 0)));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.bg));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPaddingRelative(Ui.dp(this, Ui.T.S2), 0, 0, 0);
        top.addView(Ui.iconButton(this, R.drawable.ic_back, R.string.cd_back, false, v -> finish()),
                new LinearLayout.LayoutParams(Ui.dp(this, Ui.T.MIN_TOUCH), Ui.dp(this, Ui.T.MIN_TOUCH)));
        Header header = new Header(this, MoreTab.TITLES[page]);
        header.title.setTextSize(24);
        top.addView(header, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(this, Ui.T.S5));
        sv.addView(content, new ViewGroup.LayoutParams(-1, -2));
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        header.bindScroll(sv);
        setContentView(Ui.centerColumn(this, root));

        render();
        Anim.stagger(content, 90L);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bus.listen(onBus);
        if (shown) render();
        shown = true;
    }

    @Override
    protected void onPause() {
        Bus.unlisten(onBus);
        super.onPause();
    }

    private void render() {
        content.removeAllViews();
        MoreTab.build(page, this, content);
    }
}
