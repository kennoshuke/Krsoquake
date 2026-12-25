package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

import java.util.concurrent.ConcurrentHashMap;

public final class CeaConnection {
    private static final String TAG = "KanoCea";
    private static final String URI = "wss://api.beecld.com/ws/cea_all";

    private final Context context;
    private final ReadySignal ready;
    private WsClient ws;
    private final ConcurrentHashMap<String, Long> seen = new ConcurrentHashMap<>();
    private volatile boolean running;

    public CeaConnection(Context context, ReadySignal ready) {
        this.context = context.getApplicationContext();
        this.ready = ready;
    }

    public void start() {
        if (running) return;
        running = true;
        ws = new WsClient(URI, new ListenerImpl());
        ws.start();
    }

    public boolean isRunning() {
        return running && ws != null && ws.isRunning();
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
            Log.i(TAG, "cea_all 已连接：" + URI);
            ready.markConnected("cea");
            ready.markConnected("cea-pr");
        }

        @Override
        public void onText(String text) {
            handle(text);
        }

        @Override
        public void onClosed(String reason) {
            Log.i(TAG, "cea_all 连接关闭：" + reason);
        }
    }

    private void handle(String text) {
        String t = text.trim();
        if (t.isEmpty() || (!t.startsWith("{") && !t.startsWith("["))) return;

        try {
            if (t.startsWith("[")) {
                org.json.JSONArray arr = new org.json.JSONArray(t);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj != null) handleObject(obj);
                }
            } else {
                handleObject(new JSONObject(t));
            }
        } catch (Exception e) {
            Log.w(TAG, "报文解析失败：" + e.getMessage());
        }
    }

    private void handleObject(JSONObject obj) {

        String type = obj.optString("type");
        if ("heartbeat".equals(type)) {
            String s = obj.toString();
            if (ws != null && ws.isRunning()) ws.sendText("{\"type\":\"ping\"}");
            Log.i(TAG, "收到 heartbeat，已回 ping");
            return;
        }
        if ("pong".equals(type)) {
            Log.i(TAG, "收到 pong，链路正常");
            return;
        }

        parse(obj);
    }

    private void parse(JSONObject frame) {
        QuakeEvent evt = QuakeEvent.fromJson(frame, "cea");
        if (evt == null) return;

        String key = !evt.md5.isEmpty()
                ? evt.source + "|" + evt.md5
                : evt.source + "|" + evt.id + "|" + evt.updates;
        boolean first = seen.put(key, System.currentTimeMillis()) == null;
        if (!first) return;
        if (seen.size() > 5000) seen.clear();

        ready.onEvent(context, evt);
    }
}
