package com.kano.tv.quake;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public final class TvRemote {
    private static final String TAG = "KanoTvRemote";
    private static final String KEY_URL =
            "http://%s:6095/controller?action=keyevent&keycode=%s";

    private TvRemote() {}

    public static boolean isScreenOn(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (Exception e) {
            return true;
        }
    }

    public static void sendKey(Context c, String key) {
        sendKey(c, key, null);
    }

    public static void sendKey(final Context c, final String key, final Runnable onDone) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection conn = null;
                try {
                    String ip = HttpSettingsServer.getLocalIp();
                    URL url = new URL(String.format(KEY_URL, ip, key));
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(1500);
                    conn.setReadTimeout(1500);
                    int code = conn.getResponseCode();
                    InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                    if (in != null) in.close();
                    Log.i(TAG, "按键 " + key + " -> HTTP " + code);
                } catch (Exception e) {
                    Log.w(TAG, "按键 " + key + " 失败：" + e.getMessage());
                } finally {
                    if (conn != null) conn.disconnect();
                    if (onDone != null) {
                        new Handler(Looper.getMainLooper()).post(onDone);
                    }
                }
            }
        }, "kano-tv-remote").start();
    }

    public interface AlertShown {
        boolean isShown();
    }

    public static void wakeThen(Context c, Runnable action) {
        wakeThen(c, action, null);
    }

    public static void wakeThen(final Context c, final Runnable action, final AlertShown checker) {
        final Handler h = new Handler(Looper.getMainLooper());
        if (isScreenOn(c)) {
            action.run();
            if (checker != null) h.postDelayed(verify(action, checker), 2500);
            return;
        }
        final Context app = c.getApplicationContext();
        Log.i(TAG, "屏幕已熄，发送电源键唤醒后再弹窗");
        sendKey(c, "power", new Runnable() {
            @Override public void run() {
                waitScreenOn(app, h, action, checker, 0);
            }
        });
    }

    private static void waitScreenOn(final Context app, final Handler h,
                                     final Runnable action, final AlertShown checker,
                                     final int attempt) {
        if (isScreenOn(app) || attempt >= 27) { 

            h.postDelayed(action, 2000);
            if (checker != null) {
                h.postDelayed(verify(action, checker), 2000 + 2500);
            }
            return;
        }
        h.postDelayed(new Runnable() {
            @Override public void run() {
                waitScreenOn(app, h, action, checker, attempt + 1);
            }
        }, 300);
    }

    private static Runnable verify(final Runnable action, final AlertShown checker) {
        return new Runnable() {
            @Override public void run() {
                if (checker == null || checker.isShown()) return;
                Log.i(TAG, "唤醒后未检测到预警页，重新拉起一次");
                action.run();
            }
        };
    }
}
