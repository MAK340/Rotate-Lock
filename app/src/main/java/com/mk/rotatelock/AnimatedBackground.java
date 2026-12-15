package com.mk.rotatelock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/** Slow, light animations behind the lock screen: flowing gradient, drifting particles or twinkling stars. */
final class AnimatedBackground extends View {

    private final int mode, c1, c2, accent;
    private final boolean still;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[][] dots;
    private final long start = System.currentTimeMillis();

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            invalidate();
            postDelayed(this, 40); // ~25 fps is plenty for slow motion
        }
    };

    AnimatedBackground(Context c, int mode, int c1, int c2, int accent) {
        this(c, mode, c1, c2, accent, false);
    }

    AnimatedBackground(Context c, int mode, int c1, int c2, int accent, boolean still) {
        super(c);
        this.still = still;
        this.mode = mode;
        this.c1 = c1;
        this.c2 = c2;
        this.accent = accent;
        Random r = new Random(7);
        int n = mode == Theme.ANIM_STARS ? 70 : 36;
        dots = new float[n][4];
        for (float[] d : dots) {
            d[0] = r.nextFloat();          // x
            d[1] = r.nextFloat();          // y
            d[2] = 0.4f + r.nextFloat();   // size / speed
            d[3] = r.nextFloat() * 6.28f;  // phase
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(frame);
        if (!still) post(frame);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        super.onDetachedFromWindow();
    }

    private static int shiftHue(int color, float deg) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[0] = (hsv[0] + deg + 360f) % 360f;
        return Color.HSVToColor(Color.alpha(color), hsv);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float t = (System.currentTimeMillis() - start) / 1000f;
        switch (mode) {
            case Theme.ANIM_FLOW: {
                float a = t * 0.08f;
                float dx = (float) Math.cos(a) * w, dy = (float) Math.sin(a) * h;
                float shift = (float) Math.sin(t * 0.05f) * 25f;
                paint.setShader(new LinearGradient(w / 2 - dx / 2, h / 2 - dy / 2, w / 2 + dx / 2, h / 2 + dy / 2,
                        shiftHue(c1, shift), shiftHue(c2, -shift), Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, paint);
                paint.setShader(null);
                break;
            }
            case Theme.ANIM_PARTICLES: {
                for (float[] d : dots) {
                    float y = ((d[1] - t * 0.02f * d[2]) % 1f + 1f) % 1f;
                    float x = d[0] + (float) Math.sin(t * 0.3f + d[3]) * 0.02f;
                    paint.setColor(Theme.withAlpha(accent, Math.round(18 + 22 * d[2])));
                    c.drawCircle(x * w, y * h, (2f + 5f * d[2]) * getResources().getDisplayMetrics().density, paint);
                }
                break;
            }
            case Theme.ANIM_STARS: {
                for (float[] d : dots) {
                    float a = 0.5f + 0.5f * (float) Math.sin(t * (0.6f + d[2]) + d[3]);
                    paint.setColor(Theme.withAlpha(Color.WHITE, Math.round(10 + 70 * a)));
                    c.drawCircle(d[0] * w, d[1] * h, (0.8f + 1.6f * d[2]) * getResources().getDisplayMetrics().density, paint);
                }
                break;
            }
        }
    }
}
