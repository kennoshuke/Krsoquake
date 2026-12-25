package com.kano.tv.quake;

public final class QuakeMath {

    private static final double[] VP_TOP = {0, 3, 20, 35};
    private static final double[] VP_BOT = {3, 20, 35, 999};
    private static final double[] VP_VEL = {5.6, 6.0, 6.6, 8.0};
    private static final double[] VS_TOP = {0, 3, 20, 35};
    private static final double[] VS_BOT = {3, 20, 35, 999};
    private static final double[] VS_VEL = {3.2, 3.5, 3.8, 4.5};

    public static final double REFERENCE_VS30 = 760.0;

    private QuakeMath() {}

    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    private static double[][] segmentsFromSource(double[] top, double[] bot, double[] vel, double depth) {
        int n = top.length;
        double[][] segs = new double[n][2];
        int k = 0;
        for (int i = 0; i < n; i++) {
            double lo = Math.max(top[i], 0);
            double hi = Math.min(bot[i], depth);
            if (hi > lo) { segs[k][0] = hi - lo; segs[k][1] = vel[i]; k++; }
        }
        if (k == 0) return new double[0][0];
        double[][] out = new double[k][2];
        System.arraycopy(segs, 0, out, 0, k);
        return out;
    }

    private static double[] shoot(double p, double[][] segments) {
        double x = 0, t = 0;
        for (double[] seg : segments) {
            double thickness = seg[0], velocity = seg[1];
            double sinTheta = p * velocity;
            if (sinTheta >= 1) return null;
            double cosTheta = Math.sqrt(1 - sinTheta * sinTheta);
            x += thickness * sinTheta / cosTheta;
            t += thickness / (velocity * cosTheta);
        }
        return new double[]{x, t};
    }

    private static double[] legStats(double[] top, double[] bot, double[] vel,
                                     double from, double to, double refractor) {
        double t = 0, x = 0;
        double low = Math.min(from, to), high = Math.max(from, to);
        for (int i = 0; i < top.length; i++) {
            double lo = Math.max(top[i], low);
            double hi = Math.min(bot[i], high);
            if (hi <= lo) continue;
            double v = vel[i];
            if (v >= refractor) return null;
            double sinTheta = v / refractor;
            double cosTheta = Math.sqrt(1 - sinTheta * sinTheta);
            double thickness = hi - lo;
            t += thickness / (v * cosTheta);
            x += thickness * sinTheta / cosTheta;
        }
        return new double[]{x, t};
    }

    private static double headWaveTime(double[] top, double[] bot, double[] vel, double depth, double distance) {
        double best = Double.POSITIVE_INFINITY;
        for (int index = 0; index < top.length - 1; index++) {
            double boundary = bot[index];
            double refractor = vel[index + 1];
            if (!Double.isFinite(boundary) || boundary <= depth || boundary >= 900) continue;
            double[] down = legStats(top, bot, vel, depth, boundary, refractor);
            double[] up = legStats(top, bot, vel, boundary, 0, refractor);
            if (down == null || up == null) continue;
            double covered = down[0] + up[0];
            if (distance <= covered) continue;
            double time = down[1] + up[1] + (distance - covered) / refractor;
            if (time < best) best = time;
        }
        return best;
    }

    private static double travelTime(double[] top, double[] bot, double[] vel, double depth, double distance) {
        double[][] segments = segmentsFromSource(top, bot, vel, depth);
        if (segments.length == 0) return 0;
        double direct;
        if (distance <= 0) {
            double[] d = shoot(0, segments);
            direct = d == null ? 0 : d[1];
        } else {
            double vmax = 0;
            for (double[] seg : segments) vmax = Math.max(vmax, seg[1]);
            double pmax = (1 - 1e-10) / vmax;
            double lo = 0, hi = pmax;
            for (int i = 0; i < 40; i++) {
                double mid = (lo + hi) / 2;
                double[] s = shoot(mid, segments);
                double x = s == null ? Double.POSITIVE_INFINITY : s[0];
                if (x < distance) lo = mid; else hi = mid;
            }
            double[] s = shoot((lo + hi) / 2, segments);
            direct = s == null ? 0 : s[1];
        }
        double head = headWaveTime(top, bot, vel, depth, distance);
        return Math.min(direct, Double.isFinite(head) ? head : direct);
    }

    public static double pTravelTime(double distanceKm, double depthKm) {
        return travelTime(VP_TOP, VP_BOT, VP_VEL, depthKm, distanceKm);
    }

    public static double sTravelTime(double distanceKm, double depthKm) {
        return travelTime(VS_TOP, VS_BOT, VS_VEL, depthKm, distanceKm);
    }

