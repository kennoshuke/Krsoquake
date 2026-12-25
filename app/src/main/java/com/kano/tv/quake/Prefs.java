package com.kano.tv.quake;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String FILE = "kano_quake_pref";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static double lat(Context c) {
        return getDouble(c, "lat", 35.66);
    }

    public static double lon(Context c) {
        return getDouble(c, "lon", 103.18);
    }

    public static void setLocation(Context c, double lat, double lon) {
        sp(c).edit().putString("lat", String.valueOf(lat)).putString("lon", String.valueOf(lon)).apply();
    }

    public static String locationName(Context c) {
        return sp(c).getString("loc_name", "甘肃省临夏回族自治州临夏市");
    }

    public static void setLocationName(Context c, String v) {
        sp(c).edit().putString("loc_name", v == null ? "" : v.trim()).apply();
    }

    public static int drillCount(Context c) {
        return sp(c).getInt("drill_count", 0);
    }

    public static int addDrill(Context c) {
        int n = drillCount(c) + 1;
        sp(c).edit().putInt("drill_count", n).apply();
        return n;
    }

    public static boolean serviceEnabled(Context c) {
        return sp(c).getBoolean("service_enabled", true);
    }

    public static void setServiceEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("service_enabled", v).apply();
    }

    public static String odysphereToken(Context c) {
        return sp(c).getString("odysphere_token", "");
    }

    public static void setOdysphereToken(Context c, String v) {
        sp(c).edit().putString("odysphere_token", v == null ? "" : v.trim()).apply();
    }

    public static double minMagnitude(Context c) {
        return getDouble(c, "min_mag", 3.0);
    }

    public static void setMinMagnitude(Context c, double v) {
        sp(c).edit().putString("min_mag", String.valueOf(v)).apply();
    }

    public static double minIntensity(Context c) {
        return getDouble(c, "min_int", 3.0);
    }

    public static void setMinIntensity(Context c, double v) {
        sp(c).edit().putString("min_int", String.valueOf(v)).apply();
    }

    public static double minIntensityNight(Context c) {
        return getDouble(c, "min_int_night", 3.0);
    }

    public static void setMinIntensityNight(Context c, double v) {
        sp(c).edit().putString("min_int_night", String.valueOf(v)).apply();
    }

    public static int nightStartHour(Context c) {
        return sp(c).getInt("night_start", 22);
    }

    public static int nightEndHour(Context c) {
        return sp(c).getInt("night_end", 7);
    }

    public static void setNightRange(Context c, int startHour, int endHour) {
        sp(c).edit().putInt("night_start", startHour).putInt("night_end", endHour).apply();
    }

    public static boolean isNightNow(Context c) {
        int s = nightStartHour(c);
        int e = nightEndHour(c);
        if (s == e) return false;
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return s < e ? (h >= s && h < e) : (h >= s || h < e);
    }

    public static double currentMinIntensity(Context c) {
        return isNightNow(c) ? minIntensityNight(c) : minIntensity(c);
    }

    public static boolean simSilentEnabled(Context c) {
        return sp(c).getBoolean("sim_silent", true);
    }

    public static void setSimSilentEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("sim_silent", v).apply();
    }

    public static int simSilentStartHour(Context c) {
        return sp(c).getInt("sim_silent_start", 0);
    }

    public static int simSilentEndHour(Context c) {
        return sp(c).getInt("sim_silent_end", 0);
    }

    public static void setSimSilentRange(Context c, int startHour, int endHour) {
        sp(c).edit().putInt("sim_silent_start", startHour)
                .putInt("sim_silent_end", endHour).apply();
    }

    public static boolean simSilentNow(Context c) {
        if (!simSilentEnabled(c)) return false;
        int s = simSilentStartHour(c);
        int e = simSilentEndHour(c);
        if (s == e) return true; 
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return s < e ? (h >= s && h < e) : (h >= s || h < e);
    }

    public static double maxDistanceKm(Context c) {
        return getDouble(c, "max_dist", 800.0);
    }

    public static void setMaxDistanceKm(Context c, double v) {
        sp(c).edit().putString("max_dist", String.valueOf(v)).apply();
    }

    public static double minCountdownSec(Context c) {
        return getDouble(c, "min_cd", 1.0);
    }

    public static void setMinCountdownSec(Context c, double v) {
        sp(c).edit().putString("min_cd", String.valueOf(v)).apply();
    }

    public static double vs30(Context c) {
        return SiteClass.vs30For(lat(c), lon(c));
    }

    public static void setVs30(Context c, double v) {

    }

    public static boolean httpServerEnabled(Context c) {
        return sp(c).getBoolean("http_enabled", true);
    }

    public static void setHttpServerEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("http_enabled", v).apply();
    }

    public static int httpPort(Context c) {
        return sp(c).getInt("http_port", 8421);
    }

    public static void setHttpPort(Context c, int v) {
        sp(c).edit().putInt("http_port", v).apply();
    }

    public static String weatherArea(Context c) {
        return sp(c).getString("weather_area", "甘肃省临夏回族自治州");
    }

    public static void setWeatherArea(Context c, String v) {
        sp(c).edit().putString("weather_area", v == null ? "" : v.trim()).apply();
    }

    public static long lastIpMs(Context c) {
        return sp(c).getLong("ip_last_ms", 0L);
    }

    public static void setLastIpMs(Context c, long v) {
        sp(c).edit().putLong("ip_last_ms", v).apply();
    }

    public static String ipDisplayName(Context c) {
        String p = sp(c).getString("ip_prov", "");
        String ci = sp(c).getString("ip_city", "");
        String d = sp(c).getString("ip_dist", "");
        return (p + ci + d).trim();
    }

    public static void setIpRegion(Context c, String prov, String city, String dist) {
        sp(c).edit().putString("ip_prov", prov == null ? "" : prov)
                .putString("ip_city", city == null ? "" : city)
                .putString("ip_dist", dist == null ? "" : dist).apply();
    }

    public static void clearIpRegion(Context c) {
        sp(c).edit().remove("ip_prov").remove("ip_city").remove("ip_dist").apply();
    }

    public static boolean locationLocked(Context c) {
        return sp(c).getBoolean("loc_locked", false);
    }

    public static void setLocationLocked(Context c, boolean v) {
        sp(c).edit().putBoolean("loc_locked", v).apply();
    }

    public static String weatherWatchDisplay(Context c) {
        String ipProv = sp(c).getString("ip_prov", "");
        String ipCity = sp(c).getString("ip_city", "");
        String ipDist = sp(c).getString("ip_dist", "");
        if (!ipProv.isEmpty() && !ipCity.isEmpty()) {
            return ipProv + " " + ipCity + " " + ipDist;
        }
        return weatherArea(c);
    }

    public static String weatherWatch(Context c) {
        String ipProv = sp(c).getString("ip_prov", "");
        String ipCity = sp(c).getString("ip_city", "");
        String ipDist = sp(c).getString("ip_dist", "");
        if (!ipProv.isEmpty() && !ipCity.isEmpty()) {
            return ipProv + "|" + ipCity + "|" + ipDist;
        }
        String loc = locationName(c) == null ? "" : locationName(c).trim();
        String area = weatherArea(c) == null ? "" : weatherArea(c).trim();
        if (area.contains("|")) return area; 
        if (loc.isEmpty()) return area;
        if (area.isEmpty()) return loc;
        if (loc.startsWith(area) || area.startsWith(loc)) {
            return loc.length() >= area.length() ? loc : area;
        }
        return area + "," + loc; 
    }

    public static String weatherMinLevel(Context c) {
        return sp(c).getString("weather_min_level", "蓝");
    }

    public static void setWeatherMinLevel(Context c, String v) {
        sp(c).edit().putString("weather_min_level", v == null ? "蓝" : v).apply();
    }

    public static String audioPack(Context c) {
        return sp(c).getString("audio_pack", "cea");
    }

    public static void setAudioPack(Context c, String v) {
        String s = ("icl".equals(v) || "vivo".equals(v) || "xiaomi".equals(v)) ? v : "cea";
        sp(c).edit().putString("audio_pack", s).apply();
    }

    public static boolean soundEnabled(Context c) {
        return sp(c).getBoolean("sound_enabled", true);
    }

    public static void setSoundEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("sound_enabled", v).apply();
    }

    public static void setA11yReported(Context c, boolean v) {
        sp(c).edit().putBoolean("a11y_reported", v).apply();
    }

    public static boolean a11yReported(Context c) {
        return sp(c).getBoolean("a11y_reported", false);
    }

    public static org.json.JSONObject toJson(Context c) {
        org.json.JSONObject o = new org.json.JSONObject();
        try {
            o.put("lat", lat(c));
            o.put("lon", lon(c));
            o.put("serviceEnabled", serviceEnabled(c));
            o.put("minMagnitude", minMagnitude(c));
            o.put("minIntensity", minIntensity(c));
            o.put("maxDistanceKm", maxDistanceKm(c));
            o.put("minCountdownSec", minCountdownSec(c));
            o.put("httpServerEnabled", httpServerEnabled(c));
            o.put("httpPort", httpPort(c));
            o.put("weatherArea", weatherArea(c));
            o.put("weatherMinLevel", weatherMinLevel(c));
            o.put("audioPack", audioPack(c));
            o.put("locationName", locationName(c));
            o.put("minIntensityNight", minIntensityNight(c));
            o.put("nightStart", nightStartHour(c));
            o.put("nightEnd", nightEndHour(c));
            o.put("simSilentEnabled", simSilentEnabled(c));
            o.put("simSilentStart", simSilentStartHour(c));
            o.put("simSilentEnd", simSilentEndHour(c));
            o.put("odysphereToken", odysphereToken(c));
        } catch (Exception ignored) {}
        return o;
    }

    public static void applyJson(Context c, org.json.JSONObject o) {
        if (o == null) return;
        if (o.has("lat")) setLocation(c, o.optDouble("lat", lat(c)), lon(c));
        if (o.has("lon")) setLocation(c, lat(c), o.optDouble("lon", lon(c)));
        if (o.has("serviceEnabled")) setServiceEnabled(c, o.optBoolean("serviceEnabled", true));
        if (o.has("minMagnitude")) setMinMagnitude(c, o.optDouble("minMagnitude", 3.0));
        if (o.has("minIntensity")) setMinIntensity(c, o.optDouble("minIntensity", 3.0));
        if (o.has("maxDistanceKm")) setMaxDistanceKm(c, o.optDouble("maxDistanceKm", 800.0));
        if (o.has("minCountdownSec")) setMinCountdownSec(c, o.optDouble("minCountdownSec", 1.0));
        if (o.has("httpServerEnabled")) setHttpServerEnabled(c, o.optBoolean("httpServerEnabled", true));
        if (o.has("httpPort")) setHttpPort(c, o.optInt("httpPort", 8421));
        if (o.has("weatherArea")) setWeatherArea(c, o.optString("weatherArea", ""));
        if (o.has("weatherMinLevel")) setWeatherMinLevel(c, o.optString("weatherMinLevel", "蓝"));
        if (o.has("audioPack")) setAudioPack(c, o.optString("audioPack", "cea"));
        if (o.has("locationName")) setLocationName(c, o.optString("locationName", ""));
        if (o.has("minIntensityNight")) setMinIntensityNight(c, o.optDouble("minIntensityNight", 3.0));
        if (o.has("nightStart") || o.has("nightEnd")) {
            setNightRange(c, o.optInt("nightStart", nightStartHour(c)),
                    o.optInt("nightEnd", nightEndHour(c)));
        }
        if (o.has("simSilentEnabled")) setSimSilentEnabled(c, o.optBoolean("simSilentEnabled", true));
        if (o.has("simSilentStart") || o.has("simSilentEnd")) {
            setSimSilentRange(c, o.optInt("simSilentStart", simSilentStartHour(c)),
                    o.optInt("simSilentEnd", simSilentEndHour(c)));
        }
        if (o.has("odysphereToken")) setOdysphereToken(c, o.optString("odysphereToken", ""));
    }

    private static double getDouble(Context c, String key, double def) {
        String s = sp(c).getString(key, null);
        if (s == null) return def;
        try { return Double.parseDouble(s); } catch (Exception e) { return def; }
    }
}
