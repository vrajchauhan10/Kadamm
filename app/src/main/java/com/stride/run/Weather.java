package com.stride.run;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The weather at a session's time and place: temperature, feels-like, humidity, wind and the sky, saved with the
 * session as "weather". From Open-Meteo (free, no account), asked with the session's location rounded to about 1 km
 * and its date, nothing else. Recorded hour by hour from weather stations and models: the hour the session was
 * in the middle of is used. Sessions without a location (indoor, no GPS) use the phone's last known one; with no
 * location at all they get no weather. Filled in the background after a session is saved, and for the last year.
 */
final class Weather {
    private Weather() {}
    private static final Object LOCK = new Object();
    private static volatile boolean running;

    /** Fills weather for sessions that don't have it yet, newest first, a few per run, off the main thread. */
    static void fill(Context context) {
        Context c = context.getApplicationContext(); if (running) return; running = true;
        new Thread(() -> {
            try {
                Thread.sleep(3000);   // let a session that was just finished be saved first
                if (c.getSharedPreferences("stride_state", Context.MODE_PRIVATE).getBoolean("active", false)) return;
                JSONArray all = DaySteps.sessions(c); long cut = System.currentTimeMillis() - 365L * 86400000L; int done = 0;
                for (int i = all.length() - 1; i >= 0 && done < 12; i--) {
                    JSONObject o = all.optJSONObject(i); if (o == null || o.has("weather") || o.optInt("weatherTries") >= 3) continue;
                    long start = o.optLong("startTimeMs", o.optLong("id")), end = o.optLong("endTimeMs", start + o.optLong("durationMs"));
                    if (start < cut || end > System.currentTimeMillis()) continue;
                    double[] at = where(c, o); JSONObject w = at == null ? null : fetch(at[0], at[1], (start + end) / 2);
                    synchronized (LOCK) {
                        JSONObject fresh = null; JSONArray now = DaySteps.sessions(c);
                        for (int k = 0; k < now.length(); k++) { JSONObject x = now.optJSONObject(k); if (x != null && x.optLong("id") == o.optLong("id")) { fresh = new JSONObject(x.toString()); break; } }
                        if (fresh == null) continue;
                        if (w != null) fresh.put("weather", w); else if (at == null) fresh.put("weatherTries", 3); else fresh.put("weatherTries", fresh.optInt("weatherTries") + 1);
                        MainActivity.saveSession(c.getSharedPreferences("kadamm_history", Context.MODE_PRIVATE), fresh);
                    }
                    done++;
                }
            } catch (Exception ignored) {
            } finally { running = false; }
        }, "KadammWeather").start();
    }

    /** The session's first route point, else the phone's last known location; rounded to about 1 km. */
    private static double[] where(Context c, JSONObject o) {
        try { JSONArray r = new JSONArray(o.optString("route", "[]"));
            for (int i = 0; i < r.length(); i++) { JSONObject p = r.optJSONObject(i); if (p != null && p.has("lat") && p.has("lon")) return round(p.optDouble("lat"), p.optDouble("lon")); } } catch (Exception ignored) {}
        SharedPreferences s = c.getSharedPreferences("stride_state", Context.MODE_PRIVATE);
        float la = s.getFloat("latitude", 0), lo = s.getFloat("longitude", 0); if (la == 0 && lo == 0) return null; return round(la, lo);
    }
    private static double[] round(double la, double lo) { return new double[]{Math.round(la * 100) / 100.0, Math.round(lo * 100) / 100.0}; }

