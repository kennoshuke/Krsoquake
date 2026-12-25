package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NmcSource {
    private static final String TAG = "KanoNmc";
    private static final String DETAIL_BASE = "https://www.nmc.cn";
    private static final long SLEEP_MIN = 5L * 60 * 1000;
    private static final long SLEEP_JITTER = 60L * 1000;   
    private static final int COOLDOWN_MS = 10 * 1000;

    private final Context context;
    private volatile boolean running;
    private Thread thread;
    private long lastPopupMs;

    public NmcSource(Context context) {
        this.context = context.getApplicationContext();
    }

    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(new Runnable() {
            @Override public void run() { loop(); }
        }, "KanoNmcPoll");
        thread.setDaemon(true);
        thread.start();
        Log.i(TAG, "NMC 补充轮询已启动（5~6 分钟随机）");
    }

    public void stop() {
        running = false;
        thread = null;
    }

    private void loop() {
        while (running) {
            try {
                handleList(get(String.format(LIST_URL, 1)));
            } catch (Exception e) {
                Log.w(TAG, "轮询失败：" + e.getMessage());
            }
            try {
                long jitter = (long) (Math.random() * SLEEP_JITTER);
                Thread.sleep(SLEEP_MIN + jitter);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private static final String LIST_URL =
            "https://www.nmc.cn/rest/findAlarm?pageNo=%d&pageSize=60";
    private static final int PAGE_LIMIT = 15;

    private void handleList(String text) throws Exception {
        JSONObject data = listPage(new JSONObject(text));
        if (data == null) return;
        JSONObject page = data.optJSONObject("page");
        if (page == null) return;
        int total = page.optInt("count", -1);
        int totalPage = Math.min(page.optInt("totalPage", 1), PAGE_LIMIT);
        if (totalPage < 1) totalPage = 1;

        int hit = 0;
        int emit = 0;
        int triedPages = 1;
        String watch = Prefs.weatherWatch(context);
        for (int p = 1; p <= totalPage; p++) {
            if (!running) break;
            JSONArray list = page.optJSONArray("list");
            if (p > 1) {
                try {
                    JSONObject np = new JSONObject(get(String.format(LIST_URL, p)));
                    page = np.optJSONObject("data") == null ? null
                            : np.optJSONObject("data").optJSONObject("page");
                    if (page == null) break;
                    list = page.optJSONArray("list");
                } catch (Exception e) {
                    Log.w(TAG, "第" + p + "页拉取失败：" + e.getMessage());
                    break;
                }
                triedPages = p;
            }
            if (list == null || list.length() == 0) continue;

            for (int i = 0; i < list.length(); i++) {
                if (!running) break;
                JSONObject item = list.optJSONObject(i);
                if (item == null) continue;
                String alertId = item.optString("alertid", "").trim();
                String title = item.optString("title", "").trim();
                String iss = item.optString("issuetime", "").trim();
                if (alertId.isEmpty() || title.isEmpty()) continue;

                WeatherAlarm probe = WeatherAlarm.fromJson(wrap(title, alertId, title, iss));
                if (probe == null) continue;

                WeatherHistory.record(context, probe.title, probe.area, probe.sender,
                        probe.typeName, probe.level, probe.effectiveText, probe.description);

                if (!probe.matchesProvinceCity(watch)) continue;
                hit++;

                int rank = probe.levelRank();
                if (SeenStore.already(context, "n|" + alertId, rank)) continue;

                WeatherAlarm a = probe;
                boolean gotDetail = false;
                String url = item.optString("url", "").trim();
                if (url.startsWith("/")) {
                    try {
                        Map<String, String> dt = fetchDetail(DETAIL_BASE + url);
                        String para = dt.get("para");
                        if (!para.isEmpty()) {

                            a = probe.withDescription(para);
                            gotDetail = true;
                        } else {
                            Log.w(TAG, "详情正文为空：" + alertId);
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "详情拉取异常 " + alertId + ": " + e.getMessage());
                    }
                }

                if (!a.matchesArea(watch)) {
                    Log.i(TAG, "严格匹配失败：id=" + alertId + " gotDetail=" + gotDetail
                            + " title=" + title + " area=" + a.area);
                    continue;
                }

                onAlarm(a, alertId);
                emit++;
            }
        }
        Log.i(TAG, "NMC 轮询完成：总" + total + " 拉了" + triedPages + "页 命中省市级" + hit
                + " 新弹" + emit);
    }

    private static JSONObject listPage(JSONObject root) throws Exception {
        if (root.optInt("code", -1) != 0) {
            Log.w(TAG, "列表接口异常 code=" + root.optInt("code", -1));
            return null;
        }
        JSONObject data = root.optJSONObject("data");
        if (data == null) { Log.w(TAG, "列表接口无 data"); return null; }
        return data;
    }

    private void onAlarm(final WeatherAlarm a, String alertId) {

        WeatherHistory.record(context, a.title, a.area, a.sender, a.typeName,
                a.level, a.effectiveText, a.description);

        int rank = a.levelRank();
        if (SeenStore.already(context, "n|" + alertId, rank)) return;

        String wxKey = SeenStore.windowKey("wx", a.sender, a.typeName);
        if (SeenStore.already(context, wxKey, rank)) {
            Log.i(TAG, "NMC 与 WHEWS 去重（同小时同类已弹），仅记录：" + alertId);
            return;
        }
        if (System.currentTimeMillis() - lastPopupMs < COOLDOWN_MS) {
            Log.i(TAG, "NMC 弹窗冷却中，仅记录：" + alertId);
            return;
        }
        lastPopupMs = System.currentTimeMillis();
        SeenStore.mark(context, "n|" + alertId, rank);
        SeenStore.mark(context, wxKey, rank);

        Log.i(TAG, "NMC 触发预警：" + a.sender + " " + a.typeName + " " + a.level
                + " 更新=" + a.isUpdate() + " 解除=" + a.isLifted() + "（" + a.title + "）");
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        main.post(new Runnable() {
            @Override public void run() {
                WeatherAlertActivity.launch(context, a);
            }
        });
    }

    private static JSONObject wrap(String title, String id, String desc, String eff) {
        JSONObject d = new JSONObject();
        try {
            d.put("id", id);
            d.put("title", title);
            d.put("description", desc == null || desc.isEmpty() ? title : desc);
            d.put("effective", eff);
            d.put("img", "");
        } catch (Exception ignored) {}
        JSONObject f = new JSONObject();
        try {
            f.put("Data", d);
            f.put("md5", "");
        } catch (Exception ignored) {}
        return f;
    }

    private static Map<String, String> fetchDetail(String url) {
        Map<String, String> out = new HashMap<String, String>();
        out.put("para", "");
        out.put("full", "");
        String html;
        try {
            html = get(url);
        } catch (Exception e) {
            return out;
        }
        if (html.isEmpty()) return out;

        StringBuilder sb = new StringBuilder();
        Matcher blk = Pattern.compile("id=\"?alarmtext\"?[^>]*>(.*?)(?=<div[^>]*id=\"?alarmtext|</div>|$)",
                Pattern.DOTALL).matcher(html);
        while (blk.find()) {
            String t = clean(blk.group(1));
            if (!t.isEmpty()) {
                if (sb.length() > 0) sb.append(" ");
                sb.append(t);
            }
        }
        String para = sb.toString().trim();

        if (para.isEmpty()) {
            Matcher pm = Pattern.compile("<p[^>]*>(.*?)</p>", Pattern.DOTALL).matcher(html);
            while (pm.find()) {
                String t = clean(pm.group(1));
                if (t.length() > 8 && !t.contains("热门城市")) { para = t; break; }
            }
        }
        out.put("para", para);
        out.put("full", clean(html.replaceAll("(?s)<script.*?</script>", " ")
                .replaceAll("(?s)<style.*?</style>", " ")));
        return out;
    }

    private static String clean(String s) {
        if (s == null) return "";
        String t = s.replaceAll("<[^>]+>", " ");
        t = t.replace(' ', ' ').replace('\r', ' ').replace('\n', ' ').replace('\t', ' ');
        t = t.replaceAll("\\s{2,}", " ").trim();
        return t.length() > 800 ? t.substring(0, 800) : t;
    }

    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) "
            + "Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0";
    private static final String LIST_REFERER = "https://www.nmc.cn/publish/alarm.html";
    private static final String JSON_ACCEPT = "application/json, text/javascript, */*; q=0.01";

    private static String get(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Accept", JSON_ACCEPT);
        if (url.contains("/rest/")) {

            conn.setRequestProperty("Referer", LIST_REFERER);
            conn.setRequestProperty("X-Requested-With", "XMLHttpRequest");
        } else {

            conn.setRequestProperty("Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
            conn.setRequestProperty("Referer", LIST_REFERER);
        }
        try {
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            byte[] b = bo.toByteArray();
            return new String(b, "UTF-8");
        } finally {
            conn.disconnect();
        }
    }
}
