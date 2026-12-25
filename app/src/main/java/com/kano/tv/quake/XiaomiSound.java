package com.kano.tv.quake;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.SparseIntArray;

import java.util.ArrayList;
import java.util.List;

public final class XiaomiSound {

    private static final String TAG = "KanoMiSound";
    private static volatile float vol = 0.25f;
    private static final long INTERVAL = 500L;

    private static final int[] RES = {
            0,
            R.raw.mi_eq_one, R.raw.mi_eq_two, R.raw.mi_eq_three, R.raw.mi_eq_four,
            R.raw.mi_eq_five, R.raw.mi_eq_six, R.raw.mi_eq_seven, R.raw.mi_eq_eight,
            R.raw.mi_eq_nine, R.raw.mi_eq_ten,
            R.raw.mi_eq_non, R.raw.mi_eq_di, R.raw.mi_eq_didi, R.raw.mi_eq_wu,
            0
    };

    private static final int[] ALERTS = {
            R.raw.mi_eq_alert_0, R.raw.mi_eq_alert_1, R.raw.mi_eq_alert_2,
            R.raw.mi_eq_alert_3, R.raw.mi_eq_alert_4
    };

    private static final int[] LOAD_LIST = {
            R.raw.mi_eq_one, R.raw.mi_eq_two, R.raw.mi_eq_three, R.raw.mi_eq_four,
            R.raw.mi_eq_five, R.raw.mi_eq_six, R.raw.mi_eq_seven, R.raw.mi_eq_eight,
            R.raw.mi_eq_nine, R.raw.mi_eq_ten,
            R.raw.mi_eq_non, R.raw.mi_eq_di, R.raw.mi_eq_didi, R.raw.mi_eq_wu,
            R.raw.mi_eq_alert_0, R.raw.mi_eq_alert_1, R.raw.mi_eq_alert_2,
            R.raw.mi_eq_alert_3, R.raw.mi_eq_alert_4
    };
    private static final int TOTAL = LOAD_LIST.length;

    private static final SparseIntArray SOUND_ID = new SparseIntArray();
    private static SoundPool pool;
    private static int loaded = 0;
    private static Context app;
    private static final Handler handler = new Handler(Looper.getMainLooper());

    private static int session = 0;
    private static int mediaTime = 4000;
    private static int alertRes = R.raw.mi_eq_alert_2;
    private static final List<Integer> list = new ArrayList<Integer>();
    private static int idx = 0;
    private static Runnable nextRun;
    private static int streamId;

    private static boolean pending;
    private static double pendingIntensity;
    private static int pendingCountdown;

    private XiaomiSound() {}

    public static void setVolume(float v) {
        vol = Math.max(0f, Math.min(1f, v));
    }

    public static synchronized void prepare(Context c) {
        app = c.getApplicationContext();
        ensurePool(app);
    }

    public static synchronized void play(Context c, double intensity, int countdown) {
        stop();
        app = c.getApplicationContext();
        ensurePool(app);
        session++;
        alertRes = alertResOf(intensity);
        RES[15] = alertRes;
        mediaTime = intensity < 3.0 ? 4000 : 6000;
        if (loaded < TOTAL) {
            pending = true;
            pendingIntensity = intensity;
            pendingCountdown = countdown;
            Log.i(TAG, "小米音效片段加载中，等待加载完成后开始");
            return;
        }
        buildList(intensity, countdown);
        Log.i(TAG, "小米预警音效开始：烈度=" + intensity + " 倒计时=" + countdown
                + " 列表长度=" + list.size());
        idx = 0;
        playNext(session);
    }

    public static synchronized void update(Context c, double intensity, int countdown) {
        play(c, intensity, countdown);
    }

    public static synchronized void stop() {
        session++;
        if (nextRun != null) { handler.removeCallbacks(nextRun); nextRun = null; }
        if (streamId > 0 && pool != null) {
            try { pool.stop(streamId); } catch (Exception ignored) {}
        }
        streamId = 0;
        list.clear();
        idx = 0;
        pending = false;
    }

    private static int alertResOf(double intensity) {
        if (intensity == 1.0) return ALERTS[0];
        if (intensity == 2.0) return ALERTS[1];
        if (intensity < 5.0) return ALERTS[2];
        return intensity < 7.0 ? ALERTS[3] : ALERTS[4];
    }

    private static void ensurePool(Context c) {
        if (pool != null) return;
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setLegacyStreamType(AudioManager.STREAM_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build();
        SOUND_ID.clear();
        loaded = 0;
        pool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
            @Override public void onLoadComplete(SoundPool sp, int sampleId, int status) {
                loaded++;
                if (loaded >= TOTAL && pending) {
                    pending = false;
                    play(app, pendingIntensity, pendingCountdown);
                }
            }
        });
        for (int i = 0; i < TOTAL; i++) {
            SOUND_ID.put(LOAD_LIST[i], pool.load(c, LOAD_LIST[i], 1));
        }
    }

    private static void buildList(double intensity, int countdown) {
        list.clear();
        if (countdown <= 0) {
            list.add(alertRes);
            list.add(alertRes);
            if (intensity >= 5.0) {
                for (int i = 0; i < 8; i++) list.add(alertRes);
            }
            return;
        }
        int kind = intensity <= 3.0 ? 0 : (intensity <= 5.0 ? 1 : 2);
        addToPlayList(kind, countdown);
    }

    private static void addToPlayList(int kind, int countdown) {
        int i12 = 10;
        int iMin = countdown;
        final int first = countdown;
        boolean z10 = false;
        boolean z11 = false;
        while (iMin > -2) {
            if (iMin == first) {
                list.add(RES[11]);                     
            } else if (iMin <= 0) {
                list.add(alertRes);
            } else if (iMin > i12) {
                if (iMin > 99) {
                    list.add(RES[11]);
                    list.add(RES[11]);
                } else if (z10) {
                    int i13 = iMin / 10;
                    int i14 = iMin % 10;
                    if (z11) {
                        list.add(suffixRes(kind));
                        list.add(RES[11]);
                        z11 = false;
                    } else {
                        list.add(i13 == 1 ? RES[10] : RES[i13]);
                        list.add(i14 == 0 ? RES[10] : RES[i14]);
                        z11 = true;
                    }
                } else {
                    list.add(alertRes);
                    iMin -= mediaTime / 1000;
                    z10 = true;
                }
            } else if (z10) {
                list.add(RES[iMin]);
                list.add(suffixRes(kind));
            } else {
                list.add(alertRes);
                iMin -= Math.min(mediaTime / 1000, iMin);
                z10 = true;
            }
            iMin--;
            i12 = 10;
        }
    }

    private static int suffixRes(int kind) {
        if (kind == 0) return RES[11];   
        if (kind == 1) return RES[12];   
        return RES[13];                 
    }

    private static void playNext(final int s) {
        if (s != session) return;
        if (idx >= list.size()) return;
        int res = list.get(idx++);
        int sid = SOUND_ID.get(res, 0);
        if (sid != 0 && pool != null) {
            streamId = pool.play(sid, vol, vol, 0, 0, 1f);
        }
        if (idx >= list.size()) {

            return;
        }
        long delay = (res == alertRes) ? mediaTime : INTERVAL;
        nextRun = new Runnable() {
            @Override public void run() { playNext(s); }
        };
        handler.postDelayed(nextRun, delay);
    }
}
