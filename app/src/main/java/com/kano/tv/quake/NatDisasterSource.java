package com.kano.tv.quake;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ConcurrentHashMap;

public final class NatDisasterSource {
    private static final String TAG = "KanoDisaster";
    private static final String URI =
            "https://cheji.chinaeew.cn:8011/v1/api/alertsPage?pageNum=1&pageSize=50";
    private static final long INTERVAL_MS = 30 * 1000;
    private static final long MAX_AGE_MS = 24L * 3600 * 1000;
    private static final int COOLDOWN_MS = 10 * 1000;

    private final Context context;
    private volatile boolean running;
    private Thread thread;

    private final ConcurrentHashMap<String, Integer> shown = new ConcurrentHashMap<>();
    private long lastPopupMs;

    public NatDisasterSource(Context context) {
        this.context = context.getApplicationContext();
    }

    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(new Runnable() {
            @Override public void run() { loop(); }
        }, "KanoDisasterPoll");
        thread.setDaemon(true);
        thread.start();
        Log.i(TAG, "自然灾害风险轮询已启动（30 秒）：" + URI);
    }

    public void stop() {
        running = false;
        thread = null;
    }

    private void loop() {
        while (running) {
            try {
                handle(get(URI));
            } catch (Exception e) {
                Log.w(TAG, "轮询失败：" + e.getMessage());
            }
            try { Thread.sleep(INTERVAL_MS); } catch (InterruptedException e) { break; }
        }
    }

    private String get(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(6000);
        conn.setRequestProperty("User-Agent", "KanoTv/1.0");
        try {
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            conn.disconnect();
        }
    }

    private boolean testMode;
    public void handleForTest(String text) {
        testMode = true;
        try { handle(text); } finally { testMode = false; }
    }

    private void handle(String text) {
        if (text == null) return;
        String t = text.trim();
        if (t.isEmpty()) return;
        try {
            JSONObject root = new JSONObject(t);
            if (root.optInt("code", -1) != 0) return;
            JSONObject data = root.optJSONObject("data");
            if (data == null) return;
            JSONArray list = data.optJSONArray("list");
            if (list == null) return;

            for (int i = list.length() - 1; i >= 0; i--) {
                JSONObject o = list.optJSONObject(i);
                if (o != null) handleItem(o);
            }
        } catch (Exception e) {
            Log.w(TAG, "解析失败：" + e.getMessage());
        }
    }

    private void handleItem(JSONObject o) {
        String id = o.optString("eventId", "").trim();
        if (id.isEmpty()) return;
        String name = o.optString("name", "").trim();
        if (name.isEmpty()) return;

        int level = o.optInt("latestReportLevel", 2);

        String color = level >= 5 ? "红" : level == 4 ? "橙" : level == 3 ? "黄" : "蓝";

        long ts = o.optLong("latestReportAt", 0);
        if (ts <= 0) return;
        long eventMs = ts * 1000;
        long now = System.currentTimeMillis();
        if (now - eventMs > MAX_AGE_MS) return;

        String dType = disasterType(o.optString("eventType", ""));
        String dArea = o.optString("location", "").trim();
        java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US);
        df.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
        WeatherHistory.record(context, (dArea.isEmpty() ? "" : dArea + " ") + name, dArea,
                "成都高新减灾研究所", dType, color,
                df.format(new java.util.Date(eventMs)), name);

        Integer prev = shown.get(id);
        if (prev != null && prev >= level) return;
        if (SeenStore.already(context, "d|" + id, level)) return;
        shown.put(id, level);
        if (shown.size() > 2000) shown.clear();

        double lat = o.optDouble("latitude", 0);
        double lon = o.optDouble("longitude", 0);
        double dist = QuakeMath.distanceKm(Prefs.lat(context), Prefs.lon(context), lat, lon) * 1000.0;
        double radius = radiusMeters(level);
        if (dist > radius) {
            Log.i(TAG, "风险事件在警戒圈外，不弹：" + id + " " + name + " 距" + Math.round(dist) + "m 圈" + Math.round(radius) + "m");
            return;
        }

        long cd = now - lastPopupMs;
        if (cd < COOLDOWN_MS) {
            Log.i(TAG, "风险弹窗冷却中，仅记录：" + id);
            return;
        }
        lastPopupMs = now;

        SeenStore.mark(context, "d|" + id, level);

        final String fTypeCode = o.optString("eventType", "");
        String typeName = disasterType(fTypeCode);
        String area = o.optString("location", "").trim();
        String sender = "成都高新减灾研究所";
        String title = area + " " + name;

        Log.i(TAG, "触发自然灾害预警：level=" + color + " " + name + " @" + area
                + " 距" + Math.round(dist) + "m 圈" + Math.round(radius) + "m");

        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
        final String eff = f.format(new java.util.Date(eventMs));

        final String fTitle = title;
        final String fArea = area;
        final String fSender = sender;
        final String fType = typeName;
        final String fColor = color;
        final String fDesc = name + "：请密切关注降雨预报及降雨实况，如发现水流湍急、混浊及夹杂泥沙时，可能是山洪泥石流爆发的前兆，应离开溪涧或河道。地点：" + area + "。";
        final String fImg = "";

        final Runnable show = new Runnable() {
            @Override public void run() {
                try {
                    Intent it = new Intent(context, WeatherAlertActivity.class);
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    it.putExtra("title", fTitle);
                    it.putExtra("area", fArea);
                    it.putExtra("sender", fSender);
                    it.putExtra("source", "自然灾害动态风险预警平台");
                    it.putExtra("type", fType);
                    it.putExtra("level", fColor);
                    it.putExtra("effective", eff);
                    it.putExtra("description", fDesc);
                    it.putExtra("img", fImg);
                    it.putExtra("picture", disasterPicture(fTypeCode));
                    it.putExtra("sim", testMode);
                    if (!testMode) it.putExtra("returnPkg", AlertReturn.capture(context));
                    context.startActivity(it);
                } catch (Exception e) {
                    Log.w(TAG, "启动灾害预警弹窗失败：" + e.getMessage());
                }
            }
        };
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {

                if (testMode) {
                    show.run();
                } else {
                    TvRemote.wakeThen(context, show, new TvRemote.AlertShown() {
                        @Override public boolean isShown() {
                            return WeatherAlertActivity.isVisible();
                        }
                    });
                }
            }
        });
    }

    private static double radiusMeters(int level) {
        if (level >= 5) return 1000;  
        if (level == 4) return 600;   
        if (level == 3) return 300;   
        return 100;                   
    }

    private static String disasterPicture(String eventType) {
        switch (eventType == null ? "" : eventType.trim()) {
            case "1": return "disaster/fire.jpg";
            case "2": return "disaster/landslide.jpg";
            case "6": return "disaster/mudslide.jpg";
            case "7": return "disaster/flood.jpg";
            default: return "";
        }
    }

    private static String disasterType(String eventType) {
        switch (eventType != null ? eventType.trim() : "") {
            case "1": return "山火";
            case "2": return "滑坡";
            case "6": return "山洪泥石流";
            case "7": return "内涝暴雨";
            default: return "自然灾害";
        }
    }
}
