package com.todo.app;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/** One tab of the main screen. */
abstract class TabView extends LinearLayout {
    interface Host {
        void undo(CharSequence message, Runnable undo);

        void editTask(int id);

        void editAlert(int id);

        void toTimer();
    }

    protected final Host host;

    TabView(Context c, Host h) {
        super(c);
        host = h;
        setOrientation(VERTICAL);
    }

    /** Re-reads the data and rebuilds what changed. */
    abstract void refresh();

    /** Called once a second while the tab is on screen. */
    void tick() {
    }

    void scrollToTop() {
    }

    /** The tab stops being shown. */
    void hidden() {
    }

    /** The container whose children rise in when the tab is opened; null means the tab only fades. */
    ViewGroup enterTarget() {
        return null;
    }

    /** Called right after the tab became visible through a tab switch. */
    void playEnter() {
        Anim.stagger(enterTarget());
    }
}
