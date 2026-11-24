package com.todo.app;

import android.content.Context;
import android.content.res.Configuration;
import android.util.DisplayMetrics;

/** Screen size classes and dp scaling. Everything responsive goes through here. */
public final class Screen {
    public static final int COMPACT = 0, PHONE = 1, TABLET = 2, WIDE = 3;

    private Screen() {
    }

    public static int sizeClass(Context c) {
        int sw = c.getResources().getConfiguration().smallestScreenWidthDp;
        if (sw < 360) return COMPACT;
        if (sw < 600) return PHONE;
        if (sw < 840) return TABLET;
        return WIDE;
    }

    public static boolean isLandscape(Context c) {
        return c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    public static boolean isTabletUp(Context c) {
        return sizeClass(c) >= TABLET;
    }

    private static float factor(Context c) {
        switch (sizeClass(c)) {
            case COMPACT: return 0.9f;
            case TABLET: return 1.15f;
            case WIDE: return 1.25f;
            default: return 1f;
        }
    }

    /** dp scaled by size class, returned in px. Non-text sizes only; text stays in sp. */
    public static int s(Context c, float dp) {
        float d = c.getResources().getDisplayMetrics().density;
        return Math.round(dp * factor(c) * d);
    }

    /** Font scale clamped to 1.3, for sizing boxes that hold text. */
    public static float fontScale(Context c) {
        return Math.min(1.3f, Math.max(1f, c.getResources().getConfiguration().fontScale));
    }

    /** Max content width in px; Integer.MAX_VALUE means "no limit". */
    public static int contentMaxWidth(Context c) {
        float d = c.getResources().getDisplayMetrics().density;
        switch (sizeClass(c)) {
            case TABLET: return Math.round(640 * d);
            case WIDE: return Math.round(720 * d);
            default: return Integer.MAX_VALUE;
        }
    }

    public static int columns(Context c) {
        int k = sizeClass(c);
        boolean land = isLandscape(c);
        if (k == WIDE && land) return 3;
        if (k >= TABLET || land) return 2;
        return 1;
    }

    /** Smaller side of the current window in px. */
    public static int minSide(Context c) {
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        return Math.min(m.widthPixels, m.heightPixels);
    }
}
