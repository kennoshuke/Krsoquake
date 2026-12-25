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

public final class WeatherHistory {
    private static final String FILE = "weather_history.json";
    private static final String FILE_RECEIVED = "weather_received.json";

    private WeatherHistory() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), FILE);
    }

    public static synchronized void record(Context c, String title, String area, String sender,
                                           String type, String level, String effective,
                                           String description) {
        try {
            JSONArray arr = load(c);
            String t = title == null ? "" : title;
            String e = effective == null ? "" : effective;
            String sig = signature(sender, type, level, e);
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;

                if (t.equals(o.optString("title")) && e.equals(o.optString("effective"))) {
                    return;
                }
                if (!sig.isEmpty() && sig.equals(o.optString("sig", ""))) {

                    boolean seen = o.optBoolean("seen", false) || recSeen(description);
                    if (seen) o.put("seen", true);
                    o.put("area", (o.optString("area", "").isEmpty() ? area : o.optString("area", "")));
                    if (!description.isEmpty()) o.put("description", description);
                    save(c, arr);
                    return;
                }
            }
            JSONObject rec = new JSONObject();
            rec.put("title", t);
            rec.put("area", area == null ? "" : area);
            rec.put("sender", sender == null ? "" : sender);
            rec.put("type", type == null ? "" : type);
            rec.put("level", level == null ? "" : level);
            rec.put("effective", e);
            rec.put("sig", sig);
            rec.put("description", description == null ? "" : description);
            rec.put("receivedMs", System.currentTimeMillis());
            rec.put("seen", false);
            arr.put(rec);

            save(c, arr);
        } catch (Exception ex) {
            android.util.Log.w("KanoWeatherHist", "写入失败：" + ex.getMessage());
        }
    }

    private static String signature(String sender, String type, String level, String effective) {
        String s = (sender == null ? "" : sender.trim())
                + "|" + (type == null ? "" : type.trim())
                + "|" + (level == null ? "" : level.trim())
                + "|" + (effective == null ? "" : effective.trim());
        if (s.replace("|", "").isEmpty()) return "";
        return s;
    }

    private static boolean recSeen(String description) {
        return description != null
                && (description.contains("解除") || description.contains("已解除"));
    }

    public static synchronized void recordReceived(Context c, String title, String area, String sender,
                                                   String type, String level, String effective,
                                                   String description) {
        try {
            JSONArray arr = loadFile(c, FILE_RECEIVED);
            String t = title == null ? "" : title;
            String e = effective == null ? "" : effective;
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && t.equals(o.optString("title")) && e.equals(o.optString("effective"))) {
                    return;
                }
            }
            JSONObject rec = new JSONObject();
            rec.put("title", t);
            rec.put("area", area == null ? "" : area);
            rec.put("sender", sender == null ? "" : sender);
            rec.put("type", type == null ? "" : type);
            rec.put("level", level == null ? "" : level);
            rec.put("effective", e);
            rec.put("description", description == null ? "" : description);
            rec.put("receivedMs", System.currentTimeMillis());
            rec.put("seen", true);
            arr.put(rec);

            saveFile(c, FILE_RECEIVED, arr);
        } catch (Exception ex) {
            android.util.Log.w("KanoWeatherHist", "收到预警写入失败：" + ex.getMessage());
        }
    }

    public static synchronized JSONArray loadReceived(Context c) {
        JSONArray arr = loadFile(c, FILE_RECEIVED);
        if (arr.length() > 0) return arr;
        JSONArray all = load(c);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && o.optBoolean("seen", false)) arr.put(o);
        }
        if (arr.length() > 0) saveFile(c, FILE_RECEIVED, arr);
        return arr;
    }

    public static synchronized void markShown(Context c, String title, String effective) {
        try {
            JSONArray arr = load(c);
            String t = title == null ? "" : title;
            String e = effective == null ? "" : effective;
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && t.equals(o.optString("title")) && e.equals(o.optString("effective"))) {
                    o.put("seen", true);
                    save(c, arr);
                    return;
                }
            }
        } catch (Exception ex) {
            android.util.Log.w("KanoWeatherHist", "标记失败：" + ex.getMessage());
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
            android.util.Log.w("KanoWeatherHist", "保存失败：" + e.getMessage());
        }
    }
}
