package com.todo.app;

import android.content.Context;

import java.util.Calendar;

/** Time, duration and date formatting. */
final class Fmt {
    private Fmt() {
    }

    /** Calendar day-of-week values (1 = Sunday ... 7 = Saturday) in the order an Arabic week is drawn. */
    static final int[] ORDER = {7, 1, 2, 3, 4, 5, 6};
    static final String[] DAYS = {"", "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
    static final String[] DAYS_SHORT = {"", "أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت"};

    /** Day order for the plan grid: ORDER rotated to start at "p_first_day", without Friday and Saturday when "p_weekends" is off. */
    static int[] order(Context c) {
        return rotated(c, Store.b(c, "p_weekends", true));
    }

    /** Same rotation as order(Context) but with all seven days (lists and pickers that must reach every day). */
    static int[] orderAll(Context c) {
        return rotated(c, true);
    }

    private static int[] rotated(Context c, boolean weekends) {
        int first = Store.i(c, "p_first_day", Calendar.SATURDAY);
        int at = 0;
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == first) at = i;
        int[] tmp = new int[7];
        int n = 0;
        for (int k = 0; k < 7; k++) {
            int d = ORDER[(at + k) % 7];
            if (!weekends && (d == Calendar.FRIDAY || d == Calendar.SATURDAY)) continue;
            tmp[n++] = d;
        }
        if (n == 0) return ORDER.clone();
        return java.util.Arrays.copyOf(tmp, n);
    }

    /** Reads a whole number typed with Latin, Arabic-Indic or Persian digits; {@code def} when it is not a number. */
    static int parseInt(String s, int def) {
        if (s == null) return def;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u0660' && ch <= '\u0669') b.append((char) ('0' + (ch - '\u0660')));
            else if (ch >= '\u06F0' && ch <= '\u06F9') b.append((char) ('0' + (ch - '\u06F0')));
            else if (ch >= '0' && ch <= '9') b.append(ch);
        }
        if (b.length() == 0 || b.length() > 6) return def;
        try {
            return Integer.parseInt(b.toString());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    static boolean is24(Context c) {
        return Store.b(c, "time24", false);
    }

    static String hm(Context c, int h, int m) {
        if (is24(c)) return two(h) + ":" + two(m);
        int hh = h % 12;
        if (hh == 0) hh = 12;
        return hh + ":" + two(m) + " " + c.getString(h < 12 ? R.string.am : R.string.pm);
    }

    static String hourLabel(Context c, int h) {
        if (is24(c)) return n(c, two(h) + ":00");
        int hh = h % 12;
        if (hh == 0) hh = 12;
        return n(c, hh + " " + c.getString(h < 12 ? R.string.am : R.string.pm));
    }

    static String minOfDay(Context c, int min) {
        min = ((min % 1440) + 1440) % 1440;
        return n(c, hm(c, min / 60, min % 60));
    }

    /** Countdown text HH:MM:SS (rounds up so 00:00:00 only shows at the very end). */
    static String clock(long ms) {
        long s = (Math.max(0, ms) + 999) / 1000;
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long sec = s % 60;
        return two((int) h) + ":" + two((int) m) + ":" + two((int) sec);
    }

    static String dur(int min) {
        int h = min / 60, m = min % 60;
        if (h > 0 && m > 0) return h + " س " + m + " د";
        if (h > 0) return h + " س";
        return m + " د";
    }

    /** Latin digits are turned into Arabic-Indic digits when the user prefers them. */
    static String n(Context c, String s) {
        if (s == null || !Store.b(c, "hindi", false)) return s;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') b.append((char) ('\u0660' + (ch - '0')));
            else b.append(ch);
        }
        return b.toString();
    }

    static String n(Context c, int v) {
        return n(c, String.valueOf(v));
    }

    static long startOfDay(long ms) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(ms);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** yyyyMMdd as an int. */
    static int dayKey(long ms) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(ms);
        return cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH);
    }

    static int dow(long ms) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(ms);
        return cal.get(Calendar.DAY_OF_WEEK);
    }

    static String date(Context c, long ms) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(ms);
        return n(c, DAYS[cal.get(Calendar.DAY_OF_WEEK)] + " " + cal.get(Calendar.DAY_OF_MONTH) + "/" + (cal.get(Calendar.MONTH) + 1));
    }

    /** Whole days from today to the given day (negative = past). */
    static int daysFromToday(long ms) {
        long a = startOfDay(System.currentTimeMillis());
        long b = startOfDay(ms);
        return (int) Math.round((b - a) / 86400000.0);
    }

    static String dayWord(Context c, int days) {
        if (days == 0) return "اليوم";
        if (days == 1) return "بكرة";
        if (days == 2) return "بعد بكرة";
        if (days > 2 && days <= 10) return n(c, "بعد " + days + " أيام");
        if (days > 10) return n(c, "بعد " + days + " يوم");
        if (days == -1) return "مبارح";
        return n(c, "من " + (-days) + " يوم");
    }
}
