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
                onScreenOff();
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

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen, f);
        try {
            getSystemService(android.hardware.display.DisplayManager.class).registerDisplayListener(rotationWatch, main);
        } catch (Exception ignored) {
        }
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
        releaseWait();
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
            if (keyguardLocked()) {
                showLock();
                releaseWait();
            } else if (System.currentTimeMillis() - screenOffAt < 15_000) {
                main.postDelayed(this, 500);
            } else {
                releaseWait();
            }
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
                    PowerManager pm = getSystemService(PowerManager.class);
                    if (pm != null && !pm.isInteractive() && rotation() != 0) closedSinceSleep = true;
                }
            };

    private void onScreenOff() {
        main.removeCallbacks(waitForKeyguard);
        closedSinceSleep = rotation() != 0;
        if (!Prefs.followSystemUnlock(this)) {
            showLock();
            return;
        }
        screenOffAt = System.currentTimeMillis();
        // Keep the CPU awake briefly so a delayed "lock after timeout" is noticed in time.
        try {
            releaseWait();
            PowerManager pm = getSystemService(PowerManager.class);
            waitLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rotatelock:wait");
            waitLock.setReferenceCounted(false);
            waitLock.acquire(16_000);
        } catch (Exception ignored) {
        }
        main.postDelayed(waitForKeyguard, 250);
    }

    private void onScreenOn() {
        main.removeCallbacks(waitForKeyguard);
        releaseWait();
        // Fallback: Android's lock screen engaged while we weren't watching (e.g. a long
        // "lock after" delay). Show ours on top of it.
        if (Prefs.followSystemUnlock(this) && keyguardLocked() && !LockActivity.isShowing()) {
            showLock();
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
        } catch (Exception ignored) {
            // Missing "Display over other apps" permission; HomeActivity tells the user.
        }
    }
}
