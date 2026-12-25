package com.kano.tv.quake;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.ConcurrentHashMap;

public final class WeatherAlarmSource {
    private static final String TAG = "KanoWeather";
    private static final String URI = "wss://api.2v8.cn/ws/weatheralarm";
    private static final long MAX_AGE_MS = 45L * 60 * 1000;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ConcurrentHashMap<String, Long> seen = new ConcurrentHashMap<>();
    private WsClient ws;
    private volatile boolean running;

    private long lastPopupMs = 0;

    public WeatherAlarmSource(Context context) {
        this.context = context.getApplicationContext();
    }

    public void start() {
        if (running) return;
        running = true;
        ws = new WsClient(URI, new ListenerImpl());
        ws.start();
        Log.i(TAG, "气象预警源已启动：" + URI);
    }

    public void stop() {
        running = false;
        if (ws != null) ws.stop();
        ws = null;
        seen.clear();
    }

    private final class ListenerImpl implements WsClient.Listener {
        @Override
        public void onConnected() {
            Log.i(TAG, "已连接：" + URI);
        }

        @Override
        public void onText(String text) {
            handle(text);
        }

        @Override
        public void onClosed(String reason) {
            Log.i(TAG, "连接关闭：" + reason);
        }
    }

    private void handle(String text) {
        String t = text.trim();
        if (t.isEmpty()) return;
        try {
            if (t.startsWith("[")) {
                JSONArray arr = new JSONArray(t);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) handleObject(o);
                }
            } else if (t.startsWith("{")) {
                handleObject(new JSONObject(t));
            }
        } catch (Exception e) {
            Log.w(TAG, "报文解析失败：" + e.getMessage());
        }
    }

    private void handleObject(JSONObject obj) {
        String type = obj.optString("type");
        if ("heartbeat".equals(type)) {
            if (ws != null && ws.isRunning()) ws.sendText("{\"type\":\"ping\"}");
            return;
        }
        if ("pong".equals(type)) return;

        WeatherAlarm a = WeatherAlarm.fromJson(obj);
        if (a == null) return;

        Long prev = seen.get(a.id);
        if (prev != null && prev == a.effectiveMs) return;
        seen.put(a.id, a.effectiveMs);
        if (seen.size() > 3000) seen.clear();

        WeatherHistory.record(context, a.title, a.area, a.sender, a.typeName,
                a.level, a.effectiveText, a.description);

        if (SeenStore.already(context, "w|" + a.id, a.levelRank())) {
            return;
        }

        long now = System.currentTimeMillis();
        long eff = a.effectiveMs == 0 ? now : a.effectiveMs;
        if (now - eff > MAX_AGE_MS || eff > now + 10 * 60 * 1000) {
            Log.i(TAG, "历史气象预警，仅记录：" + a.title);
            return;
        }

        int minRank = WeatherAlarm.levelRankOf(Prefs.weatherMinLevel(context));
        if (a.levelRank() < minRank) return;

        String watch = Prefs.weatherWatch(context);
        if (!a.matchesArea(watch)) {
            return;
        }

        if (now - lastPopupMs < 10 * 1000) {
            Log.i(TAG, "气象预警弹窗冷却中，仅记录：" + a.title);
            return;
        }
        lastPopupMs = now;

        SeenStore.mark(context, "w|" + a.id, a.levelRank());
        SeenStore.mark(context,
                SeenStore.windowKey("wx", a.sender, a.typeName), a.levelRank());

        Log.i(TAG, "触发气象预警弹窗：" + a.level + "色 " + a.typeName + " · " + a.area + "（" + a.title + "）");
        main.post(new Runnable() {
            @Override
            public void run() {
                WeatherAlertActivity.launch(context, a);
            }
        });
    }
}
