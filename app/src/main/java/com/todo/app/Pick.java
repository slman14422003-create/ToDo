package com.todo.app;

import android.content.Context;

/** Small dialog helpers shared by every screen. */
final class Pick {
    private Pick() {
    }

    static void choose(Context c, CharSequence title, String[] labels, int current, Ui.IntCb cb) {
        CharSequence[] items = new CharSequence[labels.length];
        for (int i = 0; i < labels.length; i++) items[i] = (i == current ? "\u2713 " : "") + labels[i];
        new Dlg(c).setTitle(title).setItems(items, (d, w) -> cb.on(w)).setNegativeButton(R.string.cancel, null).show();
    }

    static void confirm(Context c, CharSequence title, CharSequence msg, CharSequence yes, Runnable ok) {
        new Dlg(c).setTitle(title).setMessage(msg)
                .setPositiveButton(yes, (d, w) -> ok.run())
                .setNegativeButton(R.string.cancel, null).show();
    }
}
