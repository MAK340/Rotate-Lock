package com.mk.rotatelock;

import android.app.Notification;
import android.media.session.MediaController;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Shared state between the notification listener and the lock screen (all on the main thread). */
final class Hub {
    private Hub() {}

    interface Listener {
        void onNotificationsChanged();
        void onMediaChanged();
    }

    static final List<StatusBarNotification> notifications = new ArrayList<>();
    static MediaController media;
    static Listener listener;

    static void setNotifications(StatusBarNotification[] all, String ownPackage) {
        notifications.clear();
        if (all != null) {
            StatusBarNotification[] sorted = all.clone();
            Arrays.sort(sorted, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
            for (StatusBarNotification sbn : sorted) {
                if (shouldShow(sbn, ownPackage)) notifications.add(sbn);
            }
        }
        if (listener != null) listener.onNotificationsChanged();
    }

    static void setMedia(MediaController controller) {
        media = controller;
        if (listener != null) listener.onMediaChanged();
    }

    static void mediaUpdated() {
        if (listener != null) listener.onMediaChanged();
    }

    private static boolean shouldShow(StatusBarNotification sbn, String ownPackage) {
        if (ownPackage.equals(sbn.getPackageName())) return false;
        if (!sbn.isClearable()) return false; // ongoing / foreground-service notifications
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return false;
        if (n.visibility == Notification.VISIBILITY_SECRET) return false; // never on a lock screen
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return false;
        if (n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return false; // shown as the music card
        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        return !TextUtils.isEmpty(title) || !TextUtils.isEmpty(text);
    }
}
