package com.todo.app;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/** The app is Arabic only (right to left). */
final class Lang {
    private Lang() {
    }

    static void init(Context c) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"));
    }
}
