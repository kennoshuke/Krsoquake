package com.kano.tv.quake;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

public final class WeatherAlarm {
    public final String id;
    public final String title;
    public final String area;

    public final String sender;
    public final String typeName;
    public final String level;       
    public final long effectiveMs;   
    public final String effectiveText;
    public final String description;
    public final String imgUrl;
    public final String md5;
    public final String rawJson;

    private static final String[] TYPES = {
            "大雾", "道路结冰", "大风", "暴雨", "暴雪", "高温", "寒潮", "雷电", "冰雹",
            "霜冻", "干旱", "沙尘暴", "台风", "森林火险", "地质灾害", "强对流", "强降雨",
            "强降温", "霾", "雷暴大风", "雷雨大风", "海上大风", "海区大风", "海区大雾",
            "海上雷雨大风", "雪灾", "低温凝冻", "持续低温", "干热风", "强季风", "降温",
            "灰霾", "沙尘", "寒冷", "严寒", "冰冻", "低温", "暴雨"
    };

    private WeatherAlarm(String id, String title, String area, String sender, String typeName, String level,
                         long effectiveMs, String effectiveText, String description,
                         String imgUrl, String md5, String rawJson) {
        this.id = id;
        this.title = title;
        this.area = area;
        this.sender = sender;
        this.typeName = typeName;
        this.level = level;
        this.effectiveMs = effectiveMs;
        this.effectiveText = effectiveText;
        this.description = description;
        this.imgUrl = imgUrl;
        this.md5 = md5;
        this.rawJson = rawJson;
    }

    public WeatherAlarm withDescription(String newDesc) {
        return new WeatherAlarm(id, title, area, sender, typeName, level,
                effectiveMs, effectiveText, newDesc, imgUrl, md5, rawJson);
    }

    public boolean isLifted() {
        String t = (title == null ? "" : title) + " " + (description == null ? "" : description);
        return t.contains("解除") && (t.contains("预警") || t.contains("告"));
    }

    public boolean isUpdate() {
        if (isLifted()) return false;
        String t = (title == null ? "" : title) + " " + (description == null ? "" : description);
        return t.contains("继续发布") || t.contains("更新")
                || (t.contains("升级") && t.contains("预警"));
    }

    public static WeatherAlarm fromJson(JSONObject frame) {
        if (frame == null) return null;
        JSONObject d = frame.optJSONObject("Data");
        if (d == null) return null;
        String id = d.optString("id");
        if (id.isEmpty()) return null;

        String title = d.optString("title");
        if (title.isEmpty()) title = d.optString("headline");
        String desc = d.optString("description");
        String eff = d.optString("effective");
        String img = d.optString("img");

        return new WeatherAlarm(
                id,
                title,
                parseArea(title),
                parseSender(title),
                parseType(title),
                parseLevel(title),
                parseEffective(eff),
                eff,
                desc,
                img,
                frame.optString("md5"),
                frame.toString());
    }

    private static String parseLevel(String title) {
        if (title.contains("红色")) return "红";
        if (title.contains("橙色")) return "橙";
        if (title.contains("黄色")) return "黄";
        if (title.contains("蓝色")) return "蓝";
        return "白";
    }

    private static String parseType(String title) {
        for (String t : TYPES) if (title.contains(t)) return t;
        return "气象";
    }

    private static String parseArea(String title) {
        int idx = title.indexOf("气象台");
        if (idx > 0) return title.substring(0, idx).trim();

        for (String marker : ADMIN_MARKERS) {
            int i = title.indexOf(marker);
            while (i >= 0) {

                int start = i;
                while (start > 0) {
                    char c = title.charAt(start - 1);
                    if (c == '、' || c == '，' || c == ',' || c == ' ' || c == '和'
                            || c == '与' || c == '联' || c == '合' || c == '发' || c == '布') break;
                    start--;
                }
                String tok = title.substring(start, i + marker.length()).trim();
                if (!tok.isEmpty() && !tok.contains("气象") && !tok.contains("应急")
                        && !tok.contains("自然资源") && !tok.contains("水利") && !tok.contains("水务")) {
                    return tok;
                }
                i = title.indexOf(marker, i + marker.length());
            }
        }
        idx = title.indexOf("发布");
        if (idx > 0) return title.substring(0, idx).trim();
        return "";
    }

