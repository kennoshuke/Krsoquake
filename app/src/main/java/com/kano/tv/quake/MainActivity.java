package com.kano.tv.quake;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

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

public final class MainActivity extends Activity {

    private static final int BRAND = 0xFF1976D2;        
    private static final int BRAND_LIGHT = 0xFF2196F3;  
    private static final int SIDEBAR = 0xFFF0F2F5;
    private static final int NAV_BG = 0xFFE0E3E8;
    private static final int NAV_HOVER = 0xFFC8CDD4;
    private static final int CONTENT = 0xFFF5F6F8;
    private static final int CARD = 0xFFFFFFFF;
    private static final int BORDER = 0xFFDDDDDD;
    private static final int TEXT = 0xFF333333;
    private static final int HINT = 0xFF666666;

    private static final String[] NAV_NAMES = {
            "首页", "地震预警记录", "地震情报", "国家应急警报记录", "参数设置", "软件参数"
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable ticker;

    private LinearLayout navBar;
    private FrameLayout contentBox;
    private TextView warnStatusText;
    private TextView clockText;
    private int current = 0;

    private int quakeTab = 0;   
    private int alarmTab = 0;

    private TextView locationText;
    private EditText locNameInput;
    private EditText lonInput;
    private EditText latInput;
    private EditText weatherAreaInput;
    private EditText intensityInput;
    private EditText nightIntensityInput;
    private TextView nightRangeValue;
    private EditText weatherLevelInput;
    private EditText odysphereTokenInput;

    private TextView soundValue;
    private TextView packValue;
    private TextView simSilentRangeValue;

    private static final int[][] NIGHT_PRESETS = {
            {22, 7}, {23, 7}, {21, 8}, {0, 6}, {22, 8}
    };

    private static final int[][] SIM_SILENT_PRESETS = {
            {0, 0}, {22, 7}, {23, 7}, {0, 6}, {21, 8}
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildShell();
        selectNav(0, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        A11yAutoEnable.enableIfPossible(this);
        refreshStatus();
        if (Prefs.serviceEnabled(this)) {
            try { QuakeEngine.start(this); } catch (Exception ignored) {}
        }
        if (ticker == null) {
            ticker = new Runnable() {
                @Override public void run() {
                    updateClock();
                    handler.postDelayed(this, 1000);
                }
            };
            handler.post(ticker);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (ticker != null) {
            handler.removeCallbacks(ticker);
            ticker = null;
        }
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(BRAND_LIGHT);
        topBar.setPadding(dp(24), 0, dp(24), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(56)));

        topBar.addView(text("卡诺数科地震预警信息服务平台（CN）", 19, true, Color.WHITE));

        TextView spacer = new TextView(this);
        topBar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView warnLabel = text("预警服务：", 14, false, Color.WHITE);
        topBar.addView(warnLabel);
        warnStatusText = text("连接中", 14, true, Color.WHITE);
        topBar.addView(warnStatusText);

        clockText = text("", 14, false, Color.WHITE);
        clockText.setPadding(dp(36), 0, 0, 0);
        topBar.addView(clockText);
        root.addView(topBar);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setBackgroundColor(SIDEBAR);
        side.setPadding(dp(8), dp(14), dp(8), dp(14));
        GradientDrawable sideBg = new GradientDrawable();
        sideBg.setColor(SIDEBAR);
        side.setBackground(sideBg);
        side.setLayoutParams(new LinearLayout.LayoutParams(dp(230), -1));

        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.VERTICAL);
        side.addView(navBar);
        body.addView(side);

        contentBox = new FrameLayout(this);
        contentBox.setBackgroundColor(CONTENT);
        body.addView(contentBox, new LinearLayout.LayoutParams(0, -1, 1f));

        root.addView(body);
        setContentView(root);

        buildNav();
        updateClock();
    }

    private void buildNav() {
        navBar.removeAllViews();
        for (int i = 0; i < NAV_NAMES.length; i++) {
            final int index = i;
            TextView item = text(NAV_NAMES[i], 19, true, TEXT);
            item.setGravity(Gravity.CENTER);
            item.setFocusable(true);
            item.setClickable(true);
            item.setPadding(dp(10), 0, dp(10), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
            lp.bottomMargin = dp(12);
            navBar.addView(item, lp);
            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean hasFocus) {
                    paintNav();
                }
            });
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selectNav(index, true);
                }
            });
        }
        paintNav();
    }

    private void paintNav() {
        for (int i = 0; i < navBar.getChildCount(); i++) {
            View v = navBar.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            TextView item = (TextView) v;
            boolean selected = i == current;
            boolean focused = item.hasFocus();
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(6));
            if (selected) {
                bg.setColor(BRAND);
                item.setTextColor(Color.WHITE);
                if (focused) bg.setStroke(dp(3), 0xFFFFFFFF);
            } else {
                bg.setColor(focused ? NAV_HOVER : NAV_BG);
                item.setTextColor(TEXT);
                if (focused) bg.setStroke(dp(3), BRAND);
            }
            item.setBackground(bg);
        }
    }

    private void selectNav(int index, boolean moveFocusIntoPage) {
        current = index;
        paintNav();
        contentBox.removeAllViews();
        contentBox.setBackgroundColor((index == 1 || index == 2 || index == 3) ? Color.WHITE : CONTENT);
        View page;
        switch (index) {
            case 0: page = homePage(); break;
            case 1: page = quakeRecordsPage(); break;
            case 2: page = intelPage(); break;
            case 3: page = alarmRecordsPage(); break;
            case 4: page = paramPage(); break;
            default: page = softwarePage(); break;
        }
        contentBox.addView(page);
        if (moveFocusIntoPage) {
            View first = findFirstFocusable(page);
            if (first != null) first.requestFocus();
        }
    }

    private View findFirstFocusable(View parent) {
        if (parent.isFocusable()) return parent;
        if (parent instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) parent;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = findFirstFocusable(g.getChildAt(i));
                if (f != null) return f;
            }
        }
        return null;
    }

    private View homePage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.HORIZONTAL);
        page.setPadding(dp(30), dp(20), dp(30), dp(20));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER);
        page.addView(left, new LinearLayout.LayoutParams(0, -1, 1.2f));

        left.addView(text("您好，欢迎使用", 30, true, BRAND_LIGHT));
        TextView line2 = text("地震预警信息平台", 30, true, BRAND_LIGHT);
        LinearLayout.LayoutParams l2p = new LinearLayout.LayoutParams(-2, -2);
        l2p.bottomMargin = dp(16);
        left.addView(line2, l2p);

        ImageView shield = new ImageView(this);
        shield.setImageResource(R.drawable.ref_shield);
        shield.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(190), dp(190));
        sp.bottomMargin = dp(14);
        left.addView(shield, sp);

        left.addView(text("⚡防震减灾，预警能救命⚡", 17, true, BRAND_LIGHT));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(dp(20), 0, 0, 0);
        page.addView(right, new LinearLayout.LayoutParams(0, -1, 1f));

        TextView title = text("接收消息统计", 24, true, 0xFF1565C0);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(10), 0, 0);
        right.addView(title);

        JSONArray q = QuakeHistory.load(this);
        int total = 0, shown = 0;
        for (int i = 0; i < q.length(); i++) {
            JSONObject o = q.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "");
            if (o.optBoolean("sim", false) || id.startsWith("sim-") || "test".equals(id)) continue;
            total++;
        }

        JSONArray recv = QuakeHistory.loadReceived(this);
        for (int i = 0; i < recv.length(); i++) {
            JSONObject o = recv.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "");
            if (o.optBoolean("sim", false) || id.startsWith("sim-") || "test".equals(id)) continue;
            shown++;
        }
        int national = 0;
        JSONArray w = WeatherHistory.load(this);
        for (int i = 0; i < w.length(); i++) if (w.optJSONObject(i) != null) national++;

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, 0, 1f);
        right.addView(grid, gp);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        grid.addView(row1, new LinearLayout.LayoutParams(-1, 0, 1f));
        row1.addView(statCell("历史地震预警记录", String.valueOf(total), 0xFFC8E6C9, 0xFF333333, false),
                new LinearLayout.LayoutParams(0, -1, 1f));
        row1.addView(statCell("收到的预警", String.valueOf(shown), 0xFFF8BBD0, 0xFF333333, true),
                new LinearLayout.LayoutParams(0, -1, 1f));

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        grid.addView(row2, new LinearLayout.LayoutParams(-1, 0, 1f));
        row2.addView(statCell("国家应急警报", String.valueOf(national), 0xFFBBDEFB, 0xFF333333, false),
                new LinearLayout.LayoutParams(0, -1, 1f));
        statCellService(row2);

        return page;
    }

    private View statCell(String label, String value, int circleBg, int fg, boolean right) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(right ? Gravity.END : Gravity.START);
        cell.setPadding(right ? 0 : dp(10), 0, right ? dp(10) : 0, 0);

        TextView num = text(value, 30, true, fg);
        num.setGravity(Gravity.CENTER);
        GradientDrawable oval = new GradientDrawable();
        oval.setShape(GradientDrawable.OVAL);
        oval.setColor(circleBg);
        oval.setStroke(dp(2), 0xFF333333);
        num.setBackground(oval);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(96), dp(96));
        cell.addView(num, np);

        TextView lab = text(label, 16, false, 0xFF222222);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(8);
        cell.addView(lab, lp);
        return cell;
    }

    private void statCellService(LinearLayout row2) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.END);
        cell.setPadding(0, 0, dp(10), 0);

        boolean on = Prefs.serviceEnabled(this);
        TextView num = text(on ? "运行" : "停止", 24, true, Color.WHITE);
        num.setGravity(Gravity.CENTER);
        GradientDrawable oval = new GradientDrawable();
        oval.setShape(GradientDrawable.OVAL);
        oval.setColor(on ? 0xFF4CAF50 : 0xFF9E9E9E);
        oval.setStroke(dp(2), Color.WHITE);
        num.setBackground(oval);
        cell.addView(num, new LinearLayout.LayoutParams(dp(96), dp(96)));

        TextView lab = text("预警服务", 16, false, 0xFF222222);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(8);
        cell.addView(lab, lp);
        row2.addView(cell, new LinearLayout.LayoutParams(0, -1, 1f));
    }

    private View quakeRecordsPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.WHITE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(26), dp(22), dp(26), dp(30));
        scroll.addView(root);

        root.addView(text("预警信息", 32, true, 0xFF1976D2));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(18);
        root.addView(tabs, tp);
        tabs.addView(tabPill("收到的预警", quakeTab == 0, new Runnable() {
            @Override public void run() {
                quakeTab = 0;
                selectNav(1, true);
            }
        }));
        TextView pill2 = tabPill("全部预警", quakeTab == 1, new Runnable() {
            @Override public void run() {
                quakeTab = 1;
                selectNav(1, true);
            }
        });
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(-2, dp(42));
        p2.leftMargin = dp(12);
        tabs.addView(pill2, p2);

        JSONArray arr = quakeTab == 0 ? QuakeHistory.loadReceived(this) : QuakeHistory.load(this);
        List<JSONObject> rows = new ArrayList<JSONObject>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "");
            if (o.optBoolean("sim", false) || id.startsWith("sim-") || "test".equals(id)) continue;
            rows.add(o);
        }
        Collections.sort(rows, new Comparator<JSONObject>() {
            @Override public int compare(JSONObject a, JSONObject b) {
                return Long.compare(b.optLong("shockMs"), a.optLong("shockMs"));
            }
        });

        TextView count = text("共 " + rows.size() + " 条", 13, false, 0xFF888888);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(14);
        cp.bottomMargin = dp(4);
        root.addView(count, cp);

        if (rows.isEmpty()) {
            TextView empty = text(quakeTab == 0 ? "暂无收到的预警" : "暂无预警记录", 16, false, 0xFF888888);
            empty.setPadding(0, dp(30), 0, 0);
            root.addView(empty);
        } else {
            for (JSONObject o : rows) root.addView(quakeCard(o));
        }
        return scroll;
    }

    private View quakeCard(final JSONObject o) {
        final String place = o.optString("place", "--");
        final double mag = o.optDouble("mag", 0);
        final double rawIn = o.optDouble("intensity", 0);
        final int in = (int) Math.floor(rawIn); 
        final double dist = o.optDouble("dist", 0);
        final long shock = o.optLong("shockMs", 0);
        final int cardColor = rawIn >= 7 ? 0xFFC62828
                : rawIn >= 5 ? 0xFFEF6C00
                : rawIn >= 3 ? 0xFFF5E600
                : 0xFF2A2950;
        final int fg = (rawIn >= 3 && rawIn < 5) ? Color.BLACK : Color.WHITE;
        final int sub = (rawIn >= 3 && rawIn < 5) ? 0xCC000000 : 0xCCFFFFFF;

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
        cols.addView(divider(rawIn >= 3 && rawIn < 5 ? 0x33000000 : 0x33FFFFFF));
        cols.addView(column("预警震级", mag > 0 ? fmt1(mag) : "--", null, fg, sub, 1f));
        cols.addView(divider(rawIn >= 3 && rawIn < 5 ? 0x33000000 : 0x33FFFFFF));
        cols.addView(column("本地预测烈度", fmt1(rawIn), feeling(rawIn), fg, sub, 1.2f));
        card.addView(cols);

        TextView time = text("发震时刻：" + formatTime(shock), 12, false, sub);
        time.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(12);
        card.addView(time, tlp);

        String distText;
        if (dist > 0) {
            distText = "震中距你：" + Math.round(dist) + "km"
                    + (rawIn >= 1 ? "，当前位置" + feeling(rawIn) : "，当前位置无感");
        } else if (rawIn >= 1) {
            distText = "当前位置" + feeling(rawIn);
        } else {
            distText = "震中较远，当前位置无感";
        }
        TextView distView = text(distText, 12, false, sub);
        distView.setGravity(Gravity.CENTER);
        card.addView(distView);

        card.setFocusable(true);
        card.setClickable(true);
        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(round(cardColor, 16, hasFocus ? 0xFF1976D2 : 0x00000000,
                        hasFocus ? 2 : 0));
            }
        });
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                QuakeEvent evt = new QuakeEvent(
                        o.optString("id", ""), o.optInt("updates", 1), shock, shock,
                        o.optDouble("lat", 0), o.optDouble("lon", 0),
                        o.optDouble("depth", 0), mag, place, null,
                        o.optString("province", ""), o.optString("source", "cea"), "sim", "{}");
                int cd = QuakeMath.theoreticalCountdownSeconds(dist, o.optDouble("depth", 0));
                if (cd <= 0) cd = Math.max(5, o.optInt("countdown", 30));
                AlertActivity.launch(MainActivity.this, evt, dist, rawIn, cd);
            }
        });
        return card;
    }

    private LinearLayout column(String label, String value, String subText,
                                int fg, int sub, float weight) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        TextView l = text(label, 12, false, sub);
        l.setGravity(Gravity.CENTER);
        TextView v = text(value == null || value.isEmpty() ? "--" : value, 19, true, fg);
        v.setGravity(Gravity.CENTER);
        v.setMaxLines(2);
        col.addView(l);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, -2);
        vlp.topMargin = dp(4);
        col.addView(v, vlp);
        if (subText != null && !subText.isEmpty()) {
            TextView s = text(subText, 13, true, fg);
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

    private View intelPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.WHITE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(26), dp(22), dp(26), dp(30));
        scroll.addView(root);

        root.addView(text("地震情报", 32, true, 0xFF1976D2));
        TextView sub = text("中国地震台网地震信息（cenc_eqlist）· 仅展示，不触发预警", 15, false, HINT);
        sub.setPadding(0, dp(8), 0, dp(6));
        root.addView(sub);

        TextView tokenState = text("数据来源：中国地震台网地震信息（WolfX）", 13, false, 0xFF888888);
        tokenState.setPadding(0, 0, 0, dp(14));
        root.addView(tokenState);

        JSONArray arr = QuakeIntelHistory.load(this);
        TextView count = text("共 " + arr.length() + " 条", 13, false, 0xFF888888);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.bottomMargin = dp(10);
        root.addView(count, cp);

        if (arr.length() == 0) {
            TextView empty = text("暂无地震情报", 16, false, 0xFF888888);
            empty.setPadding(0, dp(20), 0, 0);
            root.addView(empty);
        } else {
            for (int i = arr.length() - 1; i >= 0; i--) {
                root.addView(intelCard(arr.optJSONObject(i)));
            }
        }
        return scroll;
    }

    private View intelCard(JSONObject o) {
        if (o == null) return new View(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(0xFFFFFFFF);
        bg.setStroke(dp(1), BORDER);
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView place = text(o.optString("place", "--"), 17, true, 0xFF222222);
        place.setMaxLines(1);
        top.addView(place, new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(text("M" + fmt1(o.optDouble("mag", 0)), 18, true, 0xFF1976D2));
        card.addView(top);

        String dataType = o.optString("dataType", "");
        String type = o.optString("type", "");
        String line = formatTime(o.optLong("shockMs", 0)) + "  深度 "
                + fmt1(o.optDouble("depth", 0)) + "km";
        if (!dataType.isEmpty()) line += "  " + dataType;
        if (!type.isEmpty()) line += " [" + type + "]";
        TextView info = text(line, 13, false, HINT);
        info.setPadding(0, dp(6), 0, 0);
        card.addView(info);
        return card;
    }

    private View alarmRecordsPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.WHITE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(26), dp(22), dp(26), dp(30));
        scroll.addView(root);

        root.addView(text("国家应急警报", 32, true, 0xFF1976D2));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(18);
        root.addView(tabs, tp);
        tabs.addView(tabPill("收到的预警", alarmTab == 0, new Runnable() {
            @Override public void run() {
                alarmTab = 0;
                selectNav(2, true);
            }
        }));
        TextView pill2 = tabPill("全部预警", alarmTab == 1, new Runnable() {
            @Override public void run() {
                alarmTab = 1;
                selectNav(2, true);
            }
        });
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(-2, dp(42));
        p2.leftMargin = dp(12);
        tabs.addView(pill2, p2);

        JSONArray arr = alarmTab == 0 ? WeatherHistory.loadReceived(this) : WeatherHistory.load(this);
        List<JSONObject> rows = new ArrayList<JSONObject>();
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            rows.add(o);
        }

        TextView count = text("共 " + rows.size() + " 条", 13, false, 0xFF888888);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(14);
        cp.bottomMargin = dp(4);
        root.addView(count, cp);

        if (rows.isEmpty()) {
            TextView empty = text(alarmTab == 0 ? "暂无收到的国家应急警报" : "暂无国家应急警报记录",
                    16, false, 0xFF888888);
            empty.setPadding(0, dp(30), 0, 0);
            root.addView(empty);
        } else {
            for (JSONObject o : rows) root.addView(alarmCard(o));
        }
        return scroll;
    }

    private View alarmCard(final JSONObject o) {
        String level = o.optString("level", "");
        int lc = levelColor(level);
        String type = o.optString("type", "");

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        card.setBackground(round(Color.WHITE, 12, 0xFFE2E2E2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        ImageView icon = new ImageView(this);
        int res = WeatherIcons.forType(type, level);
        if (res != 0) {
            icon.setImageResource(res);
        } else {
            icon.setImageResource(R.drawable.wm_warning);
            icon.setColorFilter(0xFF1976D2);
        }
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(icon, new LinearLayout.LayoutParams(dp(156), dp(128)));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), 0, 0, 0);
        TextView title = text(o.optString("title", "国家应急警报"), 18, true, 0xFF222222);
        title.setMaxLines(2);
        body.addView(title);
        TextView line2 = text(o.optString("sender", "") + " | " + o.optString("effective", ""),
                13, false, 0xFF888888);
        line2.setPadding(0, dp(4), 0, 0);
        body.addView(line2);
        TextView line3 = text("影响区域：" + o.optString("area", ""), 13, false, 0xFF666666);
        line3.setPadding(0, dp(2), 0, 0);
        body.addView(line3);
        card.addView(body, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView replay = text("回放", 13, true, 0xFF4A90E2);
        replay.setGravity(Gravity.CENTER);
        replay.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable rb = new GradientDrawable();
        rb.setCornerRadius(dp(10));
        rb.setStroke(dp(1), 0xFF4A90E2);
        replay.setBackground(rb);
        card.addView(replay, new LinearLayout.LayoutParams(-2, -2));

        card.setFocusable(true);
        card.setClickable(true);
        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(round(Color.WHITE, 12, hasFocus ? 0xFF1976D2 : 0xFFE2E2E2,
                        hasFocus ? 2 : 1));
            }
        });
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent it = new Intent(MainActivity.this, WeatherAlertActivity.class);
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    it.putExtra("title", o.optString("title", ""));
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

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private TextView tabPill(String label, final boolean selected, final Runnable action) {
        TextView v = text(label, 16, true, selected ? Color.WHITE : 0xFF555555);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(24), 0, dp(24), 0);
        v.setBackground(focusBg(selected, false));
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean hasFocus) {
                view.setBackground(focusBg(selected, hasFocus));
            }
        });
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { action.run(); }
        });
        v.setLayoutParams(new LinearLayout.LayoutParams(-2, dp(42)));
        return v;
    }

    private GradientDrawable focusBg(boolean selected, boolean focused) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(22));
        if (selected) {
            bg.setColor(0xFF3A3A3F);
            if (focused) bg.setStroke(dp(2), 0xFF1976D2);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dp(focused ? 2 : 1), focused ? 0xFF1976D2 : 0xFFCCCCCC);
        }
        return bg;
    }

    private View paramPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        wrap.setPadding(dp(16), dp(24), dp(16), dp(24));
        scroll.addView(wrap);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(form, new LinearLayout.LayoutParams(dp(620), -2));

        form.addView(text("参数设置", 30, true, 0xFF1A1A1A));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.bottomMargin = dp(22);
        form.addView(new View(this), tp);

        form.addView(label("所在地（IP 定位自动填入，可手动修改）"));
        locationText = text(Prefs.locationName(this) + "  ·  " + Prefs.lon(this) + ", " + Prefs.lat(this),
                15, false, 0xFF555555);
        locationText.setPadding(dp(12), dp(8), dp(12), dp(8));
        form.addView(locationText, new LinearLayout.LayoutParams(-1, -2));
        TextView ipBtn = plainActionButton("IP 重新定位");
        ipBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(MainActivity.this, "正在定位…", Toast.LENGTH_SHORT).show();
                IpLocator.locateAsync(MainActivity.this, new IpLocator.Listener() {
                    @Override public void onLocated(boolean ok, String name, double lat, double lon) {
                        if (ok) {

                            locNameInput.setText(name);
                            lonInput.setText(String.valueOf(lon));
                            latInput.setText(String.valueOf(lat));
                            weatherAreaInput.setText(name);
                            locationText.setText(name + "  ·  " + lon + ", " + lat);
                            Prefs.setLocationLocked(MainActivity.this, false);
                            Toast.makeText(MainActivity.this, "定位成功：" + name, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(MainActivity.this, "IP 定位失败", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        });
        LinearLayout.LayoutParams iplp = new LinearLayout.LayoutParams(-1, dp(48));
        iplp.topMargin = dp(8);
        iplp.bottomMargin = dp(10);
        form.addView(ipBtn, iplp);

        locNameInput = addField(form, "所在地名称", Prefs.locationName(this));
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout lonCol = new LinearLayout(this);
        lonCol.setOrientation(LinearLayout.VERTICAL);
        lonCol.addView(label("经度"));
        lonInput = input(String.valueOf(Prefs.lon(this)));
        lonCol.addView(lonInput, new LinearLayout.LayoutParams(-1, dp(48)));
        ll.addView(lonCol, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout latCol = new LinearLayout(this);
        latCol.setOrientation(LinearLayout.VERTICAL);
        latCol.setPadding(dp(16), 0, 0, 0);
        latCol.addView(label("纬度"));
        latInput = input(String.valueOf(Prefs.lat(this)));
        latCol.addView(latInput, new LinearLayout.LayoutParams(-1, dp(48)));
        ll.addView(latCol, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
        llp.bottomMargin = dp(14);
        form.addView(ll, llp);

        weatherAreaInput = addField(form, "气象关注地区（省 市 县，可手动修改）",
                Prefs.weatherWatchDisplay(this));

        form.addView(label("预警触发本地烈度 · 白天（0 = 收到新鲜预警即弹窗）"));
        intensityInput = input(String.valueOf(Prefs.minIntensity(this)));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, dp(48));
        ip.bottomMargin = dp(14);
        form.addView(intensityInput, ip);

        form.addView(label("预警触发本地烈度 · 夜间"));
        nightIntensityInput = input(String.valueOf(Prefs.minIntensityNight(this)));
        LinearLayout.LayoutParams nip = new LinearLayout.LayoutParams(-1, dp(48));
        nip.bottomMargin = dp(14);
        form.addView(nightIntensityInput, nip);

        form.addView(label("夜间时段（点击切换）"));
        nightRangeValue = rangeSelector(Prefs.nightStartHour(this), Prefs.nightEndHour(this),
                NIGHT_PRESETS, false, null);
        LinearLayout.LayoutParams nrp = new LinearLayout.LayoutParams(-1, dp(48));
        nrp.bottomMargin = dp(14);
        form.addView(nightRangeValue, nrp);

        form.addView(label("气象最低等级（白/蓝/黄/橙/红）"));
        weatherLevelInput = addField(form, null, Prefs.weatherMinLevel(this));

        form.addView(label("odysphere API 鉴权 Token"));
        odysphereTokenInput = addField(form, null, Prefs.odysphereToken(this));
        TextView odyHint = text("wss://api.odysphere.tech/all 连接后 5 秒内发送；留空则不连接该源。保存后自动重连。",
                12, false, HINT);
        odyHint.setPadding(0, 0, 0, dp(6));
        form.addView(odyHint);

        TextView save = text("保存设置", 18, true, Color.WHITE);
        save.setGravity(Gravity.CENTER);
        save.setFocusable(true);
        save.setClickable(true);
        save.setBackground(round(BRAND, 4, BRAND, 0));
        save.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(round(hasFocus ? BRAND_LIGHT : BRAND, 4,
                        hasFocus ? 0xFFFFFFFF : BRAND, hasFocus ? 3 : 0));
            }
        });
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveParams(); }
        });
        form.addView(save, new LinearLayout.LayoutParams(-1, dp(52)));

        TextView remote = text("远程设置：http://" + HttpSettingsServer.getLocalIp()
                + ":" + Prefs.httpPort(this), 13, false, 0xFF888888);
        remote.setPadding(0, dp(12), 0, 0);
        form.addView(remote);

        return scroll;
    }

    private TextView plainActionButton(String label) {
        TextView b = text(label, 16, true, 0xFF1976D2);
        b.setGravity(Gravity.CENTER);
        b.setFocusable(true);
        b.setClickable(true);
        b.setBackground(round(0xFFFFFFFF, 6, 0xFF90CAF9, 1));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(round(hasFocus ? 0xFFE3F2FD : 0xFFFFFFFF, 6,
                        BRAND, hasFocus ? 3 : 1));
            }
        });
        return b;
    }

    private void saveParams() {
        Double lonv = parse(lonInput.getText().toString());
        Double latv = parse(latInput.getText().toString());
        Double intv = parse(intensityInput.getText().toString());
        if (latv == null || lonv == null || (latv == 0 && lonv == 0)) {
            Toast.makeText(this, "请输入有效经纬度", Toast.LENGTH_SHORT).show();
            return;
        }
        if (intv == null || intv < 0) {
            Toast.makeText(this, "请输入有效烈度阈值（0-12）", Toast.LENGTH_SHORT).show();
            return;
        }
        String wLevel = weatherLevelInput.getText().toString().trim();
        if (wLevel.isEmpty()) wLevel = "蓝";
        if (!wLevel.matches("[白蓝黄橙红]")) {
            Toast.makeText(this, "气象最低等级请填 白/蓝/黄/橙/红", Toast.LENGTH_SHORT).show();
            return;
        }
        Double nightIntv = nightIntensityInput == null ? null
                : parse(nightIntensityInput.getText().toString());
        if (nightIntv == null || nightIntv < 0) {
            Toast.makeText(this, "请输入有效夜间烈度阈值（0-12）", Toast.LENGTH_SHORT).show();
            return;
        }
        Prefs.setLocationName(this, locNameInput.getText().toString().trim());
        Prefs.setLocation(this, latv, lonv);

        String wArea = weatherAreaInput.getText().toString().trim();
        String[] tk = wArea.split("\\s+");
        if (tk.length >= 2) wArea = android.text.TextUtils.join("|", tk);
        String ipName = Prefs.ipDisplayName(this);
        if (!wArea.replace("|", "").equals(ipName)) {
            Prefs.setWeatherArea(this, wArea);
            Prefs.clearIpRegion(this);
        }
        Prefs.setLocationLocked(this, true); 
        Prefs.setMinIntensity(this, intv);
        Prefs.setMinIntensityNight(this, nightIntv);
        if (nightRangeValue != null && nightRangeValue.getTag() instanceof int[]) {
            int[] r = (int[]) nightRangeValue.getTag();
            Prefs.setNightRange(this, r[0], r[1]);
        }
        Prefs.setWeatherMinLevel(this, wLevel);
        if (odysphereTokenInput != null) {
            String tkn = odysphereTokenInput.getText().toString().trim();
            boolean changed = !tkn.equals(Prefs.odysphereToken(this));
            Prefs.setOdysphereToken(this, tkn);
            if (changed) QuakeEngine.restartOdysphere(this);
        }
        Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
    }

    private View softwarePage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        wrap.setPadding(dp(16), dp(24), dp(16), dp(24));
        scroll.addView(wrap);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(form, new LinearLayout.LayoutParams(dp(620), -2));

        form.addView(text("软件参数", 30, true, 0xFF1A1A1A));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, dp(20));
        form.addView(new View(this), tp);

        soundValue = checkRow(form, "预警音效（读秒/警报头/报数更新）", Prefs.soundEnabled(this));
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(-1, -2);
        c1.bottomMargin = dp(14);
        soundValue.setLayoutParams(c1);

        packValue = packSelector(form);
        LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(-1, dp(48));
        c2.bottomMargin = dp(22);
        packValue.setLayoutParams(c2);

        TextView simSilent = checkRow(form, "模拟 / 回放预警静音（关闭则允许出声）",
                Prefs.simSilentEnabled(this));
        LinearLayout.LayoutParams c3 = new LinearLayout.LayoutParams(-1, -2);
        c3.bottomMargin = dp(10);
        simSilent.setLayoutParams(c3);

        form.addView(label("静音时段（点击切换，全天 = 始终静音）"));
        simSilentRangeValue = rangeSelector(Prefs.simSilentStartHour(this),
                Prefs.simSilentEndHour(this), SIM_SILENT_PRESETS, true, new Runnable() {
                    @Override public void run() {
                        int[] r = (int[]) simSilentRangeValue.getTag();
                        Prefs.setSimSilentRange(MainActivity.this, r[0], r[1]);
                    }
                });
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(-1, dp(48));
        srp.bottomMargin = dp(24);
        form.addView(simSilentRangeValue, srp);

        TextView restart = text("立即重新校时 / 重连数据源", 17, true, Color.WHITE);
        restart.setGravity(Gravity.CENTER);
        restart.setFocusable(true);
        restart.setClickable(true);
        restart.setBackground(round(BRAND, 4, BRAND, 0));
        restart.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(round(hasFocus ? BRAND_LIGHT : BRAND, 4,
                        hasFocus ? 0xFFFFFFFF : BRAND, hasFocus ? 3 : 0));
            }
        });
        restart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    QuakeEngine.stop(MainActivity.this);
                    QuakeEngine.start(MainActivity.this);
                    Toast.makeText(MainActivity.this, "已重新连接数据源", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "重连失败：" + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        form.addView(restart, new LinearLayout.LayoutParams(-1, dp(50)));

        LinearLayout remote = whiteCard();
        remote.addView(text("虚拟遥控", 16, true, TEXT));
        remote.addView(hint("通过本机 6095 遥控服务控制电视；熄屏时按「电源」可唤醒。"));
        remoteRow(remote, new String[][]{{"电源", "power"}, {"主页", "home"}, {"返回", "back"}});
        remoteRow(remote, new String[][]{null, {"↑", "up"}, null});
        remoteRow(remote, new String[][]{{"←", "left"}, {"确认", "enter"}, {"→", "right"}});
        remoteRow(remote, new String[][]{null, {"↓", "down"}, null});
        remoteRow(remote, new String[][]{{"音量 +", "volumeup"}, {"音量 -", "volumedown"}, {"菜单", "menu"}});
        form.addView(remote);

        View sep = new View(this);
        sep.setBackgroundColor(0xFFDDDDDD);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(-1, dp(1));
        sepLp.topMargin = dp(24);
        sepLp.bottomMargin = dp(18);
        form.addView(sep, sepLp);

        form.addView(text("卡诺数科地震预警信息服务平台 v1.1.0", 15, false, 0xFF333333));
        form.addView(spaced("预警源：中国地震预警网 / 大陆地震预警网 / ICL / CWA / 自然灾害动态风险预警平台"));
        form.addView(spaced("时间校准：网络时间；音效：CEA 标准音 / ICL MCL 读秒 / vivo 天气音 / 小米 MIUI 音"));
        form.addView(spaced("⚡防震减灾，预警能救命"));
        return scroll;
    }

    private static final String[] AUDIO_PACKS = {"cea", "icl", "vivo", "xiaomi"};

    private static String audioPackLabel(String p) {
        if ("icl".equals(p)) return "ICL MCL 读秒";
        if ("vivo".equals(p)) return "vivo 天气音";
        if ("xiaomi".equals(p)) return "小米 MIUI 音";
        return "CEA 标准音";
    }

    private static String packText(String p) {
        return "预警音效包：" + audioPackLabel(p) + "（点击切换）";
    }

    private TextView packSelector(LinearLayout parent) {
        final TextView v = text(packText(Prefs.audioPack(this)), 17, false, 0xFF1A1A1A);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(dp(12), 0, dp(12), 0);
        v.setBackground(round(CARD, 4, 0xFFAAAAAA, 1));
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean hasFocus) {
                view.setBackground(round(CARD, 4, hasFocus ? BRAND : 0xFFAAAAAA, hasFocus ? 3 : 1));
            }
        });
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                String cur = Prefs.audioPack(MainActivity.this);
                int idx = 0;
                for (int i = 0; i < AUDIO_PACKS.length; i++) {
                    if (AUDIO_PACKS[i].equals(cur)) { idx = i; break; }
                }
                String next = AUDIO_PACKS[(idx + 1) % AUDIO_PACKS.length];
                Prefs.setAudioPack(MainActivity.this, next);
                AlertSound.preparePack(MainActivity.this);
                v.setText(packText(next));
            }
        });
        parent.addView(v);
        return v;
    }

    private TextView rangeSelector(int startHour, int endHour, final int[][] presets,
                                   final boolean allDay, final Runnable onChanged) {
        final TextView v = text(rangeLabel(startHour, endHour, allDay), 17, false, 0xFF1A1A1A);
        v.setTag(new int[]{startHour, endHour});
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(dp(12), 0, dp(12), 0);
        v.setBackground(round(CARD, 4, 0xFFAAAAAA, 1));
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean hasFocus) {
                view.setBackground(round(CARD, 4, hasFocus ? BRAND : 0xFFAAAAAA, hasFocus ? 3 : 1));
            }
        });
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                int[] cur = (int[]) view.getTag();
                int idx = findPreset(presets, cur[0], cur[1]);
                int[] next = presets[(idx + 1) % presets.length];
                view.setTag(next);
                ((TextView) view).setText(rangeLabel(next[0], next[1], allDay));
                if (onChanged != null) onChanged.run();
            }
        });
        return v;
    }

    private static int findPreset(int[][] presets, int s, int e) {
        for (int i = 0; i < presets.length; i++) {
            if (presets[i][0] == s && presets[i][1] == e) return i;
        }
        return 0;
    }

    private static String rangeLabel(int s, int e, boolean allDay) {
        if (s == e) return allDay ? "全天" : "不启用";
        return pad2(s) + ":00 - " + pad2(e) + ":00";
    }

    private static String pad2(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    private void remoteRow(LinearLayout parent, String[][] cells) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = dp(8);
        parent.addView(row, rp);
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] == null) {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                continue;
            }
            TextView b = remoteKey(cells[i][0], cells[i][1]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            if (i > 0) lp.leftMargin = dp(8);
            row.addView(b, lp);
        }
    }

    private TextView remoteKey(String label, final String key) {
        TextView b = text(label, 16, true, 0xFF1976D2);
        b.setGravity(Gravity.CENTER);
        b.setFocusable(true);
        b.setClickable(true);
        b.setBackground(round(CARD, 6, 0xFFCCCCCC, 1));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(round(hasFocus ? 0xFFE3F2FD : CARD, 6,
                        hasFocus ? BRAND : 0xFFCCCCCC, hasFocus ? 2 : 1));
            }
        });
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                TvRemote.sendKey(MainActivity.this, key);
            }
        });
        return b;
    }

    private TextView checkRow(LinearLayout parent, String label, boolean checked) {
        TextView v = text((checked ? "☑ " : "☐ ") + label, 17, false, 0xFF1A1A1A);
        v.setPadding(dp(6), dp(10), dp(6), dp(10));
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean hasFocus) {
                view.setBackground(round(0x00000000, 4, hasFocus ? BRAND : 0x00000000, hasFocus ? 2 : 0));
            }
        });
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                TextView tv = (TextView) view;
                String s = tv.getText().toString();
                String plain = s.substring(2);
                boolean nowChecked = s.startsWith("☐");
                tv.setText((nowChecked ? "☑ " : "☐ ") + plain);
                if (plain.startsWith("预警音效")) {
                    Prefs.setSoundEnabled(MainActivity.this, nowChecked);
                } else if (plain.startsWith("模拟 / 回放")) {
                    Prefs.setSimSilentEnabled(MainActivity.this, nowChecked);
                }
            }
        });
        parent.addView(v);
        return v;
    }

    private TextView spaced(String s) {
        TextView v = text(s, 13, false, 0xFF666666);
        v.setPadding(0, dp(6), 0, 0);
        return v;
    }

    private LinearLayout whiteCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(CARD);
        bg.setStroke(dp(1), BORDER);
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView hint(String s) {
        TextView v = text(s, 12, false, HINT);
        v.setPadding(0, dp(6), 0, dp(2));
        return v;
    }

    private TextView label(String s) {
        TextView v = text(s, 16, false, 0xFF222222);
        v.setPadding(0, dp(8), 0, dp(6));
        return v;
    }

    private EditText addField(LinearLayout parent, String name, String value) {
        if (name != null) parent.addView(label(name));
        EditText input = input(value);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.bottomMargin = dp(14);
        parent.addView(input, lp);
        return input;
    }

    private EditText input(String value) {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextSize(17);
        input.setTextColor(0xFF1A1A1A);
        input.setHintTextColor(0xFF999999);
        input.setText(value == null ? "" : value);
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setBackground(round(CARD, 4, 0xFFAAAAAA, 1));
        input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(round(CARD, 4, hasFocus ? BRAND : 0xFFAAAAAA, hasFocus ? 3 : 1));
            }
        });
        return input;
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(radiusDp));
        g.setColor(color);
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    private static int levelColor(String level) {
        switch (level == null ? "" : level) {
            case "红": return 0xFFF44336;
            case "橙": return 0xFFFF9800;
            case "黄": return 0xFFFFEB3B;
            case "蓝": return 0xFF2196F3;
            case "白": return 0xFFB0BEC5;
            default: return 0xFF9E9E9E;
        }
    }

    private void refreshStatus() {
        if (warnStatusText == null) return;
        warnStatusText.setText(Prefs.serviceEnabled(this) ? "运行中" : "已停止");
    }

    private void updateClock() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        if (clockText != null) clockText.setText(f.format(new Date()));
    }

    private static String formatTime(long ms) {
        if (ms <= 0) return "--";
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("GMT+08:00"));
        return f.format(new Date(ms));
    }

    private static String fmt1(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static String feeling(double in) {
        if (in >= 7) return "强破坏";
        if (in >= 5) return "预估有破坏";
        if (in >= 3) return "强烈有感";
        if (in >= 1) return "轻微有感";
        return "无感";
    }

    private Double parse(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return null; }
    }

    private TextView text(String s, int size, boolean bold, int color) {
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
