package com.mk.rotatelock;

import android.content.ComponentName;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.List;

/** Receives notifications and finds the active music player (needs Notification access). */
public class NotifListener extends NotificationListenerService {

    private MediaSessionManager sessions;
    private MediaController current;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChanged = this::pickSession;

    private final MediaController.Callback mediaCallback = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) { Hub.mediaUpdated(); }
        @Override public void onMetadataChanged(MediaMetadata metadata) { Hub.mediaUpdated(); }
        @Override public void onSessionDestroyed() { refreshSessions(); }
    };

    @Override
    public void onListenerConnected() {
        // Android restarts this listener after the app was stopped; bring the lock screen back too.
        if (Prefs.enabled(this)) {
            try { LockService.start(this); } catch (Exception ignored) {}
        }
        refreshNotifications();
        sessions = getSystemService(MediaSessionManager.class);
        try {
            sessions.addOnActiveSessionsChangedListener(sessionsChanged, component(), main);
        } catch (SecurityException ignored) {
        }
        refreshSessions();
    }

    @Override
    public void onListenerDisconnected() {
        if (sessions != null) {
            try { sessions.removeOnActiveSessionsChangedListener(sessionsChanged); } catch (Exception ignored) {}
        }
        setCurrent(null);
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) { refreshNotifications(); }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) { refreshNotifications(); }

    private ComponentName component() { return new ComponentName(this, NotifListener.class); }

    private void refreshNotifications() {
        try {
            Hub.setNotifications(getActiveNotifications(), getPackageName());
        } catch (Exception ignored) {
        }
    }

    private void refreshSessions() {
        if (sessions == null) return;
        try {
            pickSession(sessions.getActiveSessions(component()));
        } catch (SecurityException e) {
            setCurrent(null);
        }
    }

    /** Prefer the player that is currently playing, otherwise the most recent one. */
    private void pickSession(List<MediaController> list) {
        MediaController best = null;
        if (list != null) {
            for (MediaController c : list) {
                PlaybackState s = c.getPlaybackState();
                if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { best = c; break; }
                if (best == null) best = c;
            }
        }
        setCurrent(best);
    }

    private void setCurrent(MediaController c) {
        if (current != null) {
            try { current.unregisterCallback(mediaCallback); } catch (Exception ignored) {}
        }
        current = c;
        if (c != null) c.registerCallback(mediaCallback, main);
        Hub.setMedia(c);
    }
}
