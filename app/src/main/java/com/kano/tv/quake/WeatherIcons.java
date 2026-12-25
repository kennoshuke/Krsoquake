package com.kano.tv.quake;

import java.util.HashMap;
import java.util.Map;

public final class WeatherIcons {
    private static final Map<String, Integer> MAP = new HashMap<String, Integer>();
    private static final Map<String, Integer> ANY = new HashMap<String, Integer>();
    static {
        MAP.put("严寒蓝", R.drawable.wi_01_blue);
        MAP.put("严寒黄", R.drawable.wi_01_yellow);
        MAP.put("严寒橙", R.drawable.wi_01_orange);
        MAP.put("低温蓝", R.drawable.wi_02_blue);
        MAP.put("低温黄", R.drawable.wi_02_yellow);
        MAP.put("低温橙", R.drawable.wi_02_orange);
        MAP.put("低温红", R.drawable.wi_02_red);
        MAP.put("低温凝冻蓝", R.drawable.wi_03_blue);
        MAP.put("低温凝冻黄", R.drawable.wi_03_yellow);
        MAP.put("低温凝冻橙", R.drawable.wi_03_orange);
        MAP.put("低温凝冻红", R.drawable.wi_03_red);
        MAP.put("冰冻黄", R.drawable.wi_04_yellow);
        MAP.put("冰冻橙", R.drawable.wi_04_orange);
        MAP.put("冰雹黄", R.drawable.wi_05_yellow);
        MAP.put("冰雹橙", R.drawable.wi_05_orange);
        MAP.put("冰雹红", R.drawable.wi_05_red);
        MAP.put("台风白", R.drawable.wi_06_white);
        MAP.put("台风蓝", R.drawable.wi_06_blue);
        MAP.put("台风黄", R.drawable.wi_06_yellow);
        MAP.put("台风橙", R.drawable.wi_06_orange);
        MAP.put("台风红", R.drawable.wi_06_red);
        MAP.put("地质灾害黄", R.drawable.wi_07_yellow);
        MAP.put("地质灾害红", R.drawable.wi_07_red);
        MAP.put("大雾蓝", R.drawable.wi_08_blue);
        MAP.put("大雾黄", R.drawable.wi_08_yellow);
        MAP.put("大雾橙", R.drawable.wi_08_orange);
        MAP.put("大雾红", R.drawable.wi_08_red);
        MAP.put("大风蓝", R.drawable.wi_09_blue);
        MAP.put("大风黄", R.drawable.wi_09_yellow);
        MAP.put("大风橙", R.drawable.wi_09_orange);
        MAP.put("大风红", R.drawable.wi_09_red);
        MAP.put("寒冷蓝", R.drawable.wi_10_blue);
        MAP.put("寒冷黄", R.drawable.wi_10_yellow);
        MAP.put("寒冷橙", R.drawable.wi_10_orange);
        MAP.put("寒冷红", R.drawable.wi_10_red);
        MAP.put("寒潮蓝", R.drawable.wi_11_blue);
        MAP.put("寒潮黄", R.drawable.wi_11_yellow);
        MAP.put("寒潮橙", R.drawable.wi_11_orange);
        MAP.put("寒潮红", R.drawable.wi_11_red);
        MAP.put("干旱蓝", R.drawable.wi_12_blue);
        MAP.put("干旱黄", R.drawable.wi_12_yellow);
        MAP.put("干旱橙", R.drawable.wi_12_orange);
        MAP.put("干旱红", R.drawable.wi_12_red);
        MAP.put("干热风黄", R.drawable.wi_13_yellow);
        MAP.put("干热风橙", R.drawable.wi_13_orange);
        MAP.put("干热风红", R.drawable.wi_13_red);
        MAP.put("强季风蓝", R.drawable.wi_14_blue);
        MAP.put("强季风黄", R.drawable.wi_14_yellow);
        MAP.put("强季风橙", R.drawable.wi_14_orange);
        MAP.put("强季风红", R.drawable.wi_14_red);
        MAP.put("强对流蓝", R.drawable.wi_15_blue);
        MAP.put("强对流黄", R.drawable.wi_15_yellow);
        MAP.put("强对流橙", R.drawable.wi_15_orange);
        MAP.put("强对流红", R.drawable.wi_15_red);
        MAP.put("强降温蓝", R.drawable.wi_16_blue);
        MAP.put("强降温黄", R.drawable.wi_16_yellow);
        MAP.put("强降温橙", R.drawable.wi_16_orange);
        MAP.put("强降雨蓝", R.drawable.wi_17_blue);
        MAP.put("强降雨黄", R.drawable.wi_17_yellow);
        MAP.put("强降雨橙", R.drawable.wi_17_orange);
        MAP.put("持续低温蓝", R.drawable.wi_18_blue);
        MAP.put("持续低温黄", R.drawable.wi_18_yellow);
        MAP.put("暴雨蓝", R.drawable.wi_19_blue);
        MAP.put("暴雨黄", R.drawable.wi_19_yellow);
        MAP.put("暴雨橙", R.drawable.wi_19_orange);
        MAP.put("暴雨红", R.drawable.wi_19_red);
        MAP.put("暴雪蓝", R.drawable.wi_20_blue);
        MAP.put("暴雪黄", R.drawable.wi_20_yellow);
        MAP.put("暴雪橙", R.drawable.wi_20_orange);
        MAP.put("暴雪红", R.drawable.wi_20_red);
        MAP.put("森林火险黄", R.drawable.wi_21_yellow);
        MAP.put("森林火险橙", R.drawable.wi_21_orange);
        MAP.put("森林火险红", R.drawable.wi_21_red);
        MAP.put("沙尘蓝", R.drawable.wi_22_blue);
        MAP.put("沙尘暴蓝", R.drawable.wi_23_blue);
        MAP.put("沙尘暴黄", R.drawable.wi_23_yellow);
        MAP.put("沙尘暴橙", R.drawable.wi_23_orange);
        MAP.put("沙尘暴红", R.drawable.wi_23_red);
        MAP.put("海上大风蓝", R.drawable.wi_24_blue);
        MAP.put("海上大风黄", R.drawable.wi_24_yellow);
        MAP.put("海上大风橙", R.drawable.wi_24_orange);
        MAP.put("海上大风红", R.drawable.wi_24_red);
        MAP.put("海上雷雨大风黄", R.drawable.wi_25_yellow);
        MAP.put("海上雷雨大风橙", R.drawable.wi_25_orange);
        MAP.put("海上雷雨大风红", R.drawable.wi_25_red);
        MAP.put("海区大雾黄", R.drawable.wi_26_yellow);
        MAP.put("海区大雾橙", R.drawable.wi_26_orange);
        MAP.put("海区大风黄", R.drawable.wi_27_yellow);
        MAP.put("海区大风橙", R.drawable.wi_27_orange);
        MAP.put("海区大风红", R.drawable.wi_27_red);
        MAP.put("灰霾黄", R.drawable.wi_28_yellow);
        MAP.put("道路结冰蓝", R.drawable.wi_29_blue);
        MAP.put("道路结冰黄", R.drawable.wi_29_yellow);
        MAP.put("道路结冰橙", R.drawable.wi_29_orange);
        MAP.put("道路结冰红", R.drawable.wi_29_red);
        MAP.put("降温蓝", R.drawable.wi_30_blue);
        MAP.put("降温黄", R.drawable.wi_30_yellow);
        MAP.put("降温橙", R.drawable.wi_30_orange);
        MAP.put("降温红", R.drawable.wi_30_red);
        MAP.put("雪灾橙", R.drawable.wi_31_orange);
        MAP.put("雪灾红", R.drawable.wi_31_red);
        MAP.put("雷暴黄", R.drawable.wi_32_yellow);
        MAP.put("雷暴橙", R.drawable.wi_32_orange);
        MAP.put("雷暴红", R.drawable.wi_32_red);
        MAP.put("雷暴大风蓝", R.drawable.wi_33_blue);
        MAP.put("雷暴大风黄", R.drawable.wi_33_yellow);
        MAP.put("雷暴大风橙", R.drawable.wi_33_orange);
        MAP.put("雷暴大风红", R.drawable.wi_33_red);
        MAP.put("雷电蓝", R.drawable.wi_34_blue);
        MAP.put("雷电黄", R.drawable.wi_34_yellow);
        MAP.put("雷电橙", R.drawable.wi_34_orange);
        MAP.put("雷电红", R.drawable.wi_34_red);
        MAP.put("雷雨大风蓝", R.drawable.wi_35_blue);
        MAP.put("雷雨大风黄", R.drawable.wi_35_yellow);
        MAP.put("雷雨大风橙", R.drawable.wi_35_orange);
        MAP.put("雷雨大风红", R.drawable.wi_35_red);
        MAP.put("雷雨强风黄", R.drawable.wi_36_yellow);
        MAP.put("雷雨强风橙", R.drawable.wi_36_orange);
        MAP.put("霜冻蓝", R.drawable.wi_37_blue);
        MAP.put("霜冻黄", R.drawable.wi_37_yellow);
        MAP.put("霜冻橙", R.drawable.wi_37_orange);
        MAP.put("霾橙", R.drawable.wi_38_orange);
        MAP.put("霾红", R.drawable.wi_38_red);
        MAP.put("高温蓝", R.drawable.wi_39_blue);
        MAP.put("高温黄", R.drawable.wi_39_yellow);
        MAP.put("高温橙", R.drawable.wi_39_orange);
        MAP.put("高温红", R.drawable.wi_39_red);
    }
    private WeatherIcons() {}

    public static int forType(String type, String level) {
        if (type == null || type.isEmpty()) return 0;
        String lv = level == null ? "" : level;
        Integer id = MAP.get(type + lv);
        if (id != null) return id;
        id = ANY.get(type);
        if (id != null) return id;
        for (Map.Entry<String, Integer> e : MAP.entrySet()) {
            if (e.getKey().startsWith(type)) return e.getValue();
        }

        if (!lv.isEmpty()) {
            for (Map.Entry<String, Integer> e : MAP.entrySet()) {
                String k = e.getKey();
                String base = k.substring(0, k.length() - 1);
                if (k.endsWith(lv) && type.contains(base)) return e.getValue();
            }
        }
        for (Map.Entry<String, Integer> e : MAP.entrySet()) {
            String k = e.getKey();
            String base = k.substring(0, k.length() - 1);
            if (type.contains(base)) return e.getValue();
        }
        for (Map.Entry<String, Integer> e : ANY.entrySet()) {
            if (type.contains(e.getKey())) return e.getValue();
        }
        return 0;
    }
}
