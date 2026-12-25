package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

import java.util.concurrent.ConcurrentHashMap;

public final class OdysphereSource {
    private static final String TAG = "KanoOdy";
    private static final String URI = "wss://api.odysphere.tech/all";

    private final Context context;
    private final ReadySignal ready;
    private WsClient ws;
    private final ConcurrentHashMap<String, Long> seen = new ConcurrentHashMap<>();
    private volatile boolean running;

    public OdysphereSource(Context context, ReadySignal ready) {
        this.context = context.getApplicationContext();
        this.ready = ready;
    }

    public void start() {
        if (running) return;
        running = true;
        consecutiveFail = 0;
        connectedOnce = false;
        lastConnectMs = 0;
        String token = Prefs.odysphereToken(context);
        if (token.isEmpty()) {
            Log.i(TAG, "odysphere 未配置 token，跳过连接（请先在远程配置页填写）");
            running = false;
            return;
        }
        ws = new WsClient(URI, new ListenerImpl());
        ws.start();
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
            Log.i(TAG, "odysphere 已连接：" + URI);

            String token = Prefs.odysphereToken(context);
            if (!token.isEmpty()) {
                Log.i(TAG, "odysphere 发送鉴权 token（" + token.length() + " 字符）");
                ws.sendText("{\"token\":\"" + token + "\"}");
            }
            lastConnectMs = System.currentTimeMillis();
            connectedOnce = true;
        }

        @Override
        public void onText(String text) {
            handle(text);
        }