    /** The hour around {@code at} at a place: {t, feel, rh, wind, code}; null when it can't be had. */
    static JSONObject fetch(double lat, double lon, long at) {
        String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(at));
        boolean recent = System.currentTimeMillis() - at < 60L * 86400000L;
        String base = recent ? "https://api.open-meteo.com/v1/forecast" : "https://archive-api.open-meteo.com/v1/archive";
        String q = base + "?latitude=" + lat + "&longitude=" + lon + "&start_date=" + day + "&end_date=" + day
            + "&hourly=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code&timeformat=unixtime&timezone=auto";
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(q).openConnection(); h.setConnectTimeout(8000); h.setReadTimeout(8000); h.setRequestProperty("User-Agent", "Kadamm");
            if (h.getResponseCode() != 200) return null;
            StringBuilder b = new StringBuilder(); try (BufferedReader in = new BufferedReader(new InputStreamReader(h.getInputStream()))) { String line; while ((line = in.readLine()) != null) b.append(line); }
            JSONObject hr = new JSONObject(b.toString()).optJSONObject("hourly"); if (hr == null) return null;
            JSONArray time = hr.optJSONArray("time"); if (time == null || time.length() == 0) return null;
            int best = -1; long gap = Long.MAX_VALUE;
            for (int i = 0; i < time.length(); i++) { long g = Math.abs(time.optLong(i) * 1000L - at); if (g < gap) { gap = g; best = i; } }
            if (best < 0 || gap > 90 * 60000L) return null;
            double t = hr.optJSONArray("temperature_2m").optDouble(best, Double.NaN); if (Double.isNaN(t)) return null;
            JSONObject w = new JSONObject().put("t", Math.round(t * 10) / 10.0);
            double f = hr.optJSONArray("apparent_temperature").optDouble(best, Double.NaN); if (!Double.isNaN(f)) w.put("feel", Math.round(f * 10) / 10.0);
            double rh = hr.optJSONArray("relative_humidity_2m").optDouble(best, Double.NaN); if (!Double.isNaN(rh)) w.put("rh", Math.round(rh));
            double ws = hr.optJSONArray("wind_speed_10m").optDouble(best, Double.NaN); if (!Double.isNaN(ws)) w.put("wind", Math.round(ws));
            int code = hr.optJSONArray("weather_code").optInt(best, -1); if (code >= 0) w.put("code", code);
            return w;
        } catch (Exception e) { return null; } finally { if (h != null) h.disconnect(); }
    }

    /** "Clear", "Light rain", … for a WMO weather code. */
    static String sky(int code) {
        if (code == 0) return "Clear"; if (code <= 2) return "Partly cloudy"; if (code == 3) return "Cloudy"; if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 57) return "Drizzle"; if (code >= 61 && code <= 65 || code >= 80 && code <= 82) return code == 61 || code == 80 ? "Light rain" : "Rain";
        if (code >= 66 && code <= 67) return "Freezing rain"; if (code >= 71 && code <= 77 || code == 85 || code == 86) return "Snow"; if (code >= 95) return "Thunderstorm"; return "";
    }
    static String icon(int code) { return code == 0 ? "☀" : code <= 2 ? "⛅" : code == 3 ? "☁" : code == 45 || code == 48 ? "🌫" : code >= 95 ? "⛈" : code >= 71 && code <= 86 && !(code >= 80 && code <= 82) ? "❄" : code >= 51 ? "🌧" : "☁"; }
    /** One line for a session, e.g. "☀ 31°C, feels 34° · Clear · humidity 62% · wind 9 km/h"; null without weather. */
    static String line(JSONObject o) {
        JSONObject w = o.optJSONObject("weather"); if (w == null) return null; int code = w.optInt("code", -1);
        StringBuilder b = new StringBuilder(); if (code >= 0) b.append(icon(code)).append(' ');
        b.append(Math.round(w.optDouble("t"))).append("°C"); if (w.has("feel") && Math.abs(w.optDouble("feel") - w.optDouble("t")) >= 2) b.append(", feels ").append(Math.round(w.optDouble("feel"))).append('°');
        if (code >= 0 && !sky(code).isEmpty()) b.append(" · ").append(sky(code)); if (w.has("rh")) b.append(" · humidity ").append(w.optInt("rh")).append('%'); if (w.has("wind")) b.append(" · wind ").append(w.optInt("wind")).append(" km/h");
        return b.toString();
    }
    /** A short note when the weather likely made the session harder; null otherwise. */
    static String note(JSONObject o) {
        JSONObject w = o.optJSONObject("weather"); if (w == null) return null; double feel = w.optDouble("feel", w.optDouble("t"));
        if (feel >= 32) return "Hot: in heat like this a slower pace and a higher heart rate are normal.";
        if (feel <= 5) return "Cold: muscles take longer to warm up, so the first kilometre is often slower.";
        if (w.optInt("wind") >= 25) return "Windy: a headwind costs pace, so splits may vary.";
        int code = w.optInt("code", -1); if (code >= 61 && code <= 82) return "Rain: slippery ground often means shorter strides and a slower pace.";
        return null;
    }
}
