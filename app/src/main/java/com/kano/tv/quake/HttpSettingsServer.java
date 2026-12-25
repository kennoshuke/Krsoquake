package com.kano.tv.quake;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.Map;

public final class HttpSettingsServer {
    private static final String TAG = "KanoHttp";

    private final Context context;
    private ServerSocket server;
    private Thread thread;
    private volatile boolean running;

    public HttpSettingsServer(Context context) {
        this.context = context.getApplicationContext();
    }

    public synchronized void start() {
        if (running) return;
        running = true;

        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                acceptLoop();
            }
        }, "Kano-http");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) {}
        server = null;
        thread = null;
    }

    public boolean isRunning() {
        return running && server != null;
    }

    private void acceptLoop() {
        try {
            int port = Prefs.httpPort(context);
            server = new ServerSocket();
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(port));
            Log.i(TAG, "远程设置服务已启动：http://" + getLocalIp() + ":" + port);
        } catch (Exception e) {
            Log.w(TAG, "远程设置服务启动失败：" + e.getMessage());
            running = false;
            return;
        }

        while (running) {
            try {
                Socket s = server.accept();
                handleOne(s);
            } catch (Exception e) {
                if (running) Log.w(TAG, "accept 异常：" + e.getMessage());
            }
        }
    }

    private void handleOne(final Socket socket) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    socket.setSoTimeout(5000);
                    handleRequest(socket);
                } catch (Exception e) {

                } finally {
                    try { socket.close(); } catch (Exception ignored) {}
                }
            }
        }, "Kano-http-c");
        t.setDaemon(true);
        t.start();
    }

    private void handleRequest(Socket socket) throws Exception {
        InputStream in = socket.getInputStream();

        String requestLine;
        Map<String, String> headers = new HashMap<String, String>();
        StringBuilder headerBuf = new StringBuilder();
        {
            int idx = 0;
            String line0 = null;
            while (true) {
                int b = in.read();
                if (b < 0) break;
                if (b == '\n') {
                    String line = headerBuf.toString();
                    headerBuf.setLength(0);
                    if (line.endsWith("\r")) line = line.substring(0, line.length() - 1);
                    idx++;
                    if (idx == 1) line0 = line;
                    if (line.isEmpty()) break;   
                    int ci = line.indexOf(':');
                    if (ci > 0) headers.put(line.substring(0, ci).trim().toLowerCase(), line.substring(ci + 1).trim());
                } else {
                    headerBuf.append((char) b);
                }
            }
            requestLine = line0;
            if (requestLine == null) return;
        }

        int contentLength = 0;
        String cl = headers.get("content-length");
        if (cl != null) { try { contentLength = Integer.parseInt(cl); } catch (Exception ignored) {} }
        byte[] body = new byte[contentLength];
        int read = 0;
        while (read < contentLength) {
            int n = in.read(body, read, contentLength - read);
            if (n < 0) break;
            read += n;
        }
        String bodyText = new String(body, 0, read, Charset.forName("UTF-8"));

        String[] parts = requestLine.split(" ");
        if (parts.length < 3) return;
        String method = parts[0];
        String path = parts[1];

        if (method.equals("POST") && path.startsWith("/config")) {
            org.json.JSONObject cfg;
            try {
                cfg = new org.json.JSONObject(bodyText);
            } catch (Exception e) {
                write(socket, 400, "{\"ok\":false,\"error\":\"bad json\"}");
                return;
            }
            Prefs.applyJson(context, cfg);

            AlertSound.preparePack(context);

            int newPort = Prefs.httpPort(context);
            if (newPort != server.getLocalPort()) {
                restartServer(newPort);
            }

            boolean svc = Prefs.serviceEnabled(context);
            if (svc) {
                QuakeEngine.start(context);

                QuakeEngine.restartOdysphere(context);
            } else {
                QuakeEngine.stop(context);
            }
            write(socket, 200, makeOk("{\"ok\":true,\"config\":" + Prefs.toJson(context).toString() + "}"));
            return;
        }

        if (method.equals("GET") && path.startsWith("/status")) {
            org.json.JSONObject o = buildStatus();
            write(socket, 200, o.toString());
            return;
        }

        if (method.equals("GET") && (path.equals("/") || path.startsWith("/?") || path.endsWith(".html"))) {
            writeHtml(socket, buildPage());
            return;
        }

        if (method.equals("GET") && path.startsWith("/test")) {
            long now = System.currentTimeMillis();
            QuakeEvent evt = new QuakeEvent("test-" + now, 1, now, now,
                    Prefs.lat(context) + 0.1, Prefs.lon(context), 10, 5.5,
                    "远程测试震中", null, "四川", "cea", "test", "{}");
            new ReadySignal().onEvent(context.getApplicationContext(), evt);
            write(socket, 200, makeOk("{\"ok\":true,\"message\":\"test triggered\"}"));
            return;
        }

        if (method.equals("POST") && path.startsWith("/simulate")) {
            android.util.Log.i("KanoHttp", "simulate body=" + bodyText + " len=" + bodyText.length());
            org.json.JSONObject p;
            try {
                p = new org.json.JSONObject(bodyText);
            } catch (Exception e) {
                write(socket, 400, "{\"ok\":false,\"error\":\"bad json\"}");
                return;
            }
            long now = System.currentTimeMillis();
            double lat = p.optDouble("lat", Prefs.lat(context));
            double lon = p.optDouble("lon", Prefs.lon(context));
            double mag = p.optDouble("mag", 5.0);
            double epi = p.has("epiIntensity") ? p.optDouble("epiIntensity", 0) : 0;
            double depth = p.optDouble("depth", 10);
            int updates = p.optInt("updates", 1);
            String place = p.optString("place", "远程模拟震中");

            QuakeEvent evt = new QuakeEvent("sim-" + now, updates, now, now,
                    lat, lon, depth, mag, place,
                    epi > 0 ? Double.valueOf(epi) : null,
                    p.optString("province", ""), p.optString("source", "cea"), "sim", "{}");

            new ReadySignal().onEvent(context.getApplicationContext(), evt);
            write(socket, 200, makeOk("{\"ok\":true,\"message\":\"simulate triggered\",\"place\":\"" + place + "\"}"));
            return;
        }

        if (method.equals("GET") && path.startsWith("/weathertest")) {
            try {
                java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US);
                f.setTimeZone(java.util.TimeZone.getTimeZone("GMT+08:00"));
                String eff = f.format(new java.util.Date());
                String lv = "黄";
                int lq = path.indexOf("level=");
                if (lq >= 0) {
                    String v = path.substring(lq + 6);
                    int amp = v.indexOf('&');
                    if (amp >= 0) v = v.substring(0, amp);
                    if ("red".equalsIgnoreCase(v)) lv = "红";
                    else if ("orange".equalsIgnoreCase(v)) lv = "橙";
                    else if ("yellow".equalsIgnoreCase(v)) lv = "黄";
                    else if ("blue".equalsIgnoreCase(v)) lv = "蓝";
                    else if ("white".equalsIgnoreCase(v)) lv = "白";
                }
                String wtitle = "模拟市气象台发布道路结冰" + lv + "色预警信号";
                String json = "{\"Data\":{\"id\":\"test-" + System.currentTimeMillis()
                        + "\",\"title\":\"" + wtitle + "\",\"effective\":\"" + eff
                        + "\",\"description\":\"" + wtitle + "：预计未来24小时可能出现对交通有影响的道路结冰，请注意防范。\",\"img\":\"\"}}";
                WeatherAlarm a = WeatherAlarm.fromJson(new org.json.JSONObject(json));
                if (a != null) {
                    final WeatherAlarm fa = a;
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            WeatherAlertActivity.launchTest(context, fa);
                        }
                    });
                }
                write(socket, 200, makeOk("{\"ok\":true,\"message\":\"weather test triggered\"}"));
            } catch (Exception e) {
                write(socket, 500, "{\"ok\":false,\"error\":\"weather test failed\"}");
            }
            return;
        }

        if (method.equals("POST") && path.startsWith("/disastertest")) {
            try {
                org.json.JSONObject p = new org.json.JSONObject(bodyText);
                int level = p.optInt("level", 3);
                double lat = p.optDouble("lat", Prefs.lat(context));
                double lon = p.optDouble("lon", Prefs.lon(context));
                String name = p.optString("name", "滑坡黄色风险提示");
                int type = p.optInt("type", 2);
                String loc = p.optString("location", "模拟测试位置");
                long now = System.currentTimeMillis();
                String json = "{\"code\":0,\"data\":{\"list\":[{\"eventId\":\"DIS-" + now + "\","
                        + "\"name\":\"" + name + "\",\"eventType\":" + type + ","
                        + "\"location\":\"" + loc + "\",\"longitude\":" + lon + ",\"latitude\":" + lat + ","
                        + "\"latestReportLevel\":" + level + ",\"latestReportAt\":" + (now / 1000) + "}]}}";
                new NatDisasterSource(context).handleForTest(json);
                write(socket, 200, makeOk("{\"ok\":true,\"message\":\"disaster test triggered\"}"));
            } catch (Exception e) {
                write(socket, 400, "{\"ok\":false,\"error\":\"bad json\"}");
            }
            return;
        }

        if (method.equals("POST") && path.startsWith("/weatherpush")) {
            try {
                org.json.JSONObject p = new org.json.JSONObject(bodyText);
                org.json.JSONObject d = p.optJSONObject("Data");
                if (d == null) d = p;
                final String title = d.optString("title", "气象预警");
                final String area = d.optString("area", "");
                final String sender = d.optString("sender", "");
                final String srcName = d.optString("source", sender);
                final String type = d.optString("type", "");
                final String level = d.optString("level", "");
                final String eff = d.optString("effective", "");
                final String desc = d.optString("description", "");
                final String img = d.optString("img", "");
                final Runnable show = new Runnable() {
                    @Override
                    public void run() {
                        try {
                            android.content.Intent it = new android.content.Intent(
                                    context, WeatherAlertActivity.class);
                            it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                                    | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            it.putExtra("title", title);
                            it.putExtra("area", area);
                            it.putExtra("sender", sender);
                            it.putExtra("source", srcName);
                            it.putExtra("type", type);
                            it.putExtra("level", level);
                            it.putExtra("effective", eff);
                            it.putExtra("description", desc);
                            it.putExtra("img", img);
                            it.putExtra("returnPkg", AlertReturn.capture(context));
                            context.startActivity(it);
                        } catch (Exception ignored) {}
                    }
                };
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {

                        TvRemote.wakeThen(context, show, new TvRemote.AlertShown() {
                            @Override public boolean isShown() {
                                return WeatherAlertActivity.isVisible();
                            }
                        });
                    }
                });
                write(socket, 200, makeOk("{\"ok\":true,\"message\":\"weather pushed\"}"));
            } catch (Exception e) {
                write(socket, 400, "{\"ok\":false,\"error\":\"bad json\"}");
            }
            return;
        }

        if (method.equals("GET") && path.startsWith("/config")) {
            write(socket, 200, Prefs.toJson(context).toString());
            return;
        }

        write(socket, 404, makeOk("{\"ok\":false,\"error\":\"not found\"}"));
    }

    private void restartServer(final int newPort) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(300);
                } catch (Exception ignored) {}
                synchronized (HttpSettingsServer.this) {
                    stop();
                    start();
                }
            }
        }, "Kano-http-restart");
        t.setDaemon(true);
        t.start();
    }

    private String makeOk(String json) {
        return "{\"ok\":true,\"data\":" + json + "}";
    }

    private org.json.JSONObject buildStatus() {
        org.json.JSONObject o = new org.json.JSONObject();
        try {
            o.put("serviceEnabled", Prefs.serviceEnabled(context));
            o.put("lat", Prefs.lat(context));
            o.put("lon", Prefs.lon(context));
            o.put("minMagnitude", Prefs.minMagnitude(context));
            o.put("minIntensity", Prefs.minIntensity(context));
            o.put("maxDistanceKm", Prefs.maxDistanceKm(context));
            o.put("minCountdownSec", Prefs.minCountdownSec(context));
            o.put("vs30", Prefs.vs30(context));
            o.put("httpPort", Prefs.httpPort(context));
            o.put("a11y", QuakeAccessibilityService.isEnabled(context));
            o.put("wifiIp", getLocalIp());
        } catch (Exception ignored) {}
        return o;
    }

    public static String getLocalIp() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> en = java.net.NetworkInterface.getNetworkInterfaces();
            while (en != null && en.hasMoreElements()) {
                java.net.NetworkInterface ni = en.nextElement();
                java.util.Enumeration<java.net.InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    java.net.InetAddress a = addrs.nextElement();
                    if (!a.isLoopbackAddress() && (a instanceof Inet4Address)) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    private void write(Socket s, int code, String body) throws Exception {
        byte[] bytes = body.getBytes(Charset.forName("UTF-8"));
        OutputStream out = s.getOutputStream();
        String head = "HTTP/1.1 " + code + " OK\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(Charset.forName("ISO-8859-1")));
        out.write(bytes);
        out.flush();
    }

    private void writeHtml(Socket s, String html) throws Exception {
        byte[] bytes = html.getBytes(Charset.forName("UTF-8"));
        OutputStream out = s.getOutputStream();
        String head = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: text/html; charset=utf-8\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(Charset.forName("ISO-8859-1")));
        out.write(bytes);
        out.flush();
    }

    private String buildPage() {
        String css = "body{font-family:sans-serif;background:#0f1420;color:#e8edf5;margin:0;padding:24px;}"
                + ".card{background:#1a2233;border-radius:12px;padding:20px 24px;max-width:720px;margin:0 auto 16px;}"
                + "h1{color:#ffc107;margin:0 0 4px;}p.sub{color:#8ba0c9;margin:0 0 18px;}"
                + "label{display:block;font-weight:600;margin:14px 0 4px;color:#c9d6ef;}"
                + "input,select{width:100%;box-sizing:border-box;padding:10px 12px;font-size:16px;border-radius:8px;"
                + "border:1px solid #2a3550;background:#0e1526;color:#fff;}"
                + ".hint{color:#66799e;font-size:12px;margin-top:3px;}"
                + "button{width:100%;padding:14px;font-size:17px;font-weight:700;border-radius:10px;border:none;"
                + "background:#2196f3;color:#fff;margin-top:18px;cursor:pointer;}"
                + ".row{display:flex;gap:16px;}.row>div{flex:1;}"
                + "#status{color:#7bd88f;font-size:13px;margin-top:16px;}";

        StringBuilder page = new StringBuilder();
        page.append("<!DOCTYPE html><html><head><meta charset='utf-8'>")
                .append("<meta name='viewport' content='width=device-width,initial-scale=1'>")
                .append("<title>卡诺数科 · 电视预警远程设置</title><style>").append(css).append("</style></head><body>")
                .append("<div class='card'><h1>卡诺数科电视地震预警</h1>")
                .append("<p class='sub'>局域网远程设置 · 保存后立即生效</p>")

                .append("<label>预警服务</label><select id='serviceEnabled'><option value='true'>开启</option><option value='false'>关闭</option></select>")

                .append("<label>odysphere API 鉴权 Token</label><input id='odysphereToken' type='password'>")
                .append("<div class='hint'>用于 wss://api.odysphere.tech/all （连接后 5 秒内发送）。留空则不连接该源；保存后自动重连。</div>")

                .append("<label>本地预估烈度阈值（度）</label><input id='minIntensity' type='number' step='0.1' min='0'>")
                .append("<div class='hint'>本地预估烈度 ≥ 该值时触发全屏预警（默认 3.0；填 0 表示只要有地震就预警）</div>")

                .append("<div class='row'>")
                .append("<div><label>所在地纬度</label><input id='lat' type='number' step='0.0001'></div>")
                .append("<div><label>所在地经度</label><input id='lon' type='number' step='0.0001'></div>")
                .append("</div>")

                .append("<label>气象预警关注地区</label><input id='weatherArea' type='text'>")
                .append("<div class='hint'>气象预警标题包含该地区（省+市/县）才弹窗，如「甘肃省临夏回族自治州」</div>")
                .append("<label>气象预警最低等级</label><select id='weatherMinLevel'>")
                .append("<option value='白'>白色及以上</option><option value='蓝'>蓝色及以上</option>")
                .append("<option value='黄'>黄色及以上</option><option value='橙'>橙色及以上</option>")
                .append("<option value='红'>仅红色</option></select>")

                .append("<button onclick='save()'>保存配置</button>")
                .append("<div id='status'></div></div>")

                .append("<div class='card'><h1>预警模拟</h1>")
                .append("<p class='sub'>填写参数，点击发布后立即触发一次预警（发震时间 = 点击发布的时间），走与真实预警完全相同的链路</p>")
                .append("<div class='row'>")
                .append("<div><label>震中纬度</label><input id='simLat' type='number' step='0.0001'></div>")
                .append("<div><label>震中经度</label><input id='simLon' type='number' step='0.0001'></div>")
                .append("</div>")
                .append("<label>震中名称</label><input id='simPlace' type='text'>")
                .append("<div class='row'>")
                .append("<div><label>震级 (M)</label><input id='simMag' type='number' step='0.1'></div>")
                .append("<div><label>震中最大烈度</label><input id='simEpi' type='number' step='0.1' min='0'>")
                .append("<div class='hint'>0 = 按震级+深度自动推算</div></div>")
                .append("</div>")
                .append("<div class='row'>")
                .append("<div><label>震源深度 (km)</label><input id='simDepth' type='number' step='1'></div>")
                .append("</div>")
                .append("<button onclick='sim()'>发布预警</button>")
                .append("<div id='simStatus'></div></div>")
                .append("<script>")
                .append("function $(i){return document.getElementById(i);}")
                .append("function load(){fetch('/config').then(r=>r.json()).then(c=>{")
                .append("$('serviceEnabled').value=String(c.serviceEnabled);")
                .append("$('odysphereToken').value=c.odysphereToken||'';")
                .append("$('minIntensity').value=c.minIntensity;")
                .append("$('lat').value=c.lat;$('lon').value=c.lon;")
                .append("$('weatherArea').value=c.weatherArea;$('weatherMinLevel').value=c.weatherMinLevel;")
                .append("$('simLat').value=c.lat;$('simLon').value=c.lon;")
                .append("$('simPlace').value='远程模拟震中';$('simMag').value=5.5;$('simEpi').value=6;$('simDepth').value=10;")
                .append("}).catch(e=>$('status').textContent='加载配置失败：'+e);}")
                .append("function save(){var body=JSON.stringify({")
                .append("serviceEnabled:JSON.parse($('serviceEnabled').value),")
                .append("odysphereToken:$('odysphereToken').value,")
                .append("minIntensity:parseFloat($('minIntensity').value),")
                .append("weatherArea:$('weatherArea').value,weatherMinLevel:$('weatherMinLevel').value,")
                .append("lat:parseFloat($('lat').value),lon:parseFloat($('lon').value)});")
                .append("fetch('/config',{method:'POST',body:body}).then(r=>r.json()).then(j=>{")
                .append("$('status').textContent=j.ok?'✓ 已保存并生效':'保存失败：'+j.error;")
                .append("}).catch(e=>$('status').textContent='保存失败：'+e);}")
                .append("function sim(){var body=JSON.stringify({")
                .append("lat:parseFloat($('simLat').value),lon:parseFloat($('simLon').value),")
                .append("place:$('simPlace').value||'远程模拟震中',")
                .append("mag:parseFloat($('simMag').value)||5,")
                .append("epiIntensity:parseFloat($('simEpi').value)||0,")
                .append("depth:parseFloat($('simDepth').value)||10});")
                .append("fetch('/simulate',{method:'POST',body:body}).then(r=>r.json()).then(j=>{")
                .append("$('simStatus').textContent=j.ok?'✓ 已发布预警：'+j.data.message:'模拟失败：'+j.error;")
                .append("}).catch(e=>$('simStatus').textContent='发布失败：'+e);}")
                .append("load();")
                .append("</script></body></html>");
        return page.toString();
    }
}
