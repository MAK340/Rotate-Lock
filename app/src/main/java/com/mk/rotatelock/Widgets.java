package com.mk.rotatelock;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.BatteryManager;
import android.provider.CalendarContract;
import android.text.format.DateFormat;
import android.text.format.DateUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** Small info lines for the lock screen: next calendar event, weather, battery details. */
final class Widgets {
    private Widgets() {}

    // ---------------------------------------------------------------- calendar

    static boolean hasCalendarPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    /** "Dentist · 3:00 PM" for the next event in the coming 24 hours, or null. */
    static String nextEvent(Context c) {
        if (!hasCalendarPermission(c)) return null;
        long now = System.currentTimeMillis();
        Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(b, now - DateUtils.HOUR_IN_MILLIS);
        ContentUris.appendId(b, now + DateUtils.DAY_IN_MILLIS);
        String[] proj = {CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY};
        try (Cursor cur = c.getContentResolver().query(b.build(), proj, null, null,
                CalendarContract.Instances.BEGIN + " ASC")) {
            if (cur == null) return null;
            String allDay = null;
            while (cur.moveToNext()) {
                String title = cur.getString(0);
                long begin = cur.getLong(1), end = cur.getLong(2);
                boolean isAllDay = cur.getInt(3) != 0;
                if (title == null || title.isEmpty()) title = "Event";
                if (isAllDay) {
                    if (allDay == null) allDay = title + " · today";
                    continue;
                }
                if (end < now) continue;
                String when = begin <= now ? "now" : DateFormat.getTimeFormat(c).format(begin);
                if (!DateUtils.isToday(begin) && begin > now) when = "tomorrow " + when;
                return title + " · " + when;
            }
            return allDay;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- weather (Open-Meteo, no key needed)

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("rotatelock", Context.MODE_PRIVATE);
    }

    /** Cached weather line, e.g. "☀ 41°F Madison", or null. */
    static String cachedWeather(Context c) {
        return sp(c).getString("weather_line", null);
    }

    static boolean weatherStale(Context c) {
        return System.currentTimeMillis() - sp(c).getLong("weather_time", 0) > 30 * 60_000L;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(6000);
        con.setReadTimeout(6000);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            return sb.toString();
        } finally {
            con.disconnect();
        }
    }

    /** Looks up a place name. Returns {lat, lon, "Name, Country"} or null. Call off the main thread. */
    static Object[] geocode(String place) {
        try {
            String json = get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&format=json&name="
                    + URLEncoder.encode(place.trim(), "UTF-8"));
            JSONArray res = new JSONObject(json).optJSONArray("results");
            if (res == null || res.length() == 0) return null;
            JSONObject r = res.getJSONObject(0);
            String name = r.optString("name", place);
            String region = r.optString("admin1", r.optString("country", ""));
            return new Object[]{r.getDouble("latitude"), r.getDouble("longitude"),
                    region.isEmpty() ? name : name + ", " + region};
        } catch (Exception e) {
            return null;
        }
    }

    /** Fetches current weather and caches the line. Call off the main thread. */
    static String refreshWeather(Context c, Theme t) {
        if (t.weatherPlace.isEmpty()) return null;
        try {
            String url = "https://api.open-meteo.com/v1/forecast?latitude=" + t.weatherLat + "&longitude=" + t.weatherLon
                    + "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto"
                    + (t.fahrenheit ? "&temperature_unit=fahrenheit" : "");
            JSONObject o = new JSONObject(get(url));
            JSONObject cur = o.getJSONObject("current");
            int temp = (int) Math.round(cur.getDouble("temperature_2m"));
            int code = cur.optInt("weather_code", 0);
            boolean day = cur.optInt("is_day", 1) == 1;
            String hiLo = "";
            JSONObject daily = o.optJSONObject("daily");
            if (daily != null) {
                JSONArray hi = daily.optJSONArray("temperature_2m_max"), lo = daily.optJSONArray("temperature_2m_min");
                if (hi != null && lo != null && hi.length() > 0)
                    hiLo = "  H " + Math.round(hi.getDouble(0)) + "° L " + Math.round(lo.getDouble(0)) + "°";
            }
            String city = t.weatherPlace.contains(",") ? t.weatherPlace.substring(0, t.weatherPlace.indexOf(',')) : t.weatherPlace;
            String line = icon(code, day) + " " + temp + "°" + (t.fahrenheit ? "F" : "C") + " " + describe(code)
                    + hiLo + "  ·  " + city;
            sp(c).edit().putString("weather_line", line).putLong("weather_time", System.currentTimeMillis()).apply();
            return line;
        } catch (Exception e) {
            return null;
        }
    }

    static void clearWeather(Context c) {
        sp(c).edit().remove("weather_line").remove("weather_time").apply();
    }

    private static String icon(int code, boolean day) {
        if (code == 0) return day ? "☀️" : "🌙";
        if (code <= 2) return day ? "⛅" : "☁️";
        if (code == 3) return "☁️";
        if (code == 45 || code == 48) return "🌫️";
        if (code >= 51 && code <= 67) return "🌧️";
        if (code >= 71 && code <= 77) return "❄️";
        if (code >= 80 && code <= 82) return "🌦️";
        if (code >= 85 && code <= 86) return "🌨️";
        if (code >= 95) return "⛈️";
        return "🌡️";
    }

    private static String describe(int code) {
        if (code == 0) return "Clear";
        if (code <= 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 57) return "Drizzle";
        if (code >= 61 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 85 && code <= 86) return "Snow showers";
        if (code >= 95) return "Thunderstorm";
        return "";
    }

    // ---------------------------------------------------------------- battery

    static boolean charging(Intent i) {
        if (i == null) return false;
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        return plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
    }

    static int level(Intent i) {
        if (i == null) return -1;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return level < 0 || scale <= 0 ? -1 : level * 100 / scale;
    }

    /** "31.5°C · Good · 4.12 V" */
    static String batteryDetails(Intent i, boolean fahrenheit) {
        if (i == null) return null;
        float c = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        String temp = fahrenheit ? Math.round(c * 9 / 5 + 32) + "°F" : String.format("%.1f°C", c);
        int h = i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0);
        String health = h == BatteryManager.BATTERY_HEALTH_GOOD ? "Good"
                : h == BatteryManager.BATTERY_HEALTH_OVERHEAT ? "Hot"
                : h == BatteryManager.BATTERY_HEALTH_COLD ? "Cold"
                : h == BatteryManager.BATTERY_HEALTH_DEAD ? "Worn" : "OK";
        float v = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000f;
        return "Battery " + temp + " · " + health + (v > 0 ? String.format(" · %.2f V", v) : "");
    }

    /** "Full in 1 h 5 min", or null when unknown. */
    static String timeToFull(Context c) {
        try {
            BatteryManager bm = c.getSystemService(BatteryManager.class);
            long ms = bm.computeChargeTimeRemaining();
            if (ms <= 0) return null;
            long min = Math.max(1, ms / 60_000);
            return "Full in " + (min >= 60 ? (min / 60) + " h " + (min % 60) + " min" : min + " min");
        } catch (Throwable e) {
            return null;
        }
    }
}
