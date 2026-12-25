package com.kano.tv.quake;

import org.json.JSONObject;

public final class QuakeEvent {
    public final String id;
    public final int updates;
    public final long shockTimeMs;
    public final long createTimeMs;
    public final double latitude;
    public final double longitude;
    public final double depthKm;
    public final double magnitude;
    public final String placeName;
    public final Double epiIntensity;
    public final String province;
    public final String source;
    public final String md5;
    public final String rawJson;

    public QuakeEvent(String id, int updates, long shockTimeMs, long createTimeMs,
                      double latitude, double longitude, double depthKm, double magnitude,
                      String placeName, Double epiIntensity, String province,
                      String source, String md5, String rawJson) {
        this.id = id;
        this.updates = updates;
        this.shockTimeMs = shockTimeMs;
        this.createTimeMs = createTimeMs;
        this.latitude = latitude;
        this.longitude = longitude;
        this.depthKm = depthKm;
        this.magnitude = magnitude;
        this.placeName = placeName == null ? "" : placeName;
        this.epiIntensity = epiIntensity;
        this.province = province == null ? "" : province;
        this.source = source == null ? "cea" : source;
        this.md5 = md5 == null ? "" : md5;
        this.rawJson = rawJson == null ? "" : rawJson;
    }

    public String networkName() {
        String s = source == null ? "" : source.toLowerCase();
        if (s.contains("cwa")) return "台湾中央气象署";
        if ("icl".equals(s)) return "大陆地震预警网";
        if ("cea".equals(s) || "cea-pr".equals(s)) return "中国地震预警网";
        return "中国地震预警网";
    }

    public String agencyName() {
        String s = source == null ? "" : source.toLowerCase();
        if (s.contains("cwa")) return "台湾中央气象署";
        if (s.contains("jma")) return "日本气象厅";
        if ("icl".equals(s)) return "成都高新减灾研究所";
        if (s.contains("sc_eew")) return "四川省地震局";
        if (s.contains("fj_eew")) return "福建省地震局";
        if (s.contains("cq_eew")) return "重庆市地震局";
        if (s.contains("cenc_eew")) return "中国地震台网中心";
        if (province != null && !province.isEmpty()) {
            return province.endsWith("地震局") ? province : province + "地震局";
        }
        return "中国地震台网中心";
    }

    public String sourceDisplay() {
        return agencyName();
    }

    public String agency() {
        return agencyName();
    }

    public String shockTimeText() {
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
            return f.format(new java.util.Date(shockTimeMs));
        } catch (Exception e) {
            return "--";
        }
    }

    public static QuakeEvent fromJson(JSONObject frame, String fallbackSource) {
        JSONObject data = frame.optJSONObject("Data");
        if (data == null) return null;

        String src = frame.optString("source", fallbackSource).trim().toLowerCase();
        if (src.contains("jma")) return null;

        if (data.optBoolean("isTraining")) return null;
        if (data.optBoolean("cancel")) return null;

        String id = data.optString("id");
        if (id.isEmpty()) return null;

        String shock = data.optString("shockTime");
        long shockMs = TimeUtil.parseBeijing(shock);
        if (shockMs == 0) return null;
        long createMs = TimeUtil.parseBeijing(data.optString("createTime"));

        double mag = data.optDouble("magnitude", 0.0);
        double lat = data.optDouble("latitude", 0.0);
        double lon = data.optDouble("longitude", 0.0);
        double depth = data.isNull("depth") ? 0.0 : data.optDouble("depth", 0.0);
        Double epi = data.isNull("epiIntensity") ? null : Double.valueOf(data.optDouble("epiIntensity", 0.0));

        return new QuakeEvent(
            id,
            data.optInt("updates", 1),
            shockMs,
            createMs,
            lat, lon, depth, mag,
            data.optString("placeName"),
            epi,
            data.optString("province"),
            src,
            frame.optString("md5"),
            frame.toString()
        );
    }
}
