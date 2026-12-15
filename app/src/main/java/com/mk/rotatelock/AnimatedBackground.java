package com.mk.rotatelock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * Slow, light animations behind the lock screen. Everything is drawn with plain Canvas calls at
 * ~25 fps, and the loop only runs while the view is actually visible (it stops when the screen is
 * off or the lock screen is hidden), so it costs nothing in the background.
 */
final class AnimatedBackground extends View {

    private static final int[] CONFETTI = {0xFFE4002B, 0xFFFFC300, 0xFF00A651, 0xFF0072CE, 0xFFFFFFFF};

    private final int mode, c1, c2, accent;
    private final boolean still, lightBg;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float[][] dots;
    private RadialGradient[] orbs;
    private final long start = System.currentTimeMillis();
    private boolean running;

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
        this.dp = c.getResources().getDisplayMetrics().density;
        this.lightBg = Ui.light(c1) && Ui.light(c2 == 0 ? c1 : c2);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        Random r = new Random(7);
        int n;
        switch (mode) {
            case Theme.ANIM_STARS: case Theme.ANIM_SNOW: n = 70; break;
            case Theme.ANIM_RAIN: n = 40; break;
            case Theme.ANIM_CONFETTI: case Theme.ANIM_PIXELS: n = 44; break;
            case Theme.ANIM_BOKEH: n = 14; break;
            case Theme.ANIM_RIPPLES: n = 4; break;
            default: n = 30;
        }
        dots = new float[n][5];
        for (float[] d : dots) {
            d[0] = r.nextFloat();          // x
            d[1] = r.nextFloat();          // y
            d[2] = 0.4f + r.nextFloat();   // size / speed
            d[3] = r.nextFloat() * 6.28f;  // phase
            d[4] = r.nextFloat();          // extra (color pick etc.)
        }
    }

    // ---------------------------------------------------------------- run only while visible

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        setRunning(isVisible);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setRunning(isShown());
    }

    @Override
    protected void onDetachedFromWindow() {
        setRunning(false);
        super.onDetachedFromWindow();
    }

    private void setRunning(boolean on) {
        on = on && !still;
        if (on == running) return;
        running = on;
        removeCallbacks(frame);
        if (on) post(frame);
    }

    // ---------------------------------------------------------------- drawing

    private static int shiftHue(int color, float deg) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[0] = (hsv[0] + deg + 360f) % 360f;
        return Color.HSVToColor(Color.alpha(color), hsv);
    }

    /** Color with an alpha from 0 to 255. */
    private static int argb(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
    }

    private int ink(int alpha) {
        return argb(accent, alpha);
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float t = (System.currentTimeMillis() - start) / 1000f;
        if (still) t = 7.5f; // a pleasant frame for thumbnails
        switch (mode) {
            case Theme.ANIM_FLOW: flow(c, w, h, t); break;
            case Theme.ANIM_PARTICLES: particles(c, w, h, t); break;
            case Theme.ANIM_STARS: stars(c, w, h, t); break;
            case Theme.ANIM_WAVES: waves(c, w, h, t); break;
            case Theme.ANIM_GRID: grid(c, w, h, t); break;
            case Theme.ANIM_SYNTH: synth(c, w, h, t); break;
            case Theme.ANIM_RAIN: rain(c, w, h, t); break;
            case Theme.ANIM_BOKEH: bokeh(c, w, h, t); break;
            case Theme.ANIM_SNOW: snow(c, w, h, t); break;
            case Theme.ANIM_PETALS: petals(c, w, h, t); break;
            case Theme.ANIM_SCANLINES: scanlines(c, w, h, t); break;
            case Theme.ANIM_PIXELS: pixels(c, w, h, t); break;
            case Theme.ANIM_AURORA: aurora(c, w, h, t); break;
            case Theme.ANIM_BUBBLES: bubbles(c, w, h, t); break;
            case Theme.ANIM_SPIRAL: spiral(c, w, h, t); break;
            case Theme.ANIM_RIPPLES: ripples(c, w, h, t); break;
            case Theme.ANIM_CONFETTI: confetti(c, w, h, t); break;
        }
    }

    private void flow(Canvas c, float w, float h, float t) {
        float a = t * 0.08f;
        float dx = (float) Math.cos(a) * w, dy = (float) Math.sin(a) * h;
        float shift = (float) Math.sin(t * 0.05f) * 25f;
        paint.setShader(new LinearGradient(w / 2 - dx / 2, h / 2 - dy / 2, w / 2 + dx / 2, h / 2 + dy / 2,
                shiftHue(c1, shift), shiftHue(c2, -shift), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
    }

    private void particles(Canvas c, float w, float h, float t) {
        for (float[] d : dots) {
            float y = frac(d[1] - t * 0.02f * d[2]);
            float x = d[0] + (float) Math.sin(t * 0.3f + d[3]) * 0.02f;
            paint.setColor(ink(Math.round(46 + 56 * d[2])));
            c.drawCircle(x * w, y * h, (2f + 5f * d[2]) * dp, paint);
        }
    }

    private void stars(Canvas c, float w, float h, float t) {
        int base = lightBg ? accent : Color.WHITE;
        for (float[] d : dots) {
            float a = 0.5f + 0.5f * (float) Math.sin(t * (0.6f + d[2]) + d[3]);
            paint.setColor(argb(base, Math.round(25 + 180 * a)));
            c.drawCircle(d[0] * w, d[1] * h, (0.8f + 1.6f * d[2]) * dp, paint);
        }
    }

    /** PSP / PS3-style ribbon of thin lines. */
    private void waves(Canvas c, float w, float h, float t) {
        int base = lightBg ? accent : Color.WHITE;
        stroke.setStrokeWidth(1.2f * dp);
        for (int band = 0; band < 2; band++) {
            float mid = h * (band == 0 ? 0.58f : 0.66f);
            float amp = h * (band == 0 ? 0.09f : 0.06f);
            for (int k = 0; k < 9; k++) {
                path.reset();
                float spread = (k - 4) * dp * (band == 0 ? 4.5f : 3f);
                for (int i = 0; i <= 48; i++) {
                    float x = w * i / 48f;
                    float u = x / w * 6.28f;
                    float y = mid + amp * (float) Math.sin(u * 1.1f + t * 0.35f + band * 2f)
                            + spread * (float) Math.sin(u * 1.7f - t * 0.5f + k * 0.15f);
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                int alpha = Math.round((band == 0 ? 26 : 16) * (1f - Math.abs(k - 4) / 6f));
                stroke.setColor(argb(base, alpha));
                c.drawPath(path, stroke);
            }
        }
    }

    /** Flat grid slowly sliding diagonally (DS menu, Steam Deck). */
    private void grid(Canvas c, float w, float h, float t) {
        float step = 28 * dp;
        float off = frac(t * 0.08f) * step;
        stroke.setStrokeWidth(1f * dp);
        stroke.setColor(ink(lightBg ? 30 : 22));
        for (float x = -step + off; x < w + step; x += step) c.drawLine(x, 0, x, h, stroke);
        for (float y = -step + off; y < h + step; y += step) c.drawLine(0, y, w, y, stroke);
    }

    /** Synthwave sun and perspective grid. */
    private void synth(Canvas c, float w, float h, float t) {
        float horizon = h * 0.62f;
        float sunR = w * 0.2f;
        float sx = w / 2, sy = horizon - sunR * 0.35f;
        paint.setShader(new LinearGradient(0, sy - sunR, 0, sy + sunR, argb(0xFFFFD36E, 140),
                argb(accent, 140), Shader.TileMode.CLAMP));
        c.save();
        c.clipRect(0, 0, w, horizon);
        c.drawCircle(sx, sy, sunR, paint);
        c.restore();
        paint.setShader(null);
        paint.setColor(c1);
        for (int i = 0; i < 5; i++) {               // sun stripes
            float y = sy + sunR * (0.05f + i * 0.17f);
            float hh = (1.5f + i * 1.4f) * dp;
            if (y < horizon) c.drawRect(sx - sunR, y, sx + sunR, Math.min(horizon, y + hh), paint);
        }
        stroke.setStrokeWidth(1.4f * dp);
        stroke.setColor(argb(0xFF01CDFE, 70));
        c.drawLine(0, horizon, w, horizon, stroke);
        for (int i = -10; i <= 10; i++) {           // rays to the vanishing point
            float xb = w / 2 + i * w * 0.16f;
            c.drawLine(w / 2 + i * w * 0.02f, horizon, xb, h, stroke);
        }
        float move = frac(t * 0.5f);
        for (int i = 0; i < 10; i++) {              // lines rushing toward the viewer
            float z = (i + move) / 10f;
            float y = horizon + (h - horizon) * z * z;
            stroke.setColor(argb(0xFF01CDFE, Math.round(25 + 60 * z)));
            c.drawLine(0, y, w, y, stroke);
        }
    }

    /** Falling code columns. */
    private void rain(Canvas c, float w, float h, float t) {
        float cell = 12 * dp;
        for (float[] d : dots) {
            float x = Math.round(d[0] * w / cell) * cell;
            float head = frac(d[1] + t * 0.12f * d[2]) * (h + cell * 14);
            for (int k = 0; k < 12; k++) {
                float y = head - k * cell;
                if (y < -cell || y > h) continue;
                paint.setColor(ink(k == 0 ? 150 : Math.round(70 * (1f - k / 12f))));
                c.drawRect(x, y, x + cell * 0.55f, y + cell * 0.75f, paint);
            }
        }
    }

    /** Big soft out-of-focus lights. */
    private void bokeh(Canvas c, float w, float h, float t) {
        if (orbs == null) {
            orbs = new RadialGradient[dots.length];
            for (int i = 0; i < dots.length; i++) {
                float r = (28 + 46 * dots[i][2]) * dp;
                int col = i % 3 == 0 ? shiftHue(accent, 30) : accent;
                orbs[i] = new RadialGradient(0, 0, r, argb(col, lightBg ? 50 : 60),
                        argb(col, 0), Shader.TileMode.CLAMP);
            }
        }
        for (int i = 0; i < dots.length; i++) {
            float[] d = dots[i];
            float x = (d[0] + 0.06f * (float) Math.sin(t * 0.11f * d[2] + d[3])) * w;
            float y = (d[1] + 0.05f * (float) Math.cos(t * 0.09f * d[2] + d[3])) * h;
            float r = (28 + 46 * d[2]) * dp;
            paint.setShader(orbs[i]);
            c.save();
            c.translate(x, y);
            c.drawCircle(0, 0, r, paint);
            c.restore();
        }
        paint.setShader(null);
    }

    private void snow(Canvas c, float w, float h, float t) {
        int base = lightBg ? accent : Color.WHITE;
        for (float[] d : dots) {
            float y = frac(d[1] + t * 0.03f * d[2]);
            float x = frac(d[0] + 0.03f * (float) Math.sin(t * 0.5f + d[3]));
            paint.setColor(argb(base, Math.round(40 + 70 * (d[2] - 0.4f))));
            c.drawCircle(x * w, y * h, (1f + 2.2f * d[2]) * dp, paint);
        }
    }

    private void petals(Canvas c, float w, float h, float t) {
        for (float[] d : dots) {
            float y = frac(d[1] + t * 0.025f * d[2]);
            float x = frac(d[0] + t * 0.012f + 0.04f * (float) Math.sin(t * 0.7f + d[3]));
            float s = (4f + 4f * d[2]) * dp;
            c.save();
            c.translate(x * w, y * h);
            c.rotate((t * 40f * (d[4] - 0.5f) + d[3] * 57f) % 360f);
            paint.setColor(ink(Math.round(70 + 70 * (d[2] - 0.4f))));
            rect.set(-s, -s * 0.5f, s, s * 0.5f);
            c.drawOval(rect, paint);
            c.restore();
        }
    }

    /** CRT scanlines with a slowly rolling bright band. */
    private void scanlines(Canvas c, float w, float h, float t) {
        int base = lightBg ? Color.BLACK : (Color.red(accent) > 200 && Color.green(accent) < 80 ? accent : Color.WHITE);
        paint.setColor(argb(base, lightBg ? 14 : 10));
        float gap = 3 * dp;
        for (float y = 0; y < h; y += gap) c.drawRect(0, y, w, y + dp, paint);
        float band = 70 * dp;
        float by = frac(t * 0.08f) * (h + band) - band;
        paint.setShader(new LinearGradient(0, by, 0, by + band, argb(base, 0),
                argb(base, lightBg ? 18 : 22), Shader.TileMode.MIRROR));
        c.drawRect(0, by, w, by + band, paint);
        paint.setShader(null);
    }

    /** Chunky pixels drifting up and blinking. */
    private void pixels(Canvas c, float w, float h, float t) {
        float cell = 10 * dp;
        for (float[] d : dots) {
            float x = Math.round(d[0] * w / cell) * cell;
            float y = Math.round(frac(d[1] - t * 0.02f * d[2]) * h / cell) * cell;
            float blink = 0.5f + 0.5f * (float) Math.sin(t * 1.3f * d[2] + d[3]);
            paint.setColor(ink(Math.round(15 + 55 * blink)));
            float s = d[4] > 0.7f ? cell * 2 : cell;
            c.drawRect(x, y, x + s - dp, y + s - dp, paint);
        }
    }

    /** Northern-lights curtains. */
    private void aurora(Canvas c, float w, float h, float t) {
        for (int k = 0; k < 3; k++) {
            int col = k == 1 ? shiftHue(accent, 40) : k == 2 ? shiftHue(accent, -35) : accent;
            float top = h * (0.12f + k * 0.08f);
            float depth = h * (0.28f + k * 0.04f);
            path.reset();
            for (int i = 0; i <= 40; i++) {
                float x = w * i / 40f;
                float u = x / w * 6.28f;
                float y = top + h * 0.06f * (float) Math.sin(u * (1.2f + k * 0.3f) + t * (0.25f + k * 0.07f) + k * 2f);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            for (int i = 40; i >= 0; i--) {
                float x = w * i / 40f;
                float u = x / w * 6.28f;
                float y = top + depth + h * 0.05f * (float) Math.sin(u * 0.9f - t * 0.2f + k);
                path.lineTo(x, y);
            }
            path.close();
            paint.setShader(new LinearGradient(0, top - h * 0.06f, 0, top + depth + h * 0.05f,
                    argb(col, 0), argb(col, 55), Shader.TileMode.CLAMP));
            c.drawPath(path, paint);
        }
        paint.setShader(null);
    }

    private void bubbles(Canvas c, float w, float h, float t) {
        int base = lightBg ? accent : Color.WHITE;
        stroke.setStrokeWidth(1.4f * dp);
        for (float[] d : dots) {
            float y = frac(d[1] - t * 0.03f * d[2]);
            float x = d[0] + 0.03f * (float) Math.sin(t * 0.8f + d[3]);
            float r = (5f + 13f * d[2]) * dp;
            stroke.setColor(argb(base, 45));
            paint.setColor(argb(base, 10));
            c.drawCircle(x * w, y * h, r, paint);
            c.drawCircle(x * w, y * h, r, stroke);
        }
    }

    /** Dreamcast-style swirl. */
    private void spiral(Canvas c, float w, float h, float t) {
        float cx = w * 0.5f, cy = h * 0.5f;
        float maxR = Math.max(w, h) * 0.75f;
        stroke.setStrokeWidth(14 * dp);
        stroke.setColor(ink(lightBg ? 40 : 34));
        path.reset();
        float rot = t * 0.25f;
        for (int i = 0; i <= 220; i++) {
            float th = i / 220f * 6.28f * 3.2f;
            float r = maxR * th / (6.28f * 3.2f);
            float x = cx + r * (float) Math.cos(th + rot);
            float y = cy + r * (float) Math.sin(th + rot);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        c.drawPath(path, stroke);
    }

    private void ripples(Canvas c, float w, float h, float t) {
        float maxR = Math.max(w, h) * 0.6f;
        stroke.setStrokeWidth(1.6f * dp);
        for (float[] d : dots) {
            float cx = d[0] * w, cy = d[1] * h;
            for (int k = 0; k < 3; k++) {
                float p = frac(t * 0.08f * d[2] + d[4] + k / 3f);
                stroke.setColor(ink(Math.round(45 * (1f - p))));
                c.drawCircle(cx, cy, p * maxR, stroke);
            }
        }
    }

    private void confetti(Canvas c, float w, float h, float t) {
        for (float[] d : dots) {
            float y = frac(d[1] + t * 0.04f * d[2]);
            float x = frac(d[0] + 0.03f * (float) Math.sin(t * 0.9f + d[3]));
            float s = (3f + 3f * d[2]) * dp;
            c.save();
            c.translate(x * w, y * h);
            c.rotate((t * 90f * (d[4] - 0.5f) + d[3] * 57f) % 360f);
            int col = CONFETTI[(int) (d[4] * CONFETTI.length) % CONFETTI.length];
            paint.setColor(argb(col, lightBg ? 120 : 110));
            c.drawRect(-s, -s * 0.5f, s, s * 0.5f, paint);
            c.restore();
        }
    }
}
