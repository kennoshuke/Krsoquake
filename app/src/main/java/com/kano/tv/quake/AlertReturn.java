package com.kano.tv.quake;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

public final class AlertReturn {
    private static final String TAG = "KanoAlertReturn";

    private AlertReturn() {}

    public static String capture(Context c) {
        try {
            String pkg = QuakeAccessibilityService.topPackage();
            if (pkg == null) return "";
            if (pkg.equals(c.getPackageName())) return "";
            return pkg;
        } catch (Exception e) {
            return "";
        }
    }

    public static void restore(final Context c, String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        if (pkg.equals(c.getPackageName())) return;

        if (pkg.contains("launcher") || pkg.equals("com.android.systemui")
                || pkg.startsWith("com.mitv.tvhome") || pkg.startsWith("app.orchard.tv")) {
            return;
        }
        try {
            final Intent launch = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) {
                Log.w(TAG, "找不到启动入口：" + pkg);
                return;
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            Log.i(TAG, "预警结束，回到：" + pkg);
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override public void run() {
                    try { c.startActivity(launch); } catch (Exception ignored) {}
                }
            }, 350);
        } catch (Exception e) {
            Log.w(TAG, "回到原界面失败：" + e.getMessage());
        }
    }
}
