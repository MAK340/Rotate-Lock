package com.mk.rotatelock;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

/** Shared look for the app's own screens ("silk"-style: soft glass panels, chunky rounded tiles, Nunito). */
final class Ui {
    private Ui() {}

    private static Typeface nunitoBase;

    /** Nunito at a given weight (300–900). Falls back to sans-serif. */
    static Typeface nunito(Context c, int weight) {
        try {
            if (nunitoBase == null) nunitoBase = c.getResources().getFont(R.font.nunito);
            if (Build.VERSION.SDK_INT >= 28) return Typeface.create(nunitoBase, weight, false);
            return weight >= 700 ? Typeface.create(nunitoBase, Typeface.BOLD) : nunitoBase;
        } catch (Exception e) {
            return Typeface.create("sans-serif", weight >= 700 ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static TextView text(Context c, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(nunito(c, weight));
        t.setIncludeFontPadding(false);
        return t;
    }

    static GradientDrawable round(int color, float radiusPx, int strokePx, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        if (strokePx > 0) g.setStroke(strokePx, strokeColor);
        return g;
    }

    /** Frosted glass panel. */
    static Drawable glass(Context c, float radiusDp) {
        return round(0x26FFFFFF, dp(c, radiusDp), dp(c, 1), 0x33FFFFFF);
    }

    /** Tile background: glass normally, brighter with an accent ring when focused. */
    static Drawable tile(Context c, int accent, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, round(0x40FFFFFF, dp(c, radiusDp), dp(c, 3), accent));
        s.addState(new int[]{android.R.attr.state_pressed}, round(0x38FFFFFF, dp(c, radiusDp), dp(c, 1), 0x55FFFFFF));
        s.addState(new int[]{}, round(0x1FFFFFFF, dp(c, radiusDp), dp(c, 1), 0x26FFFFFF));
        return s;
    }

    /** Makes a view pop a little when it gets focus, with a springy overshoot. */
    static void bounce(View v, Runnable onFocus) {
        OvershootInterpolator spring = new OvershootInterpolator(2.2f);
        v.setOnFocusChangeListener((view, has) -> {
            view.animate().scaleX(has ? 1.035f : 1f).scaleY(has ? 1.035f : 1f)
                    .setInterpolator(spring).setDuration(has ? 220 : 140).start();
            if (Build.VERSION.SDK_INT >= 21) view.setTranslationZ(has ? dp(view.getContext(), 6) : 0);
            if (has && onFocus != null && !view.isInTouchMode()) onFocus.run();
        });
    }

    /** A round controller-button glyph like (A). */
    static TextView glyph(Context c, String label, int bg, int fg) {
        TextView t = text(c, label.length() > 1 ? 9 : 11, fg, 900);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        int h = dp(c, 20);
        t.setMinWidth(h);
        t.setHeight(h);
        t.setPadding(dp(c, 5), 0, dp(c, 5), 0);
        t.setBackground(round(bg, h / 2f, 0, 0));
        return t;
    }

    /** Readable accent on the app's dark glass: lifts very dark accents. */
    static int uiAccent(int accent) {
        float[] hsv = new float[3];
        Color.colorToHSV(accent, hsv);
        if (hsv[2] < 0.65f) hsv[2] = 0.85f;
        if (hsv[1] > 0.9f) hsv[1] = 0.85f;
        return Color.HSVToColor(hsv);
    }

    static int darken(int color, float f) {
        return Color.rgb(Math.round(Color.red(color) * f), Math.round(Color.green(color) * f), Math.round(Color.blue(color) * f));
    }

    static boolean light(int c) {
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0 > 0.6;
    }
}
