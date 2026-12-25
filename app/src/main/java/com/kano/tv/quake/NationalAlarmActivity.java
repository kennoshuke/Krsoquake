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

public final class NationalAlarmActivity extends Activity {

    private static final int BG = 0xFF0B0B0F;
    private static final int BLUE = 0xFF4A90E2;
    private static final int WHITE = 0xFFF2F2F5;
    private static final int DIM = 0xFF8E8E99;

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
        TextView title = tv("国家应急警报", 32, true, BLUE);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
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
        if (selected) bg.setColor(0xFF2A2A2E);
        else {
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
        JSONArray w = WeatherHistory.load(this);
        List<JSONObject> rows = new ArrayList<JSONObject>();
        for (int i = w.length() - 1; i >= 0; i--) {
            JSONObject o = w.optJSONObject(i);
            if (o == null) continue;
            boolean seen = o.optBoolean("seen", false);
            if (tab == 0 && !seen) continue;
            rows.add(o);
        }
        if (rows.isEmpty()) {
            TextView empty = tv(tab == 0 ? "暂无收到的国家应急警报" : "暂无国家应急警报记录",
                    14, false, DIM);
            empty.setPadding(0, dp(30), 0, dp(10));
            listBox.addView(empty);
        } else {
            for (JSONObject o : rows) listBox.addView(card(o));
        }
    }

    private View card(final JSONObject o) {
        final String title = o.optString("title", "国家应急警报");
        final String level = o.optString("level", "");
        int lc = levelColor(level);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(0xFF16161E);
        bg.setStroke(dp(1), 0xFF2A2A38);
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        View strip = new View(this);
        GradientDrawable sb = new GradientDrawable();
        sb.setCornerRadii(new float[]{dp(14), dp(14), 0, 0, 0, 0, dp(14), dp(14)});
        sb.setColor(lc);
        strip.setBackground(sb);
        card.addView(strip, new LinearLayout.LayoutParams(dp(7), dp(86)));

        android.widget.ImageView icon = new android.widget.ImageView(this);
        int res = WeatherIcons.forType(o.optString("type", ""), level);
        if (res != 0) {
            icon.setImageResource(res);
        } else {
            icon.setImageResource(R.drawable.wm_warning);
            icon.setColorFilter(0xFF4A90E2);
        }
        icon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(156), dp(128));
        ilp.leftMargin = dp(12);
        card.addView(icon, ilp);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(10), dp(14), dp(10));
        TextView t = tv(title, 18, true, lc == 0xFFF9A825 ? Color.BLACK : WHITE);
        t.setMaxLines(2);
        body.addView(t);
        String sender = o.optString("sender", "");
        String eff = o.optString("effective", "");
        body.addView(tv("发布：" + sender + "    时间：" + eff, 12, false, DIM));
        body.addView(tv("影响区域：" + o.optString("area", ""), 13, false, 0xFFC7C7D1));
        card.addView(body, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView status = tv("回放", 13, true, BLUE);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable sb2 = new GradientDrawable();
        sb2.setCornerRadius(dp(10));
        sb2.setStroke(dp(1), BLUE);
        status.setBackground(sb2);
        card.addView(status, new LinearLayout.LayoutParams(-2, -2, 0));

        card.setFocusable(true);
        card.setClickable(true);
        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                GradientDrawable b = new GradientDrawable();
                b.setCornerRadius(dp(14));
                b.setColor(0xFF16161E);
                b.setStroke(dp(hasFocus ? 2 : 1), hasFocus ? 0xFFFFFFFF : 0xFF2A2A38);
                v.setBackground(b);
            }
        });
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent it = new Intent(NationalAlarmActivity.this, WeatherAlertActivity.class);
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    it.putExtra("title", title);
                    it.putExtra("area", o.optString("area", ""));
                    it.putExtra("sender", o.optString("sender", ""));
                    it.putExtra("type", o.optString("type", ""));
                    it.putExtra("level", o.optString("level", ""));
                    it.putExtra("effective", o.optString("effective", ""));
                    it.putExtra("description", o.optString("description", ""));
                    it.putExtra("img", "");
                    it.putExtra("sim", true); 
                    startActivity(it);
                } catch (Exception ignored) {}
            }
        });
        return card;
    }

    private static int levelColor(String level) {
        switch (level == null ? "" : level) {
            case "红": return 0xFFC62828;
            case "橙": return 0xFFEF6C00;
            case "黄": return 0xFFF9A825;
            case "蓝": return 0xFF1565C0;
            case "白": return 0xFF90A4AE;
            default: return 0xFF546E7A;
        }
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
