package com.kano.tv.quake;

import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.util.Log;

public final class RevivalListener extends NotificationListenerService {
    private static final String TAG = "KanoRevival";

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "通知监听服务创建");
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        Log.i(TAG, "通知监听已连接：拉起预警服务");
        try {
            A11yAutoEnable.enableIfPossible(this);
            QuakeEngine.start(this);
        } catch (Exception e) {
            Log.w(TAG, "拉起失败：" + e.getMessage());
        }
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        Log.i(TAG, "通知监听断开");
    }

    public static boolean isEnabled(Context c) {
        try {
            ComponentName cn = new ComponentName(c, RevivalListener.class);
            String flat = Settings.Secure.getString(c.getContentResolver(),
                    "enabled_notification_listeners");
            return flat != null && flat.contains(cn.flattenToString());
        } catch (Exception e) {
            return false;
        }
    }
}
