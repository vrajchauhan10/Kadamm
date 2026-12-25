package com.stride.run;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Developer check, reachable only from adb (the receiver needs android.permission.DUMP): draws every wrap style in
 * light and dark for one period into the app's cache, so designs can be reviewed without opening the app on screen.
 * adb shell am broadcast -n com.stride.run/.WrapPreview --es period 2026-11
 */
public class WrapPreview extends BroadcastReceiver {
    /** Developer check: times the data work behind Home, History and Profile (no screen needed). */
    private static void perf(Context c) {
        String[] names = {"sessions", "allDayTotals", "todayTotal", "phoneOn x20", "hoursOn x7", "badges", "records", "coverage", "vitals", "minuteDays", "wrapOf", "floors x7", "streaks", "forecast", "coachToday", "trainerBuild", "trainerCoachToday", "insightsCoach"};
        org.json.JSONArray h = DaySteps.sessions(c);
        double[] dist = DaySteps.distanceToday(c); double[] fl = Pro.floors(c, h, DaySteps.todayKey());
        android.util.Log.d("KadammPerf", "check distance " + dist[0] + " km estimated=" + dist[1] + " floors " + fl[0] + " source " + fl[1] + " kcal " + DaySteps.activeKcalToday(c));
        for (int round = 0; round < 2; round++) for (int k = 0; k < names.length; k++) {
            long t0 = System.nanoTime();
            try { switch (k) {
                case 0: DaySteps.sessions(c); break; case 1: DaySteps.allDayTotals(c); break; case 2: DaySteps.todayTotal(c); break;
                case 3: for (int j = 0; j < 20; j++) DaySteps.phoneOn(c, DaySteps.todayKey()); break;
                case 4: for (int j = 0; j < 7; j++) DaySteps.hoursOn(c, DaySteps.todayKey()); break;
                case 5: Progress.badges(c, h, DaySteps.allDayTotals(c), 10000); break; case 6: Insights.records(h, DaySteps.allDayTotals(c)); break;
                case 7: Insights.coverage(h); break; case 8: Vitals.all(c); break; case 9: DaySteps.minuteDays(c); break;
                case 10: Wrap.of(c, DaySteps.todayKey().substring(0, 7)); break;
                case 11: for (int j = 0; j < 7; j++) Pro.floors(c, h, DaySteps.todayKey()); break; case 12: DaySteps.streaks(DaySteps.allDayTotals(c), 10000); break;
                case 13: Trends.forecast(c, 10000); break; case 14: Coach.today(c); break; case 15: Trainer.build(c, h); break;
                case 16: TrainerCoach.today(c, h); break; case 17: break;
            } } catch (Exception e) { android.util.Log.w("KadammPerf", names[k] + " failed", e); }
            android.util.Log.d("KadammPerf", "round " + round + " " + names[k] + " " + (System.nanoTime() - t0) / 1000000 + " ms");
        }
    }
    /**
     * Only in the separate "Kadamm TEST" app (tests/stress.sh), as it removes sessions: changes one, deletes three, backs
     * everything up, empties the history like a new phone, restores, and compares every session with what it was.
     */
    private static void store(Context c) throws Exception {
        java.util.Map<Long, Integer> was = new java.util.HashMap<>(); org.json.JSONArray a = Sessions.all(c); long t = System.nanoTime();
        org.json.JSONObject one = a.optJSONObject(a.length() / 2); one.put("name", "Renamed \"\u0938\u0948\u0930\" / \\ test"); Sessions.save(one); say("save one", t);
        t = System.nanoTime(); Snapshot.deleteSessions(c, new java.util.HashSet<>(java.util.Arrays.asList(a.optJSONObject(5).optLong("id"), a.optJSONObject(6).optLong("id"), a.optJSONObject(40).optLong("id")))); say("delete three", t);
        a = Sessions.all(c); for (int k = 0; k < a.length(); k++) was.put(a.optJSONObject(k).optLong("id"), a.optJSONObject(k).toString().hashCode());
        java.io.File f = new java.io.File(c.getExternalFilesDir(null), "backup.json.gz"); t = System.nanoTime();
        try (java.io.OutputStream o = new java.util.zip.GZIPOutputStream(new java.io.FileOutputStream(f))) { Snapshot.write(c, Snapshot.export(c), o); } say("backup of " + a.length() + ", " + f.length() / 1024 + " KB", t);
        java.util.Set<Long> gone = new java.util.HashSet<>(was.keySet()); int keep = 0; for (java.util.Iterator<Long> it = gone.iterator(); it.hasNext() && keep++ < 100; ) { it.next(); it.remove(); }
        Sessions.change(java.util.Collections.emptyList(), gone); android.util.Log.d("KadammPerf", "store: emptied to " + Sessions.all(c).length()); t = System.nanoTime();
        org.json.JSONObject root; try (java.io.InputStream in = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(f))) { root = Snapshot.read(in, Snapshot.spool(c)); }
        Snapshot.Result r = Snapshot.merge(c, root); say("restore added " + r.sessions, t);
        a = Sessions.all(c); int same = 0; for (int k = 0; k < a.length(); k++) { Integer h = was.get(a.optJSONObject(k).optLong("id")); if (h != null && h == a.optJSONObject(k).toString().hashCode()) same++; }
        android.util.Log.d("KadammPerf", "store: DONE before " + was.size() + " after " + a.length() + " identical " + same);
    }
    private static void say(String what, long t0) { Runtime r = Runtime.getRuntime(); android.util.Log.d("KadammPerf", "store: " + what + " in " + (System.nanoTime() - t0) / 1000000 + " ms, heap " + (r.totalMemory() - r.freeMemory() >> 20) + " MB"); }
    @Override public void onReceive(Context c, Intent i) {
        if (i.getBooleanExtra("storeTest", false) && c.getPackageName().endsWith(".stress")) { PendingResult pr = goAsync(); new Thread(() -> { try { store(c.getApplicationContext()); } catch (Throwable e) { android.util.Log.e("KadammPerf", "store: FAILED", e); } finally { pr.finish(); } }).start(); return; }
        if (i.getBooleanExtra("perf", false)) { perf(c); return; }
        if (i.getBooleanExtra("alerts", false)) { for (HealthAlerts.Alert a : HealthAlerts.current(c)) android.util.Log.d("KadammPerf", "alert " + a.key + ": " + a.title); android.util.Log.d("KadammPerf", "alerts checked"); return; }
        if (i.getBooleanExtra("weather", false)) { Weather.fill(c); return; }
        if (i.getBooleanExtra("cancelTest", false)) { android.app.NotificationManager nm = c.getSystemService(android.app.NotificationManager.class); if (nm != null) nm.cancel(7800); return; }
        if (i.getBooleanExtra("crashTest", false)) { new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> { throw new IllegalStateException("Kadamm crash test (adb)"); }); return; }
        if (i.getBooleanExtra("syncedTest", false)) { try { org.json.JSONArray a = DaySteps.sessions(c); org.json.JSONObject s = new org.json.JSONObject(a.optJSONObject(a.length() - 1).toString()); s.put("noPhone", true); s.put("source", "Samsung Health"); Reminders.postSynced(c, s, 0); } catch (Exception ignored) {} return; }
        // The live card's swipe-away signal, as Android sends it (the service isn't exported, so adb can't send it itself).
        if (i.getBooleanExtra("cardSwiped", false)) { c.startService(new Intent(c, RecorderService.class).setAction(RecorderService.ACTION_NOTIFICATION_HIDDEN)); return; }
        if (i.getStringExtra("watchDays") != null) { DaySteps.saveWatchDays(c, i.getStringExtra("watchDays")); return; }
        String period = i.getStringExtra("period"); if (period == null) return;
        PendingResult r = goAsync();
        new Thread(() -> {
            try {
                VehicleSteps.importLedger(c); Fonts.load(c); Wrap.Data d = Wrap.of(c, period); java.io.File dir = new java.io.File(c.getCacheDir(), "wrap-preview"); dir.mkdirs();
                // --ez looks true: every app style too (Deep Ocean, Abyss, Tide), then the chosen one is put back.
                boolean looks = i.getBooleanExtra("looks", false); com.stride.run.glass.Look.load(c); int was = com.stride.run.glass.Look.INSTANCE.getStyle().ordinal();
                int lookCount = looks ? com.stride.run.glass.Style.getEntries().size() : 1;
                for (int lk = 0; lk < lookCount; lk++) { if (looks) com.stride.run.glass.Look.set(c, lk); String tag = looks ? "-" + com.stride.run.glass.Look.INSTANCE.getStyle().name() : "";
                for (int s = 0; s < Wrap.STYLES.length; s++) for (int k = 0; k < 2; k++) {
                    android.graphics.Bitmap b = Wrap.render(c, d, s, k == 1);
                    try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(dir, period + tag + "-" + s + (k == 1 ? "-dark" : "-light") + ".png"))) { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
                    b.recycle();
                } }
                if (looks) com.stride.run.glass.Look.set(c, was);
            } catch (Exception ex) { android.util.Log.w("KadammWrap", "preview failed", ex); } finally { r.finish(); }
        }).start();
    }
}
