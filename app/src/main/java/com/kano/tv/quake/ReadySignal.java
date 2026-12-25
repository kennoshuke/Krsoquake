package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ReadySignal {
    private static final String TAG = "KanoAlert";

    private static final int MAX_CACHE = 800;
    private static final long MAX_AGE_MS = 3L * 60 * 1000;
    private static final long SAME_EARTHQUAKE_TIME_MS = 60L * 1000;      
    private static final double SAME_EARTHQUAKE_DIST_KM = 100.0;          
    private static final long RECENT_WINDOW_MS = 10L * 60 * 1000;         

    private final Map<String, Integer> sourceUpdates = new ConcurrentHashMap<>();

    private final List<Point> shownQuakes = new ArrayList<Point>();

    private static final class Point {
        final long timeMs;
        final double lat;
        final double lon;
        final String place;
        Point(long timeMs, double lat, double lon, String place) {
            this.timeMs = timeMs;
            this.lat = lat;
            this.lon = lon;
            this.place = place;
        }
        boolean sameEarthquake(long t, double lat2, double lon2) {
            if (Math.abs(t - timeMs) > SAME_EARTHQUAKE_TIME_MS) return false;
            return QuakeMath.distanceKm(lat, lon, lat2, lon2) <= SAME_EARTHQUAKE_DIST_KM;
        }
    }

    public void markConnected(String source) {
        Log.i(TAG, "数据源已连接：" + source);
    }

    public void onEvent(Context context, QuakeEvent evt) {
        if (evt.id.isEmpty()) return;
        long now = System.currentTimeMillis();
        String srcKey = evt.source + "|" + evt.id;

        boolean isNewSourceUpdate;
        synchronized (this) {
            Integer prev = sourceUpdates.get(srcKey);
            isNewSourceUpdate = prev == null || evt.updates > prev;
            if (isNewSourceUpdate) sourceUpdates.put(srcKey, evt.updates);
            if (sourceUpdates.size() > MAX_CACHE) sourceUpdates.clear();

            while (!shownQuakes.isEmpty()
                    && now - shownQuakes.get(0).timeMs > RECENT_WINDOW_MS) {
                shownQuakes.remove(0);
            }
        }

        double lat = Prefs.lat(context);
        double lon = Prefs.lon(context);
        double vs30 = Prefs.vs30(context);
        QuakeMath.LocalEstimate est = QuakeMath.estimateLocal(
                evt.magnitude, evt.depthKm,
                evt.latitude, evt.longitude,
                lat, lon,
                evt.shockTimeMs, now, vs30);

        int theory = QuakeMath.theoreticalCountdownSeconds(est.distanceKm, evt.depthKm);
        QuakeHistory.record(context, evt, est.distanceKm, est.intensity, theory);

        long age = now - evt.shockTimeMs;
        if (age > MAX_AGE_MS) return;

        double minInt = Prefs.currentMinIntensity(context); 
        if (minInt > 0 && (Math.round(est.intensity * 10) / 10.0) < minInt) {
            Log.i(TAG, "本地烈度 " + round1(est.intensity) + " 低于阈值 " + minInt + "，仅记录：" + evt.placeName);
            return;
        }

        boolean alreadyShown;
        synchronized (this) {
            alreadyShown = false;
            for (Point p : shownQuakes) {
                if (p.sameEarthquake(evt.shockTimeMs, evt.latitude, evt.longitude)) {
                    alreadyShown = true;
                    break;
                }
            }
            if (!alreadyShown) {
                shownQuakes.add(new Point(evt.shockTimeMs, evt.latitude, evt.longitude, evt.placeName));
            }
        }
        if (alreadyShown) {
            Log.i(TAG, "跨源去重：同一地震已弹过，仅留底：" + evt.placeName);
            return;
        }

        Log.i(TAG, "触发全屏预警：" + evt.placeName + " M" + evt.magnitude
                + " 本地烈度" + round1(est.intensity) + " 震中烈度" + round1(est.epicentral)
                + " 剩余" + Math.round(est.remainingSeconds) + "s 震中距" + Math.round(est.distanceKm) + "km");

        if (!"sim".equals(evt.md5) && !"test".equals(evt.md5)) {
            QuakeHistory.markShown(context, evt);

            QuakeHistory.recordReceived(context, evt, est.distanceKm, est.intensity, theory);
        }

        final Context app = context.getApplicationContext();
        final QuakeEvent e = evt;
        final double d = est.distanceKm;
        final double in = est.intensity;
        final int cd = (int) Math.round(est.remainingSeconds);

        TvRemote.wakeThen(app, new Runnable() {
            @Override
            public void run() {

                AlertActivity.launch(app, e, d, in, cd);
            }
        }, new TvRemote.AlertShown() {
            @Override public boolean isShown() { return AlertActivity.isVisible(); }
        });
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
