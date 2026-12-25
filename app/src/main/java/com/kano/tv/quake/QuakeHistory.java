package com.kano.tv.quake;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.LinkedHashSet;
import java.util.Set;

public final class QuakeHistory {
    private static final String FILE = "quake_history.json";
    private static final String FILE_RECEIVED = "quake_received.json";
    private static final int MAX = 300;
    private static final int MAX_RECEIVED = 200;
    private static final long SAME_TIME_MS = 60L * 1000;
    private static final double SAME_DIST_KM = 100.0;

    private QuakeHistory() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), FILE);
    }

    public static synchronized void record(Context c, QuakeEvent evt, double distKm, double intensity, int countdown) {
        if (evt == null || evt.id.isEmpty()) return;
        try {
            JSONArray arr = load(c);
            String[] srcs = sourceParts(evt);

            JSONObject rec = new JSONObject();
            rec.put("id", evt.id);
            rec.put("updates", evt.updates);
            rec.put("shockMs", evt.shockTimeMs);
            rec.put("place", evt.placeName);
            rec.put("mag", evt.magnitude);
            rec.put("dist", distKm);
            rec.put("intensity", intensity);
            rec.put("lat", evt.latitude);
            rec.put("lon", evt.longitude);
            rec.put("depth", evt.depthKm);
            rec.put("province", evt.province);
            rec.put("countdown", countdown);
            rec.put("source", evt.source);
            rec.put("network", srcs[0]);
            rec.put("agency", srcs[1]);
            rec.put("sim", "sim".equals(evt.md5) || "test".equals(evt.md5));

            rec.put("receivedMs", System.currentTimeMillis());

            int idx = findSame(arr, evt);
            if (idx >= 0) {
                JSONObject old = arr.optJSONObject(idx);
                boolean higher = old == null || evt.updates > old.optInt("updates");
                if (old != null && idEqual(old.optString("id"), evt.id)) {

                    higher = evt.updates >= old.optInt("updates");
                }
                if (!higher) return;

                rec.put("sources", mergeSources(old, srcs));
                rec.put("shown", old != null && old.optBoolean("shown", false));
                arr.put(idx, rec);
            } else {
                JSONArray srcArr = new JSONArray();
                srcArr.put(srcs[0] + " · " + srcs[1]);
                rec.put("sources", srcArr);
                rec.put("shown", false);
                arr.put(rec);
            }
            while (arr.length() > MAX) arr.remove(0);
            save(c, arr);
        } catch (Exception e) {
            android.util.Log.w("KanoHistory", "历史记录写入失败：" + e.getMessage());
        }
    }

    private static int findSame(JSONArray arr, QuakeEvent evt) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (idEqual(o.optString("id"), evt.id)) return i;
            long tm = o.optLong("shockMs", 0);
            if (tm != 0 && Math.abs(tm - evt.shockTimeMs) <= SAME_TIME_MS
                    && QuakeMath.distanceKm(o.optDouble("lat"), o.optDouble("lon"),
                               evt.latitude, evt.longitude) <= SAME_DIST_KM) {
                return i;
            }
        }
        return -1;
    }

    private static boolean idEqual(String a, String b) {
        return a != null && b != null && a.equalsIgnoreCase(b);
    }

    private static JSONArray mergeSources(JSONObject old, String[] newSrcs) {
        Set<String> set = new LinkedHashSet<String>();
        JSONArray oldArr = old == null ? null : old.optJSONArray("sources");
        if (oldArr != null) {
            for (int i = 0; i < oldArr.length(); i++) {
                String s = oldArr.optString(i);
                if (!s.isEmpty()) set.add(s);
            }
        }
        set.add(newSrcs[0] + " · " + newSrcs[1]);
        JSONArray out = new JSONArray();
        for (String s : set) out.put(s);
        return out;
    }

    private static String[] sourceParts(QuakeEvent evt) {
        return new String[]{evt.networkName(), evt.agencyName()};
    }

    public static synchronized void recordReceived(Context c, QuakeEvent evt,
                                                   double distKm, double intensity, int countdown) {
        if (evt == null || evt.id.isEmpty()) return;
        try {
            JSONArray arr = loadFile(c, FILE_RECEIVED);
            JSONObject rec = new JSONObject();
            String[] srcs = sourceParts(evt);
            rec.put("id", evt.id);
            rec.put("updates", evt.updates);
            rec.put("shockMs", evt.shockTimeMs);
            rec.put("place", evt.placeName);
            rec.put("mag", evt.magnitude);
            rec.put("dist", distKm);
            rec.put("intensity", intensity);
            rec.put("lat", evt.latitude);
            rec.put("lon", evt.longitude);
            rec.put("depth", evt.depthKm);
            rec.put("province", evt.province);
            rec.put("countdown", countdown);
            rec.put("source", evt.source);
            rec.put("network", srcs[0]);
            rec.put("agency", srcs[1]);
            rec.put("sim", false);
            rec.put("shown", true);
            rec.put("receivedMs", System.currentTimeMillis());

            int idx = findSame(arr, evt);
            if (idx >= 0) {
                JSONObject old = arr.optJSONObject(idx);
                if (old != null && evt.updates < old.optInt("updates")) return;
                rec.put("sources", mergeSources(old, srcs));
                arr.put(idx, rec);
            } else {
                JSONArray srcArr = new JSONArray();
                srcArr.put(srcs[0] + " · " + srcs[1]);
                rec.put("sources", srcArr);
                arr.put(rec);
            }

            saveFile(c, FILE_RECEIVED, arr);
        } catch (Exception e) {
            android.util.Log.w("KanoHistory", "收到预警写入失败：" + e.getMessage());
        }
    }

    public static synchronized void seedReceived(Context c) {
        try {
            JSONArray arr = loadFile(c, FILE_RECEIVED);

            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || !o.optString("id", "").startsWith("seed-")) continue;
                try {
                    long now = System.currentTimeMillis();
                    long shock = o.optLong("shockMs", 0);
                    long calc = shock > 0 ? shock : now;
                    QuakeMath.LocalEstimate est = QuakeMath.estimateLocal(
                            o.optDouble("mag"), o.optDouble("depth"),
                            o.optDouble("lat"), o.optDouble("lon"),
                            Prefs.lat(c), Prefs.lon(c), calc, now, Prefs.vs30(c));
                    o.put("dist", est.distanceKm);
                    o.put("intensity", est.intensity);
                    o.put("countdown", QuakeMath.theoreticalCountdownSeconds(
                            est.distanceKm, o.optDouble("depth")));
                } catch (Exception ignored) {}
            }
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
            long t1 = f.parse("2023-12-18 23:59:30").getTime();
            long t2 = f.parse("2025-01-01 09:05:15").getTime();
            long t4 = f.parse("2026-12-14 05:13:19").getTime();

            seedOne(c, arr, "seed-icl-jishishan-20231218", t1, "甘肃积石山",
                    6.5, 35.8, 102.8, 8.0, "甘肃", "大陆地震预警网", "成都高新减灾研究所", "icl");

            seedOne(c, arr, "seed-icl-dingri-20250101", t2, "西藏定日",
                    6.7, 28.5, 87.5, 8.0, "西藏", "大陆地震预警网", "成都高新减灾研究所", "icl");

            long t3 = f.parse("2025-09-27 05:49:57").getTime();
            seedOne(c, arr, "seed-icl-longxi", t3, "甘肃陇西",
                    4.8, 34.9, 104.6, 8.0, "甘肃", "大陆地震预警网", "成都高新减灾研究所", "icl");

            seedOne(c, arr, "seed-cea-huining-20261214", t4, "甘肃白银市会宁县",
                    5.9, 35.796, 105.355, 5.0, "甘肃", "中国地震预警网", "甘肃地震局", "cea");

            saveFile(c, FILE_RECEIVED, arr);
        } catch (Exception e) {
            android.util.Log.w("KanoHistory", "导入收到的预警失败：" + e.getMessage());
        }
    }

    private static void seedOne(Context c, JSONArray arr, String id, long shockMs, String place,
                                double mag, double lat, double lon, double depth, String province,
                                String network, String agency, String source) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return;
        }
        try {
            long now = System.currentTimeMillis();
            long calcShock = shockMs > 0 ? shockMs : now;
            QuakeMath.LocalEstimate est = QuakeMath.estimateLocal(mag, depth, lat, lon,
                    Prefs.lat(c), Prefs.lon(c), calcShock, now, Prefs.vs30(c));
            JSONObject rec = new JSONObject();
            rec.put("id", id);
            rec.put("updates", 1);
            rec.put("shockMs", shockMs);
            rec.put("place", place);
            rec.put("mag", mag);
            rec.put("dist", est.distanceKm);
            rec.put("intensity", est.intensity);
            rec.put("lat", lat);
            rec.put("lon", lon);
            rec.put("depth", depth);
            rec.put("province", province);
            rec.put("countdown", QuakeMath.theoreticalCountdownSeconds(est.distanceKm, depth));
            rec.put("source", source);
            rec.put("network", network);
            rec.put("agency", agency);
            rec.put("sim", false);
            rec.put("shown", true);
            rec.put("receivedMs", now);
            JSONArray srcArr = new JSONArray();
            srcArr.put(network + " · " + agency);
            rec.put("sources", srcArr);
            arr.put(rec);
        } catch (Exception e) {
            android.util.Log.w("KanoHistory", "导入事件失败：" + id + " " + e.getMessage());
        }
    }

    public static synchronized JSONArray loadReceived(Context c) {
        JSONArray arr = loadFile(c, FILE_RECEIVED);
        if (arr.length() > 0) return arr;
        JSONArray all = load(c);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && o.optBoolean("shown", false)) arr.put(o);
        }
        if (arr.length() > 0) saveFile(c, FILE_RECEIVED, arr);
        return arr;
    }

    public static synchronized void markShown(Context c, QuakeEvent evt) {
        if (evt == null) return;
        try {
            JSONArray arr = load(c);
            int idx = findSame(arr, evt);
            if (idx < 0) return;
            JSONObject o = arr.optJSONObject(idx);
            if (o == null) return;
            o.put("shown", true);
            save(c, arr);
        } catch (Exception e) {
            android.util.Log.w("KanoHistory", "标记已弹失败：" + e.getMessage());
        }
    }

    public static synchronized JSONArray load(Context c) {
        return loadFile(c, FILE);
    }

    private static JSONArray loadFile(Context c, String name) {
        try {
            File f = new File(c.getFilesDir(), name);
            if (!f.exists()) return new JSONArray();
            FileInputStream in = new FileInputStream(f);
            BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return new JSONArray(sb.toString());
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static synchronized void clear(Context c) {
        try {
            File f = file(c);
            if (f.exists()) f.delete();
        } catch (Exception ignored) {}
    }

    private static void save(Context c, JSONArray arr) {
        saveFile(c, FILE, arr);
    }

    private static void saveFile(Context c, String name, JSONArray arr) {
        try {
            FileOutputStream out = new FileOutputStream(new File(c.getFilesDir(), name));
            OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
            w.write(arr.toString());
            w.close();
        } catch (Exception e) {
            android.util.Log.w("KanoHistory", "历史记录保存失败：" + e.getMessage());
        }
    }
}
