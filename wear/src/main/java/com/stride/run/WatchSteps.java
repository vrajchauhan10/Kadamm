package com.stride.run;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.google.android.gms.wearable.Node;
import com.google.android.gms.wearable.Wearable;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The watch's own steps, from its hardware step counter, sent to the phone as day totals ("/kadamm/days"), so a watch
 * worn while the phone stays behind still counts. The counter only ever grows (and restarts at 0 after a reboot), so
 * each reading adds what changed since the last one to the day it was read on. Sent with every 15-minute job.
 */
final class WatchSteps {
    private WatchSteps() {}
    static boolean allowed(Context c) { return android.os.Build.VERSION.SDK_INT < 29 || c.checkSelfPermission("android.permission.ACTIVITY_RECOGNITION") == PackageManager.PERMISSION_GRANTED; }
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("kadamm_watch", Context.MODE_PRIVATE); }
    static String day(long t) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(t)); }

    /** Takes one step-counter reading, adds it to today, then sends the last 3 days. done runs either way. */
    static void sample(Context c, Runnable done) {
        SensorManager sm = c.getSystemService(SensorManager.class); Sensor s = sm == null || !allowed(c) ? null : sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        if (s == null) { send(c); if (done != null) done.run(); return; }
        Handler h = new Handler(Looper.getMainLooper()); boolean[] over = {false}; float[] hpa = {Float.NaN};
        Sensor ps = sm.getDefaultSensor(Sensor.TYPE_PRESSURE);
        SensorEventListener pl = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) { if (Float.isNaN(hpa[0])) hpa[0] = e.values[0]; sm.unregisterListener(this); }
            @Override public void onAccuracyChanged(Sensor x, int a) {}
        };
        if (ps != null) sm.registerListener(pl, ps, SensorManager.SENSOR_DELAY_NORMAL);
        SensorEventListener l = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) { if (over[0]) return; over[0] = true; sm.unregisterListener(this); long counter = (long) e.values[0];
                // Give the barometer up to a second to answer too.
                h.postDelayed(() -> { sm.unregisterListener(pl); h.removeCallbacksAndMessages(null); long d = add(c, counter); climb(c, hpa[0], d); send(c); if (done != null) done.run(); }, Float.isNaN(hpa[0]) && ps != null ? 1000 : 0); }
            @Override public void onAccuracyChanged(Sensor x, int a) {}
        };
        sm.registerListener(l, s, SensorManager.SENSOR_DELAY_NORMAL);
        h.postDelayed(() -> { if (over[0]) return; over[0] = true; sm.unregisterListener(l); sm.unregisterListener(pl); send(c); if (done != null) done.run(); }, 10000);
    }
    /** Steps added by this reading (0 when unknown). */
    private static synchronized long add(Context c, long counter) {
        SharedPreferences p = p(c); long last = p.getLong("lastCounter", -1), lastBoot = p.getLong("lastBoot", 0); long added = 0;
        long boot = System.currentTimeMillis() - SystemClock.elapsedRealtime();
        SharedPreferences.Editor e = p.edit().putLong("lastCounter", counter).putLong("lastBoot", boot).putLong("lastAt", System.currentTimeMillis());
        if (last >= 0) {
            boolean rebooted = counter < last || Math.abs(boot - lastBoot) > 60000;
            long delta = rebooted ? counter : counter - last;
            added = delta > 0 && delta < 60000 ? delta : 0;
            if (delta > 0 && delta < 60000) {
                try { JSONObject d = new JSONObject(p.getString("days", "{}")); String k = day(System.currentTimeMillis()); d.put(k, d.optLong(k) + delta);
                    JSONObject keep = new JSONObject(); String cut = day(System.currentTimeMillis() - 10L * 86400000L);
                    for (java.util.Iterator<String> it = d.keys(); it.hasNext(); ) { String x = it.next(); if (x.compareTo(cut) >= 0) keep.put(x, d.optLong(x)); }
                    e.putString("days", keep.toString()); } catch (Exception ignored) {}
            }
        } else e.putString("since", day(System.currentTimeMillis())).putLong("sinceAt", System.currentTimeMillis());
        e.apply(); return added;
    }
    /**
     * Floors from the watch's barometer, between two readings about 15 minutes apart. Only a clear climb on foot
     * counts: a rise of 3 m or more (weather drifts about 1 m in that time), at least 16 steps for each 3 m, and no
     * more than 15 m (a bigger jump in 15 minutes is most likely a lift). Each 3 m is a floor.
     */
    private static synchronized void climb(Context c, float hpa, long steps) {
        if (Float.isNaN(hpa) || hpa < 300 || hpa > 1100) return;
        SharedPreferences p = p(c); float alt = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, hpa);
        float prev = p.getFloat("lastAlt", Float.NaN); long prevAt = p.getLong("lastAltAt", 0), now = System.currentTimeMillis();
        SharedPreferences.Editor e = p.edit().putFloat("lastAlt", alt).putLong("lastAltAt", now);
        if (!Float.isNaN(prev) && now - prevAt <= 20 * 60000L) {
            float rise = alt - prev; int floors = (int) Math.floor(rise / 3f);
            if (rise >= 3f && rise <= 15f && steps >= floors * 16L) {
                try { JSONObject f = new JSONObject(p.getString("floors", "{}")); String k = day(now); f.put(k, f.optInt(k) + floors);
                    JSONObject keep = new JSONObject(); String cut = day(now - 10L * 86400000L);
                    for (java.util.Iterator<String> it = f.keys(); it.hasNext(); ) { String x = it.next(); if (x.compareTo(cut) >= 0) keep.put(x, f.optInt(x)); }
                    e.putString("floors", keep.toString()); } catch (Exception ignored) {}
            }
        }
        e.apply();
    }
    /** Day totals to every connected phone: {"days":{day:steps},"at":ms,"since":ms}. */
    static void send(Context c) {
        try {
            JSONObject body = new JSONObject().put("days", new JSONObject(p(c).getString("days", "{}"))).put("floors", new JSONObject(p(c).getString("floors", "{}"))).put("baro", c.getSystemService(SensorManager.class) != null && c.getSystemService(SensorManager.class).getDefaultSensor(Sensor.TYPE_PRESSURE) != null).put("at", p(c).getLong("lastAt", 0)).put("since", p(c).getLong("sinceAt", 0));
            byte[] b = body.toString().getBytes(StandardCharsets.UTF_8);
            Wearable.getNodeClient(c).getConnectedNodes().addOnSuccessListener(nodes -> { for (Node n : nodes) Wearable.getMessageClient(c).sendMessage(n.getId(), "/kadamm/days", b); });
        } catch (Exception ignored) {}
    }
}
