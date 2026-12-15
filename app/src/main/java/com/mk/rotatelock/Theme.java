package com.mk.rotatelock;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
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

    // ---- text
    int textFont = 1;          // see FONTS
    int textScale = 100;       // %

    // ---- extra looks
    static final int CLOCK_IMAGE = 4;
    static final int ANIM_NONE = 0, ANIM_FLOW = 1, ANIM_PARTICLES = 2, ANIM_STARS = 3;
    int bgAnim = ANIM_NONE;
    String message = "";
    boolean showMessage = false;

    // ---- music
    boolean mediaTint = true;      // tint the music card from the album art
    boolean mediaProgress = true;  // progress / seek bar
    int nowPlaying = 0;            // 0 off (Y toggles), 1 full screen whenever music plays

    // ---- handheld extras
    List<String> shortcuts = new ArrayList<>();
    boolean chargingInfo = true;
    boolean keepAwakeCharging = false;
    static final int UNLOCK_FADE = 0, UNLOCK_SLIDE = 1, UNLOCK_ZOOM = 2, UNLOCK_NONE = 3;
    int unlockAnim = UNLOCK_SLIDE;
    boolean haptics = true;

    // ---- widgets
    boolean showCalendar = false;
    boolean showWeather = false;
    boolean showBatteryDetails = false;
    String weatherPlace = "";
    double weatherLat = 0, weatherLon = 0;
    boolean fahrenheit = true;

    // ---- automatic night look
    boolean autoNight = false;
    String nightPreset = "Midnight";
    int nightFrom = 21, nightTo = 7;

    String preset = "Midnight";

    static final String[] FONTS = {"Light", "Regular", "Bold", "Condensed", "Serif", "Mono", "Medium", "Casual", "Nunito"};
    static final int FONT_NUNITO = 8;
    static final String[] PRESETS = {"Midnight", "Aurora", "Ember", "Ocean", "Paper", "Silver", "Mono", "Neon",
            "Sakura", "Matcha", "Sunset", "Lavender", "Mocha", "Game Boy", "Famicom", "Vaporwave",
            "Terminal", "Glacier", "Forest", "Candy", "Slate", "Gold", "Cocoon", "Deep Sea"};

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
            case "Sakura":
                t.bg1 = 0xFFFFE4EC; t.bg2 = 0xFFF7B6C9; t.bgAngle = 1; t.bgAnim = ANIM_PARTICLES;
                t.text = 0xFF4A1D2C; t.accent = 0xFFE0457B; t.card = 0xFFFFFFFF; t.cardAlpha = 55; t.radius = 20;
                t.clockFont = FONT_NUNITO; t.textFont = FONT_NUNITO; t.artBackground = false;
                break;
            case "Matcha":
                t.bgType = BG_SOLID; t.bg1 = 0xFFE9EFD8; t.bg2 = 0xFFE9EFD8;
                t.text = 0xFF27331A; t.accent = 0xFF5E8C31; t.card = 0xFF5E8C31; t.cardAlpha = 12; t.radius = 18;
                t.clockFont = FONT_NUNITO; t.textFont = FONT_NUNITO; t.clockStyle = CLOCK_STACKED; t.clockSize = 70;
                t.artBackground = false;
                break;
            case "Sunset":
                t.bg1 = 0xFF2B1055; t.bg2 = 0xFFFF7E5F; t.bgAngle = 0; t.bgAnim = ANIM_FLOW;
                t.accent = 0xFFFFD36E; t.cardAlpha = 16; t.radius = 18; t.clockFont = 0; t.clockSize = 76;
                break;
            case "Lavender":
                t.bg1 = 0xFFE6E0FA; t.bg2 = 0xFFC9B8F2; t.bgAngle = 1;
                t.text = 0xFF2E2250; t.accent = 0xFF7A5AF8; t.card = 0xFFFFFFFF; t.cardAlpha = 50; t.radius = 22;
                t.clockFont = FONT_NUNITO; t.textFont = FONT_NUNITO; t.layout = LAYOUT_SPLIT; t.artBackground = false;
                break;
            case "Mocha":
                t.bg1 = 0xFF2A1E18; t.bg2 = 0xFF4A3426; t.bgAngle = 0;
                t.text = 0xFFF3E6D8; t.accent = 0xFFD9A066; t.card = 0xFFF3E6D8; t.cardAlpha = 10;
                t.clockFont = 4; t.clockSize = 70; t.clockStyle = CLOCK_ANALOG;
                break;
            case "Game Boy":
                t.bgType = BG_SOLID; t.bg1 = 0xFF9BBC0F; t.bg2 = 0xFF8BAC0F;
                t.text = 0xFF0F380F; t.accent = 0xFF306230; t.card = 0xFF306230; t.cardAlpha = 22; t.radius = 2;
                t.clockFont = 5; t.textFont = 5; t.clockSize = 64; t.notifStyle = NOTIF_COMPACT; t.artBackground = false;
                break;
            case "Famicom":
                t.bgType = BG_SOLID; t.bg1 = 0xFFEFE6D2; t.bg2 = 0xFFEFE6D2;
                t.text = 0xFF2B2B2B; t.accent = 0xFFB3262E; t.card = 0xFF8C1C22; t.cardAlpha = 10; t.radius = 6;
                t.clockFont = 3; t.textFont = 3; t.clockStyle = CLOCK_STACKED; t.clockSize = 74; t.artBackground = false;
                break;
            case "Vaporwave":
                t.bg1 = 0xFF2D0B59; t.bg2 = 0xFF00B3C4; t.bgAngle = 0; t.bgAnim = ANIM_STARS;
                t.accent = 0xFFFF71CE; t.clockAccent = true; t.card = 0xFF01CDFE; t.cardAlpha = 18; t.radius = 4;
                t.clockFont = 4; t.clockSize = 80; t.layout = LAYOUT_CENTERED; t.notifStyle = NOTIF_ICONS;
                break;
            case "Terminal":
                t.bgType = BG_SOLID; t.bg1 = 0xFF050A05; t.bg2 = 0xFF050A05;
                t.text = 0xFF39FF6A; t.accent = 0xFF39FF6A; t.card = 0xFF39FF6A; t.cardAlpha = 8; t.radius = 0;
                t.clockFont = 5; t.textFont = 5; t.align = 1; t.notifStyle = NOTIF_COMPACT; t.seconds = true; t.clockSize = 58;
                break;
            case "Glacier":
                t.bg1 = 0xFFEAF6FF; t.bg2 = 0xFFB8DDF5; t.bgAngle = 0; t.bgAnim = ANIM_PARTICLES;
                t.text = 0xFF0E2A3F; t.accent = 0xFF1C8BD6; t.card = 0xFFFFFFFF; t.cardAlpha = 55; t.radius = 18;
                t.clockFont = 0; t.clockSize = 78; t.artBackground = false;
                break;
            case "Forest":
                t.bg1 = 0xFF0C1F14; t.bg2 = 0xFF1F4D2E; t.bgAngle = 3; t.bgAnim = ANIM_PARTICLES;
                t.accent = 0xFFA7E07A; t.cardAlpha = 14; t.clockFont = 4; t.clockSize = 66;
                break;
            case "Candy":
                t.bg1 = 0xFFFFD1E8; t.bg2 = 0xFFBDE6FF; t.bgAngle = 2; t.bgAnim = ANIM_FLOW;
                t.text = 0xFF3B2150; t.accent = 0xFFFF5FA8; t.card = 0xFFFFFFFF; t.cardAlpha = 60; t.radius = 26;
                t.clockFont = FONT_NUNITO; t.textFont = FONT_NUNITO; t.clockSize = 80; t.notifStyle = NOTIF_ICONS;
                t.artBackground = false;
                break;
            case "Slate":
                t.bgType = BG_SOLID; t.bg1 = 0xFF1E2329; t.bg2 = 0xFF1E2329;
                t.accent = 0xFF9FB3C8; t.cardAlpha = 9; t.radius = 10; t.clockFont = 1; t.clockSize = 62;
                t.layout = LAYOUT_SPLIT; t.notifStyle = NOTIF_COMPACT;
                break;
            case "Gold":
                t.bgType = BG_SOLID; t.bg1 = 0xFF0B0B0C; t.bg2 = 0xFF0B0B0C;
                t.text = 0xFFF5E6C4; t.accent = 0xFFD4AF37; t.card = 0xFFD4AF37; t.cardAlpha = 10; t.radius = 8;
                t.clockFont = 4; t.clockStyle = CLOCK_ANALOG; t.clockSize = 64; t.clockAccent = true;
                break;
            case "Cocoon":
                t.bg1 = 0xFF1B1530; t.bg2 = 0xFF3B2A63; t.bgAngle = 1; t.bgAnim = ANIM_FLOW;
                t.accent = 0xFFFFC94D; t.card = 0xFFFFFFFF; t.cardAlpha = 12; t.radius = 22;
                t.clockFont = FONT_NUNITO; t.textFont = FONT_NUNITO; t.clockSize = 78; t.notifStyle = NOTIF_CARDS;
                break;
            case "Deep Sea":
                t.bg1 = 0xFF000814; t.bg2 = 0xFF003566; t.bgAngle = 0; t.bgAnim = ANIM_PARTICLES;
                t.accent = 0xFF4CC9F0; t.cardAlpha = 12; t.clockFont = 0; t.clockSize = 72; t.layout = LAYOUT_CENTERED;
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
        p.message = message; p.showMessage = showMessage;
        p.mediaProgress = mediaProgress; p.nowPlaying = nowPlaying;
        p.shortcuts = new ArrayList<>(shortcuts);
        p.chargingInfo = chargingInfo; p.keepAwakeCharging = keepAwakeCharging;
        p.unlockAnim = unlockAnim; p.haptics = haptics;
        p.showCalendar = showCalendar; p.showWeather = showWeather; p.showBatteryDetails = showBatteryDetails;
        p.weatherPlace = weatherPlace; p.weatherLat = weatherLat; p.weatherLon = weatherLon; p.fahrenheit = fahrenheit;
        p.autoNight = autoNight; p.nightPreset = nightPreset; p.nightFrom = nightFrom; p.nightTo = nightTo;
        return p;
    }

    /** The theme to actually draw right now (switches to the night preset during night hours). */
    Theme effective() {
        if (!autoNight) return this;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean night = nightFrom <= nightTo ? (h >= nightFrom && h < nightTo) : (h >= nightFrom || h < nightTo);
        if (!night) return this;
        Theme n = withPreset(nightPreset);
        n.textFont = textFont; n.textScale = textScale; n.maxNotifs = maxNotifs;
        return n;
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
             .put("preset", preset)
             .put("textFont", textFont).put("textScale", textScale).put("bgAnim", bgAnim)
             .put("message", message).put("showMessage", showMessage)
             .put("mediaTint", mediaTint).put("mediaProgress", mediaProgress).put("nowPlaying", nowPlaying)
             .put("chargingInfo", chargingInfo).put("keepAwakeCharging", keepAwakeCharging)
             .put("unlockAnim", unlockAnim).put("haptics", haptics)
             .put("showCalendar", showCalendar).put("showWeather", showWeather).put("showBatteryDetails", showBatteryDetails)
             .put("weatherPlace", weatherPlace).put("weatherLat", weatherLat).put("weatherLon", weatherLon)
             .put("fahrenheit", fahrenheit)
             .put("autoNight", autoNight).put("nightPreset", nightPreset).put("nightFrom", nightFrom).put("nightTo", nightTo);
            JSONArray sc = new JSONArray();
            for (String s : shortcuts) sc.put(s);
            o.put("shortcuts", sc);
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
        t.textFont = o.optInt("textFont", t.textFont);
        t.textScale = o.optInt("textScale", t.textScale);
        t.bgAnim = o.optInt("bgAnim", t.bgAnim);
        t.message = o.optString("message", t.message);
        t.showMessage = o.optBoolean("showMessage", t.showMessage);
        t.mediaTint = o.optBoolean("mediaTint", t.mediaTint);
        t.mediaProgress = o.optBoolean("mediaProgress", t.mediaProgress);
        t.nowPlaying = o.optInt("nowPlaying", t.nowPlaying);
        t.chargingInfo = o.optBoolean("chargingInfo", t.chargingInfo);
        t.keepAwakeCharging = o.optBoolean("keepAwakeCharging", t.keepAwakeCharging);
        t.unlockAnim = o.optInt("unlockAnim", t.unlockAnim);
        t.haptics = o.optBoolean("haptics", t.haptics);
        t.showCalendar = o.optBoolean("showCalendar", t.showCalendar);
        t.showWeather = o.optBoolean("showWeather", t.showWeather);
        t.showBatteryDetails = o.optBoolean("showBatteryDetails", t.showBatteryDetails);
        t.weatherPlace = o.optString("weatherPlace", t.weatherPlace);
        t.weatherLat = o.optDouble("weatherLat", t.weatherLat);
        t.weatherLon = o.optDouble("weatherLon", t.weatherLon);
        t.fahrenheit = o.optBoolean("fahrenheit", t.fahrenheit);
        t.autoNight = o.optBoolean("autoNight", t.autoNight);
        t.nightPreset = o.optString("nightPreset", t.nightPreset);
        t.nightFrom = o.optInt("nightFrom", t.nightFrom);
        t.nightTo = o.optInt("nightTo", t.nightTo);
        JSONArray sc = o.optJSONArray("shortcuts");
        if (sc != null) for (int i = 0; i < sc.length() && i < 4; i++) t.shortcuts.add(sc.optString(i));
        JSONArray b = o.optJSONArray("blocked");
        if (b != null) for (int i = 0; i < b.length(); i++) t.blocked.add(b.optString(i));
        return t;
    }

    // ------------------------------------------------------------------ my themes / share codes

    static JSONObject savedThemes(Context c) {
        try {
            return new JSONObject(c.getSharedPreferences("rotatelock", Context.MODE_PRIVATE).getString("saved_themes", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static void storeSavedThemes(Context c, JSONObject all) {
        c.getSharedPreferences("rotatelock", Context.MODE_PRIVATE).edit().putString("saved_themes", all.toString()).apply();
    }

    /** Look-only JSON (no hidden apps, shortcuts, places) for sharing with other people. */
    String shareCode() {
        try {
            JSONObject o = toJson();
            o.remove("blocked"); o.remove("shortcuts"); o.remove("weatherPlace");
            o.remove("weatherLat"); o.remove("weatherLon"); o.remove("message");
            byte[] raw = o.toString().getBytes("UTF-8");
            java.util.zip.Deflater d = new java.util.zip.Deflater(9);
            d.setInput(raw);
            d.finish();
            byte[] buf = new byte[raw.length + 64];
            int n = d.deflate(buf);
            d.end();
            return "RL1:" + android.util.Base64.encodeToString(java.util.Arrays.copyOf(buf, n),
                    android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
        } catch (Exception e) {
            return "";
        }
    }

    /** Applies a share code's look onto this theme. Returns null if the code isn't valid. */
    Theme fromShareCode(String code) {
        try {
            code = code.trim();
            if (!code.startsWith("RL1:")) return null;
            byte[] z = android.util.Base64.decode(code.substring(4), android.util.Base64.URL_SAFE);
            java.util.zip.Inflater inf = new java.util.zip.Inflater();
            inf.setInput(z);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
                out.write(buf, 0, n);
            }
            inf.end();
            JSONObject o = new JSONObject(out.toString("UTF-8"));
            Theme look = fromJson(o);
            look.blocked = new HashSet<>(blocked);
            look.shortcuts = new ArrayList<>(shortcuts);
            look.weatherPlace = weatherPlace; look.weatherLat = weatherLat; look.weatherLon = weatherLon;
            look.message = message;
            if (look.bgType == BG_IMAGE) look.bgType = BG_GRADIENT; // their image isn't on this device
            if (look.clockStyle == CLOCK_IMAGE) look.clockStyle = CLOCK_ANALOG;
            return look;
        } catch (Exception e) {
            return null;
        }
    }

    static File clockImage(Context c, String part) { return new File(c.getFilesDir(), "clock_" + part + ".png"); }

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
