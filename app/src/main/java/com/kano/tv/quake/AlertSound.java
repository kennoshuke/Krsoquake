package com.kano.tv.quake;

import android.content.Context;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.util.Locale;

public final class AlertSound {
    private static final String TAG = "KanoSound";
    private static final int STEP = 5;
    private static final int MAX_SEC = 100;
    private static final int FINE_SEC = 10;

    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static MediaPlayer player;
    private static MediaPlayer ceaCue;
    private static MediaPlayer weatherPlayer;
    private static int weatherPlayCount;
    private static Runnable ticker;
    private static boolean busy;

    private static int session;
    private static Context app;
    private static long startElapsed;
    private static double anchorRemaining;

    private static MediaPlayer iclPlayer;
    private static MediaPlayer iclCue;
    private static MediaPlayer iclHeader;
    private static Runnable iclTicker;
    private static int iclSession;
    private static long iclAnchorElapsed;
    private static double iclAnchorRemaining;
    private static boolean iclCounting;
    private static double iclPendingRemaining;
    private static long iclPendingAt;
    private static int iclVariantRes;

    private static int nextAnnounce;
    private static boolean arrivalPlayed;
    private static int warnRes;

    private AlertSound() {}

    private static final float QUAKE_VOLUME = 0.25f;
    private static float playVolume = QUAKE_VOLUME;

    private static void applyLoudness(double intensity) {
        boolean loud = intensity > 3.0;
        playVolume = loud ? 1.0f : QUAKE_VOLUME;
        VivoSound.setVolume(playVolume);
        XiaomiSound.setVolume(playVolume);
        if (loud) ensureMaxVolume(app);
        else restoreVolume();
        Log.i(TAG, "预警音量策略：烈度=" + intensity + (loud ? " > 3 → 最大音量" : " ≤ 3 → 25%"));
    }

    public static void preparePack(Context c) {
        try {
            String pack = Prefs.audioPack(c.getApplicationContext());
            if ("vivo".equals(pack)) VivoSound.prepare(c);
            else if ("xiaomi".equals(pack)) XiaomiSound.prepare(c);
        } catch (Exception ignored) {}
    }

    public static synchronized void play(Context c, double intensity, int remainingSeconds) {
        play(c, intensity, remainingSeconds, false);
    }

    public static synchronized void play(Context c, double intensity, int remainingSeconds,
                                         boolean maxVolume) {
        stop();
        app = c.getApplicationContext();
        if (!Prefs.soundEnabled(app)) {
            Log.i(TAG, "预警音效已关闭，跳过播放");
            return;
        }
        applyLoudness(intensity);
        String pack = Prefs.audioPack(app);
        if ("icl".equals(pack)) {
            playIcl(intensity, remainingSeconds);
            return;
        }
        if ("vivo".equals(pack)) {
            VivoSound.play(app, intensity, remainingSeconds);
            return;
        }
        if ("xiaomi".equals(pack)) {
            XiaomiSound.play(app, intensity, remainingSeconds);
            return;
        }
        warnRes = warnResFor(intensity);
        anchorRemaining = Math.max(0, remainingSeconds);
        startElapsed = SystemClock.elapsedRealtime();
        nextAnnounce = initialAnnounce(anchorRemaining);
        arrivalPlayed = false;
        session++;
        final int s = session;
        Log.i(TAG, "CEA 预警提示音开始：烈度=" + intensity + " 剩余=" + remainingSeconds
                + " 首档=" + nextAnnounce);
        if (remainingSeconds < 20) {
            Log.i(TAG, "CEA 剩余 <20 秒，跳过起报头直接读秒");
            startTicker(s);
            return;
        }
        startCeaCue();
        playClip(R.raw.ceaearthquke, new Runnable() {
            @Override
            public void run() {
                if (s == session) startTicker(s);
            }
        });
    }

    public static synchronized void update(Context c, double intensity, int remainingSeconds) {
        if (app != null) {
            applyLoudness(intensity);
            String pack = Prefs.audioPack(app);
            if ("icl".equals(pack)) {
                updateIcl(intensity, remainingSeconds);
                return;
            }
            if ("vivo".equals(pack)) {
                VivoSound.update(app, intensity, remainingSeconds);
                return;
            }
            if ("xiaomi".equals(pack)) {
                XiaomiSound.update(app, intensity, remainingSeconds);
                return;
            }
        }
        if (app == null || ticker == null) {
            play(c, intensity, remainingSeconds);
            return;
        }
        warnRes = warnResFor(intensity);
        anchorRemaining = Math.max(0, remainingSeconds);
        startElapsed = SystemClock.elapsedRealtime();
        nextAnnounce = initialAnnounce(anchorRemaining);
        arrivalPlayed = false;
    }

