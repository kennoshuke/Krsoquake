package com.kano.tv.quake;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public final class HistoryActivity extends Activity {

    private static final int BG = 0xFF0B0B0F;
    private static final int BLUE = 0xFF4A90E2;
    private static final int WHITE = 0xFFF2F2F5;
    private static final int DIM = 0xFF8E8E99;
    private static final int PURPLE = 0xFF2A2950;
    private static final int YELLOW = 0xFFF5E600;

    private LinearLayout tabsRow;
    private LinearLayout listBox;
    private int tab = 0; 

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        reload();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(26), dp(22), dp(26), dp(30));
        scroll.addView(root);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = tv("←", 30, false, WHITE);
        back.setGravity(Gravity.CENTER);
        back.setPadding(0, 0, dp(14), 0);
        back.setFocusable(true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        header.addView(back);
        TextView title = tv("预警信息", 32, true, BLUE);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView nat = tv("国家应急警报", 15, true, BLUE);
        nat.setGravity(Gravity.CENTER);
        nat.setPadding(dp(14), dp(8), dp(14), dp(8));
        GradientDrawable nb = new GradientDrawable();
        nb.setCornerRadius(dp(12));
        nb.setStroke(dp(1), 0xFF4A90E2);
        nb.setColor(0x00000000);
        nat.setBackground(nb);
        nat.setFocusable(true);
        nat.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HistoryActivity.this, NationalAlarmActivity.class));
            }
        });
        header.addView(nat);
        root.addView(header);

        tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(-1, -2);
        trlp.topMargin = dp(18);
        root.addView(tabsRow, trlp);
        buildTabs();

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
        llp.topMargin = dp(16);
        root.addView(listBox, llp);

        setContentView(scroll);
    }

    private void buildTabs() {
        tabsRow.removeAllViews();
        tabsRow.addView(pill("收到的预警", tab == 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = dp(12);
        tabsRow.addView(pill("全部预警", tab == 1, 1), lp);
    }

    private TextView pill(String text, boolean selected, final int index) {
        TextView v = tv(text, 15, true, selected ? WHITE : 0xFF9A9AA5);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(26), dp(10), dp(26), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(22));
        if (selected) {
            bg.setColor(0xFF2A2A2E);
        } else {
            bg.setColor(0x00000000);
            bg.setStroke(dp(1), 0xFF3A3A44);
        }
        v.setBackground(bg);
        v.setFocusable(true);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                if (tab == index) return;
                tab = index;
                buildTabs();
                reload();
            }
        });
        return v;
    }

    private void reload() {
        listBox.removeAllViews();

        JSONArray arr = QuakeHistory.load(this);
        List<JSONObject> rows = new ArrayList<JSONObject>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;

            String rid = o.optString("id", "");
            if (o.optBoolean("sim", false) || rid.startsWith("sim-") || "test".equals(rid)) continue;
            boolean received = o.optBoolean("shown", false)
                    || o.optDouble("intensity", 0) >= 3;
            if (tab == 0 && !received) continue;
            rows.add(o);
        }
        Collections.sort(rows, new Comparator<JSONObject>() {
            @Override public int compare(JSONObject a, JSONObject b) {
                return Long.compare(b.optLong("shockMs"), a.optLong("shockMs"));
            }
        });
        if (rows.isEmpty()) {
            TextView empty = tv(tab == 0 ? "暂无收到的预警" : "暂无预警记录", 14, false, DIM);
            empty.setPadding(0, dp(30), 0, dp(10));
            listBox.addView(empty);
        } else {
            for (JSONObject o : rows) listBox.addView(quakeCard(o));
        }
    }

    private View quakeCard(final JSONObject o) {
        final String place = o.optString("place", "--");
        final double mag = o.optDouble("mag", 0);
        final double dist = o.optDouble("dist", 0);
        final double intensity = o.optDouble("intensity", 0);
        final int in = (int) Math.floor(intensity); 
        final int updates = o.optInt("updates", 1);
        final long shock = o.optLong("shockMs", 0);
        final String source = o.optString("source", "cea");

        final int cardColor = intensity >= 7 ? 0xFFC62828
                : intensity >= 5 ? 0xFFEF6C00
                : intensity >= 3 ? YELLOW
                : PURPLE;
        final int fg = (intensity >= 3 && intensity < 5) ? Color.BLACK : Color.WHITE;
        final int sub = (intensity >= 3 && intensity < 5) ? 0xCC000000 : 0xCCFFFFFF;

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(14), dp(18), dp(14));
        card.setBackground(round(cardColor, 16, 0x00000000, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(14);
        card.setLayoutParams(lp);

        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        cols.setGravity(Gravity.CENTER_VERTICAL);
        cols.addView(column("震中位置", place, null, fg, sub, 1.5f));
        cols.addView(divider(intensity >= 3 && intensity < 5 ? 0x33000000 : 0x33FFFFFF));
        cols.addView(column("预警震级", mag > 0 ? fmt1(mag) : "--", null, fg, sub, 1f));
        cols.addView(divider(intensity >= 3 && intensity < 5 ? 0x33000000 : 0x33FFFFFF));
        cols.addView(column("本地预测烈度", fmt1(intensity), feeling(intensity), fg, sub, 1.2f));
        card.addView(cols);

        TextView time = tv("发震时刻：" + formatTime(shock), 12, false, sub);
        time.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(12);
        card.addView(time, tlp);

        String distText;
        if (dist > 0) {
            distText = "震中距你：" + Math.round(dist) + "km"
                    + (intensity >= 1 ? "，当前位置" + feeling(intensity) : "，当前位置无感");
        } else if (intensity >= 1) {
            distText = "当前位置" + feeling(intensity);
        } else {
            distText = "震中较远，当前位置无感";
        }
        TextView distView = tv(distText, 12, false, sub);
        distView.setGravity(Gravity.CENTER);
        card.addView(distView);

        card.setFocusable(true);
        card.setClickable(true);
        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(round(cardColor, 16, hasFocus ? 0xFFFFFFFF : 0x00000000,
                        hasFocus ? 2 : 0));
            }
        });
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                QuakeEvent evt = new QuakeEvent(
                        o.optString("id", ""), updates, shock, shock,
                        o.optDouble("lat", 0), o.optDouble("lon", 0),
                        o.optDouble("depth", 0), mag, place, null,
                        o.optString("province", ""), source, "sim", "{}");
                double depth = o.optDouble("depth", 0);
                int cd = QuakeMath.theoreticalCountdownSeconds(dist, depth);
                if (cd <= 0) cd = Math.max(5, o.optInt("countdown", 30));
                AlertActivity.launch(HistoryActivity.this, evt, dist, intensity, cd);
            }
        });
        return card;
    }

    private LinearLayout column(String label, String value, String subText,
                                int fg, int sub, float weight) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        TextView l = tv(label, 12, false, sub);
        l.setGravity(Gravity.CENTER);
        TextView v = tv(value == null || value.isEmpty() ? "--" : value, 19, true, fg);
        v.setGravity(Gravity.CENTER);
        v.setMaxLines(2);
        col.addView(l);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, -2);
        vlp.topMargin = dp(4);
        col.addView(v, vlp);
        if (subText != null && !subText.isEmpty()) {
            TextView s = tv(subText, 13, true, fg);
            s.setGravity(Gravity.CENTER);
            col.addView(s);
        }
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, weight));
        return col;
    }

    private View divider(int color) {
        View v = new View(this);
        v.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(1), dp(52));
        lp.leftMargin = dp(8);
        lp.rightMargin = dp(8);
        v.setLayoutParams(lp);
        return v;
    }

    private static String feeling(double in) {
        if (in >= 7) return "强破坏";
        if (in >= 5) return "预估有破坏";
        if (in >= 3) return "强烈有感";
        if (in >= 1) return "轻微有感";
        return "无感";
    }

    private static String fmt1(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static String formatTime(long ms) {
        if (ms <= 0) return "--";
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        return f.format(new Date(ms));
    }

    private GradientDrawable round(int color, int radius, int strokeColor, int strokeWidth) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(radius));
        g.setColor(color);
        if (strokeWidth > 0) g.setStroke(dp(strokeWidth), strokeColor);
        return g;
    }

    private TextView tv(String s, int size, boolean bold, int color) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
