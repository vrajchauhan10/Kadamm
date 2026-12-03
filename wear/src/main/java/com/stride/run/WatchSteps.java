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
        Handler h = new Handler(Looper.getMainLooper()); boolean[] over = {false};
        SensorEventListener l = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) { if (over[0]) return; over[0] = true; sm.unregisterListener(this); h.removeCallbacksAndMessages(null); add(c, (long) e.values[0]); send(c); if (done != null) done.run(); }
            @Override public void onAccuracyChanged(Sensor x, int a) {}
        };
        sm.registerListener(l, s, SensorManager.SENSOR_DELAY_NORMAL);
        h.postDelayed(() -> { if (over[0]) return; over[0] = true; sm.unregisterListener(l); send(c); if (done != null) done.run(); }, 10000);
    }
    private static synchronized void add(Context c, long counter) {
        SharedPreferences p = p(c); long last = p.getLong("lastCounter", -1), lastBoot = p.getLong("lastBoot", 0);
        long boot = System.currentTimeMillis() - SystemClock.elapsedRealtime();
        SharedPreferences.Editor e = p.edit().putLong("lastCounter", counter).putLong("lastBoot", boot).putLong("lastAt", System.currentTimeMillis());
        if (last >= 0) {
            boolean rebooted = counter < last || Math.abs(boot - lastBoot) > 60000;
            long delta = rebooted ? counter : counter - last;
            if (delta > 0 && delta < 60000) {
                try { JSONObject d = new JSONObject(p.getString("days", "{}")); String k = day(System.currentTimeMillis()); d.put(k, d.optLong(k) + delta);
                    JSONObject keep = new JSONObject(); String cut = day(System.currentTimeMillis() - 10L * 86400000L);
                    for (java.util.Iterator<String> it = d.keys(); it.hasNext(); ) { String x = it.next(); if (x.compareTo(cut) >= 0) keep.put(x, d.optLong(x)); }
                    e.putString("days", keep.toString()); } catch (Exception ignored) {}
            }
        } else e.putString("since", day(System.currentTimeMillis())).putLong("sinceAt", System.currentTimeMillis());
        e.apply();
    }
    /** Day totals to every connected phone: {"days":{day:steps},"at":ms,"since":ms}. */
    static void send(Context c) {
        try {
            JSONObject body = new JSONObject().put("days", new JSONObject(p(c).getString("days", "{}"))).put("at", p(c).getLong("lastAt", 0)).put("since", p(c).getLong("sinceAt", 0));
            byte[] b = body.toString().getBytes(StandardCharsets.UTF_8);
            Wearable.getNodeClient(c).getConnectedNodes().addOnSuccessListener(nodes -> { for (Node n : nodes) Wearable.getMessageClient(c).sendMessage(n.getId(), "/kadamm/days", b); });
        } catch (Exception ignored) {}
    }
}
