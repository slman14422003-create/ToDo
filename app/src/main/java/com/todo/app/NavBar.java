package com.todo.app;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Floating tab bar: a capsule with five tabs (Timer, Tasks, Plan, Alerts, More). The selected tab gets a
 * soft capsule highlight and the iOS blue tint; switching cross-fades the highlight instead of rebuilding the bar.
 */
final class NavBar {
    static final int TIMER = 0, TASKS = 1, PLAN = 2, ALERTS = 3, MORE = 4;
    private static final int COUNT = 5;
    private static final long DURATION = Anim.D_MED;
    private static final ArgbEvaluator ARGB = new ArgbEvaluator();

    interface Callback {
        void onTab(int index);
    }

    interface Reselect {
        void onReselect(int index);
    }

    private final Activity a;
    private final Callback cb;
    private final Bar bar;
    private final LinearLayout[] items = new LinearLayout[COUNT];
    private final ImageView[] icons = new ImageView[COUNT];
    private final TextView[] names = new TextView[COUNT];
    private TextView planBadge;
    private int planCount;
    private final Drawable[] pills = new Drawable[COUNT];
    private int selected = -1;
    private ValueAnimator anim;
    private Reselect reselect;
    private boolean rail;

    View view() {
        return bar;
    }

    void setOnReselect(Reselect r) {
        reselect = r;
    }

    private NavBar(Activity a, Callback cb, Bar bar) {
        this.a = a;
        this.cb = cb;
        this.bar = bar;
    }

    /** True when the window is wide enough for a side rail instead of the floating bottom bar. */
    static boolean wantsRail(Activity a) {
        android.content.res.Configuration c = a.getResources().getConfiguration();
        return Screen.isTabletUp(a) || (Screen.isLandscape(a) && c.screenWidthDp >= 600);
    }

    boolean isRail() {
        return rail;
    }

    void detach() {
        if (anim != null) anim.cancel();
        if (bar.getParent() instanceof ViewGroup) ((ViewGroup) bar.getParent()).removeView(bar);
    }

    /** Re-adds the same bar in the chosen mode. Rail goes first (start side), bottom bar goes last. */
    static NavBar attach(Activity a, LinearLayout root, int selected, Callback cb) {
        return attach(a, root, selected, cb, wantsRail(a));
    }

