package com.mk.rotatelock;

import android.content.Context;
import android.content.SharedPreferences;

/** Small wrapper around the app's saved settings. */
final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("rotatelock", Context.MODE_PRIVATE);
    }

    /** Whether the custom lock screen is switched on. */
    static boolean enabled(Context c) { return sp(c).getBoolean("enabled", false); }
    static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).apply(); }

    /**
     * When the firmware unlocks the device by itself (opening the Rotate),
     * close our lock screen too, so opening it still goes straight in.
     */
    static boolean followSystemUnlock(Context c) { return sp(c).getBoolean("follow_system_unlock", true); }
    static void setFollowSystemUnlock(Context c, boolean v) { sp(c).edit().putBoolean("follow_system_unlock", v).apply(); }
}