    public static int theoreticalCountdownSeconds(double distanceKm, double depthKm) {
        double s = sTravelTime(distanceKm, depthKm);
        return s <= 0 ? 0 : (int) Math.ceil(s);
    }

    public static double fillCnIntensity(double mag, double depthKm, double distanceKm) {
        if (mag <= 0 || distanceKm > 10000) return 0;
        double atDistance = 1.297 * mag - 4.368 * Math.log10(distanceKm + 15) + 5.363;
        return Math.min(12, Math.max(0, atDistance));
    }

    public static double magDepthIntensity(double mag, double depthKm) {
        if (mag <= 0) return 0;
        double h = Math.max(0, depthKm);
        double v = 3.6 + 1.4 * mag - 3.0 * Math.log10(h + 10);
        return Math.round(Math.max(0, Math.min(12, v)) * 10) / 10.0;
    }

    public static double feltDistanceKm(double epiIntensity) {
        if (epiIntensity <= 3.0) return 80.0;
        return 150.0 * Math.pow(1.5, epiIntensity - 4.0);
    }

    public static double intensityAt(double i0, double distanceKm) {
        double d = Math.max(0, distanceKm);
        return Math.max(0, i0 - 3.5 * Math.log10(d + 1));
    }

    public static double siteCorrection(double vs30) {
        if (vs30 <= 0) return 0;
        double clamped = Math.min(2000, Math.max(90, vs30));
        return Math.round(1.1844 * Math.log10(REFERENCE_VS30 / clamped) * 1000) / 1000.0;
    }

    public static long warningLifetimeMs(double mag) {
        long base = 5L * 60 * 1000;
        if (mag >= 8.0) return 20L * 60 * 1000;
        if (mag >= 7.0) return 15L * 60 * 1000;
        if (mag >= 6.0) return 10L * 60 * 1000;
        return base;
    }

    public static final class LocalEstimate {
        public final double distanceKm;
        public final double hypoKm;
        public final double intensity;
        public final double epicentral;

        public final double remainingSeconds;
        public final boolean sArrived;

        LocalEstimate(double distanceKm, double hypoKm, double intensity, double epicentral,
                      double remainingSeconds, boolean sArrived) {
            this.distanceKm = distanceKm;
            this.hypoKm = hypoKm;
            this.intensity = intensity;
            this.epicentral = epicentral;
            this.remainingSeconds = remainingSeconds;
            this.sArrived = sArrived;
        }
    }

    public static LocalEstimate estimateLocal(
            double mag, double depthKm,
            double eventLat, double eventLon,
            double userLat, double userLon,
            long shockTimeMs, long nowMs, double vs30) {

        double distanceKm = distanceKm(eventLat, eventLon, userLat, userLon);
        double depth = Math.max(0, depthKm);
        double hypoKm = Math.sqrt(distanceKm * distanceKm + depth * depth);

        long origin = shockTimeMs;
        if (origin > nowMs + 5000) origin = nowMs; 

        double pTravel = pTravelTime(distanceKm, depth);
        double sTravel = sTravelTime(distanceKm, depth);
        long lifetime = warningLifetimeMs(mag);
        double sArrivalTime = origin + sTravel * 1000.0;
        double elapsed = Math.max(0, Math.min(lifetime / 1000.0, (nowMs - origin) / 1000.0));

        double remaining = Math.max(-lifetime / 1000.0, Math.min(sTravel, (sArrivalTime - nowMs) / 1000.0));
        boolean sArrived = nowMs >= sArrivalTime;

        double intensity;
        double epicentral;
        if (mag > 0) {
            epicentral = fillCnIntensity(mag, depth, 0);
            intensity = fillCnIntensity(mag, depth, distanceKm);
        } else {
            epicentral = magDepthIntensity(mag, depth);
            intensity = intensityAt(epicentral, distanceKm);
        }

        double felt = feltDistanceKm(epicentral);
        double hypoSelf = hypoKm;   
        double correction = siteCorrection(vs30);
        if (hypoSelf > felt) {
            intensity = 0.0;
        } else if (Math.round(intensity * 10) / 10.0 <= 0.0) {
            intensity = 0.0;   
        } else {

            double ceiling = Math.max(epicentral, 0) + correction;
            intensity = Math.max(0, Math.min(12, Math.min(ceiling, intensity + correction)));
        }

        intensity = Math.round(Math.max(0, Math.min(12, intensity)) * 10) / 10.0;
        epicentral = Math.round(Math.max(0, Math.min(12, epicentral)) * 10) / 10.0;
        return new LocalEstimate(distanceKm, hypoKm, intensity, epicentral, remaining, sArrived);
    }
}
