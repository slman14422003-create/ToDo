package com.todo.app;

import android.graphics.drawable.ColorDrawable;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Base of every screen: keeps the system bar icons readable in day and night mode and picks the iOS transition. */
public abstract class BaseActivity extends AppCompatActivity {
    /** Screen transitions: push (default), bottom sheet, soft zoom. */
    static final int PUSH = 0, SHEET = 1, ZOOM = 2;

    /** System bar + cutout insets in px, updated whenever the window insets change. */
    protected int insetTop, insetBottom;

    /** Called after a configuration change (rotation, split-screen, fold). Subclasses relayout here. */
    protected void onScreenChanged() {
    }

    /** Called when the system bar insets change (not for the keyboard). */
    protected void onInsetsChanged() {
    }

    protected int transition() {
        return PUSH;
    }

    /** False for screens that set their own window colour (grouped, black StandBy, strict). They paint their own bars. */
    protected boolean usesDefaultBackground() {
        return !(this instanceof SheetActivity) && !(this instanceof StandByActivity) && !(this instanceof StrictActivity)
                && !(this instanceof WizardActivity);
    }

    /** iOS inset-grouped screens sit on grey in day mode; the window follows so no white strip shows. */
    protected void useGroupedBackground() {
        int c = Ui.color(this, R.color.bg_group);
        getWindow().setBackgroundDrawable(new ColorDrawable(c));
        paintSystemBars(c);
    }

    /** Makes the status and navigation bars the same colour as the screen (older Android paints them itself). */
    @SuppressWarnings("deprecation")
    protected void paintSystemBars(int color) {
        try {
            getWindow().setStatusBarColor(color);
            getWindow().setNavigationBarColor(color);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        try {
            onScreenChanged();
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        if (usesDefaultBackground()) paintSystemBars(Ui.color(this, R.color.bg));
        try {
            WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
            final View root = findViewById(android.R.id.content);
            if (root != null) {
                ViewCompat.setOnApplyWindowInsetsListener(root, (v, wi) -> {
                    Insets in = wi.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                    Insets ime = wi.getInsets(WindowInsetsCompat.Type.ime());
                    int newTop = in.top, newBottom = in.bottom;
                    boolean changed = newTop != insetTop || newBottom != insetBottom;
                    insetTop = newTop;
                    insetBottom = newBottom;
                    v.setPadding(in.left, in.top, in.right, Math.max(in.bottom, ime.bottom));
                    if (changed) onInsetsChanged();
                    return WindowInsetsCompat.CONSUMED;
                });
                ViewCompat.requestApplyInsets(root);
            }
        } catch (Throwable ignored) {
        }
        try {
            WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            boolean light = !Appearance.isNight(this);
            c.setAppearanceLightStatusBars(light);
            c.setAppearanceLightNavigationBars(light);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void finish() {
        super.finish();
        int k = transition();
        if (k == SHEET) overridePendingTransition(R.anim.sheet_close_enter, R.anim.sheet_close_exit);
        else if (k == ZOOM) overridePendingTransition(R.anim.hold_close, R.anim.viewer_close_exit);
    }
}
