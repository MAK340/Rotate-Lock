package com.mk.rotatelock;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The app's one screen, in a playful handheld-frontend style: animated backdrop, tab pods switched with
 * L1/R1, a live preview on the left, chunky focusable tiles on the right, button hints along the bottom.
 */
public class HomeActivity extends Activity {

    private static final int PICK_IMAGE = 42;
    private static final int PICK_CLOCK_BASE = 50; // + index into CLOCK_PARTS
    private static final String[] CLOCK_PARTS = {"face", "hour", "minute", "second"};
    private static final int REQ_CALENDAR = 7;
    private static final String[] TABS = {"Home", "Themes", "Look", "Clock", "Layout", "Music", "Extras"};

    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFE8EEFF, 0xFFC8D2EA, 0xFF9FAACC, 0xFF8FA3D9, 0xFF6C8CFF, 0xFF38BDF8, 0xFF7DD3FC,
            0xFF2DD4BF, 0xFF7CF5D0, 0xFF4ADE80, 0xFFA3E635, 0xFFFACC15, 0xFFFFB061, 0xFFFB923C, 0xFFF43F5E,
            0xFFEC4899, 0xFFFF2BD6, 0xFFA855F7, 0xFF7C3AED, 0xFF3D5A80, 0xFF1E2A4A, 0xFF0E4D5C, 0xFF03223F,
            0xFF16203A, 0xFF0B1020, 0xFF1A1033, 0xFF2A0E0E, 0xFF6B2A10, 0xFF0A0014, 0xFF2A2A2E, 0xFF000000,
            0xFFB9C0C9, 0xFFE7EAEE, 0xFFF5F1E8, 0xFF22201C, 0xFF9BBC0F, 0xFF0F380F, 0xFFFFE4EC, 0xFFD4AF37,
    };

    private Theme t;
    private int tab;
    private boolean previewMusic;
    private Theme hoverTheme;            // preset being browsed in the Themes tab, previewed but not applied
    private int ui;                      // UI accent (readable on dark glass)

    private FrameLayout root, backdrop, previewBox;
    private LinearLayout list, tabBar;
    private ScrollView scroll;
    private TextView statusChip, clockText, previewCaption;
    private final List<Runnable> refreshers = new ArrayList<>();
    private final List<Runnable> selectionRefreshers = new ArrayList<>();
    private int previewSize;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (clockText != null) clockText.setText(DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()));
            handler.postDelayed(this, 15000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiSound.init(this);
        t = Theme.load(this);
        if (savedInstanceState != null) tab = savedInstanceState.getInt("tab", 0);
        buildShell();
        if (Prefs.enabled(this)) LockService.start(this);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
        refreshStatus();
        if (tab == 0) showTab(0, false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    // ---------------------------------------------------------------- shell

    private void buildShell() {
        ui = Ui.uiAccent(t.accent);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        boolean wide = dm.widthPixels >= dm.heightPixels;

        root = new FrameLayout(this);
        backdrop = new FrameLayout(this);
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        paintBackdrop();

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(8));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // Top bar: title, status chip, clock
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = Ui.text(this, 13, Ui.light(ui) ? Color.BLACK : Color.WHITE, 900);
        logo.setText("●");
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(Ui.round(ui, dp(13), 0, 0));
        top.addView(logo, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView title = Ui.text(this, 19, Color.WHITE, 900);
        title.setText("Rotate Lock");
        title.setPadding(dp(8), 0, dp(10), 0);
        top.addView(title);
        statusChip = Ui.text(this, 11, Color.WHITE, 800);
        statusChip.setPadding(dp(10), dp(4), dp(10), dp(4));
        top.addView(statusChip);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        clockText = Ui.text(this, 15, Color.WHITE, 800);
        top.addView(clockText);
        col.addView(top);

        // Tab pods
        LinearLayout tabs = new LinearLayout(this);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        tabs.setPadding(0, dp(8), 0, dp(8));
        TextView l1 = Ui.glyph(this, "L1", 0x33FFFFFF, Color.WHITE);
        l1.setOnClickListener(v -> switchTab(-1));
        tabs.addView(l1);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        tabBar = new LinearLayout(this);
        tabBar.setPadding(0, 0, 0, 0);
        hs.addView(tabBar);
        LinearLayout.LayoutParams hsLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hsLp.leftMargin = dp(6);
        hsLp.rightMargin = dp(6);
        tabs.addView(hs, hsLp);
        TextView r1 = Ui.glyph(this, "R1", 0x33FFFFFF, Color.WHITE);
        r1.setOnClickListener(v -> switchTab(1));
        tabs.addView(r1);
        col.addView(tabs);

        // Body: preview + content
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        col.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        previewSize = Math.round(Math.min(dm.widthPixels, dm.heightPixels) * (wide ? 0.38f : 0.42f));
        previewBox = new FrameLayout(this);
        previewBox.setClipToOutline(true);
        previewBox.setBackground(Ui.round(Color.BLACK, dp(18), 0, 0));
        previewBox.setElevation(dp(8));
        previewBox.setOnClickListener(v -> fullPreview());
        FrameLayout ring = new FrameLayout(this);
        ring.setPadding(dp(3), dp(3), dp(3), dp(3));
        ring.setBackground(Ui.round(0x22FFFFFF, dp(21), dp(1), 0x44FFFFFF));
        ring.addView(previewBox, new FrameLayout.LayoutParams(previewSize, previewSize));
        left.addView(ring);
        previewCaption = Ui.text(this, 12, 0xDDFFFFFF, 800);
        previewCaption.setGravity(Gravity.CENTER);
        previewCaption.setPadding(0, dp(6), 0, 0);
        left.addView(previewCaption, new LinearLayout.LayoutParams(previewSize, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (wide) leftLp.rightMargin = dp(12); else leftLp.bottomMargin = dp(8);
        leftLp.gravity = Gravity.CENTER_HORIZONTAL;
        body.addView(left, leftLp);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(dp(4), dp(4), dp(4), dp(12));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        body.addView(scroll, wide
                ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Button hints
        LinearLayout hints = new LinearLayout(this);
        hints.setGravity(Gravity.CENTER_VERTICAL);
        hints.setPadding(dp(10), dp(5), dp(10), dp(5));
        hints.setBackground(Ui.round(0x33000000, dp(14), 0, 0));
        hint(hints, "A", 0xFF3DDC84, "Select");
        hint(hints, "B", 0xFFFF5C5C, "Back");
        hint(hints, "X", 0xFF4FA3FF, "Music");
        hint(hints, "Y", 0xFFFFC94D, "Full view");
        hints.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        hint(hints, "◀▶", 0x33FFFFFF, "Change");
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(6);
        col.addView(hints, hlp);

        root.getViewTreeObserver().addOnGlobalFocusChangeListener((oldF, newF) -> {
            if (newF != null && oldF != null && !newF.isInTouchMode()) UiSound.play(this, UiSound.MOVE);
            if (tab == 1 && hoverTheme != null && (newF == null || newF.getTag() == null)) {
                hoverTheme = null;
                renderPreview();
            }
        });

        setContentView(root);
        buildTabBar();
        showTab(tab, false);
        refreshStatus();
    }

    private void hint(LinearLayout bar, String key, int color, String label) {
        bar.addView(Ui.glyph(this, key, color, Ui.light(color) ? Color.BLACK : Color.WHITE));
        TextView l = Ui.text(this, 11, 0xDDFFFFFF, 700);
        l.setText(label);
        l.setPadding(dp(4), 0, dp(12), 0);
        bar.addView(l);
    }

    /** Backdrop follows the current theme, darkened so the glass panels stay readable. */
    private void paintBackdrop() {
        backdrop.removeAllViews();
        int a = Ui.darken(t.bg1, Ui.light(t.bg1) ? 0.35f : 0.75f);
        int b = Ui.darken(t.bg2, Ui.light(t.bg2) ? 0.30f : 0.70f);
        backdrop.addView(new AnimatedBackground(this, Theme.ANIM_FLOW, a, b, ui), new FrameLayout.LayoutParams(-1, -1));
        View particles = new AnimatedBackground(this, Theme.ANIM_PARTICLES, 0x00000000, 0x00000000, ui);
        particles.setAlpha(0.6f);
        backdrop.addView(particles, new FrameLayout.LayoutParams(-1, -1));
        View dim = new View(this);
        dim.setBackgroundColor(0x40000000);
        backdrop.addView(dim, new FrameLayout.LayoutParams(-1, -1));
    }

    private void buildTabBar() {
        tabBar.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            TextView pod = Ui.text(this, 13, Color.WHITE, 800);
            pod.setText(TABS[i]);
            pod.setGravity(Gravity.CENTER);
            pod.setPadding(dp(13), dp(6), dp(13), dp(6));
            boolean on = i == tab;
            pod.setBackground(on ? Ui.round(ui, dp(16), 0, 0) : Ui.round(0x1AFFFFFF, dp(16), 0, 0));
            pod.setTextColor(on ? (Ui.light(ui) ? 0xFF111111 : Color.WHITE) : 0xCCFFFFFF);
            pod.setOnClickListener(v -> { if (idx != tab) { UiSound.play(this, UiSound.TAB); showTab(idx, true); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(5);
            tabBar.addView(pod, lp);
            if (on) {
                pod.setScaleX(0.9f);
                pod.setScaleY(0.9f);
                pod.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start();
                pod.post(() -> ((HorizontalScrollView) tabBar.getParent()).smoothScrollTo(Math.max(0, pod.getLeft() - dp(40)), 0));
            }
        }
    }

    private void switchTab(int d) {
        UiSound.play(this, UiSound.TAB);
        showTab(Math.floorMod(tab + d, TABS.length), true);
    }

    private void showTab(int i, boolean animate) {
        tab = i;
        hoverTheme = null;
        buildTabBar();
        buildRows();
        scroll.scrollTo(0, 0);
        if (animate) {
            list.setAlpha(0f);
            list.setTranslationX(dp(18));
            list.animate().alpha(1f).translationX(0).setDuration(200).start();
        }
        focusFirst();
        scroll.post(() -> scroll.scrollTo(0, 0));
        renderPreview();
    }

    private void focusFirst() {
        View first = firstFocusable(list);
        if (first != null) first.requestFocus();
    }

    private View firstFocusable(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v.isFocusable() && v.getVisibility() == View.VISIBLE) return v;
            if (v instanceof ViewGroup) {
                View f = firstFocusable((ViewGroup) v);
                if (f != null) return f;
            }
        }
        return null;
    }

    private void refreshStatus() {
        if (statusChip == null) return;
        boolean on = Prefs.enabled(this);
        boolean ready = Settings.canDrawOverlays(this);
        statusChip.setText(!on ? "●  Off" : ready ? "●  On" : "●  Needs permission");
        int c = !on ? 0x66FFFFFF : ready ? 0xFF3DDC84 : 0xFFFFC94D;
        statusChip.setTextColor(c);
        statusChip.setBackground(Ui.round((c & 0x00FFFFFF) | 0x26000000, dp(12), dp(1), (c & 0x00FFFFFF) | 0x66000000));
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            switch (e.getKeyCode()) {
                case KeyEvent.KEYCODE_BUTTON_L1: switchTab(-1); return true;
                case KeyEvent.KEYCODE_BUTTON_R1: switchTab(1); return true;
                case KeyEvent.KEYCODE_BUTTON_Y: fullPreview(); return true;
                case KeyEvent.KEYCODE_BUTTON_X: toggleMusicPreview(); return true;
                case KeyEvent.KEYCODE_BUTTON_B:
                case KeyEvent.KEYCODE_BACK:
                    UiSound.play(this, UiSound.BACK);
                    if (tab != 0) { showTab(0, true); return true; }
                    finish();
                    return true;
                case KeyEvent.KEYCODE_BUTTON_A:
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    UiSound.play(this, UiSound.SELECT);
                    break;
            }
        }
        if ((e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_B || e.getKeyCode() == KeyEvent.KEYCODE_BACK) && e.getAction() == KeyEvent.ACTION_UP) return true;
        return super.dispatchKeyEvent(e);
    }

    private void fullPreview() {
        UiSound.play(this, UiSound.SELECT);
        startActivity(new Intent(this, LockActivity.class).putExtra(LockActivity.EXTRA_SAMPLE, true));
    }

    private void toggleMusicPreview() {
        previewMusic = !previewMusic;
        UiSound.play(this, previewMusic ? UiSound.ON : UiSound.OFF);
        renderPreview();
    }

    // ---------------------------------------------------------------- tabs

    private void buildRows() {
        list.removeAllViews();
        refreshers.clear();
        selectionRefreshers.clear();
        switch (tab) {
            case 0: buildHome(); break;
            case 1: buildThemes(); break;
            case 2: buildLook(); break;
            case 3: buildClock(); break;
            case 4: buildLayout(); break;
            case 5: buildMusic(); break;
            default: buildExtras();
        }
    }

    private void buildHome() {
        boolean on = Prefs.enabled(this);
        LinearLayout big = tileRow();
        big.setPadding(dp(16), dp(16), dp(14), dp(16));
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView h = Ui.text(this, 20, Color.WHITE, 900);
        h.setText("Lock screen");
        TextView s = Ui.text(this, 12, 0xCCFFFFFF, 600);
        s.setText(on ? "Showing after the power button or screen timeout" : "Turned off — Android's own lock screen is used");
        s.setPadding(0, dp(3), 0, 0);
        txt.addView(h);
        txt.addView(s);
        big.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        big.addView(switchPill(on, true));
        big.setOnClickListener(v -> {
            boolean now = !Prefs.enabled(this);
            Prefs.setEnabled(this, now);
            if (now) LockService.start(this); else LockService.stop(this);
            UiSound.play(this, now ? UiSound.ON : UiSound.OFF);
            refreshStatus();
            showTab(0, false);
        });

        toggle("Skip it when opening the lid", Prefs::followSystemUnlock, v -> Prefs.setFollowSystemUnlock(this, v), false);
        toggle("Navigation sounds", UiSound::enabled, v -> UiSound.setEnabled(this, v), false);

        header("Permissions");
        boolean notif = hasNotificationAccess();
        boolean overlay = Settings.canDrawOverlays(this);
        status("Display over other apps", overlay, "Needed so the lock screen can appear",
                () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        status("Notification access", notif, "Needed for notifications and music",
                () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        boolean exempt = EventLog.batteryExempt(this);
        status("Keep running", exempt, EventLog.lastCleaned(this) > 0
                        ? "Your device's app cleaner has been turning Rotate Lock off"
                        : "Stops the device's app cleaner from turning it off",
                this::askKeepRunning);

        header("Try it");
        action("Full-screen preview", this::fullPreview);
        action("Pick a theme", () -> { UiSound.play(this, UiSound.TAB); showTab(1, true); });

        header("Something wrong?");
        action("Share a problem report", this::shareReport);

        header("Controls on the lock screen");
        card("A or START  unlock    •    swipe up  unlock\n"
                + "X or SELECT  play / pause\n"
                + "L1 / R1  previous / next track    •    L2 / R2  seek 10 s\n"
                + "Y  full-screen music player\n\n"
                + "Keep Android's own screen lock on “Swipe”. Rotate Lock sits on top of it and removes it when you unlock.");
    }

    private void askKeepRunning() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
                Toast.makeText(this, "Battery settings not found", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void shareReport() {
        String report = EventLog.report(this);
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Rotate Lock report", report));
        new Sheet(this, t.accent)
                .title("Problem report (copied)")
                .message("It lists when the screen locked and unlocked and when the app was stopped. No notifications, music or app names.")
                .positive("Share", () -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                        .setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Rotate Lock problem report")
                        .putExtra(Intent.EXTRA_TEXT, report), "Share report")))
                .negative("Close", null)
                .show();
    }

    private void buildThemes() {
        header("Presets");
        LinearLayout row = carousel();
        for (String name : Theme.PRESETS) {
            Theme preview = t.withPreset(name);
            themeCard(row, name, preview, () -> name.equals(t.preset), () -> {
                t = t.withPreset(name);
                changed(true);
            }, null);
        }

        JSONObject saved = Theme.savedThemes(this);
        List<String> names = new ArrayList<>();
        for (Iterator<String> it = saved.keys(); it.hasNext(); ) names.add(it.next());
        Collections.sort(names, String::compareToIgnoreCase);
        header("My themes");
        if (names.isEmpty()) {
            card("Nothing saved yet. Tweak a look, then pick “Save as my theme” below.");
        } else {
            LinearLayout mine = carousel();
            for (String n : names) {
                JSONObject o = saved.optJSONObject(n);
                if (o == null) continue;
                Theme th = Theme.fromJson(o);
                th.blocked = new HashSet<>(t.blocked);
                th.shortcuts = new ArrayList<>(t.shortcuts);
                themeCard(mine, n, th, () -> ("My: " + n).equals(t.preset), () -> {
                    t = th;
                    t.preset = "My: " + n;
                    changed(true);
                }, () -> new Sheet(this, t.accent).title(n)
                        .message("Delete this saved theme?")
                        .negative("Keep", null)
                        .positive("Delete", () -> {
                            saved.remove(n);
                            Theme.storeSavedThemes(this, saved);
                            buildRows();
                        }).show());
            }
        }

        header("Save & share");
        action("Save as my theme", this::saveTheme);
        action("Share theme code", this::exportTheme);
        action("Import theme code", this::importTheme);
        action("Reset to " + t.preset.replace("My: ", ""), () -> {
            Theme r = t.reset(this);
            if (r == null) { Toast.makeText(this, "That saved theme was deleted", Toast.LENGTH_SHORT).show(); return; }
            t = r;
            changed(true);
        });

        header("Night look");
        toggle("Switch look at night", () -> t.autoNight, v -> t.autoNight = v);
        choice("Night preset", Theme.PRESETS, () -> indexOf(Theme.PRESETS, t.nightPreset), i -> t.nightPreset = Theme.PRESETS[i]);
        number("Night starts", 0, 23, 1, ":00", () -> t.nightFrom, v -> t.nightFrom = v);
        number("Night ends", 0, 23, 1, ":00", () -> t.nightTo, v -> t.nightTo = v);
    }

    private void buildLook() {
        header("Background");
        choice("Type", new String[]{"Gradient", "Solid color", "My image"}, () -> t.bgType, i -> {
            t.bgType = i;
            if (i == Theme.BG_IMAGE && !Theme.backgroundFile(this).exists()) pickImage();
        });
        color("Color 1", () -> t.bg1, c -> t.bg1 = c);
        color("Color 2", () -> t.bg2, c -> t.bg2 = c);
        choice("Gradient direction", new String[]{"Vertical", "Diagonal", "Horizontal", "Radial"}, () -> t.bgAngle, i -> t.bgAngle = i);
        choice("Animation", Theme.ANIMS, () -> t.bgAnim, i -> t.bgAnim = i);
        action("Pick background image", this::pickImage);
        number("Image dimming", 0, 90, 5, "%", () -> t.bgDim, v -> t.bgDim = v);
        toggle("Blur background", () -> t.bgBlur, v -> t.bgBlur = v);
        number("Blur amount", 5, 100, 5, "%", () -> t.blurAmount, v -> t.blurAmount = v);

        header("Colors");
        color("Text", () -> t.text, c -> t.text = c);
        color("Accent", () -> t.accent, c -> t.accent = c);
        color("Cards", () -> t.card, c -> t.card = c);
        number("Card opacity", 0, 100, 5, "%", () -> t.cardAlpha, v -> t.cardAlpha = v);
        number("Corner roundness", 0, 28, 2, "dp", () -> t.radius, v -> t.radius = v);

        header("Text");
        choice("Font", Theme.FONTS, () -> t.textFont, i -> t.textFont = i);
        number("Text size", 80, 140, 5, "%", () -> t.textScale, v -> t.textScale = v);
        toggle("Show my message", () -> t.showMessage, v -> { t.showMessage = v; if (v && t.message.isEmpty()) editMessage(); });
        action("Edit message", this::editMessage);
    }

    private void buildClock() {
        header("Clock");
        choice("Style", new String[]{"Digital", "Stacked", "Analog", "Small", "My images"}, () -> t.clockStyle, i -> {
            t.clockStyle = i;
            if (i == Theme.CLOCK_IMAGE && !ImageClockView.hasImages(this))
                Toast.makeText(this, "Pick at least the hour and minute hand images below", Toast.LENGTH_LONG).show();
        });
        choice("Font", Theme.FONTS, () -> t.clockFont, i -> t.clockFont = i);
        number("Size", 36, 120, 4, "", () -> t.clockSize, v -> t.clockSize = v);
        choice("Hours", new String[]{"System", "12-hour", "24-hour"}, () -> t.hourFormat, i -> t.hourFormat = i);
        toggle("Seconds", () -> t.seconds, v -> t.seconds = v);
        toggle("Clock in accent color", () -> t.clockAccent, v -> t.clockAccent = v);

        header("My clock images");
        for (int i = 0; i < CLOCK_PARTS.length; i++) {
            final int idx = i;
            String part = CLOCK_PARTS[i];
            boolean set = Theme.clockImage(this, part).exists();
            boolean optional = part.equals("face") || part.equals("second");
            action((i == 0 ? "Face" : Character.toUpperCase(part.charAt(0)) + part.substring(1) + " hand")
                    + (set ? "  ✓" : optional ? "  •  None" : ""), () -> { if (set || optional) clockPartMenu(idx); else pickClockPart(idx); });
        }
        card("Square PNGs with transparency work best. Hands should point to 12 and be centered on the image. "
                + "With Face set to None, only the hands show over your background.");
    }

    private void buildLayout() {
        header("Layout");
        choice("Arrangement", Theme.LAYOUTS, () -> t.layout, i -> t.layout = i);
        choice("Alignment", new String[]{"Center", "Left"}, () -> t.align, i -> t.align = i);
        choice("Notifications as", new String[]{"Cards", "Compact list", "App icons"}, () -> t.notifStyle, i -> t.notifStyle = i);
        number("Max notifications", 1, 12, 1, "", () -> t.maxNotifs, v -> t.maxNotifs = v);

        header("What's shown");
        toggle("Date", () -> t.showDate, v -> t.showDate = v);
        toggle("Battery", () -> t.showBattery, v -> t.showBattery = v);
        toggle("Notifications", () -> t.showNotifs, v -> t.showNotifs = v);
        toggle("Hide notification text", () -> t.privacy, v -> t.privacy = v);
        toggle("Unlock hint", () -> t.showHint, v -> t.showHint = v);
        action("Hide apps", this::pickHiddenApps);
    }

    private void buildMusic() {
        header("Music card");
        toggle("Music card", () -> t.showMedia, v -> t.showMedia = v);
        choice("Card style", Theme.MEDIA_STYLES, () -> t.mediaStyle, i -> t.mediaStyle = i);
        choice("Song title", new String[]{"Centered", "Left"}, () -> t.mediaTextCenter ? 0 : 1, i -> t.mediaTextCenter = i == 0);
        number("Cover size", 70, 140, 10, "%", () -> t.coverSize, v -> t.coverSize = v);
        choice("Full-screen player", new String[]{"With Y / expand", "Whenever music plays"}, () -> t.nowPlaying, i -> t.nowPlaying = i);
        toggle("Card color from album art", () -> t.mediaTint, v -> t.mediaTint = v);
        toggle("Progress bar", () -> t.mediaProgress, v -> t.mediaProgress = v);
        toggle("Album art as background", () -> t.artBackground, v -> t.artBackground = v);
        action(previewMusic ? "Show lock screen in preview" : "Show music player in preview", () -> { toggleMusicPreview(); buildRows(); });

        header("Quick launch");
        action("Choose apps (up to 4)" + (t.shortcuts.isEmpty() ? "" : "  •  " + t.shortcuts.size() + " set"), this::pickShortcuts);
    }

    private void buildExtras() {
        header("Widgets");
        toggle("Next calendar event", () -> t.showCalendar, v -> {
            t.showCalendar = v;
            if (v && !Widgets.hasCalendarPermission(this)) requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, REQ_CALENDAR);
        });
        toggle("Weather", () -> t.showWeather, v -> { t.showWeather = v; if (v && t.weatherPlace.isEmpty()) editWeatherPlace(); });
        action("Weather place" + (t.weatherPlace.isEmpty() ? "" : "  •  " + t.weatherPlace), this::editWeatherPlace);
        choice("Temperature", new String[]{"°F", "°C"}, () -> t.fahrenheit ? 0 : 1, i -> { t.fahrenheit = i == 0; Widgets.clearWeather(this); });
        toggle("Battery details", () -> t.showBatteryDetails, v -> t.showBatteryDetails = v);

        header("Charging");
        toggle("Charging info", () -> t.chargingInfo, v -> t.chargingInfo = v);
        toggle("Bedside clock (stay on, dimmed)", () -> t.keepAwakeCharging, v -> t.keepAwakeCharging = v);

        header("Unlock");
        choice("Animation", new String[]{"Fade", "Slide up", "Zoom", "None"}, () -> t.unlockAnim, i -> t.unlockAnim = i);
        toggle("Vibrate", () -> t.haptics, v -> t.haptics = v);
    }

    private void changed(boolean rebuildRows) {
        t.save(this);
        hoverTheme = null;
        if (rebuildRows) {
            int newUi = Ui.uiAccent(t.accent);
            int idx = focusIndex();
            int y = scroll.getScrollY();
            if (newUi != ui || tab == 1) {
                ui = newUi;
                paintBackdrop();
                buildTabBar();
                refreshStatus();
            }
            buildRows();
            scroll.scrollTo(0, y);
            restoreFocus(idx);
        } else {
            for (Runnable r : refreshers) r.run();
        }
        renderPreview();
    }

    private final List<View> focusables = new ArrayList<>();

    private int focusIndex() {
        focusables.clear();
        collectFocusables(list);
        View f = getCurrentFocus();
        return f == null ? -1 : focusables.indexOf(f);
    }

    private void restoreFocus(int idx) {
        focusables.clear();
        collectFocusables(list);
        if (idx >= 0 && idx < focusables.size()) focusables.get(idx).requestFocus();
        else focusFirst();
    }

    private void collectFocusables(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v.isFocusable()) focusables.add(v);
            else if (v instanceof ViewGroup) collectFocusables((ViewGroup) v);
        }
    }

    private void renderPreview() {
        previewBox.removeAllViews();
        Theme show = stillLock(hoverTheme != null ? hoverTheme : t);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int full = Math.min(dm.widthPixels, dm.heightPixels);
        LockView v = new LockView(this, show, true, null);
        if (previewMusic) v.forceNowPlaying(true);
        v.setPivotX(0);
        v.setPivotY(0);
        float s = previewSize / (float) full;
        v.setScaleX(s);
        v.setScaleY(s);
        previewBox.addView(v, new FrameLayout.LayoutParams(full, full));
        String name = show.preset.replace("My: ", "");
        previewCaption.setText(hoverTheme != null ? name + "  •  press A to use" : (previewMusic ? "Music player" : name));
    }

    // ---------------------------------------------------------------- building blocks

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private void header(String s) {
        TextView h = Ui.text(this, 13, ui, 900);
        h.setText(s);
        h.setPadding(dp(6), dp(list.getChildCount() == 0 ? 2 : 14), 0, dp(6));
        list.addView(h);
    }

    private void card(String s) {
        TextView c = Ui.text(this, 12, 0xD9FFFFFF, 600);
        c.setText(s);
        c.setLineSpacing(0, 1.2f);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.setBackground(Ui.glass(this, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        list.addView(c, lp);
    }

    private LinearLayout tileRow() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(11), dp(12), dp(11));
        r.setBackground(Ui.tile(this, ui, 16));
        r.setFocusable(true);
        r.setClickable(true);
        Ui.bounce(r, null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        list.addView(r, lp);
        return r;
    }

    /** A focusable tile with a label on the left and a value view on the right. */
    private LinearLayout row(String label, View value) {
        LinearLayout r = tileRow();
        TextView l = Ui.text(this, 14, Color.WHITE, 700);
        l.setText(label);
        r.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(value);
        return r;
    }

    private void status(String label, boolean ok, String why, Runnable fix) {
        LinearLayout r = tileRow();
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView l = Ui.text(this, 14, Color.WHITE, 700);
        l.setText(label);
        TextView s = Ui.text(this, 11, 0xB3FFFFFF, 600);
        s.setText(ok ? "Allowed" : why + " — press A to allow");
        s.setPadding(0, dp(2), 0, 0);
        txt.addView(l);
        txt.addView(s);
        r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = Ui.text(this, 14, ok ? 0xFF0B2A17 : 0xFF2B1D00, 900);
        badge.setText(ok ? "✓" : "!");
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.round(ok ? 0xFF3DDC84 : 0xFFFFC94D, dp(13), 0, 0));
        r.addView(badge, new LinearLayout.LayoutParams(dp(26), dp(26)));
        r.setOnClickListener(v -> fix.run());
    }

    /** Left/right on a row steps the value. */
    private void stepper(LinearLayout row, IntConsumer step) {
        row.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { UiSound.play(this, UiSound.MOVE); step.accept(-1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { UiSound.play(this, UiSound.MOVE); step.accept(1); return true; }
            return false;
        });
    }

    private LinearLayout arrows(TextView value, IntConsumer step) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(Ui.round(0x26000000, dp(14), 0, 0));
        box.setPadding(dp(2), dp(3), dp(2), dp(3));
        TextView l = Ui.text(this, 15, ui, 900);
        l.setText("‹");
        l.setPadding(dp(9), 0, dp(4), 0);
        l.setOnClickListener(v -> step.accept(-1));
        TextView r = Ui.text(this, 15, ui, 900);
        r.setText("›");
        r.setPadding(dp(4), 0, dp(9), 0);
        r.setOnClickListener(v -> step.accept(1));
        value.setMinWidth(dp(80));
        value.setGravity(Gravity.CENTER);
        box.addView(l);
        box.addView(value);
        box.addView(r);
        return box;
    }

    private void choice(String label, String[] values, IntSupplier get, IntConsumer set) {
        TextView value = Ui.text(this, 13, Color.WHITE, 800);
        IntConsumer step = d -> {
            int i = Math.floorMod(Math.max(0, get.getAsInt()) + d, values.length);
            set.accept(i);
            changed(false);
        };
        LinearLayout r = row(label, arrows(value, step));
        stepper(r, step);
        r.setOnClickListener(v -> new Sheet(this, t.accent).title(label).items(values, i -> { set.accept(i); changed(false); }).show());
        Runnable refresh = () -> {
            int i = get.getAsInt();
            value.setText(i >= 0 && i < values.length ? values[i] : "Custom");
        };
        refresh.run();
        refreshers.add(refresh);
    }

    private void number(String label, int min, int max, int stepSize, String suffix, IntSupplier get, IntConsumer set) {
        TextView value = Ui.text(this, 13, Color.WHITE, 800);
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
    private interface CtxBoolGet { boolean get(android.content.Context c); }

    private void toggle(String label, BoolGet get, BoolSet set) {
        toggle(label, get, set, true);
    }

    private void toggle(String label, CtxBoolGet get, BoolSet set, boolean themeSetting) {
        toggle(label, () -> get.get(this), set, themeSetting);
    }

    private void toggle(String label, BoolGet get, BoolSet set, boolean themeSetting) {
        FrameLayout holder = new FrameLayout(this);
        LinearLayout r = row(label, holder);
        IntConsumer flip = d -> {
            boolean now = !get.get();
            set.set(now);
            UiSound.play(this, now ? UiSound.ON : UiSound.OFF);
            if (themeSetting) changed(false);
            else for (Runnable x : refreshers) x.run();
        };
        stepper(r, flip);
        r.setOnClickListener(v -> flip.accept(1));
        Runnable refresh = () -> {
            holder.removeAllViews();
            holder.addView(switchPill(get.get(), false));
        };
        refresh.run();
        refreshers.add(refresh);
    }

    /** A chunky on/off switch: a knob that sits left (off) or right (on). */
    private View switchPill(boolean on, boolean big) {
        int w = dp(big ? 58 : 46), h = dp(big ? 32 : 26);
        FrameLayout track = new FrameLayout(this);
        track.setBackground(Ui.round(on ? ui : 0x33FFFFFF, h / 2f, dp(1), on ? ui : 0x44FFFFFF));
        View knob = new View(this);
        knob.setBackground(Ui.round(Color.WHITE, h / 2f, 0, 0));
        knob.setElevation(dp(2));
        int k = h - dp(6);
        FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(k, k);
        klp.gravity = Gravity.CENTER_VERTICAL | (on ? Gravity.END : Gravity.START);
        klp.leftMargin = dp(3);
        klp.rightMargin = dp(3);
        track.addView(knob, klp);
        track.setLayoutParams(new FrameLayout.LayoutParams(w, h));
        return track;
    }

    private void color(String label, IntSupplier get, IntConsumer set) {
        LinearLayout val = new LinearLayout(this);
        val.setGravity(Gravity.CENTER_VERTICAL);
        TextView hex = Ui.text(this, 11, 0xB3FFFFFF, 700);
        hex.setPadding(0, 0, dp(8), 0);
        View sw = new View(this);
        val.addView(hex);
        val.addView(sw, new LinearLayout.LayoutParams(dp(30), dp(24)));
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
            sw.setBackground(Ui.round(c, dp(8), dp(2), 0x66FFFFFF));
        };
        refresh.run();
        refreshers.add(refresh);
    }

    private void action(String label, Runnable run) {
        TextView value = Ui.text(this, 16, ui, 900);
        value.setText("›");
        LinearLayout r = row(label, value);
        r.setOnClickListener(v -> run.run());
    }

    private LinearLayout carousel() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        hs.setPadding(0, dp(4), 0, dp(8));
        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(2), 0, dp(2), 0);
        hs.addView(row);
        list.addView(hs, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    /**
     * A theme card: still thumbnail of the theme plus its name. Focusing it previews it on the left;
     * A applies it. Optional long-press / X for an extra action (delete for saved themes).
     */
    private void themeCard(LinearLayout row, String name, Theme th, BoolGet selected, Runnable apply, Runnable extra) {
        int thumb = dp(86);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(6), dp(6), dp(6), dp(7));
        card.setFocusable(true);
        card.setClickable(true);
        card.setTag(name);
        ImageView img = new ImageView(this);
        img.setClipToOutline(true);
        img.setBackground(Ui.round(th.bg1, dp(12), 0, 0));
        card.addView(img, new LinearLayout.LayoutParams(thumb, thumb));
        TextView l = Ui.text(this, 11, Color.WHITE, 800);
        l.setText(name);
        l.setSingleLine(true);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, dp(5), 0, 0);
        card.addView(l, new LinearLayout.LayoutParams(thumb, ViewGroup.LayoutParams.WRAP_CONTENT));
        Runnable paint = () -> {
            boolean on = selected.get();
            android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
            s.addState(new int[]{android.R.attr.state_focused}, Ui.round(0x40FFFFFF, dp(16), dp(3), ui));
            s.addState(new int[]{}, on ? Ui.round(0x2EFFFFFF, dp(16), dp(2), (ui & 0x00FFFFFF) | 0xAA000000)
                    : Ui.round(0x14FFFFFF, dp(16), dp(1), 0x22FFFFFF));
            card.setBackground(s);
            l.setText(on ? "✓ " + name : name);
        };
        paint.run();
        selectionRefreshers.add(paint);
        card.setOnClickListener(v -> { UiSound.play(this, UiSound.SELECT); apply.run(); });
        if (extra != null) {
            card.setOnLongClickListener(v -> { extra.run(); return true; });
            card.setOnKeyListener((v, code, e) -> {
                if (e.getAction() == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_BUTTON_SELECT) { extra.run(); return true; }
                return false;
            });
        }
        Ui.bounce(card, () -> {
            hoverTheme = selected.get() ? null : th;
            renderPreview();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        row.addView(card, lp);
        // Render the thumbnail a moment later so the tab opens instantly.
        handler.postDelayed(() -> img.setImageBitmap(snapshot(th, thumb)), 30L * row.getChildCount());
    }

    /** A copy that shows the lock screen (not the auto full-screen player) unless the music preview is on. */
    private Theme stillLock(Theme th) {
        if (previewMusic || th.nowPlaying == 0) return th;
        Theme c = Theme.fromJson(th.toJson());
        c.nowPlaying = 0;
        return c;
    }

    /** Draws a theme's lock screen once into a small bitmap (no animation, sample content). */
    private Bitmap snapshot(Theme th, int size) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int full = Math.min(dm.widthPixels, dm.heightPixels);
        LockView v = new LockView(this, stillLock(th), true, true, null);
        int spec = View.MeasureSpec.makeMeasureSpec(full, View.MeasureSpec.EXACTLY);
        v.measure(spec, spec);
        v.layout(0, 0, full, full);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float s = size / (float) full;
        c.scale(s, s);
        try {
            v.draw(c);
        } catch (Exception ignored) {
        }
        return b;
    }

    // ---------------------------------------------------------------- dialogs

    private void paletteDialog(String title, IntSupplier get, IntConsumer set) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(8);
        int current = get.getAsInt();
        Sheet[] holder = new Sheet[1];
        View first = null;
        for (int c : PALETTE) {
            View sw = new View(this);
            android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
            s.addState(new int[]{android.R.attr.state_focused}, Ui.round(c, dp(10), dp(3), Color.WHITE));
            s.addState(new int[]{}, Ui.round(c, dp(10), dp((c == current) ? 2 : 1), (c == current) ? Color.WHITE : 0x44FFFFFF));
            sw.setBackground(s);
            sw.setFocusable(true);
            sw.setClickable(true);
            Ui.bounce(sw, () -> UiSound.play(this, UiSound.MOVE));
            sw.setOnClickListener(v -> {
                UiSound.play(this, UiSound.SELECT);
                set.accept(c);
                changed(false);
                if (holder[0] != null) holder[0].dismiss();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(34);
            lp.height = dp(34);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            grid.addView(sw, lp);
            if (c == current || first == null) first = sw;
        }
        holder[0] = new Sheet(this, t.accent).title(title).view(grid).negative("Close", null).show();
        if (first != null) first.requestFocus();
    }

    private boolean hasNotificationAccess() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (flat == null) return false;
        ComponentName me = new ComponentName(this, NotifListener.class);
        return flat.contains(me.flattenToString()) || flat.contains(me.flattenToShortString());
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
        if (requestCode >= PICK_CLOCK_BASE && requestCode < PICK_CLOCK_BASE + CLOCK_PARTS.length) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                String part = CLOCK_PARTS[requestCode - PICK_CLOCK_BASE];
                if (saveClockPart(data.getData(), part)) {
                    if (ImageClockView.hasImages(this)) t.clockStyle = Theme.CLOCK_IMAGE;
                    if (part.equals("second")) t.seconds = true; // otherwise the new hand stays hidden
                    changed(true);
                } else {
                    Toast.makeText(this, "Couldn't load that image", Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }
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
        new Sheet(this, t.accent)
                .title("Hide notifications from")
                .checks(labels, checked)
                .positive("Done", () -> {
                    t.blocked.clear();
                    for (int i = 0; i < apps.size(); i++) if (checked[i]) t.blocked.add(apps.get(i)[1]);
                    changed(false);
                })
                .negative("Cancel", null)
                .show();
    }

    // ---------------------------------------------------------------- text input

    private interface TextResult { void done(String s); }

    private void askText(String title, String initial, String hint, TextResult r) {
        EditText e = new EditText(this);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0x88FFFFFF);
        e.setTypeface(Ui.nunito(this, 700));
        e.setBackground(Ui.round(0x26FFFFFF, dp(12), dp(2), Ui.uiAccent(t.accent)));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setText(initial);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setSelection(e.getText().length());
        FrameLayout f = new FrameLayout(this);
        f.addView(e);
        new Sheet(this, t.accent)
                .title(title)
                .view(f)
                .positive("OK", () -> r.done(e.getText().toString().trim()))
                .negative("Cancel", null)
                .show();
        e.requestFocus();
    }

    private void editMessage() {
        askText("Message on the lock screen", t.message, "e.g. If found, call 555-0100", s -> {
            t.message = s;
            t.showMessage = !s.isEmpty();
            changed(false);
        });
    }

    private void editWeatherPlace() {
        askText("Weather place", t.weatherPlace, "City, e.g. Madison", s -> {
            if (s.isEmpty()) return;
            Toast.makeText(this, "Looking up " + s + "\u2026", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                Object[] g = Widgets.geocode(s);
                runOnUiThread(() -> {
                    if (g == null) {
                        Toast.makeText(this, "Couldn't find \"" + s + "\" (check the name or internet)", Toast.LENGTH_LONG).show();
                        return;
                    }
                    t.weatherLat = (Double) g[0];
                    t.weatherLon = (Double) g[1];
                    t.weatherPlace = (String) g[2];
                    t.showWeather = true;
                    Widgets.clearWeather(this);
                    changed(true);
                    Toast.makeText(this, "Weather set to " + t.weatherPlace, Toast.LENGTH_SHORT).show();
                    new Thread(() -> Widgets.refreshWeather(this, t)).start();
                });
            }).start();
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CALENDAR && !Widgets.hasCalendarPermission(this)) {
            t.showCalendar = false;
            changed(false);
            Toast.makeText(this, "Calendar access is needed to show your next event", Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- quick launch

    private List<String[]> launcherApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Set<String> pkgs = new HashSet<>();
        for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) pkgs.add(ri.activityInfo.packageName);
        pkgs.remove(getPackageName());
        List<String[]> apps = new ArrayList<>();
        for (String p : pkgs) apps.add(new String[]{Items.label(pm, p), p});
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        return apps;
    }

    private void pickShortcuts() {
        List<String[]> apps = launcherApps();
        String[] labels = new String[apps.size()];
        boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = apps.get(i)[0];
            checked[i] = t.shortcuts.contains(apps.get(i)[1]);
        }
        new Sheet(this, t.accent)
                .title("Quick-launch apps (up to 4)")
                .checks(labels, checked)
                .positive("Done", () -> {
                    List<String> keep = new ArrayList<>();
                    for (String p : t.shortcuts) {          // keep existing order first
                        for (int i = 0; i < apps.size(); i++) if (checked[i] && apps.get(i)[1].equals(p)) keep.add(p);
                    }
                    for (int i = 0; i < apps.size(); i++) if (checked[i] && !keep.contains(apps.get(i)[1])) keep.add(apps.get(i)[1]);
                    t.shortcuts = new ArrayList<>(keep.subList(0, Math.min(4, keep.size())));
                    if (keep.size() > 4) Toast.makeText(this, "Kept the first 4", Toast.LENGTH_SHORT).show();
                    changed(true);
                })
                .negative("Cancel", null)
                .show();
    }

    // ---------------------------------------------------------------- my themes / sharing

    private void saveTheme() {
        askText("Save this look as", t.preset.startsWith("My: ") ? t.preset.substring(4) : "", "Theme name", name -> {
            if (name.isEmpty()) return;
            try {
                JSONObject all = Theme.savedThemes(this);
                t.preset = "My: " + name;
                all.put(name, t.toJson());
                Theme.storeSavedThemes(this, all);
                changed(true);
                Toast.makeText(this, "Saved \"" + name + "\"", Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {
            }
        });
    }

    private void exportTheme() {
        String code = t.shareCode();
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Rotate Lock theme", code));
        TextView tv = Ui.text(this, 12, Color.WHITE, 600);
        tv.setText(code);
        tv.setTextIsSelectable(true);
        tv.setPadding(dp(12), dp(10), dp(12), dp(10));
        tv.setBackground(Ui.round(0x33000000, dp(12), 0, 0));
        new Sheet(this, t.accent)
                .title("Theme code (copied)")
                .message("Share this code; anyone with Rotate Lock can import it. Your image background, hidden apps, shortcuts and weather place aren't included.")
                .view(tv)
                .positive("OK", null)
                .show();
    }

    private void importTheme() {
        String clip = "";
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence c = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (c != null && c.toString().trim().startsWith("RL1:")) clip = c.toString().trim();
        }
        askText("Import theme code", clip, "RL1:\u2026", code -> {
            Theme in = t.fromShareCode(code);
            if (in == null) {
                Toast.makeText(this, "That isn't a valid theme code", Toast.LENGTH_LONG).show();
                return;
            }
            t = in;
            changed(true);
            Toast.makeText(this, "Theme imported", Toast.LENGTH_SHORT).show();
        });
    }

    // ---------------------------------------------------------------- clock images

    private void pickClockPart(int idx) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, PICK_CLOCK_BASE + idx);
        } catch (Exception e) {
            Toast.makeText(this, "No file picker found", Toast.LENGTH_SHORT).show();
        }
    }

    /** Pick an image for a clock part, or have none. */
    private void clockPartMenu(int idx) {
        String part = CLOCK_PARTS[idx];
        boolean set = Theme.clockImage(this, part).exists();
        new Sheet(this, t.accent).title(idx == 0 ? "Clock face" : Character.toUpperCase(part.charAt(0)) + part.substring(1) + " hand")
                .items(new String[]{set ? "None" : "None  ✓", set ? "Choose another image" : "Choose an image"}, i -> {
                    if (i == 1) { pickClockPart(idx); return; }
                    Theme.clockImage(this, part).delete();
                    changed(true);
                }).show();
    }

    private boolean saveClockPart(Uri uri, String part) {
        try {
            Bitmap b = decodeScaled(uri, 720);
            if (b == null) return false;
            int s = Math.min(b.getWidth(), b.getHeight());
            Bitmap sq = Bitmap.createBitmap(b, (b.getWidth() - s) / 2, (b.getHeight() - s) / 2, s, s);
            try (FileOutputStream out = new FileOutputStream(Theme.clockImage(this, part))) {
                sq.compress(Bitmap.CompressFormat.PNG, 100, out); // keep transparency
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Bitmap decodeScaled(Uri uri, int target) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int sample = 1;
        while (Math.min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, o);
        }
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
