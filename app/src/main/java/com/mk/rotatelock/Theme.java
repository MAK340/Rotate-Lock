package com.mk.rotatelock;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

/** Everything about how the lock screen looks. Stored as JSON in the app's preferences. */
final class Theme {

    // ---- background
    static final int BG_GRADIENT = 0, BG_SOLID = 1, BG_IMAGE = 2;
    int bgType = BG_GRADIENT;
    int bg1 = 0xFF0B1020;
    int bg2 = 0xFF1E2A4A;
    int bgAngle = 0;           // 0 vertical, 1 diagonal, 2 horizontal, 3 radial
    int bgDim = 35;            // % darkening over images / album art
    boolean artBackground = true; // album art fills the background while music plays

    // ---- colors
    int text = 0xFFFFFFFF;
    int accent = 0xFF8FA3D9;
    int card = 0xFFFFFFFF;
    int cardAlpha = 14;        // %
    int radius = 14;           // dp

    // ---- clock
    static final int CLOCK_DIGITAL = 0, CLOCK_STACKED = 1, CLOCK_ANALOG = 2, CLOCK_SMALL = 3;
    int clockStyle = CLOCK_DIGITAL;
    int clockFont = 0;         // see FONTS
    int clockSize = 68;        // sp
    int hourFormat = 0;        // 0 system, 1 12h, 2 24h
    boolean seconds = false;
    boolean clockAccent = false; // clock drawn in the accent color

    // ---- layout
    static final int LAYOUT_STACKED = 0, LAYOUT_SPLIT = 1, LAYOUT_CENTERED = 2;
    int layout = LAYOUT_STACKED;
    int align = 0;             // 0 center, 1 left
    static final int NOTIF_CARDS = 0, NOTIF_COMPACT = 1, NOTIF_ICONS = 2;
    int notifStyle = NOTIF_CARDS;
    int maxNotifs = 6;
    boolean privacy = false;   // hide notification text
    boolean showDate = true, showBattery = true, showMedia = true, showNotifs = true, showHint = true;
    Set<String> blocked = new HashSet<>();

    String preset = "Midnight";

    static final String[] FONTS = {"Light", "Regular", "Bold", "Condensed", "Serif", "Mono"};
    static final String[] PRESETS = {"Midnight", "Aurora", "Ember", "Ocean", "Paper", "Silver", "Mono", "Neon"};

    // ------------------------------------------------------------------ presets

    static Theme preset(String name) {
        Theme t = new Theme();
        t.preset = name;
        switch (name) {
            case "Aurora":
                t.bg1 = 0xFF1A1033; t.bg2 = 0xFF0E4D5C; t.bgAngle = 1;
                t.accent = 0xFF7CF5D0; t.clockFont = 0;
                break;
            case "Ember":
                t.bg1 = 0xFF2A0E0E; t.bg2 = 0xFF6B2A10; t.bgAngle = 3;
                t.accent = 0xFFFFB061; t.clockFont = 3; t.clockStyle = CLOCK_STACKED; t.clockSize = 72;
                break;
            case "Ocean":
                t.bg1 = 0xFF03223F; t.bg2 = 0xFF0A6C8F; t.bgAngle = 0;
                t.accent = 0xFF7DD3FC; t.layout = LAYOUT_SPLIT; t.clockSize = 64;
                break;
            case "Paper":
                t.bgType = BG_SOLID; t.bg1 = 0xFFF5F1E8; t.bg2 = 0xFFE9E2D2;
                t.text = 0xFF22201C; t.accent = 0xFFB5552D; t.card = 0xFF000000; t.cardAlpha = 6;
                t.clockFont = 4; t.clockSize = 64; t.artBackground = false;
                break;
            case "Silver":
                t.bg1 = 0xFFE7EAEE; t.bg2 = 0xFFB9C0C9; t.bgAngle = 1;
                t.text = 0xFF1C2128; t.accent = 0xFF3D5A80; t.card = 0xFFFFFFFF; t.cardAlpha = 45;
                t.clockStyle = CLOCK_ANALOG; t.clockSize = 70; t.artBackground = false;
                break;
            case "Mono":
                t.bgType = BG_SOLID; t.bg1 = 0xFF000000; t.bg2 = 0xFF000000;
                t.accent = 0xFFFFFFFF; t.cardAlpha = 10; t.radius = 4;
                t.clockFont = 5; t.clockSize = 60; t.notifStyle = NOTIF_COMPACT; t.align = 1;
                break;
            case "Neon":
                t.bgType = BG_SOLID; t.bg1 = 0xFF0A0014; t.bg2 = 0xFF0A0014;
                t.accent = 0xFFFF2BD6; t.clockAccent = true; t.card = 0xFF7C3AED; t.cardAlpha = 22;
                t.clockFont = 2; t.layout = LAYOUT_CENTERED; t.notifStyle = NOTIF_ICONS; t.clockSize = 84;
                break;
            default:
                t.preset = "Midnight";
        }
        return t;
    }

