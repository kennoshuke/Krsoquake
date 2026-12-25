package com.kano.tv.quake;

import java.util.HashMap;
import java.util.Map;

public final class WeatherWatermarks {
    private static final Map<String, Integer> MAP = new HashMap<String, Integer>();
    static {
        MAP.put("严寒", R.drawable.wm_w_01);
        MAP.put("低温", R.drawable.wm_w_02);
        MAP.put("低温凝冻", R.drawable.wm_w_03);
        MAP.put("冰冻", R.drawable.wm_w_04);
        MAP.put("冰雹", R.drawable.wm_w_05);
        MAP.put("台风", R.drawable.wm_w_06);
        MAP.put("地质灾害", R.drawable.wm_w_07);
        MAP.put("大雾", R.drawable.wm_w_08);
        MAP.put("大风", R.drawable.wm_w_09);
        MAP.put("寒冷", R.drawable.wm_w_10);
        MAP.put("寒潮", R.drawable.wm_w_11);
        MAP.put("干旱", R.drawable.wm_w_12);
        MAP.put("干热风", R.drawable.wm_w_13);
        MAP.put("强季风", R.drawable.wm_w_14);
        MAP.put("强对流", R.drawable.wm_w_15);
        MAP.put("强降温", R.drawable.wm_w_16);
        MAP.put("强降雨", R.drawable.wm_w_17);
        MAP.put("持续低温", R.drawable.wm_w_18);
        MAP.put("暴雨", R.drawable.wm_w_19);
        MAP.put("暴雪", R.drawable.wm_w_20);
        MAP.put("森林火险", R.drawable.wm_w_21);
        MAP.put("沙尘", R.drawable.wm_w_22);
        MAP.put("沙尘暴", R.drawable.wm_w_23);
        MAP.put("海上大风", R.drawable.wm_w_24);
        MAP.put("海上雷雨大风", R.drawable.wm_w_25);
        MAP.put("海区大雾", R.drawable.wm_w_26);
        MAP.put("海区大风", R.drawable.wm_w_27);
        MAP.put("灰霾", R.drawable.wm_w_28);
        MAP.put("道路结冰", R.drawable.wm_w_29);
        MAP.put("降温", R.drawable.wm_w_30);
        MAP.put("雪灾", R.drawable.wm_w_31);
        MAP.put("雷暴", R.drawable.wm_w_32);
        MAP.put("雷暴大风", R.drawable.wm_w_33);
        MAP.put("雷电", R.drawable.wm_w_34);
        MAP.put("雷雨大风", R.drawable.wm_w_35);
        MAP.put("雷雨强风", R.drawable.wm_w_36);
        MAP.put("霜冻", R.drawable.wm_w_37);
        MAP.put("霾", R.drawable.wm_w_38);
        MAP.put("高温", R.drawable.wm_w_39);
    }
    private WeatherWatermarks() {}
    public static int forType(String type) {
        if (type == null || type.isEmpty()) return 0;
        Integer id = MAP.get(type);
        if (id != null) return id;
        for (Map.Entry<String, Integer> e : MAP.entrySet()) {
            if (type.contains(e.getKey())) return e.getValue();
        }
        return 0;
    }
}
