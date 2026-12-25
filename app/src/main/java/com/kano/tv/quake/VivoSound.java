package com.kano.tv.quake;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.SparseIntArray;

public final class VivoSound {

    private static final String TAG = "KanoVivoSound";
    private static volatile float vol = 0.25f;

    private static final int C_ALARM = 0;
    private static final int C_COUNTDOWN = 1;
    private static final int C_SECOND = 2;
    private static final int C_ONE = 3;      
    private static final int C_TEN = 12;
    private static final int C_HUNDRED = 13;
    private static final int C_RED = 14;
    private static final int C_ORANGE = 15;
    private static final int C_YELLOW = 16;
    private static final int C_BLUE = 17;

    private static final int[] CLIPS = {
            R.raw.vivo_eq_alarm,
            R.raw.vivo_eq_countdown,
            R.raw.vivo_eq_second,
            R.raw.vivo_eq_one, R.raw.vivo_eq_two, R.raw.vivo_eq_three, R.raw.vivo_eq_four,
            R.raw.vivo_eq_five, R.raw.vivo_eq_six, R.raw.vivo_eq_seven, R.raw.vivo_eq_eight,
            R.raw.vivo_eq_nine, R.raw.vivo_eq_ten,
            R.raw.vivo_eq_hundred,
            R.raw.vivo_eq_level_red, R.raw.vivo_eq_level_orange,
            R.raw.vivo_eq_level_yellow, R.raw.vivo_eq_level_blue
    };

    private static final int[] DURS = {
            2500, 741, 950,
            309, 368, 416, 404, 360, 305, 366, 291, 437, 456,
            331,
            1700, 1700, 1700, 1700
    };
    private static final int CLIP_COUNT = CLIPS.length;

    private static final SparseIntArray SOUND_ID = new SparseIntArray();
    private static final SparseIntArray DUR_BY_RES = new SparseIntArray();
    private static SoundPool pool;
    private static int loaded = 0;
    private static Context app;
    private static final Handler handler = new Handler(Looper.getMainLooper());

    private static int session = 0;
    private static boolean counting;
    private static int levelIdx = C_BLUE;
    private static int countdown;
    private static boolean levelVoicePlaying;
    private static boolean pendingVoice;
    private static Runnable pendingVoiceRun;

    private static int[] queue;
    private static int queueIdx;
    private static Runnable queueNext;
    private static int queueStream;
    private static Runnable queueDone;

    private static int alarmLoopStream;
    private static Runnable alarmLoopRun;

    private static Runnable ticker;
    private static double anchorRemaining;
    private static long anchorElapsed;
    private static int lastTick = -1;

    private static double pendingIntensity;
    private static int pendingRemaining = -1;

    private VivoSound() {}

    public static void setVolume(float v) {
        vol = Math.max(0f, Math.min(1f, v));
    }

    public static synchronized void prepare(Context c) {
        app = c.getApplicationContext();
        ensurePool(app);
    }

    public static synchronized void play(Context c, double intensity, int remainingSeconds) {
        stop();
        app = c.getApplicationContext();
        ensurePool(app);
        session++;
        counting = true;
        levelIdx = levelOf(intensity);
        countdown = Math.max(0, remainingSeconds);
        anchorRemaining = countdown;
        anchorElapsed = SystemClock.elapsedRealtime();
        levelVoicePlaying = false;
        pendingVoice = false;
        lastTick = -1;
        if (loaded < CLIP_COUNT) {
            pendingIntensity = intensity;
            pendingRemaining = remainingSeconds;
            Log.i(TAG, "vivo 音效片段加载中，等待加载完成后开始");
            return;
        }
        Log.i(TAG, "vivo 预警音效开始：烈度=" + intensity + " 剩余=" + remainingSeconds
                + " 等级=" + levelIdx);
        startLevelVoice();
        startTicker();
    }

    public static synchronized void update(Context c, double intensity, int remainingSeconds) {
        play(c, intensity, remainingSeconds);
    }