    private static void startTicker(final int s) {
        ticker = new Runnable() {
            @Override
            public void run() {
                if (s != session) return;
                double elapsed = (SystemClock.elapsedRealtime() - startElapsed) / 1000.0;
                double remaining = Math.max(0, anchorRemaining - elapsed);

                if (remaining <= 0) {
                    if (!arrivalPlayed) {
                        arrivalPlayed = true;
                        playClip(R.raw.ceaearthquke, new Runnable() {
                            @Override
                            public void run() {
                                if (s == session) stop();
                            }
                        });
                        return;
                    }
                    return;
                }

                if (nextAnnounce > 0 && remaining < nextAnnounce - 0.5) {
                    int rec = initialAnnounce(remaining);
                    if (rec > 0 && rec < nextAnnounce) nextAnnounce = rec;
                }
                if (!busy && nextAnnounce > 0 && remaining <= nextAnnounce + 0.02) {
                    final int step = nextAnnounce;

                    nextAnnounce = step > FINE_SEC ? step - STEP : step - 1;
                    final int res = rawId("second" + String.format(Locale.US, "%03d", step));
                    if (res != 0) {
                        if (step > FINE_SEC) {

                            playClip(res, new Runnable() {
                                @Override
                                public void run() {
                                    if (s == session) playClip(warnRes, null);
                                }
                            });
                        } else {
                            playClip(res, null);
                        }
                    }
                }
                handler.postDelayed(this, 100);
            }
        };
        handler.postDelayed(ticker, 0);
    }

    private static int initialAnnounce(double anchor) {
        if (anchor <= 0) return 0;
        if (anchor > FINE_SEC) {
            int floor = (int) Math.floor(anchor);
            int step = (floor / STEP) * STEP;
            return Math.max(STEP, Math.min(MAX_SEC, step));
        }
        return Math.max(1, Math.min(FINE_SEC, (int) Math.ceil(anchor)));
    }

    private static int warnResFor(double intensity) {
        if (intensity >= 7) return R.raw.warn1;
        if (intensity >= 5) return R.raw.warn2;
        if (intensity >= 3) return R.raw.warn3;
        return R.raw.warn4;
    }

    private static int rawId(String name) {
        try {
            return app.getResources().getIdentifier(name, "raw", app.getPackageName());
        } catch (Exception e) {
            return 0;
        }
    }

