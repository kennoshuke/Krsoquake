package com.kano.tv.quake;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public final class WeatherAlertActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable closeRunnable;
    private static volatile boolean visible;

    public static boolean isVisible() {
        return visible;
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        visible = false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        NightAutoSleep.onAlertStarted();
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            try { setShowWhenLocked(true); setTurnScreenOn(true); } catch (Exception ignored) {}
        }

        Intent i = getIntent();
        String alarmTitle = i.getStringExtra("title");
        String area = i.getStringExtra("area");
        String sender = i.getStringExtra("sender");
        boolean sim = i.getBooleanExtra("sim", false);
        String sourceName = i.getStringExtra("source");
        if (sourceName == null || sourceName.isEmpty()) sourceName = sender;
        String picture = i.getStringExtra("picture");
        if (picture == null || picture.isEmpty()) picture = pictureForType(i.getStringExtra("type"));
        Bitmap panelBmp = null;
        boolean hasPicture = false;
        String type = i.getStringExtra("type");
        String level = i.getStringExtra("level");
        String eff = i.getStringExtra("effective");
        String desc = i.getStringExtra("description");
        String img = i.getStringExtra("img");
        if (type == null || type.isEmpty()) type = "气象灾害";
        if (level == null) level = "";

        String state = i.getStringExtra("state");
        if (state == null || state.isEmpty()) {
            String t = alarmTitle == null ? "" : alarmTitle;
            if (t.contains("解除") && (t.contains("预警") || t.contains("告"))) state = "lifted";
            else if (t.contains("继续发布") || t.contains("更新")) state = "update";
            else state = "";
        }

        int base = levelColor(level);
        int fg = onLevelTextColor(level);
        int dim = ("黄".equals(level) || "白".equals(level)) ? 0xCC000000 : 0xCCFFFFFF;

        FrameLayout root = new FrameLayout(this);
        root.setBackground(bg(base));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(48), dp(24), dp(48), 0);
        TextView title = tv("国家应急警报", 24, true, fg);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        FrameLayout iconWrap = new FrameLayout(this);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER);
        iconWrap.addView(icon, ilp);
        TextView fallback = tv("警", 24, true, fg);
        fallback.setGravity(Gravity.CENTER);
        GradientDrawable fbBg = new GradientDrawable();
        fbBg.setCornerRadius(dp(12));
        fbBg.setColor(0x33FFFFFF);
        fallback.setBackground(fbBg);
        iconWrap.addView(fallback, new FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER));
        top.addView(iconWrap, new LinearLayout.LayoutParams(dp(64), dp(64)));

        if (state != null && !state.isEmpty()) {
            TextView badge = tv("update".equals(state) ? "更新" : "解除", 13, true, Color.WHITE);
            badge.setGravity(Gravity.CENTER);
            GradientDrawable bdg = new GradientDrawable();
            bdg.setCornerRadius(dp(10));
            bdg.setColor("update".equals(state) ? 0xFF1976D2 : 0xFF757575);
            bdg.setStroke(dp(1), 0xFFFFFFFF);
            badge.setBackground(bdg);
            badge.setPadding(dp(10), dp(2), dp(10), dp(2));
            FrameLayout.LayoutParams blob = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            iconWrap.addView(badge, blob);
        }

        TextView close = tv("×", 36, false, dim);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(18), 0, dp(6), 0);
        close.setFocusable(true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(close);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(56), dp(92), dp(56), dp(16));

        int lFg = hasPicture ? Color.WHITE : fg;
        int lDim = hasPicture ? 0xCCFFFFFF : dim;
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER);
        TextView typeText = tv(type, type.length() > 6 ? 38 : 50, true, lFg);
        typeText.setGravity(Gravity.CENTER);
        TextView levelText = tv(level.isEmpty() ? "气象灾害预警" : level + "色预警", 30, true, lFg);
        levelText.setGravity(Gravity.CENTER);
        TextView areaText = tv(area == null || area.isEmpty() ? "--" : area, 22, true, lFg);
        areaText.setGravity(Gravity.CENTER);
        areaText.setMaxLines(2);
        TextView source = tv("消息来源：" + (sourceName == null || sourceName.isEmpty() ? "--" : sourceName),
                13, false, lDim);
        source.setGravity(Gravity.CENTER);
        left.addView(typeText);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
        llp.topMargin = dp(6);
        left.addView(levelText, llp);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.topMargin = dp(22);
        left.addView(areaText, alp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.topMargin = dp(22);
        left.addView(source, slp);

        FrameLayout leftPanel = new FrameLayout(this);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setCornerRadius(dp(18));
        leftPanel.setBackground(panelBg);
        if (Build.VERSION.SDK_INT >= 21) leftPanel.setClipToOutline(true);
        if (panelBmp != null) {
            ImageView photo = new ImageView(this);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setImageBitmap(panelBmp);
            leftPanel.addView(photo, new FrameLayout.LayoutParams(-1, -1));
            View scrim = new View(this);
            GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x66000000, 0xB3000000, 0xE6000000});
            scrim.setBackground(sg);
            leftPanel.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        }
        leftPanel.addView(left, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(gridCard("☁", "预警类型", type, fg, dim, 20),
                new LinearLayout.LayoutParams(0, dp(86), 1f));
        LinearLayout.LayoutParams g1 = new LinearLayout.LayoutParams(0, dp(86), 1f);
        g1.leftMargin = dp(10);
        row1.addView(gridCard("⚠", "预警等级", level.isEmpty() ? "--" : level + "色预警",
                fg, dim, 20), g1);
        right.addView(row1, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(gridCardMarquee("◎", "发布机构", sender == null ? "--" : sender, fg, dim,
                        sender != null && sender.length() > 8 ? 18 : 20),
                new LinearLayout.LayoutParams(0, dp(86), 1f));
        LinearLayout.LayoutParams g2 = new LinearLayout.LayoutParams(0, dp(86), 1f);
        g2.leftMargin = dp(10);
        row2.addView(gridCard("◷", "发布时间", eff == null ? "--" : eff, fg, dim, 18), g2);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(-1, -2);
        r2lp.topMargin = dp(8);
        right.addView(row2, r2lp);

        LinearLayout areaCard = new LinearLayout(this);
        areaCard.setOrientation(LinearLayout.VERTICAL);
        areaCard.setPadding(dp(16), dp(10), dp(16), dp(10));
        areaCard.setBackground(round(0x40000000, 16));
        areaCard.addView(tv("⊙  影响区域", 14, false, dim));
        int areaSize = area == null ? 20 : (area.length() > 20 ? 16 : (area.length() > 12 ? 18 : 20));
        TextView areaValue = tv(area == null || area.isEmpty() ? "--" : area, areaSize, true, fg);
        areaValue.setMaxLines(2);
        areaValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        areaValue.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams avlp = new LinearLayout.LayoutParams(-1, -2);
        avlp.topMargin = dp(4);
        areaCard.addView(areaValue, avlp);
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(-1, -2);
        aclp.topMargin = dp(8);
        right.addView(areaCard, aclp);

        LinearLayout detailCard = new LinearLayout(this);
        detailCard.setOrientation(LinearLayout.VERTICAL);
        detailCard.setPadding(dp(16), dp(10), dp(16), dp(10));
        detailCard.setBackground(round(0x40000000, 16));
        detailCard.addView(tv("预警详情", 13, true, dim));
        ScrollView scroll = new ScrollView(this);
        TextView detail = tv(desc == null ? "" : desc, 15, false, fg);
        detail.setLineSpacing(dp(3), 1f);
        scroll.addView(detail, new ScrollView.LayoutParams(-1, -2));
        LinearLayout.LayoutParams dilp = new LinearLayout.LayoutParams(-1, 0, 1f);
        dilp.topMargin = dp(6);
        detailCard.addView(scroll, dilp);
        LinearLayout.LayoutParams dclp = new LinearLayout.LayoutParams(-1, 0, 1f);
        dclp.topMargin = dp(8);
        right.addView(detailCard, dclp);

        content.addView(leftPanel, new LinearLayout.LayoutParams(0, -1, 1f));

        FrameLayout rightPanel = new FrameLayout(this);
        ImageView rightWm = new ImageView(this);
        rightWm.setImageResource(watermarkForType(type));
        rightWm.setScaleType(ImageView.ScaleType.FIT_CENTER);
        rightWm.setAlpha(0.12f);
        rightPanel.addView(rightWm, new FrameLayout.LayoutParams(
                dp(460), dp(460), Gravity.CENTER));
        rightPanel.addView(right, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, -1, 1.08f);
        rlp.leftMargin = dp(40);
        content.addView(rightPanel, rlp);

        root.addView(content, new FrameLayout.LayoutParams(-1, -1));
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        setContentView(root);

        if (!sim) {
            String t = alarmTitle == null || alarmTitle.isEmpty() ? (type + "预警") : alarmTitle;
            String e = eff == null ? "" : eff;
            WeatherHistory.record(this, t, area, sender, type, level, e, desc);
            WeatherHistory.markShown(this, t, e);

            WeatherHistory.recordReceived(this, t, area, sender, type, level, e, desc);
            AlertSound.playWeather(this);
        } else if (!Prefs.simSilentNow(this)) {

            AlertSound.playWeather(this);
        }
        loadIcon(icon, fallback, img, type, level);

        closeRunnable = new Runnable() {
            @Override public void run() { if (!isFinishing()) finish(); }
        };
        handler.postDelayed(closeRunnable, 60000);
    }

    private LinearLayout gridCardMarquee(String icon, String label, String value,
                                         int fg, int dim, int valueSize) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(10), dp(16), dp(10));
        card.setBackground(round(0x40000000, 16));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(tv(icon, 15, false, dim));
        TextView l = tv(label, 13, false, dim);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
        llp.leftMargin = dp(8);
        head.addView(l, llp);
        card.addView(head);
        final TextView v = tv(value == null || value.isEmpty() ? "--" : value, valueSize, true, fg);
        v.setSingleLine(true);
        v.setHorizontallyScrolling(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        v.setMarqueeRepeatLimit(-1);
        v.setSelected(true);
        v.setGravity(Gravity.BOTTOM);
        v.setIncludeFontPadding(false);
        v.post(new Runnable() {
            @Override public void run() { v.setSelected(true); }
        });
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, 0, 1f);
        vlp.topMargin = dp(4);
        card.addView(v, vlp);
        return card;
    }

    private LinearLayout gridCard(String icon, String label, String value,
                                  int fg, int dim, int valueSize) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(10), dp(16), dp(10));
        card.setBackground(round(0x40000000, 16));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(tv(icon, 15, false, dim));
        TextView l = tv(label, 13, false, dim);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
        llp.leftMargin = dp(8);
        head.addView(l, llp);
        card.addView(head);
        TextView v = tv(value == null || value.isEmpty() ? "--" : value, valueSize, true, fg);
        v.setMaxLines(2);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, 0, 1f);
        vlp.topMargin = dp(4);
        card.addView(v, vlp);
        return card;
    }

    private Bitmap loadAssetBitmap(String asset) {
        InputStream in = null;
        try {
            in = getAssets().open(asset);
            return BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    private View buildPip(String asset, String type) {
        if (asset == null || asset.isEmpty()) return null;
        try {
            InputStream in = getAssets().open(asset);
            Bitmap bmp = BitmapFactory.decodeStream(in);
            in.close();
            if (bmp == null) return null;

            FrameLayout frame = new FrameLayout(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor(0x33FFFFFF);
            bg.setStroke(dp(2), 0x66FFFFFF);
            frame.setBackground(bg);
            frame.setPadding(dp(4), dp(4), dp(4), dp(4));

            ImageView img = new ImageView(this);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setImageBitmap(bmp);
            GradientDrawable imgBg = new GradientDrawable();
            imgBg.setCornerRadius(dp(10));
            img.setBackground(imgBg);
            if (Build.VERSION.SDK_INT >= 21) img.setClipToOutline(true);
            frame.addView(img, new FrameLayout.LayoutParams(-1, -1));

            TextView label = tv(type + " · 现场示意", 12, true, Color.WHITE);
            GradientDrawable lbg = new GradientDrawable();
            lbg.setCornerRadius(dp(8));
            lbg.setColor(0x99000000);
            label.setBackground(lbg);
            label.setPadding(dp(8), dp(3), dp(8), dp(3));
            FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(-2, -2,
                    Gravity.BOTTOM | Gravity.START);
            llp.leftMargin = dp(10);
            llp.bottomMargin = dp(10);
            frame.addView(label, llp);
            return frame;
        } catch (Exception e) {
            return null;
        }
    }

    private static int watermarkForType(String type) {
        int special = WeatherWatermarks.forType(type);
        if (special != 0) return special;
        String t = type == null ? "" : type;
        if (t.contains("内涝") || t.contains("洪水")) return R.drawable.wm_flood;
        if (t.contains("暴雨") || t.contains("山洪") || t.contains("强降雨")) return R.drawable.wm_rain;
        if (t.contains("降雪") || t.contains("暴雪") || t.contains("道路结冰")
                || t.contains("寒潮") || t.contains("低温") || t.contains("冰冻")
                || t.contains("霜冻") || t.contains("雪灾")) return R.drawable.wm_snow;
        if (t.contains("大风") || t.contains("台风") || t.contains("强对流")
                || t.contains("季风")) return R.drawable.wm_wind;
        if (t.contains("高温") || t.contains("干旱") || t.contains("干热风")) return R.drawable.wm_heat;
        if (t.contains("大雾") || t.contains("霾") || t.contains("沙尘")) return R.drawable.wm_fog;
        if (t.contains("雷电") || t.contains("雷暴") || t.contains("冰雹")) return R.drawable.wm_thunder;
        if (t.contains("森林火险") || t.contains("山火")) return R.drawable.wm_fire;
        if (t.contains("滑坡") || t.contains("泥石流") || t.contains("地质灾害")) return R.drawable.wm_landslide;
        return R.drawable.wm_warning;
    }

    public static String pictureForType(String type) {
        String t = type == null ? "" : type;
        if (t.contains("道路结冰") || t.contains("暴雪") || t.contains("降雪")
                || t.contains("寒潮") || t.contains("低温") || t.contains("冰冻")) {
            return "disaster/snow.jpg";
        }
        if (t.contains("暴雨") || t.contains("内涝") || t.contains("洪水")) {
            return "disaster/flood.jpg";
        }
        if (t.contains("滑坡") || t.contains("泥石流") || t.contains("地质灾害")) {
            return "disaster/mudslide.jpg";
        }
        if (t.contains("山火") || t.contains("森林火险")) {
            return "disaster/fire.jpg";
        }
        return "";
    }

    private void loadIcon(final ImageView icon, final TextView fallback, final String url,
                          final String type, final String level) {
        Bitmap local = loadLocalIcon(type, level);
        if (local != null) {
            icon.setImageBitmap(local);
            fallback.setVisibility(View.GONE);
            return;
        }
        if (url == null || url.isEmpty()) return;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                    conn.setConnectTimeout(5000);
                    conn.setReadTimeout(5000);
                    InputStream in = conn.getInputStream();
                    final Bitmap bmp = BitmapFactory.decodeStream(in);
                    in.close();
                    if (bmp != null) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                icon.setImageBitmap(bmp);
                                fallback.setVisibility(View.GONE);
                            }
                        });
                    }
                } catch (Exception ignored) {}
            }
        }, "KanoWeatherIcon");
        t.setDaemon(true);
        t.start();
    }

    private Bitmap loadLocalIcon(String type, String level) {
        String name = WeatherIconMap.assetFor(type, level);
        if (name == null) return null;
        InputStream in = null;
        try {
            in = getAssets().open("weather/" + name);
            return BitmapFactory.decodeStream(in);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    private static int levelColor(String level) {
        switch (level == null ? "" : level) {
            case "红": return 0xFFC62828;
            case "橙": return 0xFFEF6C00;
            case "黄": return 0xFFF9A825;
            case "白": return 0xFF90A4AE;
            default: return 0xFF1565C0;
        }
    }

    private static int onLevelTextColor(String level) {
        return ("黄".equals(level) || "白".equals(level)) ? Color.BLACK : Color.WHITE;
    }

    private static GradientDrawable bg(int base) {
        int top = blend(base, Color.WHITE, 0.16f);
        int bottom = blend(base, Color.BLACK, 0.30f);
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, base, bottom});
    }

    private static int blend(int color, int target, float ratio) {
        int r = (int) (Color.red(color) * (1 - ratio) + Color.red(target) * ratio);
        int g = (int) (Color.green(color) * (1 - ratio) + Color.green(target) * ratio);
        int b = (int) (Color.blue(color) * (1 - ratio) + Color.blue(target) * ratio);
        return Color.rgb(Math.min(255, r), Math.min(255, g), Math.min(255, b));
    }

    private TextView tv(String text, int size, boolean bold, int color) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        recreate();
    }

    @Override
    protected void onDestroy() {
        if (closeRunnable != null) handler.removeCallbacks(closeRunnable);
        AlertSound.stopWeather();
        if (isFinishing() && getIntent() != null) {
            AlertReturn.restore(this, getIntent().getStringExtra("returnPkg"));
            NightAutoSleep.onAlertEnded(this);
        }
        super.onDestroy();
    }

    public static void launch(Context c, WeatherAlarm a) {
        launchInternal(c, a, false);
    }

    public static void launchTest(Context c, WeatherAlarm a) {
        launchInternal(c, a, true);
    }

    private static void launchInternal(final Context c, final WeatherAlarm a, final boolean sim) {
        if (!sim) {

            TvRemote.wakeThen(c, new Runnable() {
                @Override public void run() { launchNow(c, a, sim); }
            }, new TvRemote.AlertShown() {
                @Override public boolean isShown() { return WeatherAlertActivity.isVisible(); }
            });
            return;
        }
        launchNow(c, a, sim);
    }

    private static void launchNow(Context c, WeatherAlarm a, boolean sim) {
        try {
            Intent it = new Intent(c, WeatherAlertActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            it.putExtra("title", a.title);
            it.putExtra("area", a.area);
            it.putExtra("sender", a.sender);
            it.putExtra("type", a.typeName);
            it.putExtra("level", a.level);
            it.putExtra("effective", a.effectiveText);
            it.putExtra("description", a.description);
            it.putExtra("img", a.imgUrl);
            it.putExtra("picture", pictureForType(a.typeName));
            it.putExtra("sim", sim);
            it.putExtra("state", a.isLifted() ? "lifted" : (a.isUpdate() ? "update" : ""));
            if (!sim) it.putExtra("returnPkg", AlertReturn.capture(c)); 
            c.startActivity(it);
        } catch (Exception e) {
            android.util.Log.w("KanoWeather", "启动气象预警弹窗失败：" + e.getMessage());
        }
    }
}
