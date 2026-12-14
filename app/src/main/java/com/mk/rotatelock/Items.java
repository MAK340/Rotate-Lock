package com.mk.rotatelock;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;

/** Plain data the lock view draws, built from live notifications/media or from preview samples. */
final class Items {
    private Items() {}

    static final class Notif {
        String pkg, app;
        Drawable icon;
        CharSequence title, text;
        long time;
        PendingIntent intent;
    }

    static final class Media {
        String pkg, app;
        CharSequence title, artist;
        Bitmap art;
        Drawable appIcon;
        boolean playing;
    }

    static String label(PackageManager pm, String pkg) {
        try { return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(); }
        catch (PackageManager.NameNotFoundException e) { return pkg; }
    }

    static Drawable icon(PackageManager pm, String pkg) {
        try { return pm.getApplicationIcon(pkg); }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }

    static List<Notif> notifications(Context c, List<StatusBarNotification> all, Theme t) {
        List<Notif> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        for (StatusBarNotification sbn : all) {
            if (t.blocked.contains(sbn.getPackageName())) continue;
            Notification n = sbn.getNotification();
            Notif it = new Notif();
            it.pkg = sbn.getPackageName();
            it.app = label(pm, it.pkg);
            it.icon = icon(pm, it.pkg);
            if (it.icon == null && n.getSmallIcon() != null) it.icon = n.getSmallIcon().loadDrawable(c);
            it.title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            it.text = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (TextUtils.isEmpty(it.text)) it.text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            it.time = sbn.getPostTime();
            it.intent = n.contentIntent;
            out.add(it);
        }
        return out;
    }

    static Media media(Context c, MediaController mc) {
        if (mc == null) return null;
        MediaMetadata md = mc.getMetadata();
        PlaybackState st = mc.getPlaybackState();
        if (md == null || st == null) return null;
        int s = st.getState();
        if (s == PlaybackState.STATE_NONE || s == PlaybackState.STATE_STOPPED || s == PlaybackState.STATE_ERROR) return null;
        Media m = new Media();
        m.title = md.getText(MediaMetadata.METADATA_KEY_TITLE);
        if (TextUtils.isEmpty(m.title)) m.title = md.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        if (TextUtils.isEmpty(m.title)) return null;
        m.artist = md.getText(MediaMetadata.METADATA_KEY_ARTIST);
        if (TextUtils.isEmpty(m.artist)) m.artist = md.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        if (TextUtils.isEmpty(m.artist)) m.artist = md.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        m.art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (m.art == null) m.art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (m.art == null) m.art = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        m.pkg = mc.getPackageName();
        PackageManager pm = c.getPackageManager();
        m.app = label(pm, m.pkg);
        m.appIcon = icon(pm, m.pkg);
        m.playing = s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING;
        return m;
    }

    // ------------------------------------------------------------------ preview samples

    static List<Notif> sampleNotifications(Context c) {
        PackageManager pm = c.getPackageManager();
        Drawable own = icon(pm, c.getPackageName());
        String[][] rows = {
                {"Messages", "Sam", "Dinner at 7? I will grab the bread on the way"},
                {"Discord", "#handhelds", "New Cocoon theme just dropped, check Silk Pod"},
                {"RetroArch", "Achievement unlocked", "Clear stage 1 without taking damage"},
                {"Mail", "GitHub", "rotate-lock: build succeeded"},
        };
        List<Notif> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (int i = 0; i < rows.length; i++) {
            Notif n = new Notif();
            n.pkg = "sample." + i;
            n.app = rows[i][0];
            n.title = rows[i][1];
            n.text = rows[i][2];
            n.icon = own;
            n.time = now - (i * 7L + 2) * 60_000L;
            out.add(n);
        }
        return out;
    }

    static Media sampleMedia(Context c) {
        Media m = new Media();
        m.title = "Midnight City";
        m.artist = "Sample Artist";
        m.app = "Music";
        m.appIcon = icon(c.getPackageManager(), c.getPackageName());
        m.playing = true;
        return m;
    }
}