        @Override
        public void onClosed(String reason) {
            String r = reason == null ? "" : reason;
            Log.i(TAG, "odysphere 连接关闭：" + r);
            boolean tokenSet = Prefs.odysphereToken(context) != null
                    && !Prefs.odysphereToken(context).isEmpty();
            if (!tokenSet) return;

            if (r.contains("403")) {
                Log.w(TAG, "odysphere 收到 403（IP 被封或 Token 被拒），停止重连，"
                        + "请核对 Token 或联系服务商解封。");
                if (ws != null) ws.stop();
                ws = null;
                running = false;
                return;
            }

            boolean shortLived = !connectedOnce
                    || (System.currentTimeMillis() - lastConnectMs < 5000);
            if (shortLived) {
                consecutiveFail++;
                Log.w(TAG, "odysphere 连接/鉴权失败 第 " + consecutiveFail + " 次：" + r);
            } else {
                consecutiveFail = 0;
            }
            connectedOnce = false;
            if (consecutiveFail >= 5) {
                Log.w(TAG, "odysphere 连续 " + consecutiveFail
                        + " 次失败，停止重连以防 IP 被 ban。请核对 Token 后重新保存。");
                if (ws != null) ws.stop();
                ws = null;
                running = false;
            }
        }
    }

    private volatile long lastConnectMs = 0;
    private volatile int consecutiveFail = 0;
    private volatile boolean connectedOnce = false;

    private void handle(String text) {
        String t = text.trim();
        if (t.isEmpty()) return;
        try {
            if (t.startsWith("{")) {
                handleObject(new JSONObject(t));
            } else if (t.startsWith("[")) {
                org.json.JSONArray arr = new org.json.JSONArray(t);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) handleObject(o);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "报文解析失败：" + e.getMessage());
        }
    }

    private void handleObject(JSONObject frame) {

        String type = frame.optString("type");
        if ("pong".equals(type) || "heartbeat".equals(type)) return;
        String pong = frame.optString("pong");
        if (!pong.isEmpty()) return;

        String source = frame.optString("Source", "").trim().toLowerCase();
        if (source.isEmpty()) source = frame.optString("source", "").trim().toLowerCase();
        String md5 = frame.optString("md5", "").trim();
        JSONObject data = frame.optJSONObject("Data");
        if (data == null) return;

        if (!md5.isEmpty()) {
            Long prev = seen.putIfAbsent("m|" + source + "|" + md5, System.currentTimeMillis());
            if (prev != null) return;
            if (seen.size() > 8000) seen.clear();
        }

        switch (source) {
            case "cenc":
                handleCenc(frame, data, md5);
                break;
            case "cea":
            case "fj":
                handleWarning(frame, data, md5, source);
                break;
            case "cwa":
                handleCwaWd(frame, data, md5);
                break;
            case "cmt":
            default:
                Log.i(TAG, "odysphere 忽略分类 Source=" + source);
                break;
        }
    }

    private void handleCenc(JSONObject frame, JSONObject data, String md5) {
        String shock = data.optString("shockTime");
        long shockMs = TimeUtil.parseBeijing(shock);
        if (shockMs == 0) return;
        String eventId = data.optString("eventId");
        String place = data.optString("placeName");
        double lat = data.optDouble("latitude", 0);
        double lon = data.optDouble("longitude", 0);
        double mag = data.optDouble("magnitude", 0);
        double depth = data.isNull("depth") ? 0 : data.optDouble("depth", 0);
        String dataType = data.optString("DataType", "");
        String type = data.optString("Type", "");
        int updates = data.optInt("updates", 1);

        QuakeIntelHistory.record(context, md5, eventId, shockMs, lat, lon, place,
                mag, depth, dataType, type, updates);
        Log.i(TAG, "地震情报：cenc " + place + " M" + mag + " 深度" + depth
                + "km " + shock + (type.isEmpty() ? "" : " [" + type + "]"));
    }

    private void handleWarning(JSONObject frame, JSONObject data, String md5, String source) {
        String id = data.optString("id");
        if (id.isEmpty()) id = data.optString("eventId");
        if (id.isEmpty()) return;
        String shock = data.optString("shockTime");
        long shockMs = TimeUtil.parseBeijing(shock);
        if (shockMs == 0) return;
        double lat = data.optDouble("latitude", 0);
        double lon = data.optDouble("longitude", 0);
        double mag;
        Object magRaw = data.opt("magnitude");
        if (magRaw instanceof String) {
            try { mag = Double.parseDouble((String) magRaw); } catch (Exception e) { mag = 0; }
        } else {
            mag = data.optDouble("magnitude", 0);
        }
        double depth = data.isNull("depth") ? 0 : data.optDouble("depth", 0);
        Double epi = data.isNull("epiIntensity") ? null : data.optDouble("epiIntensity", 0);
        if (epi != null && epi == 0) epi = null;
        int updates = data.optInt("updates", 1);
        String place = data.optString("placeName", "");
        String province = "";

        QuakeEvent evt = new QuakeEvent(id, updates, shockMs, shockMs,
                lat, lon, depth, mag, place, epi, province, source, md5, frame.toString());
        ready.onEvent(context, evt);
    }

    private void handleCwaWd(JSONObject frame, JSONObject data, String md5) {
        String id = data.optString("eventId");
        if (id.isEmpty()) return;
        String shock = data.optString("shockTime");
        long shockMs = TimeUtil.parseBeijing(shock);
        if (shockMs == 0) return;
        double lat = data.optDouble("latitude", 0);
        double lon = data.optDouble("longitude", 0);
        double mag = data.optDouble("magnitude", 0);
        double depth = data.isNull("depth") ? 0 : data.optDouble("depth", 0);
        String shindo = data.optString("epiIntensity", "");
        Double epi = cwaToIntensity(shindo);
        int updates = data.optInt("updates", 1);
        QuakeEvent evt = new QuakeEvent(id, updates, shockMs, shockMs,
                lat, lon, depth, mag, data.optString("placeName", "台湾"), epi,
                "台湾", "cwa_ody", md5, frame.toString());
        ready.onEvent(context, evt);
    }

    private static Double cwaToIntensity(String raw) {
        if (raw == null) return null;
        String s = raw.trim().replace(" ", "");
        if (s.isEmpty()) return null;
        if (s.contains("7")) return 9.0;
        if (s.contains("6強") || s.contains("6强") || s.contains("6+")) return 8.0;
        if (s.contains("6弱") || s.contains("6-")) return 7.0;
        if (s.contains("5強") || s.contains("5强") || s.contains("5+")) return 6.0;
        if (s.contains("5弱") || s.contains("5-")) return 5.0;
        if (s.contains("4")) return 4.0;
        if (s.contains("3")) return 3.0;
        if (s.contains("2")) return 2.0;
        if (s.contains("1")) return 1.0;
        return null;
    }
}