    private static String parseSender(String title) {
        int idx = title.indexOf("气象台");
        if (idx > 0) return title.substring(0, idx + 3).trim();
        idx = title.indexOf("气象局");
        if (idx > 0) return title.substring(0, idx + 3).trim();
        idx = title.indexOf("联合发布");
        if (idx > 0) return title.substring(0, idx).trim() + "联合发布";
        idx = title.indexOf("发布");
        if (idx > 0) return title.substring(0, idx).trim();
        return title;
    }

    private static final String[] ADMIN_MARKERS = {
            "自治州", "自治县", "自治旗", "地区", "盟", "市", "州", "县", "区"
    };

    private static long parseEffective(String s) {
        if (s == null || s.isEmpty()) return 0;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
            return f.parse(s.trim()).getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    public int levelRank() {
        switch (level) {
            case "红": return 4;
            case "橙": return 3;
            case "黄": return 2;
            case "蓝": return 1;
            default: return 0;
        }
    }

    public static int levelRankOf(String level) {
        if (level == null) return 1;
        switch (level.trim()) {
            case "红": return 4;
            case "橙": return 3;
            case "黄": return 2;
            case "蓝": return 1;
            case "白": return 0;
            default: return 1;
        }
    }

    public boolean matchesArea(String watch) {
        if (watch == null || watch.trim().isEmpty()) return false;

        if (matchesOffice(watch)) return true;

        String hay = (area == null ? "" : area) + " " + (description == null ? "" : description);
        return matchesTokens(watch, hay);
    }

    public boolean matchesOffice(String watch) {
        if (sender == null) return false;
        String office = sender.trim();
        if (office.isEmpty()) return false;

        int last = -1;
        for (int i = 0; i < office.length(); i++) {
            char c = office.charAt(i);
            if (c == '、' || c == '，' || c == ',' || c == ' ') last = i;
        }
        if (last >= 0) office = office.substring(last + 1).trim();

        office = office.replace("气象台", "").replace("气象局", "")
                .replace("气象站", "").replace("联合发布", "").trim();
        if (office.isEmpty()) return false;

        String oRegion = stripProvinceTail(office);   
        String oCity = extractCity(oRegion);
        String oDist = extractDistrict(oRegion);
        boolean oCounty = !oDist.isEmpty();
        boolean officeHasProv = office.contains("省") || office.contains("自治区");

        for (String part : watch.split("[\\s,，、]+")) {
            part = part.trim();
            if (part.isEmpty()) continue;

            String wProv, wCity, wDist;
            if (part.indexOf('|') >= 0) {
                String[] f = part.split("\\|", -1);
                wProv = f.length > 0 ? f[0].trim() : "";
                wCity = f.length > 1 ? f[1].trim() : "";
                wDist = f.length > 2 ? f[2].trim() : "";
            } else {
                wProv = part.length() >= 2 ? part.substring(0, 2) : part;
                if (part.length() <= 2) {
                    wCity = ""; wDist = "";
                } else {
                    String wRegion = stripProvinceTail(part.substring(2));
                    wCity = wRegion.isEmpty() ? "" : extractCity(wRegion);
                    wDist = wRegion.isEmpty() ? "" : extractDistrict(wRegion);
                }
            }
            if (wProv.isEmpty()) continue;
            if (officeHasProv && !office.contains(wProv)) continue;
            if (wCity.isEmpty() && wDist.isEmpty()) return true; 
            if (wCity.isEmpty() || oCity.isEmpty() || !wCity.equals(oCity)) continue;
            if (!oCounty) return true;
            if (wDist.isEmpty() || wDist.equals(oDist)) return true;
        }
        return false;
    }

    public boolean matchesProvinceCity(String watch) {
        if (watch == null || watch.trim().isEmpty()) return false;
        String hay = (area == null ? "" : area) + " "
                + (title == null ? "" : title);
        for (String part : watch.split("[\\s,，、]+")) {
            if (part == null) continue;
            part = part.trim();
            if (part.isEmpty()) continue;
            String province, city;
            if (part.indexOf('|') >= 0) {
                String[] f = part.split("\\|", -1);
                province = f.length > 0 ? f[0].trim() : "";
                city = f.length > 1 ? f[1].trim() : "";
            } else {
                if (part.length() < 4) return false; 
                province = part.substring(0, 2);
                String rest = stripProvinceTail(part.substring(2));
                city = rest.isEmpty() ? "" : extractCity(rest);
            }
            if (!hay.contains(province)) return false;
            if (!city.isEmpty() && !hay.contains(city)) return false;
            return true;
        }
        return false;
    }

    private static boolean matchesTokens(String watch, String hay) {
        for (String part : watch.split("[\\s,，、]+")) {
            if (part == null) continue;
            part = part.trim();
            if (part.isEmpty()) continue;
            String province, city, district;
            if (part.indexOf('|') >= 0) {
                String[] f = part.split("\\|", -1);
                province = f.length > 0 ? f[0].trim() : "";
                city = f.length > 1 ? f[1].trim() : "";
                district = f.length > 2 ? f[2].trim() : "";
            } else {
                province = part.length() >= 2 ? part.substring(0, 2) : part;
                if (part.length() <= 2) {
                    city = ""; district = "";
                } else {
                    String region = stripProvinceTail(part.substring(2));
                    city = region.isEmpty() ? "" : extractCity(region);
                    district = region.isEmpty() ? "" : extractDistrict(region);
                }
            }
            if (province.isEmpty() || !hay.contains(province)) continue;
            if (city.isEmpty() && district.isEmpty()) return true; 

            if (!city.isEmpty() && !containsToken(hay, city)) continue;
            if (!district.isEmpty() && !containsToken(hay, district)) continue;
            return true;
        }
        return false;
    }

    private static boolean containsToken(String hay, String token) {
        if (hay.contains(token)) return true;
        return false;
    }

    private static String stripProvinceTail(String s) {
        int sheng = s.indexOf("省");
        int zizhi = s.indexOf("自治区");
        if (zizhi >= 0 && (sheng < 0 || zizhi < sheng)) {
            return s.substring(zizhi + 3).trim();
        }
        if (sheng >= 0) {
            return s.substring(sheng + 1).trim();
        }
        return s.trim();
    }

    private static String extractCity(String region) {
        int i = firstOf(region, "自治州", "地区", "盟", "市");
        if (i < 0) return normCity(region);
        return normCity(region.substring(0, i).trim());
    }

    private static String extractDistrict(String region) {
        int i = firstOf(region, "自治州", "地区", "盟", "市");
        if (i < 0) return "";
        int skip = region.startsWith("自治州", i) ? 3
                : region.startsWith("地区", i) ? 2
                : region.startsWith("盟", i) ? 1 : 1;
        String dist = region.substring(i + skip).trim();

        while (!dist.isEmpty()) {
            char c = dist.charAt(0);
            if (c == '下' || c == '辖' || c == '旗' || c == '属') dist = dist.substring(1).trim();
            else break;
        }

        int zzx = firstOf(dist, "自治县", "自治旗", "自治州");
        if (zzx >= 0) dist = dist.substring(0, zzx).trim();
        return dist;
    }

    private static String normCity(String s) {
        String[] ethnics = {"哈萨克", "维吾尔", "蒙古", "朝鲜", "土家", "布依", "回", "苗",
                "侗", "傣", "瑶", "壮", "彝", "羌", "傈僳", "拉祜", "佤", "藏", "白",
                "纳西", "景颇", "布朗", "阿昌", "怒", "普米", "德昂", "独龙", "畲", "京", "裕固"};
        for (String e : ethnics) {
            int j = s.indexOf(e);
            if (j > 0) return s.substring(0, j).trim();
        }
        return s;
    }

    private static int firstOf(String s, String... keys) {
        int best = -1;
        for (String k : keys) {
            int i = s.indexOf(k);
            if (i >= 0 && (best < 0 || i < best)) best = i;
        }
        return best;
    }
}
