package com.kano.tv.quake;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;

public final class QuakeAccessibilityService extends AccessibilityService {

    private static volatile QuakeAccessibilityService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        Prefs.setA11yReported(this, true);

        QuakeEngine.start(this);
    }

    public static String topPackage() {
        QuakeAccessibilityService s = instance;
        if (s == null) return "";
        try {
            java.util.List<android.view.accessibility.AccessibilityWindowInfo> ws = s.getWindows();
            if (ws == null) return "";
            String fallback = "";
            for (android.view.accessibility.AccessibilityWindowInfo w : ws) {
                if (w == null || w.getType() != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) {
                    continue;
                }
                android.view.accessibility.AccessibilityNodeInfo root = w.getRoot();
                String pkg = root == null ? "" : String.valueOf(root.getPackageName());
                if (pkg.isEmpty() || pkg.equals(s.getPackageName())) continue;
                if (w.isFocused()) return pkg;
                if (fallback.isEmpty()) fallback = pkg;
            }
            return fallback;
        } catch (Exception e) {
            return "";
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {

        if (event == null) return;
        int t = event.getEventType();
        if (t == AccessibilityEvent.TYPE_VIEW_CLICKED
                || t == AccessibilityEvent.TYPE_VIEW_FOCUSED
                || t == AccessibilityEvent.TYPE_VIEW_SELECTED
                || t == AccessibilityEvent.TYPE_VIEW_SCROLLED
                || t == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED
                || t == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            NightAutoSleep.onUserInteraction();
        }
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        Prefs.setA11yReported(this, false);
        return super.onUnbind(intent);
    }

    public static boolean isEnabled(android.content.Context c) {
        try {
            AccessibilityManager am = (AccessibilityManager) c.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE);
            java.util.List<AccessibilityServiceInfo> enabled =
                    am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
            for (AccessibilityServiceInfo info : enabled) {
                if (info.getResolveInfo() != null
                        && info.getResolveInfo().serviceInfo != null
                        && c.getPackageName().equals(info.getResolveInfo().serviceInfo.packageName)) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static void openSettings(android.content.Context c) {
        try {
            Intent it = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(it);
        } catch (Exception e) {
            android.util.Log.w("KanoA11y", "打开无障碍设置失败：" + e.getMessage());
        }
    }
}
