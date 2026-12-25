package com.kano.tv.quake;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;

public final class SeenStore {
    private static final String FILE = "kano_warn_seen";

    private SeenStore() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static synchronized boolean already(Context c, String key, int level) {
        SharedPreferences p = sp(c);
        int has = p.getInt(key, -1);
        return has >= level;
    }

    public static synchronized void mark(Context c, String key, int level) {
        SharedPreferences.Editor e = sp(c).edit();
        int has = sp(c).getInt(key, -1);
        if (level > has) e.putInt(key, level);

        int count = sp(c).getAll().size();
        if (count > 5000) e.clear();
        e.apply();
    }

    public static String windowKey(String prefix, String sender, String type) {
        java.text.SimpleDateFormat f =
                new java.text.SimpleDateFormat("yyyyMMddHH", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
        return prefix + "|" + (sender == null ? "" : sender)
                + "|" + (type == null ? "" : type)
                + "|" + f.format(new java.util.Date());
    }
}
