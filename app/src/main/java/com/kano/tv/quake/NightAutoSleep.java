package com.kano.tv.quake;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

public final class NightAutoSleep {
    private static final String TAG = "KanoAutoSleep";
    private static final long IDLE_MS = 10L * 60L * 1000L;

    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Runnable sleepRun;
    private static Context app;

    private NightAutoSleep() {}

    public static synchronized void onAlertStarted() {
        if (sleepRun == null) return;
        Log.i(TAG, "新预警开始，取消自动熄屏计时");
        cancelInternal();
    }

    public static synchronized void onAlertEnded(Context c) {
        if (c == null) return;
        try {
            if (!Prefs.isNightNow(c)) {
                cancelInternal();
                return;
            }
            app = c.getApplicationContext();
            cancelInternal();
            Log.i(TAG, "夜间预警结束，10 分钟无操作将自动熄屏");
            sleepRun = new Runnable() {
                @Override public void run() {
                    sleepRun = null;
                    try {
                        Context ctx = app;
                        if (ctx == null) return;
                        if (!TvRemote.isScreenOn(ctx)) {
                            Log.i(TAG, "屏幕已熄，跳过自动熄屏");
                            return;
                        }
                        Log.i(TAG, "夜间预警结束 10 分钟无人操作，发送电源键熄屏");
                        TvRemote.sendKey(ctx, "power");
                    } catch (Exception e) {
                        Log.w(TAG, "自动熄屏失败：" + e.getMessage());
                    }
                }
            };
            handler.postDelayed(sleepRun, IDLE_MS);
        } catch (Exception ignored) {}
    }

    public static synchronized void onUserInteraction() {
        if (sleepRun == null) return;
        Log.i(TAG, "检测到用户操作，取消自动熄屏计时");
        cancelInternal();
    }

    private static void cancelInternal() {
        if (sleepRun != null) {
            handler.removeCallbacks(sleepRun);
            sleepRun = null;
        }
    }
}
