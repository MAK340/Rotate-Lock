package com.mk.rotatelock;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A rounded, glassy pop-up "sheet" that replaces system dialogs. Controller friendly. */
final class Sheet {

    interface OnItem { void picked(int which); }

    private final Context c;
    private final int accent;
    private String title, message;
    private View custom;
    private String[] items;
    private OnItem onItem;
    private boolean[] checked;
    private String posLabel, negLabel;
    private Runnable pos, neg;
    private Dialog dialog;
    private View firstFocus;

    Sheet(Context c, int accent) {
        this.c = c;
        this.accent = Ui.uiAccent(accent);
    }

    Sheet title(String s) { title = s; return this; }
    Sheet message(String s) { message = s; return this; }
    Sheet view(View v) { custom = v; return this; }
    Sheet items(String[] list, OnItem l) { items = list; onItem = l; return this; }
    Sheet checks(String[] list, boolean[] state) { items = list; checked = state; return this; }
    Sheet positive(String label, Runnable r) { posLabel = label; pos = r; return this; }
    Sheet negative(String label, Runnable r) { negLabel = label; neg = r; return this; }

    void dismiss() { if (dialog != null) dialog.dismiss(); }

    Sheet show() {
        dialog = new Dialog(c);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(c, 16);
        panel.setPadding(p, p, p, Ui.dp(c, 12));
        panel.setBackground(Ui.round(0xF2161A28, Ui.dp(c, 24), Ui.dp(c, 2), (accent & 0x00FFFFFF) | 0x88000000));

        if (title != null) {
            TextView t = Ui.text(c, 18, Color.WHITE, 900);
            t.setText(title);
            t.setPadding(Ui.dp(c, 4), 0, 0, Ui.dp(c, 10));
            panel.addView(t);
        }
        if (message != null) {
            TextView m = Ui.text(c, 13, 0xFFC4CADB, 500);
            m.setText(message);
            m.setLineSpacing(0, 1.15f);
            m.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), Ui.dp(c, 10));
            panel.addView(m);
        }
        if (custom != null) {
            ViewGroup parent = (ViewGroup) custom.getParent();
            if (parent != null) parent.removeView(custom);
            panel.addView(custom);
        }
        if (items != null) {
            ScrollView sv = new ScrollView(c);
            sv.setVerticalScrollBarEnabled(false);
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(c, 2), Ui.dp(c, 2), Ui.dp(c, 2), Ui.dp(c, 2));
            sv.addView(col);
            for (int i = 0; i < items.length; i++) {
                final int idx = i;
                LinearLayout r = new LinearLayout(c);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
                r.setBackground(Ui.tile(c, accent, 14));
                r.setFocusable(true);
                r.setClickable(true);
                TextView l = Ui.text(c, 14, Color.WHITE, 700);
                l.setText(items[i]);
                r.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (checked != null) {
                    TextView box = Ui.text(c, 13, Color.WHITE, 900);
                    box.setGravity(Gravity.CENTER);
                    Runnable paint = () -> {
                        box.setText(checked[idx] ? "✓" : "");
                        box.setTextColor(Ui.light(accent) ? Color.BLACK : Color.WHITE);
                        box.setBackground(checked[idx] ? Ui.round(accent, Ui.dp(c, 8), 0, 0)
                                : Ui.round(0x22FFFFFF, Ui.dp(c, 8), Ui.dp(c, 2), 0x55FFFFFF));
                    };
                    paint.run();
                    r.addView(box, new LinearLayout.LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24)));
                    r.setOnClickListener(v -> {
                        checked[idx] = !checked[idx];
                        UiSound.play(c, checked[idx] ? UiSound.ON : UiSound.OFF);
                        paint.run();
                    });
                } else {
                    r.setOnClickListener(v -> {
                        UiSound.play(c, UiSound.SELECT);
                        dismiss();
                        if (onItem != null) onItem.picked(idx);
                    });
                }
                Ui.bounce(r, () -> UiSound.play(c, UiSound.MOVE));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = Ui.dp(c, 5);
                col.addView(r, lp);
                if (firstFocus == null) firstFocus = r;
            }
            int maxH = Math.round(c.getResources().getDisplayMetrics().heightPixels * 0.55f);
            panel.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            sv.post(() -> {
                if (sv.getHeight() > maxH) sv.getLayoutParams().height = maxH;
                sv.requestLayout();
            });
        }
        if (posLabel != null || negLabel != null) {
            LinearLayout buttons = new LinearLayout(c);
            buttons.setGravity(Gravity.END);
            buttons.setPadding(0, Ui.dp(c, 8), 0, 0);
            if (negLabel != null) buttons.addView(button(negLabel, false, () -> { UiSound.play(c, UiSound.BACK); dismiss(); if (neg != null) neg.run(); }));
            if (posLabel != null) buttons.addView(button(posLabel, true, () -> { UiSound.play(c, UiSound.SELECT); dismiss(); if (pos != null) pos.run(); }));
            panel.addView(buttons);
        }

        dialog.setContentView(panel);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = Math.min(Ui.dp(c, 400), Math.round(c.getResources().getDisplayMetrics().widthPixels * 0.86f));
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.55f);
        }
        dialog.setOnKeyListener((d, code, e) -> {
            if (e.getAction() == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_BUTTON_B) {
                UiSound.play(c, UiSound.BACK);
                dismiss();
                return true;
            }
            return false;
        });
        dialog.show();
        panel.setScaleX(0.9f);
        panel.setScaleY(0.9f);
        panel.setAlpha(0f);
        panel.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220).setInterpolator(new OvershootInterpolator(1.6f)).start();
        if (firstFocus != null) firstFocus.requestFocus();
        return this;
    }

    private TextView button(String label, boolean primary, Runnable r) {
        TextView b = Ui.text(c, 14, primary ? (Ui.light(accent) ? Color.BLACK : Color.WHITE) : Color.WHITE, 800);
        b.setText(label);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(c, 18), Ui.dp(c, 9), Ui.dp(c, 18), Ui.dp(c, 9));
        b.setFocusable(true);
        b.setClickable(true);
        if (primary) {
            android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
            s.addState(new int[]{android.R.attr.state_focused}, Ui.round(accent, Ui.dp(c, 20), Ui.dp(c, 3), Color.WHITE));
            s.addState(new int[]{}, Ui.round(accent, Ui.dp(c, 20), 0, 0));
            b.setBackground(s);
        } else {
            b.setBackground(Ui.tile(c, accent, 20));
        }
        b.setOnClickListener(v -> r.run());
        Ui.bounce(b, () -> UiSound.play(c, UiSound.MOVE));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(c, 8);
        b.setLayoutParams(lp);
        if (primary && firstFocus == null && custom == null) firstFocus = b;
        return b;
    }
}
