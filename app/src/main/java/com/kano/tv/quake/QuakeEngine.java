package com.kano.tv.quake;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

public class QuakeEngine extends Service {

    private static volatile QuakeEngine sInstance;

    private CeaConnection ceaAll;
    private ReadySignal ready;
    private HttpSettingsServer http;
    private IclHttpSource icl;
    private MangXuSource mangxu;
    private CwaEewSource cwa;
    private NatDisasterSource disaster;
    private WeatherAlarmSource weather;
    private NmcSource nmc;
    private OdysphereSource ody;
    private WolfxSource wolfx;
    private android.os.PowerManager.WakeLock keepCpuWake;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        acquireCpuWakeLock();
        A11yAutoEnable.enableIfPossible(this);
        startForegroundCompat();
        startConnections();
        startHttp();
        scheduleWatchdogAlarm();
    }

    private void startWatchdog() {
        android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {

                    startForegroundCompat();

                    A11yAutoEnable.enableIfPossible(QuakeEngine.this);

                    if (ceaAll == null) startConnections();
                } catch (Exception ignored) {}
                handler.postDelayed(this, 30000);
            }
        }, 30000);
    }

    private void acquireCpuWakeLock() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm == null) return;
            keepCpuWake = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "kano:quake-engine");
            keepCpuWake.setReferenceCounted(false);
            keepCpuWake.acquire();
        } catch (Exception ignored) {}
    }

    private void releaseCpuWakeLock() {
        if (keepCpuWake != null) {
            try { if (keepCpuWake.isHeld()) keepCpuWake.release(); } catch (Exception ignored) {}
            keepCpuWake = null;
        }
    }

    private void startHttp() {
        if (!Prefs.httpServerEnabled(this)) return;
        http = new HttpSettingsServer(this);
        http.start();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundCompat();

        if (ceaAll == null) startConnections();
        return START_STICKY;
    }

    private synchronized void startConnections() {

        if (ceaAll != null) return;
        if (ready == null) ready = new ReadySignal();
        ceaAll = new CeaConnection(this, ready);
        icl = new IclHttpSource(this, ready);
        mangxu = new MangXuSource(this, ready);
        cwa = new CwaEewSource(this, ready);
        disaster = new NatDisasterSource(this);
        weather = new WeatherAlarmSource(this);
        nmc = new NmcSource(this);
        wolfx = new WolfxSource(this, ready);

        if (ENABLE_ODYSPHERE) ody = new OdysphereSource(this, ready);
        ceaAll.start();
        icl.start();
        mangxu.start();
        cwa.start();
        disaster.start();
        weather.start();
        nmc.start();
        wolfx.start();
        if (ENABLE_ODYSPHERE && ody != null) ody.start();
        AlertSound.preparePack(this);
        Log.i(TAG, "预警服务启动：cea_all / ICL / mangxu / weather / nmc / wolfx"
                + (ENABLE_ODYSPHERE ? " / odysphere" : ""));
    }

    private static final boolean ENABLE_ODYSPHERE = false;

    @Override
    public void onDestroy() {
        sInstance = null;
        if (ceaAll != null) ceaAll.stop();
        if (icl != null) icl.stop();
        if (mangxu != null) mangxu.stop();
        if (cwa != null) cwa.stop();
        if (disaster != null) disaster.stop();
        if (weather != null) weather.stop();
        if (nmc != null) nmc.stop();
        if (wolfx != null) wolfx.stop();
        if (ody != null) ody.stop();
        if (http != null) http.stop();
        http = null;
        releaseCpuWakeLock();
        super.onDestroy();
        Log.i(TAG, "预警服务已停止");
    }

    private void startForegroundCompat() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, "地震预警服务", NotificationManager.IMPORTANCE_LOW);
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(this, MainActivity.class);
            PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(this, CHANNEL_ID)
                    : new Notification.Builder(this);
            Notification n = b.setContentTitle("地震预警服务运行中")
                    .setContentText("正实时接收地震预警与气象预警")
                    .setSmallIcon(android.R.drawable.ic_menu_info_details)
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .setCategory(Notification.CATEGORY_SERVICE)
                    .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                    .build();

            nm.notify(NOTIF_ID, n);
            startForeground(NOTIF_ID, n);
            Log.i(TAG, "前台服务已标记（notification " + NOTIF_ID + "）");
        } catch (Exception e) {
            Log.w(TAG, "startForeground 失败：" + e.getMessage());
        }
    }

    public static void start(Context ctx) {
        try {
            ctx.startForegroundService(new Intent(ctx, QuakeEngine.class));
        } catch (Exception e) {
            Log.w(TAG, "启动服务失败：" + e.getMessage());
        }
    }

    public static void stop(Context ctx) {
        try {
            ctx.stopService(new Intent(ctx, QuakeEngine.class));
        } catch (Exception ignored) {}
    }

    public static void restartOdysphere(Context ctx) {
        if (!ENABLE_ODYSPHERE) return;
        try {
            QuakeEngine inst = sInstance;
            if (inst == null || inst.ody == null) return;
            inst.ody.stop();
            inst.ody = new OdysphereSource(inst, inst.ready);
            inst.ody.start();
        } catch (Exception e) {
            Log.w(TAG, "重连 odysphere 失败：" + e.getMessage());
        }
    }

    public static final class WatchdogReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            try {
                Log.i("KanoWatchdog", "闹钟触发，自愈拉起服务");
                A11yAutoEnable.enableIfPossible(context);
                QuakeEngine.start(context);
                scheduleNext(context);
            } catch (Exception e) {
                Log.w("KanoWatchdog", "自愈失败：" + e.getMessage());
            }
        }
    }

    private static void scheduleNext(Context ctx) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            Intent it = new Intent(ctx, WatchdogReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 0, it,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            long next = System.currentTimeMillis() + 3 * 60 * 1000;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, next, pi);
            }
        } catch (Exception e) {
            Log.w("KanoWatchdog", "调度自愈闹钟失败：" + e.getMessage());
        }
    }

    private void scheduleWatchdogAlarm() {
        scheduleNext(this);
        Log.i(TAG, "自愈闹钟已调度（每 3 分钟）");
    }

    private static final String TAG = "KanoQuakeEngine";
    private static final String CHANNEL_ID = "quake_service";
    private static final int NOTIF_ID = 1001;
}