    public static synchronized void stop() {
        session++;
        counting = false;
        if (ticker != null) { handler.removeCallbacks(ticker); ticker = null; }
        cancelPendingVoice();
        stopQueue();
        stopAlarmLoop();
        levelVoicePlaying = false;
        pendingRemaining = -1;
    }

    private static int levelOf(double intensity) {
        if (intensity >= 7) return C_RED;
        if (intensity >= 5) return C_ORANGE;
        if (intensity >= 3) return C_YELLOW;
        return C_BLUE;
    }

    private static void ensurePool(Context c) {
        if (pool != null) return;
        DUR_BY_RES.clear();
        for (int i = 0; i < CLIP_COUNT; i++) DUR_BY_RES.put(CLIPS[i], DURS[i]);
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
                if (loaded >= CLIP_COUNT && pendingRemaining >= 0) {
                    int r = pendingRemaining;
                    double it = pendingIntensity;
                    pendingRemaining = -1;
                    play(app, it, r);
                }
            }
        });
        for (int i = 0; i < CLIP_COUNT; i++) {
            SOUND_ID.put(CLIPS[i], pool.load(c, CLIPS[i], 1));
        }
    }

    private static void stopQueue() {   
        if (queueNext != null) { handler.removeCallbacks(queueNext); queueNext = null; }
        if (queueStream > 0 && pool != null) {
            try { pool.stop(queueStream); } catch (Exception ignored) {}
        }
        queueStream = 0;
        levelVoicePlaying = false;
        queue = null;
        queueIdx = 0;
        queueDone = null;
    }

    private static void playArray(int[] arr, Runnable onDone) {   
        stopQueue();
        if (arr == null || arr.length == 0) {
            if (onDone != null) onDone.run();
            return;
        }
        stopAlarmLoop();
        queue = arr;
        queueIdx = 0;
        queueDone = onDone;
        playQueueItem(session);
    }

    private static void playQueueItem(final int s) {
        if (s != session) return;
        if (queue == null) return;
        if (queueIdx >= queue.length) {
            queue = null;
            finishSequence();
            return;
        }
        final int res = queue[queueIdx++];
        int sid = SOUND_ID.get(res, 0);
        if (sid == 0) {
            queueNext = new Runnable() {
                @Override public void run() { playQueueItem(s); }
            };
            handler.postDelayed(queueNext, 100);
            return;
        }
        if (pool != null) queueStream = pool.play(sid, vol, vol, 2, 0, 1f);
        queueNext = new Runnable() {
            @Override public void run() { playQueueItem(s); }
        };
        handler.postDelayed(queueNext, DUR_BY_RES.get(res, 300));
    }

    private static void finishSequence() {
        if (queueDone != null) {
            Runnable r = queueDone;
            queueDone = null;
            r.run();
        }
        boolean z10 = false;
        if ((levelIdx == C_RED || levelIdx == C_ORANGE) && countdown <= 10) z10 = true;
        if (!z10 && levelIdx == C_YELLOW && (countdown > 60 || countdown <= 10)) z10 = true;
        boolean z11 = (z10 || levelIdx != C_BLUE) ? z10 : true;
        if (!z11 && !pendingVoice) startAlarmLoop();
    }

    private static void startLevelVoice() {
        playArray(new int[]{CLIPS[C_ALARM], CLIPS[levelIdx]}, new Runnable() {
            @Override public void run() { levelVoicePlaying = false; }
        });
        levelVoicePlaying = true;
    }

    private static void startAlarmLoop() {
        stopAlarmLoop();
        int sid = SOUND_ID.get(CLIPS[C_ALARM], 0);
        if (sid == 0 || pool == null) return;
        alarmLoopStream = pool.play(sid, vol, vol, 1, 0, 1f);
        alarmLoopRun = new Runnable() {
            @Override public void run() {
                if (!counting) return;
                startAlarmLoop();
            }
        };
        handler.postDelayed(alarmLoopRun, 2500);
    }

    private static void stopAlarmLoop() {
        if (alarmLoopRun != null) { handler.removeCallbacks(alarmLoopRun); alarmLoopRun = null; }
        if (alarmLoopStream > 0 && pool != null) {
            try { pool.stop(alarmLoopStream); } catch (Exception ignored) {}
        }
        alarmLoopStream = 0;
    }

    private static void startTicker() {
        if (ticker != null) handler.removeCallbacks(ticker);
        ticker = new Runnable() {
            @Override public void run() {
                if (!counting) return;
                double remain = anchorRemaining
                        - (SystemClock.elapsedRealtime() - anchorElapsed) / 1000.0;
                int tick = (int) Math.ceil(Math.max(0, remain));
                if (tick != lastTick) {
                    int prev = lastTick;
                    lastTick = tick;
                    onTick(tick, prev);
                }
                if (tick > 0) handler.postDelayed(this, 100);
            }
        };
        handler.postDelayed(ticker, 100);
    }

    private static void onTick(int count, int prev) {
        countdown = count;
        if (count <= 0) {
            if (prev > 0) {
                cancelPendingVoice();
                startLevelVoice();
            }
            return;
        }
        if (count > 10) {
            int n = count - 1;
            if (n <= 10) return;

            if ((levelIdx == C_YELLOW || levelIdx == C_BLUE) && n > 60) return;
            boolean hit;
            if (n < 100) {
                if (n < 30) hit = (n == 25 || n == 20 || n == 15 || (n >= 1 && n <= 10));
                else hit = (n % 10 == 0);
            } else {
                hit = (n % 20 == 0);
            }
            if (hit && !pendingVoice) {
                final int[] arr = numberClips(n);
                if (arr != null) {
                    final int nn = n;
                    pendingVoice = true;
                    pendingVoiceRun = new Runnable() {
                        @Override public void run() {
                            pendingVoiceRun = null;
                            pendingVoice = false;
                            if (!counting) return;
                            if (levelVoicePlaying) return;
                            Log.i(TAG, "vivo 读秒 " + nn + "（剩余 " + countdown + "）");
                            playArray(arr, null);
                        }
                    };
                    handler.postDelayed(pendingVoiceRun, 259);
                }
            }
            return;
        }

        if (levelVoicePlaying) return;
        int[] arr = numberClips(count);
        if (arr != null) {
            Log.i(TAG, "vivo FINAL 读秒 " + count);
            playArray(arr, null);
        }
    }

    private static void cancelPendingVoice() {
        if (pendingVoiceRun != null) { handler.removeCallbacks(pendingVoiceRun); pendingVoiceRun = null; }
        pendingVoice = false;
    }

    private static int[] numberClips(int n) {
        if (n <= 0 || n > 999) return null;
        int[] core;
        if (n <= 10) {
            core = new int[]{ digit(n) };
        } else if (n < 20) {
            core = new int[]{ CLIPS[C_TEN], digit(n - 10) };
        } else if (n < 100) {
            int tens = n / 10, ones = n % 10;
            if (ones == 0) core = new int[]{ digit(tens), CLIPS[C_TEN] };
            else core = new int[]{ digit(tens), CLIPS[C_TEN], digit(ones) };
        } else {
            int h = n / 100, rem = n % 100;
            if (rem >= 10) core = new int[]{ digit(h), CLIPS[C_HUNDRED], digit(rem / 10), CLIPS[C_TEN] };
            else core = new int[]{ digit(h), CLIPS[C_HUNDRED] };
        }
        if (n <= 10) return core;
        int[] full = new int[core.length + 2];
        full[0] = CLIPS[C_COUNTDOWN];
        System.arraycopy(core, 0, full, 1, core.length);
        full[full.length - 1] = CLIPS[C_SECOND];
        return full;
    }

    private static int digit(int d) { return CLIPS[C_ONE + d - 1]; }
}
