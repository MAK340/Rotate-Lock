package com.mk.rotatelock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.app.KeyguardManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

/**
 * Keeps running while the lock screen is switched on. When the screen turns off it opens
 * LockActivity, so the custom lock screen is already there when the screen wakes up.
 */
public class LockService extends Service {

    private static final String CHANNEL = "lock_service";

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String a = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                onScreenOff();   // usually already handled, see awake
            } else if (Intent.ACTION_SCREEN_ON.equals(a)) {
                onScreenOn();
            } else if (Intent.ACTION_USER_PRESENT.equals(a)) {
                // Android's own lock screen went away. If we didn't do that ourselves, the
                // firmware unlocked the device (e.g. the Rotate was opened): follow it.
                LockActivity.onSystemUnlocked(context);
            }
        }
    };

    static void start(Context c) {
        c.startForegroundService(new Intent(c, LockService.class));
    }

    static void stop(Context c) {
        c.stopService(new Intent(c, LockService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Lock screen running", NotificationManager.IMPORTANCE_MIN);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);

        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, HomeActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_lock)
                .setContentTitle("Rotate Lock is on")
                .setContentText("Tap to change settings")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        startForeground(1, n);
        EventLog.add(this, "service started");

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen, f);
        try {
            getSystemService(android.hardware.display.DisplayManager.class).registerDisplayListener(rotationWatch, main);
        } catch (Exception ignored) {
        }
        if (!interactive()) onScreenOff(); // (re)started while the screen is off
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Prefs.enabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        main.removeCallbacks(waitForKeyguard);
        main.removeCallbacks(coverCheck);
        releaseWait();
        EventLog.add(this, "service stopped");
        try { getSystemService(android.hardware.display.DisplayManager.class).unregisterDisplayListener(rotationWatch); } catch (Exception ignored) {}
        try { unregisterReceiver(screen); } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    private final Handler main = new Handler(Looper.getMainLooper());
    private long screenOffAt;

    /**
     * The Rotate's firmware puts the device to sleep WITHOUT Android's lock screen when it is
     * closed, and wakes it straight to the last app when opened. Power button / screen timeout
     * do engage Android's lock screen (immediately, or a few seconds later). So: only show our
     * lock screen once Android's own lock screen has actually engaged.
     */
    private PowerManager.WakeLock waitLock;

    private final Runnable waitForKeyguard = new Runnable() {
        @Override
        public void run() {
            long waited = SystemClock.elapsedRealtime() - screenOffAt;
            if (keyguardLocked()) {
                EventLog.add(LockService.this, "android locked after " + waited + " ms, showing");
                showLock();
                releaseWait();
            } else if (waited < 15_000) {
                // Android normally locks within half a second: look often at first so a quick
                // off/on doesn't flash the stock clock, then relax.
                main.postDelayed(this, waited < 1_500 ? 40 : 500);
            } else {
                EventLog.add(LockService.this, "android not locked after 15 s, waiting for wake");
                releaseWait();
            }
        }
    };

    /**
     * For a moment after waking, make sure our lock screen is really the one on top while Android
     * is locked. Covers a lock that engaged late and a lock screen that got hidden.
     */
    private long screenOnAt;
    private int uncovered;
    private final Runnable coverCheck = new Runnable() {
        @Override
        public void run() {
            if (!interactive()) return;
            boolean opened = closedSinceSleep && rotation() == 0; // the firmware unlocks by itself then
            boolean missing = keyguardLocked() && !opened && !LockActivity.isCovering() && !LockActivity.isUnlocking();
            uncovered = missing ? uncovered + 1 : 0;
            if (uncovered == 1 && !LockActivity.isShowing() || uncovered == 6) {
                EventLog.add(LockService.this, "woke up uncovered, showing");
                showLock();
            }
            if (SystemClock.elapsedRealtime() - screenOnAt < 4_000) main.postDelayed(this, 60);
        }
    };

    /** Let the CPU sleep again as soon as we know the answer (instead of holding it for 16 s). */
    private void releaseWait() {
        try {
            if (waitLock != null && waitLock.isHeld()) waitLock.release();
        } catch (Exception ignored) {
        }
        waitLock = null;
    }

    /**
     * Closing the Rotate turns the display (rotation != 0); opening it turns it back to 0. The
     * power button never rotates. True when the Rotate was closed at some point since the screen
     * went off, so a wake with rotation 0 means "it was opened".
     */
    static volatile boolean closedSinceSleep;

    private int rotation() {
        try {
            android.hardware.display.DisplayManager dm = getSystemService(android.hardware.display.DisplayManager.class);
            return dm.getDisplay(android.view.Display.DEFAULT_DISPLAY).getRotation();
        } catch (Exception e) {
            return 0;
        }
    }

    private final android.hardware.display.DisplayManager.DisplayListener rotationWatch =
            new android.hardware.display.DisplayManager.DisplayListener() {
                @Override public void onDisplayAdded(int id) {}
                @Override public void onDisplayRemoved(int id) {}
                @Override public void onDisplayChanged(int id) {
                    if (id != android.view.Display.DEFAULT_DISPLAY) return;
                    boolean on = interactive();
                    if (!on && awake) onScreenOff();
                    else if (on && !awake) onScreenOn();
                    if (!on && rotation() != 0) closedSinceSleep = true;
                }
            };

    /**
     * Whether the last thing handled was a wake or a sleep. Android's "screen off" and "screen on"
     * messages arrive up to a second late, which let the stock clock show on a quick off/on. The
     * display itself changes right away, so whichever notices first does the work.
     */
    private boolean awake = true;

    private boolean interactive() {
        PowerManager pm = getSystemService(PowerManager.class);
        return pm != null && pm.isInteractive();
    }

    private void onScreenOff() {
        if (!awake) return; // already handled
        if (interactive()) {
            // Late message: it went off and on again before anything noticed. Just catch up.
            awake = false;
            closedSinceSleep = false;
            if (!Prefs.followSystemUnlock(this)) showLock();
            onScreenOn();
            return;
        }
        awake = false;
        main.removeCallbacks(waitForKeyguard);
        main.removeCallbacks(coverCheck);
        closedSinceSleep = rotation() != 0;
        EventLog.add(this, "screen off, rotation " + rotation());
        if (!Prefs.followSystemUnlock(this)) {
            showLock();
            return;
        }
        screenOffAt = SystemClock.elapsedRealtime();
        // Keep the CPU awake briefly so a delayed "lock after timeout" is noticed in time.
        try {
            releaseWait();
            PowerManager pm = getSystemService(PowerManager.class);
            waitLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rotatelock:wait");
            waitLock.setReferenceCounted(false);
            waitLock.acquire(16_000);
        } catch (Exception ignored) {
        }
        main.post(waitForKeyguard);
    }

    private void onScreenOn() {
        if (awake || !interactive()) return;
        awake = true;
        main.removeCallbacks(waitForKeyguard);
        releaseWait();
        EventLog.add(this, "screen on, rotation " + rotation() + ", closed " + closedSinceSleep
                + ", locked " + keyguardLocked() + ", showing " + LockActivity.isShowing());
        if (Prefs.followSystemUnlock(this)) {
            screenOnAt = SystemClock.elapsedRealtime();
            uncovered = 0;
            main.removeCallbacks(coverCheck);
            main.post(coverCheck);
        }
    }

    private boolean keyguardLocked() {
        KeyguardManager km = getSystemService(KeyguardManager.class);
        return km != null && km.isKeyguardLocked();
    }

    private void showLock() {
        Intent i = new Intent(this, LockActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        try {
            startActivity(i);
        } catch (Exception e) {
            EventLog.add(this, "could not show: " + e.getClass().getSimpleName());
            // Missing "Display over other apps" permission; HomeActivity tells the user.
        }
    }
}
