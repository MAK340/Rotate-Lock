package com.mk.rotatelock;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Settings screen: on/off switch, permissions, preview. */
public class MainActivity extends Activity {

    private Switch enabledSwitch;
    private Switch followSwitch;
    private TextView notifStatus, overlayStatus, warning;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView scroll = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(18);
        col.setPadding(p, p, p, p);
        scroll.addView(col);

        TextView title = text(24, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setText("Rotate Lock");
        col.addView(title);
        TextView sub = text(13, 0xFFB0B8CC);
        sub.setText("A lock screen with a clock, notifications and music controls.");
        sub.setPadding(0, 0, 0, dp(14));
        col.addView(sub);

        enabledSwitch = new Switch(this);
        enabledSwitch.setText("Lock screen on");
        enabledSwitch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        enabledSwitch.setTextColor(Color.WHITE);
        col.addView(enabledSwitch, rowLp());

        followSwitch = new Switch(this);
        followSwitch.setText("Skip it when opening the Rotate (show only after the power button or screen timeout)");
        followSwitch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        followSwitch.setTextColor(0xFFDDE3F0);
        col.addView(followSwitch, rowLp());

        warning = text(13, 0xFFFFC26B);
        warning.setPadding(0, dp(6), 0, dp(6));
        col.addView(warning);

        Button customize = button("Customize look\u2026");
        customize.setOnClickListener(v -> startActivity(new Intent(this, CustomizeActivity.class)));
        col.addView(customize, rowLp());

        col.addView(section("Permissions"));
        notifStatus = text(14, Color.WHITE);
        col.addView(notifStatus);
        Button notifButton = button("Open Notification access");
        notifButton.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        col.addView(notifButton, rowLp());

        overlayStatus = text(14, Color.WHITE);
        col.addView(overlayStatus);
        Button overlayButton = button("Open Display over other apps");
        overlayButton.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()))));
        col.addView(overlayButton, rowLp());

        col.addView(section("Try it"));
        Button preview = button("Preview lock screen");
        preview.setOnClickListener(v -> startActivity(new Intent(this, LockActivity.class)));
        col.addView(preview, rowLp());

        TextView help = text(13, 0xFFB0B8CC);
        help.setText("Unlock: swipe up, or press A / START.\n"
                + "D-pad moves between cards and buttons, A opens/presses.\n"
                + "X or SELECT: play/pause.  L1 / R1: previous / next track.\nL2 / R2: seek 10 s.  Y: full-screen music player.\n\n"
                + "Keep Android's own Screen lock on \"Swipe\" (the default). "
                + "Rotate Lock sits on top of it and removes it when you unlock.");
        help.setPadding(0, dp(10), 0, 0);
        col.addView(help);

        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean notif = hasNotificationAccess();
        boolean overlay = Settings.canDrawOverlays(this);
        notifStatus.setText("Notification access: " + (notif ? "granted ✓" : "not granted"));
        overlayStatus.setText("Display over other apps: " + (overlay ? "granted ✓" : "not granted"));

        enabledSwitch.setOnCheckedChangeListener(null);
        enabledSwitch.setChecked(Prefs.enabled(this));
        enabledSwitch.setOnCheckedChangeListener(this::onEnabledChanged);

        followSwitch.setOnCheckedChangeListener(null);
        followSwitch.setChecked(Prefs.followSystemUnlock(this));
        followSwitch.setOnCheckedChangeListener((b, on) -> Prefs.setFollowSystemUnlock(this, on));

        if (Prefs.enabled(this)) LockService.start(this);

        StringBuilder w = new StringBuilder();
        if (!overlay) w.append("• Allow \"Display over other apps\", or the lock screen can't appear.\n");
        if (!notif) w.append("• Allow Notification access to see notifications and music.\n");
        warning.setText(w.toString().trim());
    }

    private void onEnabledChanged(CompoundButton b, boolean on) {
        Prefs.setEnabled(this, on);
        if (on) LockService.start(this);
        else LockService.stop(this);
        refresh();
    }

    private boolean hasNotificationAccess() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (flat == null) return false;
        ComponentName me = new ComponentName(this, NotifListener.class);
        return flat.contains(me.flattenToString()) || flat.contains(me.flattenToShortString());
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView text(float sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private TextView section(String s) {
        TextView t = text(13, 0xFF8FA3D9);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setText(s.toUpperCase());
        t.setPadding(0, dp(14), 0, dp(4));
        return t;
    }

    private Button button(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        return b;
    }

    private LinearLayout.LayoutParams rowLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(4);
        return lp;
    }
}