    static NavBar attach(Activity a, LinearLayout root, int selected, Callback cb, boolean rail) {
        Bar bar = new Bar(a);
        if (rail) {
            bar.setOrientation(LinearLayout.VERTICAL);
            bar.setGravity(Gravity.CENTER_HORIZONTAL);
            bar.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
            bar.setBackgroundResource(R.drawable.bg_nav_float);
            bar.setPadding(Ui.dp(a, 5), Ui.dp(a, 8), Ui.dp(a, 5), Ui.dp(a, 8));
            bar.setElevation(Ui.dp(a, 8));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(a, 84), ViewGroup.LayoutParams.MATCH_PARENT);
            rlp.setMargins(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 4), Ui.dp(a, 10));
            root.addView(bar, 0, rlp);
            NavBar n = new NavBar(a, cb, bar);
            n.rail = true;
            n.build();
            n.apply(selected, false);
            return n;
        }
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
        bar.setBackgroundResource(R.drawable.bg_nav_float);
        bar.setPadding(Ui.dp(a, 5), Ui.dp(a, 5), Ui.dp(a, 5), Ui.dp(a, 5));
        bar.setElevation(Ui.dp(a, 8));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(Ui.dp(a, 14), Ui.dp(a, 6), Ui.dp(a, 14), Ui.dp(a, 10));
        root.addView(bar, blp);
        NavBar n = new NavBar(a, cb, bar);
        n.build();
        n.apply(selected, false);
        return n;
    }

    private void build() {
        int[] iconRes = {R.drawable.ic_timer, R.drawable.ic_check_circle, R.drawable.ic_calendar, R.drawable.ic_bell, R.drawable.ic_more};
        int[] labelRes = {R.string.nav_timer, R.string.nav_tasks, R.string.nav_plan, R.string.nav_alerts, R.string.nav_more};
        for (int i = 0; i < COUNT; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(a);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setContentDescription(a.getString(labelRes[i]));
            item.setBackgroundResource(R.drawable.bg_nav_pill);
            item.setMinimumHeight(Ui.dp(a, 48));
            item.setMinimumWidth(Ui.dp(a, 48));
            pills[i] = item.getBackground().mutate();
            pills[i].setAlpha(0);

            ImageView icon = new ImageView(a);
            icon.setImageResource(iconRes[i]);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout iconHolder = new FrameLayout(a);
            iconHolder.setClipChildren(false);
            iconHolder.addView(icon, new FrameLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24)));
            if (i == PLAN) {
                planBadge = new TextView(a);
                planBadge.setTextSize(9.5f);
                planBadge.setSingleLine(true);
                planBadge.setGravity(Gravity.CENTER);
                planBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                planBadge.setTextColor(0xFFFFFFFF);
                planBadge.setBackground(Ui.rect(Ui.color(a, R.color.bad), Ui.dpf(a, 999)));
                planBadge.setMinWidth(Ui.dp(a, 16));
                planBadge.setMinHeight(Ui.dp(a, 16));
                planBadge.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
                planBadge.setVisibility(View.GONE);
                FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
                bp.setMarginEnd(-Ui.dp(a, 8));
                bp.topMargin = -Ui.dp(a, 4);
                iconHolder.addView(planBadge, bp);
                item.setClipChildren(false);
                bar.setClipChildren(false);
            }
            item.addView(iconHolder, new LinearLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24)));

            TextView t = new TextView(a);
            t.setText(labelRes[i]);
            t.setTextSize(10.5f);
            t.setSingleLine(true);
            t.setGravity(Gravity.CENTER);
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            t.setTextColor(Ui.color(a, R.color.text_secondary));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.topMargin = Ui.dp(a, 2);
            item.addView(t, tp);

            Ui.press(a, item);
            item.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (idx != selected) cb.onTab(idx);
                else if (reselect != null) reselect.onReselect(idx);
            });
            LinearLayout.LayoutParams lp = rail
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                    : new LinearLayout.LayoutParams(0, Ui.dp(a, 54), 1f);
            if (rail) lp.setMargins(0, Ui.dp(a, 2), 0, Ui.dp(a, 2));
            else lp.setMargins(Ui.dp(a, 1), 0, Ui.dp(a, 1), 0);
            bar.addView(item, lp);
            items[i] = item;
            icons[i] = icon;
            names[i] = t;
        }
        bar.bind(items);
        showBadge();
    }

    void setPlanBadge(int count) {
        planCount = Math.max(0, count);
        showBadge();
    }

    private void showBadge() {
        if (planBadge == null) return;
        if (planCount <= 0) {
            planBadge.setVisibility(View.GONE);
            items[PLAN].setContentDescription(a.getString(R.string.nav_plan));
            return;
        }
        planBadge.setText(Fmt.n(a, planCount > 9 ? "9+" : String.valueOf(planCount)));
        planBadge.setVisibility(View.VISIBLE);
        items[PLAN].setContentDescription(a.getString(R.string.nav_plan) + " " + Fmt.n(a, String.valueOf(planCount)));
    }

    void render(int sel) {
        apply(sel, selected >= 0);
    }

    private void apply(final int sel, boolean animate) {
        if (sel == selected) return;
        final int from = selected;
        selected = sel;
        if (anim != null) anim.cancel();
        for (int i = 0; i < COUNT; i++) items[i].setSelected(i == sel);
        animate = animate && bar.isLaidOut();
        if (!animate || from < 0 || Anim.level(a) == Anim.OFF) {
            bar.move(-1, sel, 1f);
            paint(from, sel, 1f);
            return;
        }
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(Anim.D_LONG);
        anim.setInterpolator(Anim.SPRING);
        anim.addUpdateListener(v -> {
            float p = (float) v.getAnimatedValue();
            bar.move(from, sel, p);
            paint(from, sel, Math.max(0f, Math.min(1f, p)));
        });
        anim.start();
        Anim.bounce(icons[sel]);
    }

    private void paint(int from, int to, float t) {
        int on = Ui.color(a, R.color.accent);
        int off = Ui.color(a, R.color.text_secondary);
        for (int i = 0; i < COUNT; i++) {
            float k = i == to ? t : i == from ? 1f - t : 0f;
            int col = (Integer) ARGB.evaluate(k, off, on);
            icons[i].setImageTintList(ColorStateList.valueOf(col));
            float sc = 1f + 0.12f * k;
            icons[i].setScaleX(sc);
            icons[i].setScaleY(sc);
            names[i].setTextColor(col);
        }
    }

    /** The tab capsule: draws one highlight that slides between the tabs with a spring instead of cross-fading. */
    private static final class Bar extends LinearLayout {
        private final Drawable pill;
        private LinearLayout[] tabs;
        private int from = -1, to = -1;
        private float t = 1f;

        Bar(Context c) {
            super(c);
            setWillNotDraw(false);
            Drawable d = c.getDrawable(R.drawable.bg_nav_pill);
            pill = d == null ? null : d.mutate();
        }

        void bind(LinearLayout[] items) {
            tabs = items;
        }

        void move(int fromIdx, int toIdx, float progress) {
            from = fromIdx;
            to = toIdx;
            t = progress;
            invalidate();
        }

        @Override
        protected void dispatchDraw(Canvas cv) {
            if (pill != null && tabs != null && to >= 0 && tabs[to] != null && tabs[to].getWidth() > 0) {
                View a = from >= 0 && tabs[from] != null ? tabs[from] : tabs[to];
                View b = tabs[to];
                float k = from < 0 ? 1f : t;
                int l = Math.round(a.getLeft() + (b.getLeft() - a.getLeft()) * k);
                int tp = Math.round(a.getTop() + (b.getTop() - a.getTop()) * k);
                int r = Math.round(a.getRight() + (b.getRight() - a.getRight()) * k);
                int bt = Math.round(a.getBottom() + (b.getBottom() - a.getBottom()) * k);
                pill.setBounds(l, tp, r, bt);
                pill.draw(cv);
            }
            super.dispatchDraw(cv);
        }
    }
}
