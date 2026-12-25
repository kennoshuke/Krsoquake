package com.kano.tv.quake;

import android.util.Log;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Locale;
import java.util.UUID;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

public final class WsClient {
    private static final String TAG = "KanoWs";

    public interface Listener {
        void onConnected();
        void onText(String text);
        void onClosed(String reason);
    }

    private final URI uri;
    private final Listener listener;
    private final Thread thread;
    private volatile boolean stopped;
    private volatile boolean running;
    private Socket socket;

    public WsClient(String url, Listener listener) {
        this.uri = URI.create(url);
        this.listener = listener;
        this.thread = new Thread(new Runnable() {
            @Override
            public void run() {
                runLoop();
            }
        }, "Kano-ws-" + uri.getHost());
        this.thread.setDaemon(true);
    }

    public void start() {
        if (running) return;
        running = true;
        stopped = false;
        thread.start();
    }

    public void stop() {
        stopped = true;
        running = false;

        final Socket s = socket;
        if (s != null) {
            Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    try { s.close(); } catch (Exception ignored) {}
                }
            }, "Kano-ws-close");
            t.setDaemon(true);
            t.start();
        }
    }

    public boolean isRunning() {
        return running && socket != null && socket.isConnected() && !socket.isClosed();
    }

    public synchronized void sendText(final String text) {
        if (!isRunning()) return;
        final Socket s = socket;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    byte[] payload = text.getBytes("UTF-8");
                    byte[] frame = buildClientFrame(0x1, payload);
                    OutputStream out = s.getOutputStream();
                    out.write(frame);
                    out.flush();
                } catch (Exception ignored) {
                }
            }
        }, "Kano-ws-send");
        t.setDaemon(true);
        t.start();
    }

    private static byte[] buildClientFrame(int opcode, byte[] payload) {
        int len = payload.length;
        int header = 2 + 4; 
        if (len >= 126 && len < 65536) header += 2;
        else if (len >= 65536) header += 8;
        byte[] frame = new byte[header + len];
        frame[0] = (byte) (0x80 | (opcode & 0x0F));
        int idx = 1;
        if (len < 126) {
            frame[idx++] = (byte) (0x80 | len);
        } else if (len < 65536) {
            frame[idx++] = (byte) (0x80 | 126);
            frame[idx++] = (byte) (len >> 8);
            frame[idx++] = (byte) len;
        } else {
            frame[idx++] = (byte) (0x80 | 127);
            for (int i = 7; i >= 0; i--) frame[idx++] = (byte) (len >> (8 * i));
        }
        byte[] mask = new byte[4];
        new SecureRandom().nextBytes(mask);
        frame[idx++] = mask[0];
        frame[idx++] = mask[1];
        frame[idx++] = mask[2];
        frame[idx++] = mask[3];
        for (int i = 0; i < len; i++) {
            frame[idx + i] = (byte) (payload[i] ^ mask[i & 3]);
        }
        return frame;
    }

    private void closeSocket() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
    }

    private void runLoop() {
        int attempt = 0;
        while (!stopped) {
            try {
                connectOnce();
                attempt = 0;
            } catch (Exception e) {
                Log.w(TAG, "连接异常：" + e.getMessage());

                try { listener.onClosed("连接失败：" + e.getMessage()); } catch (Exception ignored) {}
            }
            if (stopped) break;
            try {
                long delay = Math.min(30000L, 3000L * (attempt + 1));
                attempt++;
                Thread.sleep(delay);
            } catch (InterruptedException ignored) {}
        }
        running = false;
    }

    private void connectOnce() throws Exception {
        int port = uri.getPort() > 0 ? uri.getPort() : (uri.getScheme().equals("wss") ? 443 : 80);
        Socket sock;
        if (uri.getScheme().equalsIgnoreCase("wss")) {
            sock = createTlsSocket(uri.getHost(), port);
        } else {
            sock = new Socket(uri.getHost(), port);
        }
        this.socket = sock;
        sock.setSoTimeout(120000);

        OutputStream out = sock.getOutputStream();
        InputStream in = sock.getInputStream();

        String key = base64(16);
        StringBuilder req = new StringBuilder();
        req.append("GET ").append(uri.getPath().isEmpty() ? "/" : uri.getPath())
           .append(uri.getQuery() != null ? "?" + uri.getQuery() : "").append(" HTTP/1.1\r\n");
        req.append("Host: ").append(uri.getHost()).append("\r\n");
        req.append("Upgrade: websocket\r\n");
        req.append("Connection: Upgrade\r\n");
        req.append("Sec-WebSocket-Key: ").append(key).append("\r\n");
        req.append("Sec-WebSocket-Version: 13\r\n");
        req.append("User-Agent: KanoTv/1.0\r\n\r\n");
        out.write(req.toString().getBytes("UTF-8"));
        out.flush();

        byte[] buf = new byte[4096];
        StringBuilder head = new StringBuilder();
        int headerEnd = -1;
        while (headerEnd < 0) {
            int n = in.read(buf);
            if (n < 0) throw new EOFException("握手失败：连接被关闭");
            String chunk = new String(buf, 0, n, "ISO-8859-1");
            head.append(chunk);
            String headStr = head.toString();
            if (!headStr.startsWith("HTTP/1.1") && !headStr.startsWith("HTTP/1.0")) {
                throw new IOException("非法响应：" + headStr);
            }
            int idx = headStr.indexOf("\r\n\r\n");
            if (idx >= 0) {
                headerEnd = idx + 4;
                if (!headStr.startsWith("HTTP/1.1 101") && !headStr.startsWith("HTTP/1.0 101")) {
                    throw new IOException("握手被拒绝：" + headStr.split("\r\n")[0]);
                }
            }
        }
        listener.onConnected();

        readFrames(sock, in);
    }

    private void readFrames(Socket sock, InputStream in) throws Exception {
        while (!stopped && !sock.isClosed()) {
            int b0 = in.read();
            if (b0 < 0) return;
            int opcode = b0 & 0x0F;
            int b1 = in.read();
            if (b1 < 0) return;
            long len = b1 & 0x7F;
            boolean masked = (b1 & 0x80) != 0;
            if (masked) {
                throw new IOException("服务端不应掩码");
            }
            if (len == 126) {
                len = ((long) in.read()) << 8 | in.read();
            } else if (len == 127) {
                long l = 0;
                for (int i = 0; i < 8; i++) l = (l << 8) | in.read();
                len = l;
            }
            if (len > 4 * 1024 * 1024) {
                throw new IOException("帧过长：" + len);
            }
            byte[] payload = new byte[(int) len];
            int read = 0;
            while (read < len) {
                int n = in.read(payload, read, (int) len - read);
                if (n < 0) return;
                read += n;
            }
            switch (opcode) {
                case 0x1: 
                    String text = new String(payload, "UTF-8");
                    try { listener.onText(text); }
                    catch (Throwable t) { Log.w(TAG, "消息处理异常：" + t.getMessage()); }
                    break;
                case 0x9: 
                    try {
                        byte[] pong = buildClientFrame(0xA, payload);
                        sock.getOutputStream().write(pong);
                        sock.getOutputStream().flush();
                    } catch (Exception ignored) {}
                    break;
                case 0x8: 
                    closeSocket();
                    return;
            }
        }
    }

    private static byte[] frameFrame(int opcode, byte[] payload) {
        int header = 2 + (payload.length >= 126 ? (payload.length >= 65536 ? 10 : 4) : 0);
        byte[] frame = new byte[header + payload.length];
        frame[0] = (byte) (0x80 | opcode);
        int idx = 1;
        if (payload.length < 126) {
            frame[idx++] = (byte) payload.length;
        } else if (payload.length < 65536) {
            frame[idx++] = 126;
            frame[idx++] = (byte) (payload.length >> 8);
            frame[idx++] = (byte) payload.length;
        } else {
            frame[idx++] = 127;
            for (int i = 7; i >= 0; i--) frame[idx++] = (byte) (payload.length >> (8 * i));
        }
        System.arraycopy(payload, 0, frame, idx, payload.length);
        return frame;
    }

    private static SSLSocket createTlsSocket(String host, int port) throws Exception {
        TrustManager[] trustAll = new TrustManager[]{
            new X509TrustManager() {
                public void checkClientTrusted(X509Certificate[] chain, String authType) {}
                public void checkServerTrusted(X509Certificate[] chain, String authType) {}
                public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            }
        };
        SSLContext sc = SSLContext.getInstance("TLS");
        sc.init(null, trustAll, new SecureRandom());
        SSLSocketFactory f = sc.getSocketFactory();
        SSLSocket sock = (SSLSocket) f.createSocket(host, port);
        sock.setUseClientMode(true);

        try { sock.setEnabledProtocols(new String[]{"TLSv1.2", "TLSv1.3"}); } catch (Exception ignored) {}
        return sock;
    }

    private static String base64(int n) {
        byte[] bytes = new byte[n];
        new SecureRandom().nextBytes(bytes);
        return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);
    }
}
