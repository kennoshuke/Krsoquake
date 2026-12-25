package com.kano.tv.quake;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;
import android.util.Log;

import java.util.LinkedHashSet;
import java.util.Set;

public final class A11yAutoEnable {
    private static final String TAG = "KanoA11y";

    private A11yAutoEnable() {}

    public static void enableIfPossible(Context c) {
        try {
            ContentResolver cr = c.getContentResolver();
            String component = c.getPackageName() + "/" + QuakeAccessibilityService.class.getName();

            String existing = Settings.Secure.getString(cr,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            Set<String> set = new LinkedHashSet<String>();
            if (existing != null) {
                for (String s : existing.split(":")) {
                    if (s != null && !s.trim().isEmpty()) set.add(s.trim());
                }
            }
            boolean added = set.add(component);

            if (added) {
                StringBuilder sb = new StringBuilder();
                for (String s : set) {
                    if (sb.length() > 0) sb.append(':');
                    sb.append(s);
                }
                Settings.Secure.putString(cr,
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, sb.toString());
            }
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
            Log.i(TAG, added ? "已自动启用无障碍服务" : "无障碍服务已在启用列表中");
        } catch (Exception e) {
            Log.w(TAG, "自动启用无障碍失败（需 WRITE_SECURE_SETTINGS）：" + e.getMessage());
        }
    }
}
