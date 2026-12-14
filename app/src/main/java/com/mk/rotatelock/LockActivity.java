package com.mk.rotatelock;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;

/** The lock screen itself: clock, music controls and notification cards. */
public class LockActivity extends Activity implements Hub.Listener {

    private static LockActivity current;

    private LinearLayout root;
    private ScrollView notifScroll;
    private LinearLayout notifList;
    private TextView emptyText;
    private LinearLayout mediaCard;
    private ImageView mediaArt;
    private TextView mediaTitle, mediaArtist;
    private ImageButton playButton;
    private TextView battery;

    private boolean unlocking;
    private float downX, downY;
    private boolean tracking;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent i) { showBattery(i); }
    };

    /** Called by LockService when Android's own lock screen was dismissed. */
    static void onSystemUnlocked(Context c) {
        LockActivity a = current;
        if (a != null && !a.unlocking && Prefs.followSystemUnlock(c)) {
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
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true);
        buildUi();
        hideSystemBars();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        unlocking = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        current = this;
        unlocking = false;
        Hub.listener = this;
        onNotificationsChanged();
        onMediaChanged();
        Intent sticky = registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) showBattery(sticky);
        hideSystemBars();
    }

    @Override
    protected void onPause() {
        super.onPause();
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

    // ---------------------------------------------------------------- UI

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private static Drawable cardBackground(float radius) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, rounded(0x55FFFFFF, radius, 0xCCFFFFFF));
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(0x44FFFFFF, radius, 0));
        s.addState(new int[]{}, rounded(0x22FFFFFF, radius, 0));
        return s;
    }

    private static GradientDrawable rounded(int color, float radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        if (stroke != 0) g.setStroke(3, stroke);
        return g;
    }

    private TextView text(float sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private void buildUi() {
        FrameLayout frame = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0B1020, 0xFF16203A, 0xFF0B1020});
        frame.setBackground(bg);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(14), dp(18), dp(10));
        frame.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Clock + date + battery
        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 68);
        clock.setTextColor(Color.WHITE);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clock.setGravity(Gravity.CENTER_HORIZONTAL);
        clock.setIncludeFontPadding(false);
        root.addView(clock, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout sub = new LinearLayout(this);
        sub.setGravity(Gravity.CENTER);
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, MMMM d");
        date.setFormat24Hour("EEEE, MMMM d");
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        date.setTextColor(0xFFC8D2EA);
        sub.addView(date);
        battery = text(15, 0xFFC8D2EA);
        battery.setPadding(dp(12), 0, 0, 0);
        sub.addView(battery);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.bottomMargin = dp(10);
        root.addView(sub, subLp);

        // Music card
        mediaCard = new LinearLayout(this);
        mediaCard.setOrientation(LinearLayout.HORIZONTAL);
        mediaCard.setGravity(Gravity.CENTER_VERTICAL);
        mediaCard.setPadding(dp(8), dp(8), dp(8), dp(8));
        mediaCard.setBackground(rounded(0x2BFFFFFF, dp(16), 0));
        mediaArt = new ImageView(this);
        mediaArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mediaArt.setClipToOutline(true);
        mediaArt.setBackground(rounded(0x33FFFFFF, dp(10), 0));
        mediaCard.addView(mediaArt, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout mediaText = new LinearLayout(this);
        mediaText.setOrientation(LinearLayout.VERTICAL);
        mediaText.setPadding(dp(10), 0, dp(6), 0);
        mediaTitle = text(14, Color.WHITE);
        mediaTitle.setTypeface(Typeface.DEFAULT_BOLD);
        mediaTitle.setSingleLine(true);
        mediaTitle.setEllipsize(TextUtils.TruncateAt.END);
        mediaArtist = text(12, 0xFFB8C2DA);
        mediaArtist.setSingleLine(true);
        mediaArtist.setEllipsize(TextUtils.TruncateAt.END);
        mediaText.addView(mediaTitle);
        mediaText.addView(mediaArtist);
        mediaCard.addView(mediaText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        mediaCard.addView(mediaButton(android.R.drawable.ic_media_previous, v -> skipPrevious()));
        playButton = mediaButton(android.R.drawable.ic_media_play, v -> playPause());
        mediaCard.addView(playButton);
        mediaCard.addView(mediaButton(android.R.drawable.ic_media_next, v -> skipNext()));
        LinearLayout.LayoutParams mediaLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mediaLp.bottomMargin = dp(8);
        root.addView(mediaCard, mediaLp);
        mediaCard.setVisibility(View.GONE);

        // Notifications
        notifScroll = new ScrollView(this);
        notifScroll.setVerticalScrollBarEnabled(false);
        notifScroll.setFillViewport(true);
        notifList = new LinearLayout(this);
        notifList.setOrientation(LinearLayout.VERTICAL);
        notifScroll.addView(notifList);
        root.addView(notifScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        emptyText = text(13, 0x88FFFFFF);
        emptyText.setGravity(Gravity.CENTER);
        emptyText.setText("No notifications");

        // Hint
        TextView hint = text(12, 0x99FFFFFF);
        hint.setGravity(Gravity.CENTER);
        hint.setText("Swipe up or press A / START to unlock");
        hint.setPadding(0, dp(6), 0, 0);
        root.addView(hint, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(frame);
    }

    private ImageButton mediaButton(int icon, View.OnClickListener click) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(icon);
        b.setColorFilter(Color.WHITE);
        b.setBackground(cardBackground(dp(22)));
        b.setFocusable(true);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.leftMargin = dp(4);
        b.setLayoutParams(lp);
        return b;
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

    private void showBattery(Intent i) {
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (level < 0 || scale <= 0) { battery.setText(""); return; }
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        battery.setText((level * 100 / scale) + "%" + (charging ? " ⚡" : ""));
    }

    // ---------------------------------------------------------------- notifications

    @Override
    public void onNotificationsChanged() {
        notifList.removeAllViews();
        if (Hub.notifications.isEmpty()) {
            notifList.addView(emptyText, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));
            return;
        }
        PackageManager pm = getPackageManager();
        long now = System.currentTimeMillis();
        for (StatusBarNotification sbn : Hub.notifications) {
            notifList.addView(notificationCard(sbn, pm, now));
        }
    }

    private View notificationCard(StatusBarNotification sbn, PackageManager pm, long now) {
        Notification n = sbn.getNotification();
        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence body = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (TextUtils.isEmpty(body)) body = n.extras.getCharSequence(Notification.EXTRA_TEXT);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(10), dp(8), dp(10), dp(8));
        card.setBackground(cardBackground(dp(14)));
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnClickListener(v -> openNotification(sbn));

        ImageView icon = new ImageView(this);
        Drawable d = null;
        try { d = pm.getApplicationIcon(sbn.getPackageName()); } catch (PackageManager.NameNotFoundException ignored) {}
        if (d == null && n.getSmallIcon() != null) d = n.getSmallIcon().loadDrawable(this);
        icon.setImageDrawable(d);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        iconLp.rightMargin = dp(10);
        iconLp.topMargin = dp(2);
        card.addView(icon, iconLp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        String app = sbn.getPackageName();
        try { app = pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString(); } catch (PackageManager.NameNotFoundException ignored) {}
        TextView meta = text(11, 0xFF9FAACC);
        meta.setSingleLine(true);
        meta.setText(app + "  ·  " + DateUtils.getRelativeTimeSpanString(sbn.getPostTime(), now,
                DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE));
        col.addView(meta);
        if (!TextUtils.isEmpty(title)) {
            TextView t = text(14, Color.WHITE);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setText(title);
            col.addView(t);
        }
        if (!TextUtils.isEmpty(body)) {
            TextView b = text(13, 0xFFD0D8EE);
            b.setMaxLines(2);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setText(body);
            col.addView(b);
        }
        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        card.setLayoutParams(lp);
        return card;
    }

    private void openNotification(StatusBarNotification sbn) {
        PendingIntent pi = sbn.getNotification().contentIntent;
        unlock(() -> {
            if (pi != null) {
                try { pi.send(); } catch (PendingIntent.CanceledException ignored) {}
            }
        });
    }

    // ---------------------------------------------------------------- music

    @Override
    public void onMediaChanged() {
        MediaController c = Hub.media;
        MediaMetadata md = c == null ? null : c.getMetadata();
        PlaybackState st = c == null ? null : c.getPlaybackState();
        CharSequence title = null, artist = null;
        Bitmap art = null;
        if (md != null) {
            title = md.getText(MediaMetadata.METADATA_KEY_TITLE);
            if (TextUtils.isEmpty(title)) title = md.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            artist = md.getText(MediaMetadata.METADATA_KEY_ARTIST);
            if (TextUtils.isEmpty(artist)) artist = md.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
            if (TextUtils.isEmpty(artist)) artist = md.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
            art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        }
        boolean stopped = st == null || st.getState() == PlaybackState.STATE_NONE
                || st.getState() == PlaybackState.STATE_STOPPED || st.getState() == PlaybackState.STATE_ERROR;
        if (c == null || TextUtils.isEmpty(title) || stopped) {
            if (mediaCard.hasFocus()) root.requestFocus();
            mediaCard.setVisibility(View.GONE);
            return;
        }
        mediaCard.setVisibility(View.VISIBLE);
        mediaTitle.setText(title);
        mediaArtist.setText(TextUtils.isEmpty(artist) ? appLabel(c.getPackageName()) : artist);
        if (art != null) {
            mediaArt.setImageBitmap(art);
        } else {
            try { mediaArt.setImageDrawable(getPackageManager().getApplicationIcon(c.getPackageName())); }
            catch (PackageManager.NameNotFoundException e) { mediaArt.setImageDrawable(null); }
        }
        playButton.setImageResource(isPlaying(st) ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
    }

    private String appLabel(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private static boolean isPlaying(PlaybackState s) {
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
    }

    private void playPause() {
        MediaController c = Hub.media;
        if (c == null) return;
        if (isPlaying(c.getPlaybackState())) c.getTransportControls().pause();
        else c.getTransportControls().play();
    }

    private void skipNext() {
        if (Hub.media != null) Hub.media.getTransportControls().skipToNext();
    }

    private void skipPrevious() {
        if (Hub.media != null) Hub.media.getTransportControls().skipToPrevious();
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX();
                downY = e.getRawY();
                // A swipe that starts on a notification list that can still scroll is a scroll, not an unlock.
                tracking = !(inside(notifScroll, e) && (notifScroll.canScrollVertically(1) || notifScroll.canScrollVertically(-1)));
                break;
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

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_ENTER:
                unlock(null);
                return true;
            case KeyEvent.KEYCODE_BUTTON_A: {
                View f = getCurrentFocus();
                if (f != null && f != root && f.isClickable()) f.performClick();
                else unlock(null);
                return true;
            }
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_BACK: {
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
                skipPrevious();
                return true;
            case KeyEvent.KEYCODE_BUTTON_R1:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                skipNext();
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---------------------------------------------------------------- unlock

    private void unlock(Runnable after) {
        if (unlocking) return;
        unlocking = true;
        KeyguardManager km = getSystemService(KeyguardManager.class);
        if (km != null && km.isKeyguardLocked()) {
            // Dismisses Android's lock screen underneath (or asks for the PIN if one is set).
            km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                @Override public void onDismissSucceeded() { done(after); }
                @Override public void onDismissError() { done(after); }
                @Override public void onDismissCancelled() { unlocking = false; }
            });
        } else {
            done(after);
        }
    }

    private void done(Runnable after) {
        if (after != null) after.run();
        finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }
}
