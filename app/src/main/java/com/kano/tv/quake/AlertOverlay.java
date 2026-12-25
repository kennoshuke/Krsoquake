package com.kano.tv.quake;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

public final class AlertOverlay {
    private static final String TAG = "KanoOverlay";
    private static View showing;
    private static String showingId;
    private static AlertViewFactory.Built showingBuilt;

    private AlertOverlay() {}

    public static boolean tryShow(Context context, final QuakeEvent evt, final double dist,
                                  final double local, final int countdown) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !Settings.canDrawOverlays(context)) {
            return false;
        }

        if (showing != null && showingId != null && evt != null && evt.id.equals(showingId)) {
            if (showingBuilt != null) {
                showingBuilt.countdownText.setText(String.valueOf(Math.max(0, countdown)));
            }
            AlertSound.update(context, local, countdown);
            return true;
        }
        dismiss();
        final AlertViewFactory.Built built = AlertViewFactory.build(context, evt, dist, local, countdown);
        built.closeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();

            int panelW = (int) (dm.widthPixels * 0.84);
            int panelH = (int) (dm.heightPixels * 0.78);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    panelW,
                    panelH,
                    type,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                            | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.CENTER;
            wm.addView(built.root, lp);
            showing = built.root;
            showingId = evt == null ? null : evt.id;
            showingBuilt = built;
            AlertViewFactory.startCountdown(built, countdown);
            AlertSound.play(context, local, countdown);

            long closeMs = Math.max(12000L, (Math.max(countdown, 0) + 8L) * 1000L);
            if (closeMs > 180000L) closeMs = 180000L;
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    dismiss();
                }
            }, closeMs);
            wakeScreen(context);
            return true;
        } catch (Exception e) {
            android.util.Log.w(TAG, "悬浮窗失败：" + e.getMessage());
            dismiss();
            return false;
        }
    }

    private static void wakeScreen(Context context) {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) context.getSystemService(Context.POWER_SERVICE);
            android.os.PowerManager.WakeLock wl = pm.newWakeLock(
                    android.os.PowerManager.FULL_WAKE_LOCK | android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "kano:quake");
            wl.acquire(3000);
            if (wl.isHeld()) wl.release();
        } catch (Exception ignored) {}
    }

    public static void dismiss() {
        AlertSound.stop();
        View v = showing;
        showing = null;
        showingId = null;
        showingBuilt = null;
        if (v == null) return;
        try {
            WindowManager wm = (WindowManager) v.getContext().getSystemService(Context.WINDOW_SERVICE);
            wm.removeView(v);
        } catch (Exception ignored) {}
    }
}
