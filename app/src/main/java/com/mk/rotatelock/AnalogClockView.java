package com.mk.rotatelock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.util.Calendar;

/** A simple drawn analog clock that follows the theme colors. */
final class AnalogClockView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color, accent, face;
    private final boolean seconds;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidate();
            long now = System.currentTimeMillis();
            postDelayed(this, seconds ? 1000 - (now % 1000) : 60_000 - (now % 60_000));
        }
    };

    AnalogClockView(Context c, int color, int accent, int face, boolean seconds) {
        super(c);
        this.color = color;
        this.accent = accent;
        this.face = face;
        this.seconds = seconds;
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(tick);
        post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(cx, cy) * 0.96f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(face);
        c.drawCircle(cx, cy, r, paint);

        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 60; i++) {
            boolean hour = i % 5 == 0;
            paint.setColor(hour ? color : Theme.withAlpha(color, 40));
            paint.setStrokeWidth(r * (hour ? 0.03f : 0.012f));
            double a = Math.toRadians(i * 6);
            float inner = r * (hour ? 0.82f : 0.88f), outer = r * 0.93f;
            c.drawLine(cx + (float) Math.sin(a) * inner, cy - (float) Math.cos(a) * inner,
                    cx + (float) Math.sin(a) * outer, cy - (float) Math.cos(a) * outer, paint);
        }

        Calendar cal = Calendar.getInstance();
        float sec = cal.get(Calendar.SECOND);
        float min = cal.get(Calendar.MINUTE) + sec / 60f;
        float hr = (cal.get(Calendar.HOUR) + min / 60f);

        hand(c, cx, cy, hr * 30, r * 0.5f, r * 0.055f, color);
        hand(c, cx, cy, min * 6, r * 0.74f, r * 0.04f, color);
        if (seconds) hand(c, cx, cy, sec * 6, r * 0.84f, r * 0.015f, accent);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(accent);
        c.drawCircle(cx, cy, r * 0.045f, paint);
    }

    private void hand(Canvas c, float cx, float cy, float deg, float len, float width, int col) {
        double a = Math.toRadians(deg);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(col);
        c.drawLine(cx - (float) Math.sin(a) * len * 0.12f, cy + (float) Math.cos(a) * len * 0.12f,
                cx + (float) Math.sin(a) * len, cy - (float) Math.cos(a) * len, paint);
    }
}