    private static void playClip(int res, final Runnable onDone) {
        if (res == 0) {
            busy = false;
            if (onDone != null) onDone.run();
            return;
        }
        releasePlayer();
        busy = true;
        try {
            MediaPlayer mp = MediaPlayer.create(app, res);
            if (mp == null) {
                busy = false;
                if (onDone != null) onDone.run();
                return;
            }
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    try { m.release(); } catch (Exception ignored) {}
                    if (player == m) player = null;
                    busy = false;
                    if (onDone != null) onDone.run();
                }
            });
            player = mp;
            mp.setVolume(playVolume, playVolume);
            mp.start();
        } catch (Exception e) {
            Log.w(TAG, "音频播放失败：" + e.getMessage());
            busy = false;
            if (onDone != null) onDone.run();
        }
    }

    private static void releasePlayer() {
        MediaPlayer mp = player;
        player = null;
        if (mp == null) return;
        try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) {}
        try { mp.release(); } catch (Exception ignored) {}
    }

    public static boolean isNightNow() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return h >= 22 || h < 7;
    }

    private static Context volumeApp;
    private static int prevMusicVolume = -1;

    public static synchronized void ensureMaxVolume(Context c) {
        if (c == null) return;
        try {
            android.media.AudioManager am = (android.media.AudioManager)
                    c.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
            int cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC);
            if (volumeApp == null) {
                volumeApp = c.getApplicationContext();
                prevMusicVolume = cur;
            }
            if (cur < max) {
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, max, 0);
            }
            Log.i(TAG, "系统媒体音量拉满：" + cur + " → " + max + "（原音量 " + prevMusicVolume + "）");
        } catch (Exception e) {
            Log.w(TAG, "拉满系统音量失败：" + e.getMessage());
        }
    }

    private static void restoreVolume() {
        if (prevMusicVolume < 0 || volumeApp == null) return;
        try {
            android.media.AudioManager am = (android.media.AudioManager)
                    volumeApp.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, prevMusicVolume, 0);
            }
        } catch (Exception ignored) {}
        prevMusicVolume = -1;
        volumeApp = null;
    }

    public static synchronized void playWeather(Context c) {
        stopWeather();
        if (!Prefs.soundEnabled(c.getApplicationContext())) {
            Log.i(TAG, "预警音效已关闭，跳过气象警报音");
            return;
        }
        weatherPlayCount = 0;
        try {
            final MediaPlayer mp = MediaPlayer.create(c.getApplicationContext(), R.raw.weather_alert);
            if (mp == null) return;
            mp.setLooping(false);
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    weatherPlayCount++;
                    if (weatherPlayCount < 3 && weatherPlayer == m) {
                        try { m.seekTo(0); m.start(); } catch (Exception ignored) {}
                    } else {
                        try { m.release(); } catch (Exception ignored) {}
                        if (weatherPlayer == m) weatherPlayer = null;
                    }
                }
            });
            weatherPlayer = mp;
            mp.start();
            Log.i(TAG, "气象提示音开始播放（共 3 遍）");
        } catch (Exception e) {
            Log.w(TAG, "气象提示音播放失败：" + e.getMessage());
        }
    }

    public static synchronized void stopWeather() {
        MediaPlayer mp = weatherPlayer;
        weatherPlayer = null;
        if (mp == null) return;
        try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) {}
        try { mp.release(); } catch (Exception ignored) {}
    }

    public static synchronized void stop() {
        session++;
        iclSession++;
        VivoSound.stop();
        XiaomiSound.stop();
        if (ticker != null) handler.removeCallbacks(ticker);
        ticker = null;
        if (iclTicker != null) handler.removeCallbacks(iclTicker);
        iclTicker = null;
        iclCounting = false;
        busy = false;
        restoreVolume();
        releasePlayer();
        releaseCeaCue();
        releaseIclPlayer();
        releaseIclCue();
        releaseIclHeader();
        nextAnnounce = 0;
        arrivalPlayed = false;
    }

    private static void playIcl(double intensity, int remainingSeconds) {
        iclSession++;
        final int s = iclSession;
        iclAnchorRemaining = Math.max(0, remainingSeconds);
        iclAnchorElapsed = SystemClock.elapsedRealtime();
        iclPendingRemaining = iclAnchorRemaining;
        iclPendingAt = iclAnchorElapsed;
        iclCounting = false;
        iclVariantRes = iclVariant(intensity);
        Log.i(TAG, "ICL 预警音频开始：烈度=" + intensity + " 剩余=" + remainingSeconds);
        if (remainingSeconds < 20) {
            Log.i(TAG, "ICL 剩余 <20 秒，跳过起报头直接读秒");
            startIclCountdown(s);
            return;
        }

        try {
            iclCue = MediaPlayer.create(app, R.raw.icl_cue);
            if (iclCue != null) {
                iclCue.setVolume(playVolume, playVolume);
                iclCue.start();
            }
        } catch (Exception e) {
            Log.w(TAG, "ICL 提示音失败：" + e.getMessage());
        }

        try {
            iclHeader = MediaPlayer.create(app, R.raw.icl_received);
            if (iclHeader == null) {
                startIclCountdown(s);
                return;
            }
            iclHeader.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    try { m.release(); } catch (Exception ignored) {}
                    if (iclHeader == m) iclHeader = null;
                    if (s == iclSession) startIclCountdown(s);
                }
            });
            iclHeader.setVolume(playVolume, playVolume);
            iclHeader.start();
        } catch (Exception e) {
            Log.w(TAG, "ICL 警报头失败：" + e.getMessage());
            startIclCountdown(s);
        }
    }

    private static void startIclCountdown(final int s) {
        if (s != iclSession) return;
        long now = SystemClock.elapsedRealtime();
        double remaining = Math.max(0, iclPendingRemaining - (now - iclPendingAt) / 1000.0);
        if (remaining <= 0) {
            finishIcl(false);
            return;
        }
        iclAnchorRemaining = remaining;
        iclAnchorElapsed = now;
        iclCounting = true;
        openIclVariant(iclVariantRes, remaining);
        iclTicker = new Runnable() {
            @Override
            public void run() {
                if (s != iclSession) return;
                double remain = iclAnchorRemaining
                        - (SystemClock.elapsedRealtime() - iclAnchorElapsed) / 1000.0;
                if (remain <= 0) {
                    finishIcl(true);
                    return;
                }
                handler.postDelayed(this, 200);
            }
        };
        handler.postDelayed(iclTicker, 200);
    }

    private static void updateIcl(double intensity, int remainingSeconds) {
        int res = iclVariant(intensity);
        if (!iclCounting) {
            iclPendingRemaining = Math.max(0, remainingSeconds);
            iclPendingAt = SystemClock.elapsedRealtime();
            iclVariantRes = res;
            return;
        }
        iclAnchorRemaining = Math.max(0, remainingSeconds);
        iclAnchorElapsed = SystemClock.elapsedRealtime();
        if (res != iclVariantRes) {
            iclVariantRes = res;
            openIclVariant(res, remainingSeconds);
        } else {
            seekIcl(remainingSeconds);
        }
    }

    private static void openIclVariant(int res, double remaining) {
        releaseIclPlayer();
        try {
            iclPlayer = MediaPlayer.create(app, res);
            if (iclPlayer == null) return;
            int duration = iclPlayer.getDuration();
            int pos = (int) ((200 - Math.min(200, remaining)) * 1000);
            pos = Math.max(0, Math.min(pos, Math.max(0, duration - 5000)));
            iclPlayer.seekTo(pos);
            iclPlayer.setVolume(playVolume, playVolume);
            iclPlayer.start();
            Log.i(TAG, "ICL 读秒开始：res=" + res + " seek=" + pos + "ms");
        } catch (Exception e) {
            Log.w(TAG, "ICL 读秒失败：" + e.getMessage());
        }
    }

    private static void seekIcl(double remaining) {
        if (iclPlayer == null) return;
        try {
            int duration = iclPlayer.getDuration();
            int pos = (int) ((200 - Math.min(200, remaining)) * 1000);
            pos = Math.max(0, Math.min(pos, Math.max(0, duration - 5000)));
            iclPlayer.seekTo(pos);
        } catch (Exception ignored) {}
    }

    private static int iclVariant(double intensity) {
        if (intensity >= 5.5) return R.raw.icl_int2;
        if (intensity > 2.5) return R.raw.icl_int1;
        return R.raw.icl_int0;
    }

    private static void startCeaCue() {
        try {
            ceaCue = MediaPlayer.create(app, R.raw.cea_cue);
            if (ceaCue != null) {
                ceaCue.setVolume(playVolume, playVolume);
                ceaCue.start();
            }
        } catch (Exception e) {
            Log.w(TAG, "CEA 提示音失败：" + e.getMessage());
        }
    }

    private static void finishIcl(boolean arrival) {
        iclCounting = false;
        if (iclTicker != null) handler.removeCallbacks(iclTicker);
        iclTicker = null;
        releaseIclPlayer();
        releaseIclCue();
        releaseIclHeader();
        if (arrival && app != null) {
            try {
                final MediaPlayer mp = MediaPlayer.create(app, R.raw.ceaearthquke);
                if (mp != null) {
                    mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                        @Override
                        public void onCompletion(MediaPlayer m) {
                            try { m.release(); } catch (Exception ignored) {}
                        }
                    });
                    mp.setVolume(playVolume, playVolume);
                    mp.start();
                    Log.i(TAG, "ICL 到达提示音已播放");
                }
            } catch (Exception e) {
                Log.w(TAG, "ICL 到达提示音失败：" + e.getMessage());
            }
        }
    }

    private static void releaseCeaCue() {
        MediaPlayer mp = ceaCue;
        ceaCue = null;
        if (mp == null) return;
        try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) {}
        try { mp.release(); } catch (Exception ignored) {}
    }

    private static void releaseIclPlayer() {
        MediaPlayer mp = iclPlayer;
        iclPlayer = null;
        if (mp == null) return;
        try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) {}
        try { mp.release(); } catch (Exception ignored) {}
    }

    private static void releaseIclCue() {
        MediaPlayer mp = iclCue;
        iclCue = null;
        if (mp == null) return;
        try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) {}
        try { mp.release(); } catch (Exception ignored) {}
    }

    private static void releaseIclHeader() {
        MediaPlayer mp = iclHeader;
        iclHeader = null;
        if (mp == null) return;
        try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) {}
        try { mp.release(); } catch (Exception ignored) {}
    }
}
