package com.kano.tv.quake;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class AlertViewFactory {

    private AlertViewFactory() {}

    public static final class Built {
        public final View root;
        public final TextView countdownText;
        public final TextView unitText;
        public final TextView closeButton;
        public final TextView replayButton;
        public final TextView statusText;
        public final TextView arrivedTitle;
        public final TextView arrivedValue;

        Built(View root, TextView countdownText, TextView unitText,
              TextView closeButton, TextView replayButton, TextView statusText,
              TextView arrivedTitle, TextView arrivedValue) {
            this.root = root;
            this.countdownText = countdownText;
            this.unitText = unitText;
            this.closeButton = closeButton;
            this.replayButton = replayButton;
            this.statusText = statusText;
            this.arrivedTitle = arrivedTitle;
            this.arrivedValue = arrivedValue;
        }
    }

    public static Built build(Context ctx, QuakeEvent evt, double dist, double local, int countdown) {
        boolean yellow = local >= 3 && local < 5;
        int fg = yellow ? Color.BLACK : Color.WHITE;
        int dim = yellow ? 0xCC000000 : 0xCCFFFFFF;
        int base = levelColor(local);

        FrameLayout root = new FrameLayout(ctx);
        root.setBackground(bg(local));
        root.addView(new WaveBackdrop(ctx), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(ctx, 48), dp(ctx, 24), dp(ctx, 48), 0);

        String netName = evt.networkName();
        String agency = evt.agencyName();
        int report = Math.max(1, evt.updates);
        String topText = (agency == null || agency.isEmpty()) ? netName : agency;
        topText += " 第" + report + "报";
        TextView net = tv(ctx, topText, 17, false, dim);
        net.setSingleLine(true);
        top.addView(net, new LinearLayout.LayoutParams(0, -2, 1f));

        ImageView topIcon = new ImageView(ctx);
        topIcon.setImageResource(iconResFor(local));
        topIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams tilp = new LinearLayout.LayoutParams(
                dp(ctx, 64), dp(ctx, 64));
        tilp.rightMargin = dp(ctx, 16);
        top.addView(topIcon, tilp);

        TextView close = tv(ctx, "×", 36, false, dim);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(ctx, 20), 0, dp(ctx, 8), 0);
        close.setFocusable(true);
        top.addView(close);

        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(ctx, 56), dp(ctx, 92), dp(ctx, 56), dp(ctx, 12));

        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER);

        TextView arrivedTitle = tv(ctx, "您的预警时间", 26, true, fg);
        arrivedTitle.setGravity(Gravity.CENTER);
        arrivedTitle.setVisibility(View.GONE);
        TextView arrivedValue = tv(ctx, "", 110, true, fg);
        arrivedValue.setGravity(Gravity.CENTER);
        arrivedValue.setIncludeFontPadding(false);
        arrivedValue.setVisibility(View.GONE);

        TextView seconds = tv(ctx, "0", 150, true, fg);
        seconds.setGravity(Gravity.CENTER);
        seconds.setIncludeFontPadding(false);
        TextView unit = tv(ctx, "秒后地震波到达", 24, false, fg);
        unit.setGravity(Gravity.CENTER);
        TextView status = tv(ctx, statusOf(local), 32, true, fg);
        status.setGravity(Gravity.CENTER);
        left.addView(seconds);
        left.addView(unit);
        left.addView(arrivedTitle);
        left.addView(arrivedValue);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.topMargin = dp(ctx, 14);
        left.addView(status, slp);

        LinearLayout right = new LinearLayout(ctx);
        right.setOrientation(LinearLayout.VERTICAL);

        String place = evt.placeName == null ? "" : evt.placeName;
        LinearLayout row1 = new LinearLayout(ctx);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(gridCard(ctx, "≋", "预计烈度 " + fmt(local), descriptor(local), fg, dim, 22, false),
                new LinearLayout.LayoutParams(0, dp(ctx, 86), 1f));
        LinearLayout.LayoutParams g1 = new LinearLayout.LayoutParams(0, dp(ctx, 86), 1f);
        g1.leftMargin = dp(ctx, 10);
        row1.addView(gridCard(ctx, "◎", "震中距你", Math.round(dist) + "km", fg, dim, 22, false), g1);
        right.addView(row1, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout row2 = new LinearLayout(ctx);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(gridCardMarquee(ctx, "⊙", "震中位置", place, fg, dim, 22),
                new LinearLayout.LayoutParams(0, dp(ctx, 92), 1f));
        LinearLayout.LayoutParams g2 = new LinearLayout.LayoutParams(0, dp(ctx, 92), 1f);
        g2.leftMargin = dp(ctx, 10);
        row2.addView(gridCard(ctx, "⚠", "预警震级", fmt(evt.magnitude) + "级", fg, dim, 22, false), g2);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(-1, -2);
        r2lp.topMargin = dp(ctx, 6);
        right.addView(row2, r2lp);

        LinearLayout timeCard = new LinearLayout(ctx);
        timeCard.setOrientation(LinearLayout.HORIZONTAL);
        timeCard.setGravity(Gravity.CENTER_VERTICAL);
        timeCard.setPadding(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), dp(ctx, 8));
        timeCard.setBackground(round(ctx, 0x40000000, 16));
        timeCard.addView(tv(ctx, "◷", 16, false, dim));
        TextView tLabel = tv(ctx, "发震时间", 14, false, dim);
        LinearLayout.LayoutParams tllp = new LinearLayout.LayoutParams(-2, -2);
        tllp.leftMargin = dp(ctx, 8);
        timeCard.addView(tLabel, tllp);
        timeCard.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
        timeCard.addView(tv(ctx, evt.shockTimeText(), 20, true, fg));
        LinearLayout.LayoutParams tclp = new LinearLayout.LayoutParams(-1, -2);
        tclp.topMargin = dp(ctx, 6);
        right.addView(timeCard, tclp);

        LinearLayout tips = new LinearLayout(ctx);
        tips.setOrientation(LinearLayout.HORIZONTAL);
        tips.setGravity(Gravity.CENTER_VERTICAL);
        tips.setPadding(dp(ctx, 18), dp(ctx, 10), dp(ctx, 18), dp(ctx, 10));
        tips.setBackground(round(ctx, 0x33FF5252, 14));
        TextView warn = tv(ctx, "⚠", 28, true, 0xFFFF7043);
        tips.addView(warn);
        TextView tipText = tv(ctx,
                "地震避险要点：勿慌乱、先躲避、后撤离、找空间、保护头、忌电梯",
                16, false, fg);
        tipText.setLineSpacing(dp(ctx, 3), 1f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = dp(ctx, 12);
        tips.addView(tipText, tlp);
        LinearLayout.LayoutParams tipsLp = new LinearLayout.LayoutParams(-1, -2);
        tipsLp.topMargin = dp(ctx, 6);
        right.addView(tips, tipsLp);

        TextView guide = tv(ctx, "地震避险指南", 18, true, levelColor(local));
        guide.setGravity(Gravity.CENTER);
        guide.setPadding(dp(ctx, 24), dp(ctx, 8), dp(ctx, 24), dp(ctx, 8));
        guide.setBackground(round(ctx, 0xFFFFFFFF, 12));
        guide.setFocusable(true);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2);
        glp.topMargin = dp(ctx, 8);
        right.addView(guide, glp);

        String sourceText = "消息来源：" + netName
                + (netName.contains("中国地震预警网") || netName.contains("大陆地震预警网")
                   ? "提供（试运行）" : "");
        TextView source = tv(ctx, sourceText, 13, false, dim);
        source.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams srcLp = new LinearLayout.LayoutParams(-1, -2);
        srcLp.topMargin = dp(ctx, 4);
        right.addView(source, srcLp);

        content.addView(left, new LinearLayout.LayoutParams(0, -1, 1f));

        FrameLayout rightPanel = new FrameLayout(ctx);
        ImageView rightWm = new ImageView(ctx);
        rightWm.setImageResource(R.drawable.quake_watermark);
        rightWm.setScaleType(ImageView.ScaleType.FIT_CENTER);
        rightWm.setAlpha(0.07f);
        rightPanel.addView(rightWm, new FrameLayout.LayoutParams(
                dp(ctx, 460), dp(ctx, 460), Gravity.CENTER));
        rightPanel.addView(right, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, -1, 1.08f);
        rlp.leftMargin = dp(ctx, 40);
        content.addView(rightPanel, rlp);

        root.addView(content, new FrameLayout.LayoutParams(-1, -1));
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        return new Built(root, seconds, unit, close, null, status, arrivedTitle, arrivedValue);
    }

    public static void startCountdown(final Built built, final int remainingSeconds) {
        final Handler handler = new Handler(Looper.getMainLooper());
        final long start = SystemClock.elapsedRealtime();
        final int[] last = {Integer.MIN_VALUE};
        Runnable ticker = new Runnable() {
            @Override
            public void run() {
                double remain = remainingSeconds - (SystemClock.elapsedRealtime() - start) / 1000.0;
                if (remain <= 0) {

                    built.countdownText.setVisibility(View.GONE);
                    if (built.unitText != null) built.unitText.setVisibility(View.GONE);
                    if (built.arrivedTitle != null) built.arrivedTitle.setVisibility(View.VISIBLE);
                    if (built.arrivedValue != null) {
                        built.arrivedValue.setVisibility(View.VISIBLE);
                        built.arrivedValue.setText(remainingSeconds > 0
                                ? remainingSeconds + " 秒" : "0 秒");
                    }
                    if (built.statusText != null) built.statusText.setText("地震波已到达");
                    return;
                }
                int shown = (int) Math.ceil(remain);
                if (shown != last[0]) {
                    last[0] = shown;
                    built.countdownText.setText(String.valueOf(shown));
                }
                handler.postDelayed(this, 100);
            }
        };
        handler.post(ticker);
    }

    private static void fitText(final TextView v, final String text, final int maxLines) {
        v.post(new Runnable() {
            @Override
            public void run() {
                int width = v.getWidth() - v.getPaddingLeft() - v.getPaddingRight();
                int height = v.getHeight();
                if (width <= 0 || height <= 0) return;
                android.text.TextPaint paint = v.getPaint();
                float start = v.getTextSize();
                float min = dp(v.getContext(), 11);
                float step = Math.max(1f, v.getResources().getDisplayMetrics().density);
                for (float size = start; size >= min; size -= step) {
                    paint.setTextSize(size);
                    android.text.StaticLayout layout = android.text.StaticLayout.Builder
                            .obtain(text, 0, text.length(), paint, width)
                            .setMaxLines(maxLines)
                            .setLineSpacing(dp(v.getContext(), 1), 1f)
                            .setIncludePad(false)
                            .build();
                    if (layout.getHeight() <= height && layout.getLineCount() <= maxLines) {
                        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
                        return;
                    }
                }
                v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, min);
            }
        });
    }

    private static String formatPlace(String place) {
        if (place == null) return "";
        String p = place.trim();
        if (p.length() <= 8 || p.contains("\n")) return p;
        int idx = -1;
        for (String sep : new String[]{"市", "州", "县"}) {
            int i = p.indexOf(sep);
            if (i > 0 && i < p.length() - 1) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return p;
        return p.substring(0, idx + 1) + "\n" + p.substring(idx + 1);
    }

    private static LinearLayout gridCard(Context ctx, String icon, String label, String value,
                                         int fg, int dim, int valueSize, boolean wrap) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 10));
        card.setBackground(round(ctx, 0x40000000, 16));

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ic = tv(ctx, icon, 16, false, dim);
        head.addView(ic);
        TextView l = tv(ctx, label, 14, false, dim);
        l.setSingleLine(true);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
        llp.leftMargin = dp(ctx, 8);
        head.addView(l, llp);
        card.addView(head);

        final String shown = value == null || value.isEmpty() ? "--" : value;
        TextView v = tv(ctx, shown, valueSize, true, fg);
        v.setSingleLine(!wrap);
        v.setMaxLines(wrap ? 2 : 1);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setGravity(Gravity.BOTTOM);
        v.setIncludeFontPadding(false);
        if (wrap) {
            v.setLineSpacing(dp(ctx, 1), 1f);
            fitText(v, shown, 2);
        }
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, 0, 1f);
        vlp.topMargin = dp(ctx, 4);
        card.addView(v, vlp);
        return card;
    }

    private static LinearLayout gridCardMarquee(Context ctx, String icon, String label, String value,
                                                int fg, int dim, int valueSize) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 10));
        card.setBackground(round(ctx, 0x40000000, 16));

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ic = tv(ctx, icon, 16, false, dim);
        head.addView(ic);
        TextView l = tv(ctx, label, 14, false, dim);
        l.setSingleLine(true);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
        llp.leftMargin = dp(ctx, 8);
        head.addView(l, llp);
        card.addView(head);

        final String shown = value == null || value.isEmpty() ? "--" : value;
        final TextView v = tv(ctx, shown, valueSize, true, fg);
        v.setSingleLine(true);
        v.setHorizontallyScrolling(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        v.setMarqueeRepeatLimit(-1);
        v.setSelected(true);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setIncludeFontPadding(false);
        v.post(new Runnable() {
            @Override public void run() {
                v.setSelected(true);
            }
        });
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, 0, 1f);
        vlp.topMargin = dp(ctx, 4);
        card.addView(v, vlp);
        return card;
    }

    private static LinearLayout column(Context ctx, String label, String value,
                                       int fg, int dim, float weight, int valueSize) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        TextView l = tv(ctx, label, 13, false, dim);
        l.setGravity(Gravity.CENTER);
        TextView v = tv(ctx, value == null || value.isEmpty() ? "--" : value, valueSize, true, fg);
        v.setGravity(Gravity.CENTER);
        v.setMaxLines(2);
        col.addView(l);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, -2);
        vlp.topMargin = dp(ctx, 5);
        col.addView(v, vlp);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, weight));
        return col;
    }

    private static int iconResFor(double local) {
        if (local >= 7) return R.drawable.quake_red;
        if (local >= 5) return R.drawable.quake_orange;
        if (local >= 3) return R.drawable.quake_yellow;
        return R.drawable.quake_blue;
    }

    private static int levelColor(double local) {
        if (local >= 7) return 0xFFC62828;
        if (local >= 5) return 0xFFEF6C00;
        if (local >= 3) return 0xFFF9A825;
        return 0xFF3F3DBF;
    }

    private static GradientDrawable bg(double local) {
        int base = levelColor(local);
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

    private static String statusOf(double local) {
        if (local >= 7) return "强破坏，请立即避险";
        if (local >= 5) return "预估有破坏，请立即避险";
        if (local >= 3) return "强烈有感，请注意避险";
        if (local >= 1) return "轻微有感，请注意避险";
        return "无感，请勿惊慌";
    }

    private static String descriptor(double local) {
        if (local >= 7) return "强破坏";
        if (local >= 5) return "预估有破坏";
        if (local >= 3) return "强烈有感";
        if (local >= 1) return "轻微有感";
        return "无感";
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.US, "%.1f", v);
    }

    private static TextView tv(Context c, String text, int size, boolean bold, int color) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    private static GradientDrawable round(Context c, int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    private static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static final class WaveBackdrop extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Runnable ticker = new Runnable() {
            @Override
            public void run() {
                invalidate();
                postDelayed(this, 40);
            }
        };

        WaveBackdrop(Context c) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(c, 1));
            paint.setColor(0x20FFFFFF);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            postDelayed(ticker, 40);
        }

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(ticker);
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            float t = (SystemClock.uptimeMillis() % 60000L) / 1000f;
            for (int k = 0; k < 6; k++) {
                Path path = new Path();
                for (int x = 0; x <= w; x += 10) {
                    float y = (float) (h * 0.12 + k * dp(getContext(), 14)
                            + Math.sin(x * 0.012 + k * 0.8 + t * 1.2) * dp(getContext(), 6)
                            + Math.sin(x * 0.004 - t * 0.7 + k * 1.7) * dp(getContext(), 3));
                    if (x == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                canvas.drawPath(path, paint);
            }
        }
    }
}
