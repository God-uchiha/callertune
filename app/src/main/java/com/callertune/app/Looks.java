package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Changes to the look, with undo and saved looks. */
public class Looks {
    private static final String[] KEYS = {"theme", "font", "size", "shape", "accent", "home", "everyone", "dim", "style",
            "mode", "cBg", "cSurface", "cInk", "cBorder", "radius", "depth", "stroke", "opacity",
            "fxGlow", "fxShine", "fxInner", "fxGrain", "fxAurora", "fxBlur", "press", "motion",
            "track", "icons", "density"};
    private static final String SAVED = "look:";

    private static SharedPreferences current(Context c) {
        return c.getSharedPreferences("design", Context.MODE_PRIVATE);
    }

    private static SharedPreferences book(Context c) {
        return c.getSharedPreferences("looks", Context.MODE_PRIVATE);
    }

    public static int get(Context c, String key) {
        return current(c).getInt(key, 0);
    }

    private static String snapshot(Context c) {
        SharedPreferences p = current(c);
        StringBuilder text = new StringBuilder();
        for (String key : KEYS) {
            text.append(p.contains(key) ? String.valueOf(p.getInt(key, 0)) : "-").append(',');
        }
        return text.toString();
    }

    private static void restore(Context c, String snapshot) {
        String[] parts = snapshot.split(",");
        SharedPreferences.Editor editor = current(c).edit();
        for (int i = 0; i < KEYS.length; i++) {
            if (i >= parts.length || parts[i].equals("-")) editor.remove(KEYS[i]);
            else editor.putInt(KEYS[i], Integer.parseInt(parts[i]));
        }
        editor.apply();
    }

    /** Keeps the last 10 looks for undo. */
    private static void remember(Context c) {
        String[] old = book(c).getString("undo", "").split(";");
        StringBuilder history = new StringBuilder(snapshot(c));
        for (int i = 0; i < old.length && i < 9; i++) {
            if (!old[i].isEmpty()) history.append(';').append(old[i]);
        }
        book(c).edit().putString("undo", history.toString()).apply();
    }

    public static void set(Context c, String key, int value) {
        remember(c);
        current(c).edit().putInt(key, value).apply();
    }

    /** True when the person has chosen this setting themselves. */
    public static boolean has(Context c, String key) {
        return current(c).contains(key);
    }

    /** Goes back to what the chosen style would do on its own. */
    public static void clear(Context c, String key) {
        remember(c);
        current(c).edit().remove(key).apply();
    }

    public static boolean rename(Context c, String from, String to) {
        String saved = book(c).getString(SAVED + from, null);
        if (saved == null || to.isEmpty()) return false;
        if (!from.equals(to) && book(c).contains(SAVED + to)) return false;
        book(c).edit().remove(SAVED + from).putString(SAVED + to, saved).apply();
        return true;
    }

    public static boolean undo(Context c) {
        String history = book(c).getString("undo", "");
        if (history.isEmpty()) return false;
        int cut = history.indexOf(';');
        restore(c, cut < 0 ? history : history.substring(0, cut));
        book(c).edit().putString("undo", cut < 0 ? "" : history.substring(cut + 1)).apply();
        return true;
    }

    public static void reset(Context c) {
        remember(c);
        current(c).edit().clear().apply();
    }

    public static List<String> names(Context c) {
        List<String> names = new ArrayList<>();
        for (String key : book(c).getAll().keySet()) {
            if (key.startsWith(SAVED)) names.add(key.substring(SAVED.length()));
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public static void save(Context c, String name) {
        book(c).edit().putString(SAVED + name, snapshot(c)).apply();
    }

    public static void use(Context c, String name) {
        String saved = book(c).getString(SAVED + name, null);
        if (saved == null) return;
        remember(c);
        restore(c, saved);
    }

    public static void delete(Context c, String name) {
        book(c).edit().remove(SAVED + name).apply();
    }

    /** Changes whenever the layout or wallpaper changes. */
    public static String stamp(Context c) {
        return snapshot(c) + Wallpaper.file(c).lastModified();
    }
}