package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;

public final class MangXuSource {
    private static final String TAG = "KanoMang";
    private static final String URI_CEA = "wss://api.mangxuproject.top/ws/agency/cea";
    private static final String URI_CEA_PR = "wss://api.mangxuproject.top/ws/agency/cea_pr";

    private final Context context;
    private final ReadySignal ready;
    private final ConcurrentHashMap<String, Long> seen = new ConcurrentHashMap<>();
    private volatile boolean running;
    private WsClient wsA;
    private WsClient wsPr;

    public MangXuSource(Context context, ReadySignal ready) {
        this.context = context.getApplicationContext();
        this.ready = ready;
    }

    public void start() {
        if (running) return;
        running = true;
        wsA = new WsClient(URI_CEA, new ListenerImpl("cea"));
        wsPr = new WsClient(URI_CEA_PR, new ListenerImpl("cea-pr"));
        wsA.start();
        wsPr.start();
        Log.i(TAG, "mangxu 补充源已启动：cea / cea_pr");
    }

    public void stop() {
        running = false;
        if (wsA != null) { wsA.stop(); wsA = null; }
        if (wsPr != null) { wsPr.stop(); wsPr = null; }
        seen.clear();
    }

    private final class ListenerImpl implements WsClient.Listener {
        private final String channelSource;

        ListenerImpl(String source) {
            this.channelSource = source;
        }

        @Override
        public void onConnected() {
            Log.i(TAG, "已连接：" + (channelSource.equals("cea") ? URI_CEA : URI_CEA_PR));
            ready.markConnected(channelSource);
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
                    JSONObject item = arr.optJSONObject(i);
                    if (item != null) parse(item);
                }
            } else if (t.startsWith("{")) {
                JSONObject obj = new JSONObject(t);
                String type = obj.optString("type");
                if ("heartbeat".equals(type) || "pong".equals(type)) {

                    return;
                }
                parse(obj);
            }
        } catch (Exception e) {
            Log.w(TAG, "报文解析失败：" + e.getMessage());
        }
    }

    private void parse(JSONObject item) {
        String outerId = item.optString("id", "");
        if (outerId.isEmpty()) return;

        Long prev = seen.put(outerId, System.currentTimeMillis());
        if (prev != null) return;
        if (seen.size() > 5000) seen.clear();

        JSONObject cd = item.optJSONObject("cea_data");
        int updates = cd != null ? cd.optInt("updates", 1) : 1;

        long shockMs = 0;
        if (cd != null) {
            shockMs = cd.optLong("event_time", 0);
        }
        if (shockMs == 0) {
            shockMs = parseUtc(item.optString("time_utc"));
        }
        if (shockMs == 0) return;

        double mag = item.optDouble("magnitude", 0);
        double lat = item.optDouble("latitude", 0);
        double lon = item.optDouble("longitude", 0);
        double depth = item.optDouble("depth_km", 0);

        String place = (cd != null && !cd.optString("placeName").isEmpty())
                ? cd.optString("placeName")
                : item.optString("location", "");
        String province = cd != null ? cd.optString("province", "") : "";
        String eventId = cd != null && !cd.optString("eventId").isEmpty()
                ? cd.optString("eventId")
                : outerId;

        String source = outerId.toLowerCase().startsWith("cea_pr") ? "cea-pr" : "cea";

        QuakeEvent evt = new QuakeEvent(
                eventId,
                updates,
                shockMs,
                shockMs,
                lat, lon, depth, mag,
                place,
                null, 
                province,
                source,
                outerId + "|" + updates,
                item.toString());

        ready.onEvent(context, evt);
    }

    private static long parseUtc(String s) {
        if (s == null || s.isEmpty()) return 0;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(s).getTime();
        } catch (Exception e) {
            return 0;
        }
    }
}
