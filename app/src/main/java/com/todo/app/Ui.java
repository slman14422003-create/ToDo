package com.todo.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

/** Small builders for the iOS look shared by every screen (same language as the Gallery app). */
final class Ui {
    private Ui() {
    }

    interface IntCb {
        void on(int value);
    }

    /** Spacing scale (dp, routed through Screen.s so it follows the size class). */
    static final int SP4 = 4, SP8 = 8, SP12 = 12, SP16 = 16, SP24 = 24;

    /** Typography scale in sp. */
    static final float T_TITLE = 22f, T_SUBTITLE = 17f, T_BODY = 15f, T_CAPTION = 13f;

    /** Design tokens (dp / sp). Screens use these instead of numbers written by hand. */
    static final class T {
        private T() {
        }

        static final int S1 = 4, S2 = 8, S3 = 12, S4 = 16, S5 = 24;
        static final int TITLE = 22, BODY = 16, NOTE = 13;
        static final int R_CARD = 16, R_CHIP = 999, R_BTN = 12;
        static final int MIN_TOUCH = 48;
    }

    /** Spacing token in px: Ui.sp(c, Ui.SP16). */
    static int sp(Context c, int token) {
        return Screen.s(c, token);
    }

    /** Wraps content in a frame that is capped at Screen.contentMaxWidth and centered horizontally. */
    static FrameLayout centerColumn(Context c, View content) {
        FrameLayout outer = new FrameLayout(c);
        int max = Screen.contentMaxWidth(c);
        int w = max == Integer.MAX_VALUE ? ViewGroup.LayoutParams.MATCH_PARENT : max;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        if (content.getParent() instanceof ViewGroup) ((ViewGroup) content.getParent()).removeView(content);
        outer.addView(content, lp);
        return outer;
    }

