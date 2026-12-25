package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class IclHttpSource {
    private static final String TAG = "KanoIcl";
    private static final String URL =
            "https://mobile-new.chinaeew.cn/v1/earlywarnings?updates=3&start_at=0";
    private static final long POLL_MS = 1000; 

    private final Context context;
    private final ReadySignal ready;
    private final ConcurrentHashMap<String, Integer> seen = new ConcurrentHashMap<>();
    private volatile boolean running;
    private ScheduledExecutorService scheduler;

    public IclHttpSource(Context context, ReadySignal ready) {
        this.context = context.getApplicationContext();
        this.ready = ready;
    }

    public void start() {
        if (running) return;
        running = true;
        scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                pollOnce();
            }
        }, 0, POLL_MS, TimeUnit.MILLISECONDS);
        Log.i(TAG, "ICL 预警源已启动（1 秒轮询）");
    }

    public void stop() {
        running = false;
        if (scheduler != null) {
            try { scheduler.shutdownNow(); } catch (Exception ignored) {}
            scheduler = null;
        }
        seen.clear();
        Log.i(TAG, "ICL 预警源已停止");
    }

    private void pollOnce() {
        if (!running) return;
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(URL).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "KanoTv/1.0");
            int code = conn.getResponseCode();
            if (code != 200) {
                Log.w(TAG, "请求失败 HTTP " + code);
                return;
            }
            InputStream in = conn.getInputStream();
            BufferedReader br = new BufferedReader(new InputStreamReader(in, Charset.forName("UTF-8")));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONObject root = new JSONObject(sb.toString());
            if (root.optInt("code", -1) != 0) {
                Log.w(TAG, "接口返回非 0：code=" + root.optInt("code"));
                return;
            }
            JSONArray arr = root.optJSONArray("data");
            if (arr == null) return;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item != null) parse(item);
            }
        } catch (Exception e) {

        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Exception ignored) {}
        }
    }

    private void parse(JSONObject item) {
        long eventId = item.optLong("eventId", 0);
        if (eventId == 0) return;
        int updates = item.optInt("updates", 1);
        String key = String.valueOf(eventId);

        Integer prev = seen.get(key);
        if (prev != null && updates <= prev) return;
        seen.put(key, updates);
        if (seen.size() > 2000) seen.clear();

        long start = item.optLong("startAt", 0);
        long update = item.optLong("updateAt", start);
        Double epi = item.isNull("epiIntensity") ? null
                : Double.valueOf(item.optDouble("epiIntensity", 0));

        QuakeEvent evt = new QuakeEvent(
                key,
                updates,
                start,
                update,
                item.optDouble("latitude", 0),
                item.optDouble("longitude", 0),
                item.isNull("depth") ? 0 : item.optDouble("depth", 0),
                item.optDouble("magnitude", 0),
                item.optString("epicenter", ""),
                epi,
                "",
                "icl",
                key + "|" + updates,
                item.toString());

        ready.onEvent(context, evt);
    }
}
