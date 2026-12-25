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

public final class QuakeIntelHistory {
    private static final String FILE = "quake_intel.json";

    private QuakeIntelHistory() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), FILE);
    }

    public static synchronized void record(Context c, String md5, String eventId,
                                           long shockMs, double lat, double lon, String placeName,
                                           double magnitude, double depth, String dataType,
                                           String type, int updates) {
        try {
            JSONArray arr = load(c);
            String m = md5 == null ? "" : md5;
            String eid = eventId == null ? "" : eventId;
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (!m.isEmpty() && m.equals(o.optString("md5"))) return;
                if (!eid.isEmpty() && eid.equals(o.optString("eventId"))) return;
            }
            JSONObject rec = new JSONObject();
            rec.put("md5", m);
            rec.put("eventId", eid);
            rec.put("shockMs", shockMs);
            rec.put("lat", lat);
            rec.put("lon", lon);
            rec.put("place", placeName == null ? "" : placeName);
            rec.put("mag", magnitude);
            rec.put("depth", depth);
            rec.put("dataType", dataType == null ? "" : dataType);
            rec.put("type", type == null ? "" : type);
            rec.put("updates", updates);
            rec.put("receivedMs", System.currentTimeMillis());
            arr.put(rec);

            save(c, arr);
        } catch (Exception e) {
            android.util.Log.w("KanoIntel", "地震情报写入失败：" + e.getMessage());
        }
    }

    public static synchronized JSONArray load(Context c) {
        try {
            File f = file(c);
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
        try {
            FileOutputStream out = new FileOutputStream(file(c));
            OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
            w.write(arr.toString());
            w.close();
        } catch (Exception e) {
            android.util.Log.w("KanoIntel", "地震情报保存失败：" + e.getMessage());
        }
    }
}
