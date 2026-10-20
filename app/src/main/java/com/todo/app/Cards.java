package com.todo.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Flashcards with Leitner spaced repetition: a known card moves up a box and comes back later, a missed one restarts. */
final class Cards {
    private Cards() {
    }

    static final String KEY = "cards";
    static final int MAX_BOX = 5;
    private static final int[] DAYS = {0, 1, 2, 4, 8, 16};
    private static final long DAY = 86400000L;

    static final class Card {
        int id, subject, box = 1;
        String q = "", a = "";
        long due;
    }

    static List<Card> all(Context c) {
        List<Card> out = new ArrayList<>();
        JSONArray arr = Store.array(c, KEY);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Card k = new Card();
            k.id = o.optInt("id");
            k.subject = o.optInt("s");
            k.q = o.optString("q");
            k.a = o.optString("a");
            k.box = Math.max(1, Math.min(MAX_BOX, o.optInt("b", 1)));
            k.due = o.optLong("d");
            out.add(k);
        }
        return out;
    }

    private static void write(Context c, List<Card> list) {
        JSONArray arr = new JSONArray();
        for (Card k : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", k.id);
                o.put("s", k.subject);
                o.put("q", k.q);
                o.put("a", k.a);
                o.put("b", k.box);
                o.put("d", k.due);
                arr.put(o);
            } catch (JSONException ignored) {
            }
        }
        Store.putArray(c, KEY, arr);
        Bus.changed();
    }

    static void add(Context c, int subject, String q, String a) {
        List<Card> list = all(c);
        Card k = new Card();
        k.id = Store.nextId(c);
        k.subject = subject;
        k.q = q;
        k.a = a;
        list.add(k);
        write(c, list);
    }

    static void delete(Context c, int id) {
        List<Card> list = all(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == id) {
                list.remove(i);
                break;
            }
        }
        write(c, list);
    }

    /** subject: -1 = every subject. */
    static List<Card> forSubject(Context c, int subject) {
        List<Card> out = new ArrayList<>();
        for (Card k : all(c)) if (subject < 0 || k.subject == subject) out.add(k);
        return out;
    }

    static List<Card> due(Context c, int subject) {
        long now = System.currentTimeMillis();
        List<Card> out = new ArrayList<>();
        for (Card k : forSubject(c, subject)) if (k.due <= now) out.add(k);
        Collections.sort(out, new Comparator<Card>() {
            @Override
            public int compare(Card x, Card y) {
                return x.box != y.box ? x.box - y.box : Long.compare(x.due, y.due);
            }
        });
        return out;
    }

    static int dueCount(Context c) {
        return due(c, -1).size();
    }

    static void answer(Context c, int id, boolean known) {
        List<Card> list = all(c);
        for (Card k : list) {
            if (k.id != id) continue;
            k.box = known ? Math.min(MAX_BOX, k.box + 1) : 1;
            k.due = Fmt.startOfDay(System.currentTimeMillis()) + (known ? DAYS[k.box] : 1) * DAY;
            break;
        }
        write(c, list);
        int key = Fmt.dayKey(System.currentTimeMillis());
        if (Store.i(c, "cards_day", 0) != key) {
            Store.putI(c, "cards_day", key);
            Store.putI(c, "cards_today", 0);
        }
        Store.putI(c, "cards_today", Store.i(c, "cards_today", 0) + 1);
        Store.putI(c, "cards_total", Store.i(c, "cards_total", 0) + 1);
    }

    static int reviewedTotal(Context c) {
        return Store.i(c, "cards_total", 0);
    }

    static int mastered(Context c) {
        int n = 0;
        for (Card k : all(c)) if (k.box >= MAX_BOX) n++;
        return n;
    }
}
