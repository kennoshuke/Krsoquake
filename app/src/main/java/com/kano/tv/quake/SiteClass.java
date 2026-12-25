package com.kano.tv.quake;

public final class SiteClass {
    private SiteClass() {}

    public static double vs30For(double lat, double lon) {
        if (lat == 0 && lon == 0) return 300;

        if (lat >= 28 && lat <= 38 && lon >= 78 && lon <= 100) return 520;

        if (lat >= 39 && lat <= 46 && lon >= 78 && lon <= 98) return 580;

        if (lat >= 22 && lat < 30 && lon >= 98 && lon < 109) return 400;

        if (lat >= 33.5 && lat <= 40.5 && lon >= 100.5 && lon <= 113) return 280;

        if (lat >= 28 && lat <= 32.5 && lon >= 103 && lon <= 108.5) return 240;

        if (lat >= 32 && lat <= 40.5 && lon > 113 && lon <= 120.5) return 210;

        if (lat >= 28 && lat < 33 && lon > 108.5 && lon <= 122.5) return 180;

        if (lat >= 20 && lat < 28 && lon >= 115 && lon <= 122) return 190;

        if (lat >= 21 && lat < 28 && lon >= 108 && lon < 118) return 300;

        if (lat > 40.5 && lat <= 49 && lon > 120 && lon <= 128) return 190;

        if (lat > 35 && lat <= 42 && lon > 118 && lon <= 126) return 300;

        if (lat >= 36 && lat <= 46 && lon >= 75 && lon <= 103) return 350;

        return 300;
    }
}