    /** Applies a preset's look but keeps the user's content choices (what's shown, hidden apps). */
    Theme withPreset(String name) {
        Theme p = preset(name);
        p.maxNotifs = maxNotifs;
        p.privacy = privacy;
        p.showDate = showDate; p.showBattery = showBattery; p.showMedia = showMedia;
        p.showNotifs = showNotifs; p.showHint = showHint;
        p.blocked = new HashSet<>(blocked);
        p.hourFormat = hourFormat;
        p.seconds = seconds;
        return p;
    }

    // ------------------------------------------------------------------ storage

    static File backgroundFile(Context c) { return new File(c.getFilesDir(), "background.jpg"); }

    static Theme load(Context c) {
        String s = c.getSharedPreferences("rotatelock", Context.MODE_PRIVATE).getString("theme", null);
        if (s == null) return new Theme();
        try {
            return fromJson(new JSONObject(s));
        } catch (Exception e) {
            return new Theme();
        }
    }

    void save(Context c) {
        c.getSharedPreferences("rotatelock", Context.MODE_PRIVATE).edit().putString("theme", toJson().toString()).apply();
    }

    JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("bgType", bgType).put("bg1", bg1).put("bg2", bg2).put("bgAngle", bgAngle).put("bgDim", bgDim)
             .put("artBackground", artBackground)
             .put("text", text).put("accent", accent).put("card", card).put("cardAlpha", cardAlpha).put("radius", radius)
             .put("clockStyle", clockStyle).put("clockFont", clockFont).put("clockSize", clockSize)
             .put("hourFormat", hourFormat).put("seconds", seconds).put("clockAccent", clockAccent)
             .put("layout", layout).put("align", align).put("notifStyle", notifStyle).put("maxNotifs", maxNotifs)
             .put("privacy", privacy).put("showDate", showDate).put("showBattery", showBattery)
             .put("showMedia", showMedia).put("showNotifs", showNotifs).put("showHint", showHint)
             .put("preset", preset);
            JSONArray b = new JSONArray();
            for (String p : blocked) b.put(p);
            o.put("blocked", b);
        } catch (Exception ignored) {
        }
        return o;
    }

    static Theme fromJson(JSONObject o) {
        Theme t = new Theme();
        t.bgType = o.optInt("bgType", t.bgType);
        t.bg1 = o.optInt("bg1", t.bg1);
        t.bg2 = o.optInt("bg2", t.bg2);
        t.bgAngle = o.optInt("bgAngle", t.bgAngle);
        t.bgDim = o.optInt("bgDim", t.bgDim);
        t.artBackground = o.optBoolean("artBackground", t.artBackground);
        t.text = o.optInt("text", t.text);
        t.accent = o.optInt("accent", t.accent);
        t.card = o.optInt("card", t.card);
        t.cardAlpha = o.optInt("cardAlpha", t.cardAlpha);
        t.radius = o.optInt("radius", t.radius);
        t.clockStyle = o.optInt("clockStyle", t.clockStyle);
        t.clockFont = o.optInt("clockFont", t.clockFont);
        t.clockSize = o.optInt("clockSize", t.clockSize);
        t.hourFormat = o.optInt("hourFormat", t.hourFormat);
        t.seconds = o.optBoolean("seconds", t.seconds);
        t.clockAccent = o.optBoolean("clockAccent", t.clockAccent);
        t.layout = o.optInt("layout", t.layout);
        t.align = o.optInt("align", t.align);
        t.notifStyle = o.optInt("notifStyle", t.notifStyle);
        t.maxNotifs = o.optInt("maxNotifs", t.maxNotifs);
        t.privacy = o.optBoolean("privacy", t.privacy);
        t.showDate = o.optBoolean("showDate", t.showDate);
        t.showBattery = o.optBoolean("showBattery", t.showBattery);
        t.showMedia = o.optBoolean("showMedia", t.showMedia);
        t.showNotifs = o.optBoolean("showNotifs", t.showNotifs);
        t.showHint = o.optBoolean("showHint", t.showHint);
        t.preset = o.optString("preset", t.preset);
        JSONArray b = o.optJSONArray("blocked");
        if (b != null) for (int i = 0; i < b.length(); i++) t.blocked.add(b.optString(i));
        return t;
    }

    // ------------------------------------------------------------------ helpers

    static int withAlpha(int color, int percent) {
        int a = Math.max(0, Math.min(255, Math.round(percent * 2.55f)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    int subText() { return withAlpha(text, 75); }
    int metaText() { return withAlpha(text, 58); }
    int cardColor() { return withAlpha(card, cardAlpha); }
    int clockColor() { return clockAccent ? accent : text; }
}
