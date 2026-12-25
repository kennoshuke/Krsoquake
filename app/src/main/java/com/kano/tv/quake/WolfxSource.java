package com.kano.tv.quake;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.util.concurrent.ConcurrentHashMap;

public final class WolfxSource {
    private static final String TAG = "KanoWolfx";
    private static final String URI = "wss://ws-api.wolfx.jp/all_eew";

    private static final String[] QUERIES = {
            "query_sceew", "query_fjeew", "query_cqeew",
            "query_cenceew", "query_cenceqlist"
    };
    private static final long QUERY_GAP_MS = 300;

    private final Context context;
    private final ReadySignal ready;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ConcurrentHashMap<String, Long> seen = new ConcurrentHashMap<>();
    private WsClient ws;
    private volatile boolean running;

    public WolfxSource(Context context, ReadySignal ready) {
        this.context = context.getApplicationContext();
        this.ready = ready;
    }

    public void start() {
        if (running) return;
        running = true;
        ws = new WsClient(URI, new ListenerImpl());
        ws.start();
        Log.i(TAG, "WolfX all_eew 源已启动：" + URI);
    }

    public void stop() {
        running = false;
        if (ws != null) ws.stop();
        ws = null;
        seen.clear();
    }

    public boolean isRunning() {
        return running && ws != null && ws.isRunning();
    }

    private final class ListenerImpl implements WsClient.Listener {
        @Override
        public void onConnected() {
            Log.i(TAG, "WolfX all_eew 已连接，排队发送查询指令");

            for (int i = 0; i < QUERIES.length; i++) {
                final String cmd = QUERIES[i];
                main.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (ws != null && ws.isRunning()) {
                            Log.i(TAG, "WolfX 发送查询指令：" + cmd);
                            ws.sendText(cmd);
                        }
                    }
                }, i * QUERY_GAP_MS);
            }
        }

        @Override
        public void onText(String text) {
            handle(text);
        }

        @Override
        public void onClosed(String reason) {
            Log.i(TAG, "WolfX all_eew 连接关闭：" + reason);
        }
    }

    private void handle(String text) {
        String t = text.trim();
        if (t.isEmpty()) return;

        if ("pong".equalsIgnoreCase(t)) return;
        try {
            JSONObject o = t.startsWith("{") ? new JSONObject(t) : null;
            if (o == null) return;
            String type = o.optString("type", "").trim();
            if ("heartbeat".equals(type)) {

                if (ws != null && ws.isRunning()) ws.sendText("ping");
                return;
            }
            if ("pong".equals(type)) return;

            if (type.startsWith("jma")) return; 
            switch (type) {
                case "sc_eew":
                case "fj_eew":
                case "cq_eew":
                case "cenc_eew":
                    handleEew(o, type);
                    break;
                case "cenc_eqlist":
                    handleEqlist(o);
                    break;
                default:
                    break;
            }
        } catch (Exception e) {
            Log.w(TAG, "报文解析失败：" + e.getMessage());
        }
    }

    private void handleEew(JSONObject o, String type) {
        String eventId = o.optString("EventID", "").trim();
        String id = o.optString("ID", "").trim();
        if (eventId.isEmpty()) eventId = id;
        if (eventId.isEmpty()) return;

        int reportNum = o.optInt("ReportNum", 1);
        long shock = TimeUtil.parseBeijing(o.optString("OriginTime"));
        if (shock == 0) return;
        long reportTime = TimeUtil.parseBeijing(o.optString("ReportTime"));
        double lat = o.optDouble("Latitude", 0);
        double lon = o.optDouble("Longitude", 0);
        double mag = o.optDouble("Magnitude", 0);
        double depth = o.isNull("Depth") ? 0 : o.optDouble("Depth", 0);
        Double epi = o.isNull("MaxIntensity") ? null : Double.valueOf(o.optDouble("MaxIntensity", 0));
        String place = o.optString("HypoCenter", "");

        String key = type + "|" + eventId + "|" + reportNum;
        if (seen.putIfAbsent(key, System.currentTimeMillis()) != null) return;
        if (seen.size() > 5000) seen.clear();

        QuakeEvent evt = new QuakeEvent(eventId, reportNum, shock, reportTime,
                lat, lon, depth, mag, place, epi, "", type, "", o.toString());
        Log.i(TAG, "WolfX 预警：" + type + " " + place + " M" + mag
                + " 第" + reportNum + "报 最大烈度" + epi);
        ready.onEvent(context, evt);
    }

    private void handleEqlist(JSONObject o) {
        for (int i = 1; i <= 50; i++) {
            JSONObject e = o.optJSONObject("No" + i);
            if (e == null) continue;
            String eventId = e.optString("EventID", "").trim();
            if (eventId.isEmpty()) continue;
            String md5 = e.optString("md5", "");
            long shock = TimeUtil.parseBeijing(e.optString("time"));
            if (shock == 0) continue;
            double lat = parseDouble(e.optString("latitude"));
            double lon = parseDouble(e.optString("longitude"));
            double mag = parseDouble(e.optString("magnitude"));
            double depth = parseDouble(e.optString("depth"));
            String place = e.optString("placeName", "").trim();
            if (place.isEmpty()) place = e.optString("location", "").trim();
            String t = e.optString("type", "");
            String typeCn = "reviewed".equalsIgnoreCase(t) ? "正式测定"
                    : ("automatic".equalsIgnoreCase(t) ? "自动测定" : t);
            QuakeIntelHistory.record(context, md5, eventId, shock, lat, lon, place,
                    mag, depth, "", typeCn, 1);
        }
    }

    private static double parseDouble(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }
}
