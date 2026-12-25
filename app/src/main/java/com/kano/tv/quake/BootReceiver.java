package com.kano.tv.quake;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.UserManager;
import android.util.Log;

public final class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "KanoBoot";
    private static final String ACTION_LOCKED_BOOT = "android.intent.action.LOCKED_BOOT_COMPLETED";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (action == null) return;
        boolean isBoot = Intent.ACTION_BOOT_COMPLETED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action)
                || ACTION_LOCKED_BOOT.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
        if (!isBoot) return;

        if (ACTION_LOCKED_BOOT.equals(action) && !isUserUnlocked(context)) {

            return;
        }

        Log.i(TAG, "自启动触发：" + action + "，拉起预警服务");
        A11yAutoEnable.enableIfPossible(context);
        QuakeEngine.start(context);

        final Context app = context.getApplicationContext();
        Thread retry = new Thread(new Runnable() {
            @Override
            public void run() {
                try { Thread.sleep(5000); } catch (InterruptedException ignored) {}
                try {
                    A11yAutoEnable.enableIfPossible(app);
                    QuakeEngine.start(app);
                    Log.i(TAG, "开机自启补启动完成");
                } catch (Exception e) {
                    Log.w(TAG, "开机自启补启动失败：" + e.getMessage());
                }
            }
        }, "KanoBoot-retry");
        retry.setDaemon(true);
        retry.start();

        if (!ACTION_LOCKED_BOOT.equals(action)) {
            try {
                Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    context.startActivity(launch);
                }
            } catch (Exception e) {
                Log.w(TAG, "开机启动主界面失败：" + e.getMessage());
            }
        }
    }

    private static boolean isUserUnlocked(Context c) {
        try {
            UserManager um = (UserManager) c.getSystemService(Context.USER_SERVICE);
            return um == null || um.isUserUnlocked();
        } catch (Exception e) {
            return true;
        }
    }
}
