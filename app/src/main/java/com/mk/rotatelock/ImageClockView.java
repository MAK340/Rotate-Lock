package com.mk.rotatelock;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.io.File;
import java.util.Calendar;

/**
 * Analog clock drawn from your own images (face, hour, minute, second). Like Anbernic's custom
 * clock: square images, hands pointing at 12 with the pivot in the exact center.
 * Missing parts fall back to the drawn analog clock look.
 */
final class ImageClockView extends View {

    private final Bitmap face, hour, minute, second;
    private final AnalogClockView fallback;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF dst = new RectF();

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidate();
            long every = second != null || fallback != null ? 1000 : 10_000; // the minute hand creeps
            postDelayed(this, every - (System.currentTimeMillis() % every));
        }
    };

    ImageClockView(Context c, int color, int accent, int faceColor, boolean seconds) {
        super(c);
        face = load(c, "face");
        hour = load(c, "hour");
        minute = load(c, "minute");
        second = seconds ? load(c, "second") : null;
        fallback = (hour == null || minute == null) ? new AnalogClockView(c, color, accent, faceColor, seconds) : null;
    }

    static boolean hasImages(Context c) {
        return Theme.clockImage(c, "hour").exists() && Theme.clockImage(c, "minute").exists();
    }

    private static Bitmap load(Context c, String part) {
        File f = Theme.clockImage(c, part);
        return f.exists() ? BitmapFactory.decodeFile(f.getAbsolutePath()) : null;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(tick);
        post(tick);
    }

    /** Only tick while visible. */
    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        removeCallbacks(tick);
        if (isVisible) post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (fallback != null) {
            fallback.layout(0, 0, w, h);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (fallback != null) {
            fallback.draw(c);
            return;
        }
        float size = Math.min(getWidth(), getHeight());
        float left = (getWidth() - size) / 2f, top = (getHeight() - size) / 2f;
        dst.set(left, top, left + size, top + size);
        float cx = dst.centerX(), cy = dst.centerY();
        Calendar cal = Calendar.getInstance();
        float sec = cal.get(Calendar.SECOND);
        float min = cal.get(Calendar.MINUTE) + sec / 60f;
        float hr = cal.get(Calendar.HOUR) + min / 60f;
        if (face != null) c.drawBitmap(face, null, dst, paint);
        draw(c, hour, hr * 30, cx, cy);
        draw(c, minute, min * 6, cx, cy);
        if (second != null) draw(c, second, sec * 6, cx, cy);
    }

    private void draw(Canvas c, Bitmap b, float deg, float cx, float cy) {
        if (b == null) return;
        c.save();
        c.rotate(deg, cx, cy);
        c.drawBitmap(b, null, dst, paint);
        c.restore();
    }
}
