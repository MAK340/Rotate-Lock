package com.mk.rotatelock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Controller-first customize screen: live preview on the left, settings on the right.
 * D-pad up/down moves between rows, left/right changes the value, A opens pickers.
 */
public class CustomizeActivity extends Activity {

    private static final int PICK_IMAGE = 42;

    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFE8EEFF, 0xFFC8D2EA, 0xFF9FAACC, 0xFF8FA3D9, 0xFF6C8CFF, 0xFF38BDF8, 0xFF7DD3FC,
            0xFF2DD4BF, 0xFF7CF5D0, 0xFF4ADE80, 0xFFA3E635, 0xFFFACC15, 0xFFFFB061, 0xFFFB923C, 0xFFF43F5E,
            0xFFEC4899, 0xFFFF2BD6, 0xFFA855F7, 0xFF7C3AED, 0xFF3D5A80, 0xFF1E2A4A, 0xFF0E4D5C, 0xFF03223F,
            0xFF16203A, 0xFF0B1020, 0xFF1A1033, 0xFF2A0E0E, 0xFF6B2A10, 0xFF0A0014, 0xFF2A2A2E, 0xFF000000,
            0xFFB9C0C9, 0xFFE7EAEE, 0xFFF5F1E8, 0xFF22201C,
    };

    private Theme t;
    private FrameLayout previewBox;
    private LinearLayout list;
    private final List<Runnable> refreshers = new ArrayList<>();
    private int previewSize;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        t = Theme.load(this);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        boolean wide = dm.widthPixels >= dm.heightPixels;

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        outer.setBackgroundColor(0xFF0E121C);
        outer.setPadding(dp(10), dp(10), dp(10), dp(10));

        // Preview column
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        previewSize = Math.round(Math.min(dm.widthPixels, dm.heightPixels) * 0.40f);
        previewBox = new FrameLayout(this);
        previewBox.setClipChildren(true);
        previewBox.setClipToOutline(true);
        GradientDrawable frame = new GradientDrawable();
        frame.setCornerRadius(dp(10));
        frame.setColor(Color.BLACK);
        previewBox.setBackground(frame);
        left.addView(previewBox, new LinearLayout.LayoutParams(previewSize, previewSize));
        TextView pl = text(11, 0xFF8792AD);
        pl.setText("Live preview");
        pl.setPadding(0, dp(4), 0, dp(8));
        left.addView(pl);
        Button full = button("Full preview");
        full.setOnClickListener(v -> startActivity(new Intent(this, LockActivity.class)));
        left.addView(full, new LinearLayout.LayoutParams(previewSize, ViewGroup.LayoutParams.WRAP_CONTENT));
        Button reset = button("Reset to preset");
        reset.setOnClickListener(v -> { t = t.withPreset(t.preset); changed(true); });
        left.addView(reset, new LinearLayout.LayoutParams(previewSize, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams leftLp = wide
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        leftLp.rightMargin = dp(10);
        outer.addView(left, leftLp);

        // Settings column
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        outer.addView(scroll, wide
                ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildRows();
        setContentView(outer);
        renderPreview();
        if (list.getChildCount() > 1) list.getChildAt(1).requestFocus();
    }

    // ---------------------------------------------------------------- rows

    private void buildRows() {
        list.removeAllViews();
        refreshers.clear();

        header("Theme");
        choice("Preset", Theme.PRESETS, () -> indexOf(Theme.PRESETS, t.preset), i -> { t = t.withPreset(Theme.PRESETS[i]); changed(true); }, false);

        header("Background");
        choice("Type", new String[]{"Gradient", "Solid color", "My image"}, () -> t.bgType, i -> {
            t.bgType = i;
            if (i == Theme.BG_IMAGE && !Theme.backgroundFile(this).exists()) pickImage();
        });
        color("Color 1", () -> t.bg1, c -> t.bg1 = c);
        color("Color 2", () -> t.bg2, c -> t.bg2 = c);
        choice("Gradient direction", new String[]{"Vertical", "Diagonal", "Horizontal", "Radial"}, () -> t.bgAngle, i -> t.bgAngle = i);
        action("Pick background image…", this::pickImage);
        number("Image dimming", 0, 90, 5, "%", () -> t.bgDim, v -> t.bgDim = v);
        toggle("Album art as background", () -> t.artBackground, v -> t.artBackground = v);

        header("Colors");
        color("Text", () -> t.text, c -> t.text = c);
        color("Accent", () -> t.accent, c -> t.accent = c);
        color("Cards", () -> t.card, c -> t.card = c);
        number("Card opacity", 0, 100, 5, "%", () -> t.cardAlpha, v -> t.cardAlpha = v);
        number("Corner roundness", 0, 28, 2, "dp", () -> t.radius, v -> t.radius = v);

        header("Clock");
        choice("Style", new String[]{"Digital", "Stacked", "Analog", "Small"}, () -> t.clockStyle, i -> t.clockStyle = i);
        choice("Font", Theme.FONTS, () -> t.clockFont, i -> t.clockFont = i);
        number("Size", 36, 120, 4, "", () -> t.clockSize, v -> t.clockSize = v);
        choice("Hours", new String[]{"System", "12-hour", "24-hour"}, () -> t.hourFormat, i -> t.hourFormat = i);
        toggle("Seconds", () -> t.seconds, v -> t.seconds = v);
        toggle("Clock in accent color", () -> t.clockAccent, v -> t.clockAccent = v);

        header("Layout");
        choice("Arrangement", new String[]{"Stacked", "Split", "Centered"}, () -> t.layout, i -> t.layout = i);
        choice("Alignment", new String[]{"Center", "Left"}, () -> t.align, i -> t.align = i);
        choice("Notifications as", new String[]{"Cards", "Compact list", "App icons"}, () -> t.notifStyle, i -> t.notifStyle = i);
        number("Max notifications", 1, 12, 1, "", () -> t.maxNotifs, v -> t.maxNotifs = v);

        header("What's shown");
        toggle("Date", () -> t.showDate, v -> t.showDate = v);
        toggle("Battery", () -> t.showBattery, v -> t.showBattery = v);
        toggle("Music card", () -> t.showMedia, v -> t.showMedia = v);
        toggle("Notifications", () -> t.showNotifs, v -> t.showNotifs = v);
        toggle("Hide notification text", () -> t.privacy, v -> t.privacy = v);
        toggle("Unlock hint", () -> t.showHint, v -> t.showHint = v);
        action("Hide apps…", this::pickHiddenApps);
    }

    private void changed(boolean rebuildRows) {
        t.save(this);
        if (rebuildRows) {
            View f = getCurrentFocus();
            int idx = f == null ? -1 : list.indexOfChild(f);
            buildRows();
            if (idx >= 0 && idx < list.getChildCount()) list.getChildAt(idx).requestFocus();
        } else {
            for (Runnable r : refreshers) r.run();
        }
        renderPreview();
    }

    private void renderPreview() {
        previewBox.removeAllViews();
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int full = Math.min(dm.widthPixels, dm.heightPixels);
        LockView v = new LockView(this, t, true, null);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(full, full);
        v.setPivotX(0);
        v.setPivotY(0);
        float s = previewSize / (float) full;
        v.setScaleX(s);
        v.setScaleY(s);
        previewBox.addView(v, lp);
    }

    // ---------------------------------------------------------------- row widgets

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView text(float sp, int color) {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        return tv;
    }

    private Button button(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        return b;
    }

    private static StateListDrawable rowBg(float r) {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable f = new GradientDrawable();
        f.setColor(0xFF243150);
        f.setStroke(3, 0xFF8FA3D9);
        f.setCornerRadius(r);
        GradientDrawable p = new GradientDrawable();
        p.setColor(0xFF1E2840);
        p.setCornerRadius(r);
        GradientDrawable n = new GradientDrawable();
        n.setColor(0xFF161C2A);
        n.setCornerRadius(r);
        s.addState(new int[]{android.R.attr.state_focused}, f);
        s.addState(new int[]{android.R.attr.state_pressed}, p);
        s.addState(new int[]{}, n);
        return s;
    }

    private void header(String s) {
        TextView h = text(12, 0xFF8FA3D9);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setText(s.toUpperCase());
        h.setPadding(dp(4), dp(12), 0, dp(4));
        list.addView(h);
    }

    /** A focusable row with a label on the left and a value view on the right. */
    private LinearLayout row(String label, View value) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(12), dp(9), dp(10), dp(9));
        r.setBackground(rowBg(dp(10)));
        r.setFocusable(true);
        r.setClickable(true);
        TextView l = text(14, Color.WHITE);
        l.setText(label);
        r.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(value);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4);
        list.addView(r, lp);
        return r;
    }

    /** Left/right on a row steps the value; A (click) steps forward. */
    private void stepper(LinearLayout row, IntConsumer step) {
        row.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { step.accept(-1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { step.accept(1); return true; }
            if (code == KeyEvent.KEYCODE_BUTTON_L1) { step.accept(-1); return true; }
            if (code == KeyEvent.KEYCODE_BUTTON_R1) { step.accept(1); return true; }
            return false;
        });
    }

    private LinearLayout arrows(TextView value, IntConsumer step) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = text(16, 0xFF8FA3D9);
        l.setText("‹");
        l.setPadding(dp(10), 0, dp(8), 0);
        l.setOnClickListener(v -> step.accept(-1));
        TextView r = text(16, 0xFF8FA3D9);
        r.setText("›");
        r.setPadding(dp(8), 0, dp(4), 0);
        r.setOnClickListener(v -> step.accept(1));
        value.setMinWidth(dp(84));
        value.setGravity(Gravity.CENTER);
        box.addView(l);
        box.addView(value);
        box.addView(r);
        return box;
    }

    private void choice(String label, String[] values, IntSupplier get, IntConsumer set) {
        choice(label, values, get, set, false);
    }

    private void choice(String label, String[] values, IntSupplier get, IntConsumer set, boolean rebuildOnly) {
        TextView value = text(14, 0xFFDDE3F0);
        IntConsumer step = d -> {
            int i = Math.floorMod(Math.max(0, get.getAsInt()) + d, values.length);
            set.accept(i);
            changed(label.equals("Preset"));
        };
        LinearLayout r = row(label, arrows(value, step));
        stepper(r, step);
        r.setOnClickListener(v -> step.accept(1));
        Runnable refresh = () -> {
            int i = get.getAsInt();
            value.setText(i >= 0 && i < values.length ? values[i] : "Custom");
        };
        refresh.run();
        refreshers.add(refresh);
    }

    private void number(String label, int min, int max, int stepSize, String suffix, IntSupplier get, IntConsumer set) {
        TextView value = text(14, 0xFFDDE3F0);
        IntConsumer step = d -> {
            set.accept(Math.max(min, Math.min(max, get.getAsInt() + d * stepSize)));
            changed(false);
        };
        LinearLayout r = row(label, arrows(value, step));
        stepper(r, step);
        r.setOnClickListener(v -> {
            int next = get.getAsInt() + stepSize;
            set.accept(next > max ? min : next);
            changed(false);
        });
        Runnable refresh = () -> value.setText(get.getAsInt() + suffix);
        refresh.run();
        refreshers.add(refresh);
    }

    private interface BoolGet { boolean get(); }
    private interface BoolSet { void set(boolean v); }

    private void toggle(String label, BoolGet get, BoolSet set) {
        TextView value = text(14, 0xFFDDE3F0);
        value.setMinWidth(dp(56));
        value.setGravity(Gravity.CENTER);
        LinearLayout r = row(label, value);
        IntConsumer flip = d -> { set.set(!get.get()); changed(false); };
        stepper(r, flip);
        r.setOnClickListener(v -> flip.accept(1));
        Runnable refresh = () -> {
            boolean on = get.get();
            value.setText(on ? "On" : "Off");
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(12));
            g.setColor(on ? t.accent : 0xFF2A3348);
            value.setBackground(g);
            value.setTextColor(on ? (luminance(t.accent) > 0.6 ? Color.BLACK : Color.WHITE) : 0xFFB0B8CC);
            value.setPadding(dp(10), dp(3), dp(10), dp(3));
        };
        refresh.run();
        refreshers.add(refresh);
    }

    private void color(String label, IntSupplier get, IntConsumer set) {
        LinearLayout val = new LinearLayout(this);
        val.setGravity(Gravity.CENTER_VERTICAL);
        TextView hex = text(12, 0xFFB0B8CC);
        hex.setPadding(0, 0, dp(8), 0);
        View sw = new View(this);
        val.addView(hex);
        val.addView(sw, new LinearLayout.LayoutParams(dp(30), dp(22)));
        IntConsumer step = d -> {
            int cur = indexOfColor(get.getAsInt());
            int next = cur < 0 ? 0 : Math.floorMod(cur + d, PALETTE.length);
            set.accept(PALETTE[next]);
            changed(false);
        };
        LinearLayout r = row(label, val);
        stepper(r, step);
        r.setOnClickListener(v -> paletteDialog(label, get, set));
        Runnable refresh = () -> {
            int c = get.getAsInt();
            hex.setText(String.format("#%06X", c & 0xFFFFFF));
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(6));
            g.setColor(c);
            g.setStroke(2, 0x55FFFFFF);
            sw.setBackground(g);
        };
        refresh.run();
        refreshers.add(refresh);
    }

    private void action(String label, Runnable run) {
        TextView value = text(16, 0xFF8FA3D9);
        value.setText("›");
        LinearLayout r = row(label, value);
        r.setOnClickListener(v -> run.run());
    }

    // ---------------------------------------------------------------- dialogs

    private void paletteDialog(String title, IntSupplier get, IntConsumer set) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(6);
        grid.setPadding(dp(12), dp(8), dp(12), dp(8));
        AlertDialog[] holder = new AlertDialog[1];
        int current = get.getAsInt();
        View first = null;
        for (int c : PALETTE) {
            View sw = new View(this);
            StateListDrawable s = new StateListDrawable();
            GradientDrawable focused = new GradientDrawable();
            focused.setColor(c);
            focused.setCornerRadius(dp(8));
            focused.setStroke(dp(3), Color.WHITE);
            GradientDrawable normal = new GradientDrawable();
            normal.setColor(c);
            normal.setCornerRadius(dp(8));
            normal.setStroke(dp(1), (c == current) ? Color.WHITE : 0x44FFFFFF);
            s.addState(new int[]{android.R.attr.state_focused}, focused);
            s.addState(new int[]{}, normal);
            sw.setBackground(s);
            sw.setFocusable(true);
            sw.setClickable(true);
            sw.setOnClickListener(v -> {
                set.accept(c);
                changed(false);
                if (holder[0] != null) holder[0].dismiss();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(36);
            lp.height = dp(36);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            grid.addView(sw, lp);
            if (c == current || first == null) first = sw;
        }
        holder[0] = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(grid)
                .setNegativeButton("Close", null)
                .show();
        if (first != null) first.requestFocus();
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, PICK_IMAGE);
        } catch (Exception e) {
            Toast.makeText(this, "No file picker found", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_IMAGE || resultCode != RESULT_OK || data == null || data.getData() == null) {
            if (t.bgType == Theme.BG_IMAGE && !Theme.backgroundFile(this).exists()) {
                t.bgType = Theme.BG_GRADIENT;
                changed(false);
            }
            return;
        }
        if (saveBackground(data.getData())) {
            t.bgType = Theme.BG_IMAGE;
            changed(false);
        } else {
            Toast.makeText(this, "Couldn't load that image", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean saveBackground(Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            int target = 1080, sample = 1;
            while (Math.min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap b;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                b = BitmapFactory.decodeStream(in, null, o);
            }
            if (b == null) return false;
            try (FileOutputStream out = new FileOutputStream(Theme.backgroundFile(this))) {
                b.compress(Bitmap.CompressFormat.JPEG, 90, out);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void pickHiddenApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Set<String> pkgs = new HashSet<>();
        for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) pkgs.add(ri.activityInfo.packageName);
        pkgs.addAll(t.blocked);
        pkgs.remove(getPackageName());
        List<String[]> apps = new ArrayList<>();
        for (String p : pkgs) apps.add(new String[]{Items.label(pm, p), p});
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size()];
        boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = apps.get(i)[0];
            checked[i] = t.blocked.contains(apps.get(i)[1]);
        }
        new AlertDialog.Builder(this)
                .setTitle("Hide notifications from")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Done", (d, w) -> {
                    t.blocked.clear();
                    for (int i = 0; i < apps.size(); i++) if (checked[i]) t.blocked.add(apps.get(i)[1]);
                    changed(false);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------------------------------------------------------------- utils

    private static int indexOf(String[] a, String s) {
        for (int i = 0; i < a.length; i++) if (a[i].equals(s)) return i;
        return 0;
    }

    private static int indexOfColor(int c) {
        for (int i = 0; i < PALETTE.length; i++) if ((PALETTE[i] & 0xFFFFFF) == (c & 0xFFFFFF)) return i;
        return -1;
    }

    private static double luminance(int c) {
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
    }
}