    static void press(Context c, View v) {
        if (v == null || v.getStateListAnimator() != null) return;
        v.setStateListAnimator(android.animation.AnimatorInflater.loadStateListAnimator(c, R.animator.press_scale));
    }

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density);
    }

    static float dpf(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    static int hairPx(Context c) {
        return Math.max(1, Math.round(c.getResources().getDisplayMetrics().density * 0.5f));
    }

    /** Colour by resource id; the theme attributes make day / night and the grouped backgrounds resolve correctly. */
    static int color(Context c, int res) {
        if (res == R.color.accent || res == R.color.accent_text || res == R.color.accent_soft) {
            int ov = accentOverride(c, res);
            if (ov != 0) return ov;
        }
        if ((res == R.color.text_secondary || res == R.color.text_hint) && Store.b(c, "hc", false)) res = R.color.text_primary;
        int attr = 0;
        if (res == R.color.accent) attr = R.attr.cAccent;
        else if (res == R.color.accent_text) attr = R.attr.cAccentText;
        else if (res == R.color.accent_soft) attr = R.attr.cAccentSoft;
        else if (res == R.color.bg) attr = R.attr.cBg;
        else if (res == R.color.bg_group) attr = R.attr.cGroupBg;
        else if (res == R.color.surface) attr = R.attr.cSurface;
        else if (res == R.color.surface_high) attr = R.attr.cSurfaceHigh;
        else if (res == R.color.field) attr = R.attr.cField;
        else if (res == R.color.stroke) attr = R.attr.cStroke;
        else if (res == R.color.stroke_soft) attr = R.attr.cStrokeSoft;
        else if (res == R.color.text_primary) attr = R.attr.cTextPrimary;
        else if (res == R.color.text_secondary) attr = R.attr.cTextSecondary;
        else if (res == R.color.text_hint) attr = R.attr.cTextHint;
        else if (res == R.color.neutral_soft) attr = R.attr.cNeutralSoft;
        if (attr != 0) {
            TypedValue tv = new TypedValue();
            if (c.getTheme().resolveAttribute(attr, tv, true)
                    && tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                return tv.data;
            }
        }
        return ContextCompat.getColor(c, res);
    }

    /** Eight accent presets; index 0 keeps the theme's own blue. Store key "accent_idx". */
    static final int[] ACCENTS = {0xFF007AFF, 0xFF5856D6, 0xFFAF52DE, 0xFFFF2D55, 0xFFFF9500, 0xFF34C759, 0xFF00A8A8, 0xFF8E8E93};
    static final int[] ACCENT_RES = {R.color.accent_p1, R.color.accent_p2, R.color.accent_p3, R.color.accent_p4,
            R.color.accent_p5, R.color.accent_p6, R.color.accent_p7, R.color.accent_p8};
    static final String[] ACCENT_NAMES = {"أزرق", "نيلي", "بنفسجي", "وردي", "برتقالي", "أخضر", "فيروزي", "رمادي"};

    private static int accentOverride(Context c, int res) {
        int idx = Store.i(c, "accent_idx", 0);
        if (idx <= 0 || idx >= ACCENTS.length) return 0;
        int col = ContextCompat.getColor(c, ACCENT_RES[idx]);
        if (res == R.color.accent_soft) return alpha(col, 0x24);
        return col;
    }

    /** Rounded tinted square behind an icon (settings rows, empty states). */
    static ImageView iconBadge(Context c, int drawableRes, int color) {
        ImageView v = new ImageView(c);
        v.setImageResource(drawableRes);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setImageTintList(ColorStateList.valueOf(color));
        v.setBackground(rect(alpha(color, 0x26), dpf(c, T.R_BTN)));
        return v;
    }

    /** Illustrated empty state drawn by EmptyArt (no assets). type: 0 tasks, 1 plan, 2 cards, 3 ideas, 4 stats. */
    static LinearLayout emptyState(Context c, CharSequence title, CharSequence hint, int illustrationType) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(c, 32), dp(c, T.S5), dp(c, 32), dp(c, T.S5));
        EmptyArt art = new EmptyArt(c, illustrationType);
        box.addView(art, new LinearLayout.LayoutParams(Screen.s(c, 132), Screen.s(c, 112)));
        TextView t = text(c, title, T_SUBTITLE, R.color.text_primary);
        t.setTypeface(medium());
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = dp(c, T.S3);
        box.addView(t, tl);
        TextView h = text(c, hint, T_CAPTION, R.color.text_secondary);
        h.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-2, -2);
        hl.topMargin = dp(c, T.S2);
        box.addView(h, hl);
        return box;
    }

    static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    static GradientDrawable rect(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    static Typeface medium() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    static Typeface thin() {
        return Typeface.create("sans-serif-thin", Typeface.NORMAL);
    }

    static Typeface light() {
        return Typeface.create("sans-serif-light", Typeface.NORMAL);
    }

    static TextView text(Context c, CharSequence t, float sp, int colorRes) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color(c, colorRes));
        return v;
    }

    static TextView tabular(TextView v) {
        v.setFontFeatureSettings("tnum");
        v.setIncludeFontPadding(false);
        return v;
    }

    static View hairline(Context c, int insetStartDp) {
        View v = new View(c);
        v.setBackgroundColor(color(c, R.color.stroke));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, hairPx(c));
        lp.setMarginStart(dp(c, insetStartDp));
        v.setLayoutParams(lp);
        return v;
    }

    static void ripple(Context c, View v) {
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(color(c, R.color.ripple)), null, new ColorDrawable(Color.WHITE)));
    }

    static ImageButton iconButton(Context c, int icon, int desc, boolean accent, View.OnClickListener click) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(icon);
        b.setImageTintList(ColorStateList.valueOf(color(c, accent ? R.color.accent : R.color.text_primary)));
        b.setScaleType(ImageView.ScaleType.CENTER);
        b.setBackgroundResource(R.drawable.bg_icon_btn);
        b.setContentDescription(c.getString(desc));
        b.setTooltipText(c.getString(desc));
        b.setMinimumWidth(dp(c, T.MIN_TOUCH));
        b.setMinimumHeight(dp(c, T.MIN_TOUCH));
        b.setOnClickListener(x -> {
            Anim.icon(b, icon);
            if (click != null) click.onClick(x);
        });
        press(c, b);
        return b;
    }

    /** Blue text button of an iOS navigation bar. */
    static TextView navText(Context c, CharSequence text, boolean semibold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(T.BODY);
        t.setTextColor(color(c, R.color.accent));
        t.setTypeface(semibold ? Typeface.create("sans-serif-medium", Typeface.BOLD) : Typeface.DEFAULT);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 44));
        t.setSingleLine(true);
        t.setPadding(dp(c, T.S4), 0, dp(c, T.S4), 0);
        press(c, t);
        return t;
    }

    /** iOS sheet header: Cancel on one side, title in the middle, Done on the other. */
    static LinearLayout sheetBar(Context c, CharSequence title, CharSequence left, View.OnClickListener onLeft,
                                 CharSequence right, View.OnClickListener onRight) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(c, 2), dp(c, T.S2), dp(c, 2), dp(c, 2));
        TextView l = navText(c, left, false);
        l.setOnClickListener(onLeft);
        TextView t = text(c, title, T.BODY, R.color.text_primary);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        TextView r = navText(c, right, true);
        r.setOnClickListener(onRight);
        bar.addView(l, new LinearLayout.LayoutParams(-2, -2));
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        bar.addView(r, new LinearLayout.LayoutParams(-2, -2));
        return bar;
    }

    // ------------------------------------------------------------------ segmented control

    static LinearLayout segmented(Context c, CharSequence[] labels, int selected, IntCb cb) {
        final LinearLayout track = new LinearLayout(c);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
        track.setBackground(rect(color(c, R.color.neutral_soft), dpf(c, 9)));
        track.setPadding(dp(c, 2), dp(c, 2), dp(c, 2), dp(c, 2));
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView t = new TextView(c);
            t.setText(labels[i]);
            t.setTextSize(T.NOTE);
            t.setSingleLine(true);
            t.setGravity(Gravity.CENTER);
            t.setTypeface(medium());
            t.setOnClickListener(v -> {
                tick(v);
                setSegment(track, idx);
                if (cb != null) cb.on(idx);
            });
            track.addView(t, new LinearLayout.LayoutParams(0, dp(c, 32), 1f));
        }
        setSegment(track, selected);
        return track;
    }

    static void setSegment(LinearLayout track, int sel) {
        Context c = track.getContext();
        int thumb = Appearance.isNight(c) ? 0xFF636366 : 0xFFFFFFFF;
        for (int i = 0; i < track.getChildCount(); i++) {
            TextView t = (TextView) track.getChildAt(i);
            boolean on = i == sel;
            t.setBackground(on ? rect(thumb, dpf(c, 7)) : null);
            t.setTextColor(color(c, on ? R.color.text_primary : R.color.text_secondary));
        }
        track.setTag(sel);
    }

    static int segment(LinearLayout track) {
        Object o = track.getTag();
        return o instanceof Integer ? (Integer) o : 0;
    }

    // ------------------------------------------------------------------ iOS round buttons (timer / stopwatch)

    static TextView circleButton(Context c, CharSequence label, int base) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(T.BODY);
        t.setTypeface(medium());
        t.setSingleLine(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 84), dp(c, 84)));
        press(c, t);
        setCircleColor(t, base);
        return t;
    }

    static void setCircleColor(TextView t, int base) {
        Context c = t.getContext();
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(0);
        ring.setStroke(dp(c, 2), alpha(base, 0x70));
        GradientDrawable fill = oval(alpha(base, 0x33));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{ring, fill});
        ld.setLayerInset(1, dp(c, T.S1), dp(c, T.S1), dp(c, T.S1), dp(c, T.S1));
        t.setBackground(ld);
        t.setTextColor(base);
    }

    // ------------------------------------------------------------------ inset grouped rows

    static LinearLayout group(Context c) {
        LinearLayout g = new LinearLayout(c);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(rect(color(c, R.color.surface), dpf(c, 20)));
        g.setClipToOutline(true);
        g.setElevation(dpf(c, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(c, T.S4), 0, dp(c, T.S4), dp(c, T.S2));
        g.setLayoutParams(lp);
        return g;
    }

    static void addRow(LinearLayout group, View row, boolean hasIcon) {
        if (group.getChildCount() > 0) group.addView(hairline(group.getContext(), hasIcon ? 58 : 16));
        group.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    static ImageView tile(Context c, int icon, int colorRes) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(icon);
        iv.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int p = dp(c, T.S2);
        iv.setPadding(p, p, p, p);
        iv.setBackground(rect(color(c, colorRes), dpf(c, 7)));
        return iv;
    }

    static LinearLayout row(Context c, int icon, int tileColor, CharSequence title, CharSequence value,
                            boolean chevron, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(c, 52));
        r.setPaddingRelative(dp(c, T.S4), dp(c, T.S2), dp(c, T.S4), dp(c, T.S2));
        final ImageView tileView = icon != 0 ? tile(c, icon, tileColor) : null;
        if (tileView != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 30), dp(c, 30));
            lp.setMarginEnd(dp(c, T.S3));
            r.addView(tileView, lp);
        }
        TextView t = text(c, title, T.BODY, R.color.text_primary);
        t.setId(R.id.row_title);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null) {
            TextView v = text(c, value, T.BODY, R.color.text_secondary);
            v.setId(R.id.row_value);
            v.setSingleLine(true);
            v.setEllipsize(android.text.TextUtils.TruncateAt.END);
            v.setMaxWidth(dp(c, 170));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(dp(c, T.S2));
            r.addView(v, lp);
        }
        if (chevron) {
            ImageView ch = new ImageView(c);
            ch.setImageResource(R.drawable.ic_chevron);
            ch.setImageTintList(ColorStateList.valueOf(color(c, R.color.text_hint)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, T.S4), dp(c, T.S4));
            lp.setMarginStart(dp(c, T.S2));
            r.addView(ch, lp);
        }
        if (click != null) {
            r.setOnClickListener(x -> {
                if (tileView != null) Anim.icon(tileView, icon);
                click.onClick(x);
            });
            ripple(c, r);
        }
        return r;
    }

    static LinearLayout navRow(Context c, int icon, int tileColor, CharSequence title, CharSequence sub, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(c, 64));
        r.setPaddingRelative(dp(c, T.S4), dp(c, T.S2), dp(c, T.S4), dp(c, T.S2));
        final ImageView tileView = tile(c, icon, tileColor);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(dp(c, 34), dp(c, 34));
        tlp.setMarginEnd(dp(c, T.S3));
        r.addView(tileView, tlp);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(c, title, T.BODY, R.color.text_primary);
        t.setId(R.id.row_title);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t);
        if (sub != null) {
            TextView s = text(c, sub, T.NOTE, R.color.text_secondary);
            s.setId(R.id.row_value);
            s.setSingleLine(true);
            s.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(c, 2);
            col.addView(s, slp);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView ch = new ImageView(c);
        ch.setImageResource(R.drawable.ic_chevron);
        ch.setImageTintList(ColorStateList.valueOf(color(c, R.color.text_hint)));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(c, T.S4), dp(c, T.S4));
        clp.setMarginStart(dp(c, T.S2));
        r.addView(ch, clp);
        if (click != null) {
            r.setOnClickListener(x -> {
                Anim.icon(tileView, icon);
                click.onClick(x);
            });
            ripple(c, r);
        }
        return r;
    }

    static void setValue(View row, CharSequence value) {
        TextView v = row.findViewById(R.id.row_value);
        if (v != null) v.setText(value);
    }

    static SwitchCompat styledSwitch(Context c, boolean checked) {
        SwitchCompat s = new SwitchCompat(c);
        s.setBackground(null);
        s.setThumbDrawable(ContextCompat.getDrawable(c, R.drawable.switch_thumb));
        s.setTrackDrawable(ContextCompat.getDrawable(c, R.drawable.switch_track));
        s.setShowText(false);
        s.setSplitTrack(false);
        s.setChecked(checked);
        return s;
    }

    static LinearLayout switchRow(Context c, int icon, int tileColor, CharSequence title, CharSequence sub,
                                  boolean checked, CompoundButton.OnCheckedChangeListener l) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(c, 52));
        r.setPaddingRelative(dp(c, T.S4), dp(c, T.S2), dp(c, T.S4), dp(c, T.S2));
        if (icon != 0) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 30), dp(c, 30));
            lp.setMarginEnd(dp(c, T.S3));
            r.addView(tile(c, icon, tileColor), lp);
        }
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(c, title, T.BODY, R.color.text_primary);
        t.setId(R.id.row_title);
        col.addView(t);
        if (sub != null) {
            TextView s = text(c, sub, T.NOTE, R.color.text_secondary);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(c, 2);
            col.addView(s, lp);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginEnd(dp(c, T.S3));
        r.addView(col, clp);
        final SwitchCompat sw = styledSwitch(c, checked);
        sw.setId(R.id.row_switch);
        sw.setOnCheckedChangeListener((btn, on) -> {
            tick(btn);
            if (l != null) l.onCheckedChanged(btn, on);
        });
        r.addView(sw, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        r.setOnClickListener(v -> sw.toggle());
        ripple(c, r);
        return r;
    }

    static TextView sectionTitle(Context c, CharSequence text) {
        TextView t = text(c, text, T.NOTE, R.color.text_secondary);
        t.setPaddingRelative(dp(c, 32), dp(c, T.S5), dp(c, 32), dp(c, T.S2));
        return t;
    }

    static TextView footnote(Context c, CharSequence text) {
        TextView t = text(c, text, T.NOTE, R.color.text_secondary);
        t.setPaddingRelative(dp(c, 32), dp(c, 2), dp(c, 32), dp(c, T.S2));
        return t;
    }

    static LinearLayout empty(Context c, int icon, CharSequence title, CharSequence sub) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(dp(c, 40), 0, dp(c, 40), dp(c, 60));
        ImageView iv = new ImageView(c);
        iv.setImageResource(icon);
        iv.setImageTintList(ColorStateList.valueOf(color(c, R.color.text_hint)));
        l.addView(iv, new LinearLayout.LayoutParams(dp(c, 64), dp(c, 64)));
        TextView t = text(c, title, T.TITLE, R.color.text_primary);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = dp(c, T.S4);
        l.addView(t, tl);
        TextView s = text(c, sub, T.BODY, R.color.text_secondary);
        s.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.topMargin = dp(c, T.S2);
        l.addView(s, sl);
        return l;
    }

    /** Fades and slides a freshly shown item into place; index staggers neighbours. */
    static void enter(View v, int index) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), T.S5));
        v.animate().alpha(1f).translationY(0f)
                .setStartDelay(Math.min(Math.max(index, 0), 9) * 34L)
                .setDuration(Anim.D_MED)
                .setInterpolator(Anim.OUT)
                .withLayer()
                .start();
    }

    /** Soft haptic tick for switches, segments and pick-ups (can be turned off in Settings). */
    static void tick(View v) {
        if (v == null || !Store.haptics(v.getContext())) return;
        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    /** Opens a screen as an iOS bottom sheet. */
    static void openSheet(Activity a, Intent i) {
        a.startActivity(i);
        a.overridePendingTransition(R.anim.sheet_open_enter, R.anim.sheet_open_exit);
    }

    /** Opens a screen with the soft iOS zoom (full-screen viewers such as StandBy). */
    static void openZoom(Activity a, Intent i) {
        a.startActivity(i);
        a.overridePendingTransition(R.anim.viewer_open_enter, R.anim.hold);
    }

    /** Opens a screen with the transition that matches how it closes: sheet screens rise, the rest zoom. */
    static void go(Context c, Intent i) {
        Activity a = null;
        Context x = c;
        while (x instanceof android.content.ContextWrapper) {
            if (x instanceof Activity) {
                a = (Activity) x;
                break;
            }
            x = ((android.content.ContextWrapper) x).getBaseContext();
        }
        if (a == null) {
            c.startActivity(i);
            return;
        }
        boolean sheet = false;
        try {
            if (i.getComponent() != null) sheet = SheetActivity.class.isAssignableFrom(Class.forName(i.getComponent().getClassName()));
        } catch (Throwable ignored) {
            sheet = false;
        }
        if (sheet) openSheet(a, i);
        else openZoom(a, i);
    }

    static void toast(Context c, CharSequence t) {
        Toast.makeText(c, t, Toast.LENGTH_SHORT).show();
    }

    static GradientDrawable groupShape(Context c, boolean first, boolean last, int fillRes) {
        float big = dpf(c, 20);
        float top = first ? big : 0;
        float bottom = last ? big : 0;
        GradientDrawable g = new GradientDrawable();
        g.setColor(color(c, fillRes));
        g.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        return g;
    }

    /** Grey capsule chip with a tap action (quick timer presets). */
    static TextView chipView(Context c, CharSequence text, View.OnClickListener click) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(T.NOTE);
        t.setSingleLine(true);
        t.setTypeface(medium());
        t.setTextColor(color(c, R.color.text_primary));
        t.setBackground(rect(color(c, R.color.neutral_soft), dpf(c, 100)));
        t.setPadding(dp(c, T.S4), dp(c, T.S2), dp(c, T.S4), dp(c, T.S2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp(c, T.S2));
        t.setLayoutParams(lp);
        t.setOnClickListener(click);
        press(c, t);
        return t;
    }

    /** Bottom pill with an undo action for screens that have no host (wizard, intro). Gone after five seconds. */
    static void undoToast(Activity a, CharSequence msg, Runnable undo) {
        ViewGroup content = a.findViewById(android.R.id.content);
        if (content == null) {
            toast(a, msg);
            return;
        }
        final LinearLayout pill = new LinearLayout(a);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(rect(color(a, R.color.text_primary), dpf(a, 24)));
        pill.setPaddingRelative(dp(a, T.S4), 0, dp(a, T.S2), 0);
        pill.setElevation(dp(a, T.S2));
        TextView m = text(a, msg, T.BODY, R.color.bg);
        pill.addView(m, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView u = text(a, "تراجع", T.BODY, R.color.accent);
        u.setTypeface(medium());
        u.setGravity(Gravity.CENTER);
        u.setMinHeight(dp(a, T.MIN_TOUCH));
        u.setMinWidth(dp(a, 64));
        u.setPadding(dp(a, T.S3), 0, dp(a, T.S3), 0);
        final Runnable remove = () -> content.removeView(pill);
        u.setOnClickListener(v -> {
            pill.removeCallbacks(remove);
            remove.run();
            if (undo != null) undo.run();
        });
        pill.addView(u, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.setMargins(dp(a, T.S4), 0, dp(a, T.S4), dp(a, 96));
        content.addView(pill, lp);
        if (Anim.level(a) != Anim.OFF) {
            pill.setAlpha(0f);
            pill.animate().alpha(1f).setDuration(Anim.D_SHORT).start();
        }
        pill.postDelayed(remove, 5000);
    }
}
