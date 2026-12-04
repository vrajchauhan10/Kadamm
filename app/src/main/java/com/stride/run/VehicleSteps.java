package com.stride.run;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/**
 * Leaves out phone steps counted while you were in a car, bus or train, or on a bike: road vibration makes the step
 * counter tick at a slow, steady rate (about 5–40 a minute) for the whole ride.
 *
 * Counting itself is unchanged (DaySteps keeps the raw total). This only works out what to take off it:
 *  - Trips come from Android's activity recognition (entered / left a vehicle or bicycle), starting 2 minutes before
 *    Android noticed, because it notices late.
 *  - Only steps inside a trip are taken off, and only from stretches slower than 60 a minute. Anything faster is
 *    walking, and walking also ends the trip there, so a trip Android never closes can't swallow a walk.
 *  - A trip with no end closes by itself after 3 hours. You can mark any trip "I was walking" to count it again.
 *
 * Readings are kept 3 days; what each day lost is saved, so older days keep their corrected totals.
 */
final class VehicleSteps {
    private VehicleSteps() {}
    static final long LEAD_MS = 2 * 60000L, MAX_TRIP_MS = 3 * 3600000L, KEEP_MS = 3 * 86400000L;
    static final double WALK_RATE = 60;   // steps a minute: at or above this, it's walking
    private static final Object LOCK = new Object();
    private static SharedPreferences p(Context c) { return c.getSharedPreferences(DaySteps.PREFS, Context.MODE_PRIVATE); }
    static boolean enabled(Context c) { return c.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).getBoolean("skipVehicleSteps", true); }

    /** One sensor reading: delta steps somewhere in (from, to]. Short readings are joined into chunks of at least a minute. */
    static void reading(Context c, long from, long to, long delta) {
        if (delta <= 0 || to <= from) return;
        synchronized (LOCK) {
            SharedPreferences s = p(c);
            try {
                JSONArray r = new JSONArray(s.getString("vehReadings", "[]")); int n = r.length();
                JSONArray last = n > 0 ? r.optJSONArray(n - 1) : null;
                if (last != null && Math.abs(last.optLong(1) - from) < 5000 && last.optLong(1) - last.optLong(0) < 60000) { last.put(1, to); last.put(2, last.optLong(2) + delta); }
                else r.put(new JSONArray().put(from).put(to).put(delta));
                JSONArray keep = new JSONArray(); long cut = System.currentTimeMillis() - KEEP_MS;
                for (int i = 0; i < r.length(); i++) { JSONArray x = r.optJSONArray(i); if (x != null && x.optLong(1) > cut) keep.put(x); }
                s.edit().putString("vehReadings", keep.toString()).apply();
            } catch (Exception ignored) {}
        }
        recompute(c);
    }

    /** Android's activity recognition: entered or left a vehicle or bicycle, or started walking/running. */
    static void transition(Context c, boolean vehicle, boolean enter, long at) {
        synchronized (LOCK) {
            SharedPreferences s = p(c);
            try {
                JSONArray t = new JSONArray(s.getString("vehTrips", "[]")); JSONArray open = null;
                for (int i = 0; i < t.length(); i++) { JSONArray x = t.optJSONArray(i); if (x != null && x.optLong(1) == 0) open = x; }
                if (vehicle && enter) { if (open == null) t.put(new JSONArray().put(at - LEAD_MS).put(0L).put(0)); }
                else if (open != null) open.put(1, Math.max(open.optLong(0), at));
                JSONArray keep = new JSONArray(); long cut = System.currentTimeMillis() - KEEP_MS;
                for (int i = 0; i < t.length(); i++) { JSONArray x = t.optJSONArray(i); if (x != null && (x.optLong(1) == 0 || x.optLong(1) > cut)) keep.put(x); }
                s.edit().putString("vehTrips", keep.toString()).apply();
            } catch (Exception ignored) {}
        }
        recompute(c);
    }

    /** "I was walking": counts a trip's steps again. */
    static void ignoreTrip(Context c, long start) {
        synchronized (LOCK) {
            try { JSONArray t = new JSONArray(p(c).getString("vehTrips", "[]"));
                for (int i = 0; i < t.length(); i++) { JSONArray x = t.optJSONArray(i); if (x != null && x.optLong(0) == start) x.put(2, 1); }
                p(c).edit().putString("vehTrips", t.toString()).apply(); } catch (Exception ignored) {}
        }
        recompute(c);
    }

    /** A trip as shown: start, end (now if still open), steps left out, ignored by you. */
    static final class Trip { long start, end, removed; boolean ignored, open; }

    /** Works out each trip's end (walking or the 3-hour cap closes it) and the steps it leaves out, and saves per day and hour. */
    static java.util.List<Trip> recompute(Context c) {
        java.util.List<Trip> out = new java.util.ArrayList<>();
        synchronized (LOCK) {
            SharedPreferences s = p(c);
            try {
                JSONArray r = new JSONArray(s.getString("vehReadings", "[]")), t = new JSONArray(s.getString("vehTrips", "[]"));
                JSONObject days = new JSONObject(s.getString("vehRemoved", "{}")), hours = new JSONObject(s.getString("vehRemovedHours", "{}"));
                long now = System.currentTimeMillis(), covered = r.length() > 0 ? r.optJSONArray(0).optLong(0) : now;
                // Days the readings fully cover are worked out again from scratch; older days keep what they had.
                // The first day may be only partly covered (its early readings have aged out), so it keeps the larger of
                // what it had and what's worked out now.
                java.util.Set<String> fresh = new java.util.HashSet<>(); String partial = DaySteps.key(covered);
                for (long d = covered; d <= now + 86400000L; d += 86400000L) { String k = DaySteps.key(d); if (k.compareTo(DaySteps.todayKey()) <= 0) fresh.add(k); }
                fresh.add(DaySteps.todayKey());
                long oldPartial = days.optLong(partial); JSONArray oldPartialH = hours.optJSONArray(partial);
                for (String k : fresh) { days.remove(k); hours.remove(k); }
                boolean changed = false;
                for (int i = 0; i < t.length(); i++) {
                    JSONArray x = t.optJSONArray(i); if (x == null) continue;
                    Trip trip = new Trip(); trip.start = x.optLong(0); trip.ignored = x.optInt(2) == 1; trip.open = x.optLong(1) == 0;
                    long end = trip.open ? Math.min(now, trip.start + MAX_TRIP_MS) : x.optLong(1);
                    // Walking ends the trip: the first stretch at walking pace inside it.
                    for (int j = 0; j < r.length(); j++) {
                        JSONArray q = r.optJSONArray(j); if (q == null) continue; long f = q.optLong(0), to = q.optLong(1);
                        if (to <= trip.start + LEAD_MS || f >= end) continue;
                        if (walking(q)) { end = Math.max(trip.start, f); break; }
                    }
                    if (trip.open && (end < Math.min(now, trip.start + MAX_TRIP_MS) || now - trip.start >= MAX_TRIP_MS)) { x.put(1, end); trip.open = false; changed = true; }
                    trip.end = end;
                    for (int j = 0; j < r.length(); j++) {
                        JSONArray q = r.optJSONArray(j); if (q == null || walking(q)) continue;
                        long f = q.optLong(0), to = q.optLong(1), lo = Math.max(f, trip.start), hi = Math.min(to, end); if (hi <= lo) continue;
                        long gone = Math.round(q.optLong(2) * (hi - lo) / (double) (to - f)); if (gone <= 0) continue;
                        trip.removed += gone;
                        if (trip.ignored || !enabled(c)) continue;
                        long mid = (lo + hi) / 2; String k = DaySteps.key(mid); if (!fresh.contains(k)) continue;
                        days.put(k, days.optLong(k) + gone);
                        JSONArray h = hours.optJSONArray(k); if (h == null) { h = new JSONArray(); for (int z = 0; z < 24; z++) h.put(0); hours.put(k, h); }
                        Calendar cal = Calendar.getInstance(); cal.setTimeInMillis(mid); int hr = cal.get(Calendar.HOUR_OF_DAY); h.put(hr, h.optLong(hr) + gone);
                    }
                    out.add(trip);
                }
                if (oldPartial > days.optLong(partial)) { days.put(partial, oldPartial); if (oldPartialH != null) hours.put(partial, oldPartialH); }
                SharedPreferences.Editor e = s.edit().putString("vehRemoved", days.toString()).putString("vehRemovedHours", hours.toString());
                if (changed) e.putString("vehTrips", t.toString());
                e.apply();
            } catch (Exception ignored) {}
        }
        return out;
    }
    private static boolean walking(JSONArray q) {
        long f = q.optLong(0), to = q.optLong(1), d = q.optLong(2); double min = Math.max(1, to - f) / 60000.0;
        return d >= 30 && d / Math.max(min, 0.5) >= WALK_RATE;
    }

    /**
     * Steps this phone's own step counter took between two times (last 3 days only), sharing each reading's steps by
     * how much of it falls inside; -1 when the readings don't reach back that far, so nothing can be said.
     */
    static long phoneStepsBetween(Context c, long from, long to) {
        try { JSONArray r = new JSONArray(p(c).getString("vehReadings", "[]")); if (r.length() == 0 || r.optJSONArray(0).optLong(0) > from) return -1;
            double n = 0; for (int i = 0; i < r.length(); i++) { JSONArray q = r.optJSONArray(i); if (q == null) continue; long f = q.optLong(0), t = q.optLong(1); long lo = Math.max(f, from), hi = Math.min(t, to); if (hi > lo && t > f) n += q.optLong(2) * (hi - lo) / (double) (t - f); }
            return Math.round(n); } catch (Exception e) { return -1; }
    }
    /** Steps left out of a day (0 when the setting is off). */
    static long removed(Context c, String day) {
        if (!enabled(c)) return 0;
        return DaySteps.json(c, DaySteps.PREFS, "vehRemoved").optLong(day, 0);
    }
    static long removedHour(Context c, String day, int hour) {
        if (!enabled(c)) return 0;
        JSONArray h = DaySteps.json(c, DaySteps.PREFS, "vehRemovedHours").optJSONArray(day); return h == null ? 0 : h.optLong(hour);
    }
    /** Trips that touch a day, newest first. */
    static java.util.List<Trip> tripsOn(Context c, String day) {
        java.util.List<Trip> all = recompute(c), out = new java.util.ArrayList<>();
        for (Trip t : all) if (DaySteps.key(t.start).equals(day) || DaySteps.key(t.end).equals(day)) out.add(0, t);
        return out;
    }

    /**
     * One-time: the unreleased 10.5.1–10.5.4 builds saved minute steps and vehicle events. Turned into readings and
     * trips here, so the days they covered (30 Nov, 1 Dec) are corrected the same way.
     */
    static void importLedger(Context c) {
        SharedPreferences s = p(c); if (s.getBoolean("vehImported", false)) return;
        synchronized (LOCK) {
            try {
                JSONArray rows = new JSONArray(s.getString("ledger", "[]")), ev = new JSONArray(s.getString("ledgerEvents", "[]"));
                JSONArray r = new JSONArray(), t = new JSONArray();
                java.util.List<long[]> mins = new java.util.ArrayList<>();
                for (int i = 0; i < rows.length(); i++) { JSONObject x = rows.optJSONObject(i); if (x != null && x.optLong("r") > 0) mins.add(new long[]{x.optLong("m"), x.optLong("r")}); }
                mins.sort((a, b) -> Long.compare(a[0], b[0]));
                for (long[] m : mins) r.put(new JSONArray().put(m[0]).put(m[0] + 60000).put(m[1]));
                long open = 0;
                for (int i = 0; i < ev.length(); i++) {
                    JSONArray x = ev.optJSONArray(i); if (x == null) continue; long at = x.optLong(0); int st = x.optInt(1);
                    boolean veh = st == 3 || st == 4;
                    if (veh && open == 0) open = at - LEAD_MS;
                    else if (!veh && open != 0) { t.put(new JSONArray().put(open).put(at).put(0)); open = 0; }
                }
                if (open != 0) t.put(new JSONArray().put(open).put(0L).put(0));
                SharedPreferences.Editor e = s.edit().putBoolean("vehImported", true);
                if (r.length() > 0 && s.getString("vehReadings", "[]").equals("[]")) e.putString("vehReadings", r.toString());
                if (t.length() > 0 && s.getString("vehTrips", "[]").equals("[]")) e.putString("vehTrips", t.toString());
                e.apply();
            } catch (Exception e) { s.edit().putBoolean("vehImported", true).apply(); }
        }
        recompute(c);
    }
}
