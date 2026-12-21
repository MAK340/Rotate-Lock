package com.mk.rotatelock;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * A short history of what the lock screen did, kept only on this device, so "it got stuck" can be
 * looked into. Never contains notifications, music, apps or anything else personal.
 */
final class EventLog {
    private EventLog() {}

    private static final int KEEP = 200;
    private static ArrayDeque<String> lines;
    private static int unsaved;

    private static File file(Context c) { return new File(c.getFilesDir(), "events.txt"); }

    static synchronized void add(Context c, String what) {
        load(c);
        lines.add(new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(new Date()) + "  " + what);
        boolean trimmed = false;
        while (lines.size() > KEEP) { lines.poll(); trimmed = true; }
        try {
            if (trimmed && ++unsaved >= 50) { // rewrite now and then, append the rest of the time
                unsaved = 0;
                Files.write(file(c).toPath(), lines, StandardCharsets.UTF_8);
            } else {
                try (FileOutputStream out = new FileOutputStream(file(c), true)) {
                    out.write((lines.peekLast() + "\n").getBytes(StandardCharsets.UTF_8));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void load(Context c) {
        if (lines != null) return;
        lines = new ArrayDeque<>();
        try {
            if (file(c).exists()) lines.addAll(Files.readAllLines(file(c).toPath(), StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    /**
     * When the device's own app cleaner last force-stopped Rotate Lock (0 = never seen). The RG
     * Rotate does this a while after locking, and Android then keeps the app off until it's opened.
     */
    static long lastCleaned(Context c) {
        long last = 0;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                for (ApplicationExitInfo i : exits(c)) {
                    String d = i.getDescription();
                    if (d != null && d.contains("clean up apps")) last = Math.max(last, i.getTimestamp());
                }
            } catch (Exception ignored) {
            }
        }
        return last;
    }

    private static List<ApplicationExitInfo> exits(Context c) {
        return c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(c.getPackageName(), 0, 16);
    }

    static boolean batteryExempt(Context c) {
        PowerManager pm = c.getSystemService(PowerManager.class);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    static synchronized String report(Context c) {
        load(c);
        StringBuilder b = new StringBuilder("Rotate Lock problem report\n");
        try {
            b.append("Version ").append(c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName).append('\n');
        } catch (Exception ignored) {
        }
        KeyguardManager km = c.getSystemService(KeyguardManager.class);
        b.append("Device ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(", Android ")
                .append(Build.VERSION.RELEASE).append(", ").append(Build.DISPLAY).append('\n')
                .append("On ").append(Prefs.enabled(c)).append(", skip on lid ").append(Prefs.followSystemUnlock(c))
                .append(", overlay ").append(Settings.canDrawOverlays(c))
                .append(", battery exempt ").append(batteryExempt(c))
                .append(", PIN ").append(km != null && km.isDeviceSecure()).append('\n');
        if (Build.VERSION.SDK_INT >= 30) {
            b.append("\nTimes the app was stopped\n");
            SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US);
            try {
                for (ApplicationExitInfo i : exits(c)) {
                    b.append(f.format(new Date(i.getTimestamp()))).append("  reason ").append(i.getReason())
                            .append("  ").append(i.getDescription()).append('\n');
                }
            } catch (Exception ignored) {
            }
        }
        b.append("\nEvents\n");
        for (String s : lines) b.append(s).append('\n');
        return b.toString();
    }
}
