package com.kano.tv.quake;

import java.text.SimpleDateFormat;
import java.util.TimeZone;

public final class TimeUtil {
    private static final TimeZone BEIJING = TimeZone.getTimeZone("GMT+08:00");

    private TimeUtil() {}

    public static long parseBeijing(String text) {
        if (text == null || text.trim().isEmpty()) return 0;
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US);
            fmt.setTimeZone(BEIJING);
            java.util.Date d = fmt.parse(text.trim());
            return d.getTime();
        } catch (Exception e) {
            return 0;
        }
    }
}
