package com.kano.tv.quake;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;

public final class AlertActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable closeRunnable;
    private static volatile boolean visible;

    public static boolean isVisible() {
        return visible;
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        visible = false;
    }
    private AlertViewFactory.Built built;
    private android.os.PowerManager.WakeLock wakeLock;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            try { setShowWhenLocked(true); setTurnScreenOn(true); } catch (Exception ignored) {}
        }

        acquireWakeLock();
        NightAutoSleep.onAlertStarted();
        showFromIntent(getIntent(), true);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        NightAutoSleep.onAlertStarted();

        showFromIntent(intent, false);
    }

    private void showFromIntent(Intent i, boolean firstShow) {
        long now = System.currentTimeMillis();
        QuakeEvent evt = new QuakeEvent(
                i.getStringExtra("id") == null ? "" : i.getStringExtra("id"),
                i.getIntExtra("updates", 1),
                i.getLongExtra("shock", now),
                i.getLongExtra("shock", now),
                i.getDoubleExtra("lat", 0), i.getDoubleExtra("lon", 0),
                i.getDoubleExtra("depth", 0), i.getDoubleExtra("mag", 0),
                i.getStringExtra("place") == null ? "" : i.getStringExtra("place"),
                null,
                i.getStringExtra("province") == null ? "" : i.getStringExtra("province"),
                i.getStringExtra("source") == null ? "cea" : i.getStringExtra("source"),
                "", "{}");
        double dist = i.getDoubleExtra("dist", 0);
        double local = i.getDoubleExtra("local", 0);
        int countdown = i.getIntExtra("countdown", 0);
        android.util.Log.i("KanoAlertAct", "展示预警：id=" + evt.id + " 倒计时=" + countdown
                + "s 烈度=" + local + " 距离=" + dist);

        built = AlertViewFactory.build(this, evt, dist, local, countdown);
        built.closeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        if (built.replayButton != null) {
            built.replayButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    recreate();
                }
            });
        }

        setContentView(built.root);
        AlertViewFactory.startCountdown(built, countdown);

        boolean sim = i.getBooleanExtra("sim", false);
        boolean simSilent = sim && Prefs.simSilentNow(this);
        if (simSilent) {
            android.util.Log.i("KanoAlertAct", "模拟/回放预警：静音时段内，不播放声音");
        } else if (firstShow) {

            AlertSound.play(this, local, countdown, false);
        } else {
            AlertSound.update(this, local, countdown);
        }

        if (closeRunnable != null) handler.removeCallbacks(closeRunnable);

        long closeMs = (Math.max(countdown, 0) + 60L) * 1000L;
        if (closeMs < 70000L) closeMs = 70000L;
        if (closeMs > 240000L) closeMs = 240000L;
        closeRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isFinishing()) finish();
            }
        };
        handler.postDelayed(closeRunnable, closeMs);
    }

    @Override
    protected void onDestroy() {
        if (closeRunnable != null) handler.removeCallbacks(closeRunnable);
        AlertSound.stop();
        releaseWakeLock();
        if (isFinishing() && getIntent() != null) {
            AlertReturn.restore(this, getIntent().getStringExtra("returnPkg"));
            NightAutoSleep.onAlertEnded(this);
        }
        super.onDestroy();
    }

    private void acquireWakeLock() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            wakeLock = pm.newWakeLock(android.os.PowerManager.FULL_WAKE_LOCK
                    | android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP
                    | android.os.PowerManager.ON_AFTER_RELEASE, "kano:quake-alert");
            wakeLock.acquire(180000); 
        } catch (Exception ignored) {}
    }

    private void releaseWakeLock() {
        if (wakeLock != null) {
            try { if (wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) {}
            wakeLock = null;
        }
    }

    public static void launch(Context c, QuakeEvent evt, double dist, double local, int countdown) {
        try {
            Intent it = new Intent(c, AlertActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            it.putExtra("id", evt.id);
            it.putExtra("updates", evt.updates);
            it.putExtra("shock", evt.shockTimeMs);
            it.putExtra("returnPkg", AlertReturn.capture(c)); 
            it.putExtra("lat", evt.latitude);
            it.putExtra("lon", evt.longitude);
            it.putExtra("depth", evt.depthKm);
            it.putExtra("mag", evt.magnitude);
            it.putExtra("place", evt.placeName);
            it.putExtra("province", evt.province);
            it.putExtra("source", evt.source);
            it.putExtra("dist", dist);
            it.putExtra("local", local);
            it.putExtra("countdown", countdown);
            it.putExtra("sim", "sim".equals(evt.md5) || "test".equals(evt.md5)
                    || "sim".equals(evt.source));
            c.startActivity(it);
        } catch (Exception e) {
            android.util.Log.w("KanoAlertAct", "启动预警页失败：" + e.getMessage());
        }
    }
}
