package com.mk.rotatelock;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.WindowManager;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.ScrollView;

/** The lock screen itself. The look comes from Theme / LockView. */
public class LockActivity extends Activity implements Hub.Listener, LockView.Actions {

    private static LockActivity current;
    private static boolean resumed;

    private LockView view;
    private Theme theme;
    private String themeJson;

    private boolean unlocking;
    private Intent battery;
    private final Handler main = new Handler(Looper.getMainLooper());
    private float downX, downY;
    private boolean tracking;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent i) {
            battery = i;
            if (view != null) view.setBattery(i);
            applyChargingAwake();
        }
    };

    static boolean isShowing() { return current != null && !current.isFinishing(); }

    /** True while the lock screen is actually in front, not just still alive in the background. */
    static boolean isCovering() { return isShowing() && resumed; }

    /** True while an unlock (or Android's PIN prompt) is in progress. */
    static boolean isUnlocking() { return current != null && current.unlocking; }

    /** Called by LockService when Android's own lock screen was dismissed by someone else. */
    static void onSystemUnlocked(Context c) {
        LockActivity a = current;
        if (a != null && !a.unlocking && !a.sample && Prefs.followSystemUnlock(c)) {
            // This message can arrive late, after the device was locked again.
            KeyguardManager km = c.getSystemService(KeyguardManager.class);
            if (km != null && km.isKeyguardLocked()) return;
            EventLog.add(c, "android unlocked by itself, closing");
            a.unlocking = true;
            a.finish();
            a.overridePendingTransition(0, 0);
        }
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        current = this;
        sample = getIntent().getBooleanExtra(EXTRA_SAMPLE, false);
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true);
        rebuildIfThemeChanged();
        hideSystemBars();
    }

    /** Extra for the app's "Full view": show sample notifications and music instead of real ones. */
    static final String EXTRA_SAMPLE = "sample";
    private boolean sample;

    private void rebuildIfThemeChanged() {
        Theme t = Theme.load(this).effective();
        if (sample) t.shortcuts = new java.util.ArrayList<>();
        String json = t.toJson().toString() + sample;
        if (view != null && json.equals(themeJson)) return;
        theme = t;
        themeJson = json;
        view = new LockView(this, theme, sample, this);
        setContentView(view);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        sample = intent.getBooleanExtra(EXTRA_SAMPLE, false);
        cancelUnlock();
    }

    /**
     * Locked again before an unlock finished. An unlock animation is frozen while the screen is
     * off, and would otherwise finish (and close this lock screen) at the next wake.
     */
    private void cancelUnlock() {
        unlocking = false;
        unlockRun++;
        if (view != null) {
            view.animate().cancel();
            view.setAlpha(1f);
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
        }
    }

    /** Changes whenever an unlock is cancelled, so late callbacks of the old one are ignored. */
    private int unlockRun;

    @Override
    protected void onResume() {
        super.onResume();
        current = this;
        resumed = true;
        unlocking = false;
        rebuildIfThemeChanged();
        Hub.listener = this;
        onNotificationsChanged();
        onMediaChanged();
        Intent sticky = registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        battery = sticky;
        view.setBattery(sticky);
        applyChargingAwake();
        loadWidgets();
        hideSystemBars();
        lidChecks = 0;
        main.removeCallbacks(watchKeyguard);
        main.post(watchKeyguard);
    }

    /**
     * Opening the Rotate swivels the screen, which rotates the display (closed = turned, open = 0).
     * The firmware would then dismiss Android's lock screen, but it skips that while we cover it.
     * The power button never rotates the display. So: if the Rotate was closed since the screen
     * went off and is open now, do what the firmware would have done (dismiss Android's swipe lock
     * screen) and get out of the way. Also leave if Android isn't locked at all.
     */
    private int lidChecks;
    private final Runnable watchKeyguard = new Runnable() {
        @Override
        public void run() {
            if (!resumed || sample || unlocking) return;
            if (!Prefs.followSystemUnlock(LockActivity.this)) return;
            android.os.PowerManager pm = getSystemService(android.os.PowerManager.class);
            KeyguardManager km = getSystemService(KeyguardManager.class);
            boolean screenOn = pm != null && pm.isInteractive();
            boolean locked = km != null && km.isKeyguardLocked();
            boolean opened = LockService.closedSinceSleep && currentRotation() == 0;
            if (screenOn && (opened || !locked)) {
                if (++lidChecks >= 2) {
                    followLid();
                    return;
                }
            } else {
                lidChecks = 0;
            }
            main.postDelayed(this, lidChecks > 0 ? 120 : 300);
        }
    };

    private int currentRotation() {
        try {
            android.view.Display d = getWindowManager().getDefaultDisplay();
            return d.getRotation();
        } catch (Exception e) {
            return -1;
        }
    }

    /** The Rotate was opened: unlock like the firmware would and leave without any animation. */
    private void followLid() {
        unlocking = true;
        EventLog.add(this, LockService.closedSinceSleep ? "opened, unlocking" : "android not locked, closing");
        LockService.closedSinceSleep = false;
        KeyguardManager km = getSystemService(KeyguardManager.class);
        Runnable leave = () -> {
            finish();
            overridePendingTransition(0, 0);
        };
        if (km != null && km.isKeyguardLocked()) {
            km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                @Override public void onDismissSucceeded() { leave.run(); }
                @Override public void onDismissError() { leave.run(); }
                @Override public void onDismissCancelled() {
                    unlocking = false;
                    main.removeCallbacks(watchKeyguard);
                    if (resumed) main.post(watchKeyguard);
                }
            });
        } else {
            leave.run();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(watchKeyguard);
        resumed = false;
        if (Hub.listener == this) Hub.listener = null;
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        if (current == this) current = null;
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        // Back does nothing on the lock screen.
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    // ---------------------------------------------------------------- widgets / charging

    private void loadWidgets() {
        final LockView v = view;
        final Theme th = theme;
        if (th.showWeather) v.setWeather(Widgets.cachedWeather(this));
        new Thread(() -> {
            String cal = th.showCalendar ? Widgets.nextEvent(this) : null;
            String weather = th.showWeather && Widgets.weatherStale(this) ? Widgets.refreshWeather(this, th) : null;
            main.post(() -> {
                if (view != v) return;
                v.setCalendar(cal);
                if (weather != null) v.setWeather(weather);
            });
        }).start();
    }

    /** Bedside-clock mode: keep the screen on (dimmed) while charging, if enabled. */
    private void applyChargingAwake() {
        boolean on = theme != null && theme.keepAwakeCharging && Widgets.charging(battery);
        WindowManager.LayoutParams a = getWindow().getAttributes();
        if (on) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            a.screenBrightness = 0.08f;
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            a.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        }
        getWindow().setAttributes(a);
    }

    // ---------------------------------------------------------------- data

    @Override
    public void onNotificationsChanged() {
        if (view != null && !sample) view.setNotifications(Items.notifications(this, Hub.notifications, theme));
    }

    @Override
    public void onMediaChanged() {
        if (view != null && !sample) view.setMedia(Items.media(this, Hub.media));
    }

    @Override
    public void open(Items.Notif n) {
        PendingIntent pi = n.intent;
        unlock(() -> {
            if (pi != null) {
                try { pi.send(); } catch (PendingIntent.CanceledException ignored) {}
            }
        });
    }

    private static boolean isPlaying(PlaybackState s) {
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
    }

    @Override
    public void playPause() {
        MediaController c = Hub.media;
        if (c == null) return;
        if (isPlaying(c.getPlaybackState())) c.getTransportControls().pause();
        else c.getTransportControls().play();
    }

    @Override
    public void seek(long ms) {
        if (Hub.media != null) Hub.media.getTransportControls().seekTo(Math.max(0, ms));
    }

    private void seekBy(long deltaMs) {
        Items.Media m = Items.media(this, Hub.media);
        if (m != null && m.positionNow() >= 0) seek(m.positionNow() + deltaMs);
    }

    @Override
    public void openMedia(Items.Media m) {
        PendingIntent pi = m.open;
        String pkg = m.pkg;
        unlock(() -> {
            try {
                if (pi != null) pi.send();
                else {
                    Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
                    if (i != null) startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            } catch (Exception ignored) {
            }
        });
    }

    @Override
    public void launch(String pkg) {
        unlock(() -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) {
                try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception ignored) {}
            }
        });
    }

    @Override
    public void next() {
        if (Hub.media != null) Hub.media.getTransportControls().skipToNext();
    }

    @Override
    public void previous() {
        if (Hub.media != null) Hub.media.getTransportControls().skipToPrevious();
    }

    // ---------------------------------------------------------------- input

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = e.getRawX();
                downY = e.getRawY();
                ScrollView s = view == null ? null : view.notificationScroll();
                // A swipe that starts on a notification list that can still scroll is a scroll, not an unlock.
                tracking = !(s != null && inside(s, e) && (s.canScrollVertically(1) || s.canScrollVertically(-1)));
                break;
            }
            case MotionEvent.ACTION_UP:
                if (tracking) {
                    tracking = false;
                    float dy = downY - e.getRawY();
                    float dx = Math.abs(e.getRawX() - downX);
                    if (dy > dp(70) && dy > dx * 1.5f) {
                        MotionEvent cancel = MotionEvent.obtain(e);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        unlock(null);
                        return true;
                    }
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                tracking = false;
                break;
        }
        return super.dispatchTouchEvent(e);
    }

    private static boolean inside(View v, MotionEvent e) {
        Rect r = new Rect();
        v.getGlobalVisibleRect(r);
        return r.contains((int) e.getRawX(), (int) e.getRawY());
    }

    /**
     * Keys made by software instead of real buttons (device "Virtual"). If one reaches RetroArch
     * right after waking, it takes player 1 from the built-in pad, so note who sends them.
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getDeviceId() <= 0 && event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            EventLog.add(this, "software key " + KeyEvent.keyCodeToString(event.getKeyCode()));
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_ENTER:
                unlock(null);
                return true;
            case KeyEvent.KEYCODE_BUTTON_A: {
                View f = getCurrentFocus();
                if (f != null && f.isClickable()) f.performClick();
                else unlock(null);
                return true;
            }
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_BACK: {
                if (view.isNowPlayingShown()) { view.minimizeNowPlaying(); return true; }
                View f = getCurrentFocus();
                if (f != null) f.clearFocus();
                return true;
            }
            case KeyEvent.KEYCODE_BUTTON_X:
            case KeyEvent.KEYCODE_BUTTON_SELECT:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                playPause();
                return true;
            case KeyEvent.KEYCODE_BUTTON_L1:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                previous();
                return true;
            case KeyEvent.KEYCODE_BUTTON_R1:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                next();
                return true;
            case KeyEvent.KEYCODE_BUTTON_Y:
                view.toggleNowPlaying();
                return true;
            case KeyEvent.KEYCODE_BUTTON_L2:
                seekBy(-10_000);
                return true;
            case KeyEvent.KEYCODE_BUTTON_R2:
                seekBy(10_000);
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---------------------------------------------------------------- unlock

    private void unlock(Runnable after) {
        if (unlocking) return;
        unlocking = true;
        final int run = unlockRun;
        KeyguardManager km = getSystemService(KeyguardManager.class);
        if (km != null && km.isKeyguardLocked()) {
            // Dismisses Android's lock screen underneath (or asks for the PIN if one is set).
            km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                @Override public void onDismissSucceeded() { done(after, run); }
                @Override public void onDismissError() { done(after, run); }
                @Override public void onDismissCancelled() { unlocking = false; }
            });
        } else {
            done(after, run);
        }
    }

    private void done(Runnable after, int run) {
        if (run != unlockRun) return; // locked again in the meantime
        EventLog.add(this, "unlocked by user");
        if (theme != null && theme.haptics) {
            try {
                Vibrator vib = getSystemService(Vibrator.class);
                if (vib != null) vib.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE));
            } catch (Exception ignored) {
            }
        }
        int anim = theme == null ? Theme.UNLOCK_FADE : theme.unlockAnim;
        if (anim == Theme.UNLOCK_NONE || view == null) {
            finishNow(after, false);
            return;
        }
        android.view.ViewPropertyAnimator a = view.animate().setDuration(200).alpha(0f);
        if (anim == Theme.UNLOCK_SLIDE) a.translationY(-view.getHeight() * 0.35f);
        if (anim == Theme.UNLOCK_ZOOM) a.scaleX(1.12f).scaleY(1.12f);
        a.withEndAction(() -> { if (run == unlockRun) finishNow(after, true); }).start();
    }

    private void finishNow(Runnable after, boolean animated) {
        if (after != null) after.run();
        finish();
        overridePendingTransition(0, animated ? 0 : android.R.anim.fade_out);
    }
}
