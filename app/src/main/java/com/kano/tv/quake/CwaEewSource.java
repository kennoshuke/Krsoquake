package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public final class CwaEewSource {
    private static final String TAG = "KanoCwa";
    private static final String URI = "https://api.wolfx.jp/cwa_eew.json";
    private static final long INTERVAL_MS = 3000;

    private final Context context;
    private final ReadySignal ready;
    private volatile boolean running;
    private Thread thread;
    private String lastKey = "";

    public CwaEewSource(Context context, ReadySignal ready) {
        this.context = context.getApplicationContext();
        this.ready = ready;
    }

    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(new Runnable() {
            @Override public void run() { loop(); }
        }, "KanoCwaPoll");
        thread.setDaemon(true);
        thread.start();
        Log.i(TAG, "CWA 轮询已启动（3 秒）：" + URI);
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
            try {
                Thread.sleep(INTERVAL_MS);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private String get(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        conn.setRequestProperty("User-Agent", "KanoTv/1.0");
        try {
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            conn.disconnect();
        }
    }

    private void handle(String text) {
        if (text == null) return;
        String t = text.trim();
        if (t.isEmpty() || "null".equals(t)) return;
        try {
            JSONObject o;
            if (t.startsWith("[")) {
                JSONArray arr = new JSONArray(t);
                if (arr.length() == 0) return;
                o = arr.optJSONObject(arr.length() - 1);
            } else {
                o = new JSONObject(t);
            }
            if (o == null || o.optBoolean("isCancel")) return;

            String id = o.optString("ID", "").trim();
            int report = o.optInt("ReportNum", 1);
            if (id.isEmpty() || report <= 0) return;
            String key = id + "|" + report;
            if (key.equals(lastKey)) return;

            long shock = TimeUtil.parseBeijing(o.optString("OriginTime"));
            if (shock == 0) return;
            long reportTime = TimeUtil.parseBeijing(o.optString("ReportTime"));
            double lat = o.optDouble("Latitude", 0);
            double lon = o.optDouble("Longitude", 0);
            double mag = o.optDouble("Magnitude", o.optDouble("Magunitude", 0));
            double depth = o.optDouble("Depth", 0);
            String place = o.optString("HypoCenter", "台湾");
            String shindo = o.optString("MaxIntensity", "");
            Double epi = cwaToIntensity(shindo);

            lastKey = key;
            QuakeEvent evt = new QuakeEvent(id, report, shock, reportTime,
                    lat, lon, depth, mag, place, epi, "台湾", "cwa_eew", "", o.toString());
            Log.i(TAG, "CWA 预警：ID=" + id + " 第" + report + "报 " + place
                    + " M" + mag + " 震度" + shindo + " → 烈度" + epi);
            ready.onEvent(context, evt);
        } catch (Exception e) {
            Log.w(TAG, "解析失败：" + e.getMessage());
        }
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
        try {
            return (double) Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return null;
        }
    }
}
