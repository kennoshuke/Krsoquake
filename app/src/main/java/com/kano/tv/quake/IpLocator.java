package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public final class IpLocator {
    private static final String TAG = "KanoIpLoc";
    private static final String API = "https://api.sismotide.top/get/ip.php";
    private static final long INTERVAL_MS = 15L * 24 * 3600 * 1000;

    private IpLocator() {}

    public static void maybeLocate(final Context c) {
        final Context app = c.getApplicationContext();
        if (Prefs.locationLocked(app)) return; 
        long last = Prefs.lastIpMs(app);
        if (last > 0 && System.currentTimeMillis() - last < INTERVAL_MS) return;
        locateAsync(app, null);
    }

    public interface Listener {
        void onLocated(boolean ok, String name, double lat, double lon);
    }

    public static void locateAsync(final Context c, final Listener listener) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                String name = "";
                double lat = 0, lon = 0;
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(API).openConnection();
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(8000);
                    conn.setRequestProperty("User-Agent", "KanoQuakePlatform/1.0");
                    InputStream in = conn.getInputStream();
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    in.close();
                    JSONObject o = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
                    String prov = o.optString("province", "").trim();
                    String city = o.optString("city", "").trim();
                    String dist = o.optString("district", "").trim();
                    lat = o.optDouble("lat", 0);
                    lon = o.optDouble("lon", 0);
                    if (!prov.isEmpty() && lat != 0 && lon != 0) {
                        name = prov + city + dist;
                        Prefs.setLocationName(app, name);
                        Prefs.setLocation(app, lat, lon);
                        Prefs.setWeatherArea(app, name);
                        Prefs.setIpRegion(app, prov, city, dist);
                        ok = true;
                        Log.i(TAG, "IP 定位成功：" + name + " (" + lat + ", " + lon + ")");
                    }
                } catch (Exception e) {
                    Log.w(TAG, "IP 定位失败：" + e.getMessage());
                } finally {
                    if (conn != null) conn.disconnect();

                    long now = System.currentTimeMillis();
                    Prefs.setLastIpMs(app, ok ? now : now - INTERVAL_MS + 24L * 3600 * 1000);
                }
                if (listener != null) {
                    final boolean fok = ok;
                    final String fname = name;
                    final double flat = lat, flon = lon;
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() { listener.onLocated(fok, fname, flat, flon); }
                    });
                }
            }
        }, "KanoIpLocate").start();
    }
}
