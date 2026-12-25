package com.stride.run;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Month and year wraps: a story-sized picture (1080 × 1920) of a period's steps, distance, goal days and more,
 * in three styles (Night line, Editorial, Capsule), each in light and dark, in Kadamm's own colours.
 * Every figure comes from what Kadamm recorded; nothing is estimated except where a card says "about".
 */
final class Wrap {
    private Wrap() {}
    static final String[] STYLES = {"Night line", "Editorial", "Capsule", "Bento", "Receipt", "Poster", "Stats card", "Headline", "Route", "Bib"};

    /** One period's figures. */
    static final class Data {
        String label, shortLabel, prevName; boolean year;
        long steps, prevSteps, bestSteps; double km, prevKm, climb; long ms, prevMs;
        int prevGoalDays, prevActiveDays, prevSessions, runSessions; boolean inProgress;
        /** "vs November", or "vs 1–15 Nov" while the period is still going (the same days of the one before). */
        String vsLabel = "", prevPhrase = "";
        int days, goalDays, activeDays, streak, sessions, bestIndex = -1, goal;
        String bestText = "", personality = "", comparison = "", thought = "", strongestDay = "";
        double longestKm; List<String> highlights = new ArrayList<>(); String walkHours = "";
        final Map<String, String> lines = new java.util.LinkedHashMap<>();
        long[] series = new long[0]; String[] seriesLabels = new String[0];
        long[] groups = new long[0]; String[] groupLabels = new String[0]; int bestGroup = -1;
        /** Your name for the bib; null for a guest. */
        String name;
        /** The longest streak's first and last day ("yyyy-MM-dd"); null without one. */
        String streakFrom, streakTo;
        /** "14 Oct – 24 Dec", or one day. */
        String streakDates() { if (streakFrom == null) return ""; try { SimpleDateFormat f = new SimpleDateFormat("d MMM", Locale.getDefault()); String a = f.format(DaySteps.parseDay(streakFrom)), b = f.format(DaySteps.parseDay(streakTo)); return a.equals(b) ? a : a + " – " + b; } catch (Exception e) { return ""; } }
        /** The routes of the period's GPS sessions in the area you walk most, each as x, y pairs from 0 to 1 (north up, same scale both ways). */
        final List<float[]> shapes = new ArrayList<>(); int routeWalks; double routeKm;
        boolean empty() { return steps <= 0 && sessions == 0; }
        int changePct() { return prevSteps > 0 ? (int) Math.round((steps - prevSteps) * 100.0 / prevSteps) : Integer.MIN_VALUE; }
    }

    /** A month ("yyyy-MM") or a year ("yyyy"). */
    static Data of(Context c, String period) {
        Data d = new Data(); d.year = period.length() == 4;
        Map<String, Long> totals = DaySteps.allDayTotals(c); JSONArray hist = DaySteps.sessions(c);
        d.goal = c.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).getInt("stepGoal", 10000);
        String today = DaySteps.todayKey();
        Calendar start = Calendar.getInstance(); start.clear();
        int y = Integer.parseInt(period.substring(0, 4)), m = d.year ? 0 : Integer.parseInt(period.substring(5, 7)) - 1;
        start.set(y, m, 1);
        Calendar end = (Calendar) start.clone(); end.add(d.year ? Calendar.YEAR : Calendar.MONTH, 1);
        Calendar prev = (Calendar) start.clone(); prev.add(d.year ? Calendar.YEAR : Calendar.MONTH, -1);
        String prevKey = d.year ? String.valueOf(y - 1) : new SimpleDateFormat("yyyy-MM", Locale.US).format(prev.getTime());
        d.label = d.year ? String.valueOf(y) : new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(start.getTime()).toUpperCase(Locale.getDefault());
        d.shortLabel = d.year ? String.valueOf(y) : new SimpleDateFormat("MMMM", Locale.getDefault()).format(start.getTime());
        d.prevName = d.year ? String.valueOf(y - 1) : new SimpleDateFormat("MMMM", Locale.getDefault()).format(prev.getTime());

        // Day by day through the period, up to today.
        List<Long> daily = new ArrayList<>(); List<String> dayKeys = new ArrayList<>();
        int run = 0; String runFrom = null; double[] hours = new double[24];
        for (Calendar cur = (Calendar) start.clone(); cur.before(end); cur.add(Calendar.DAY_OF_YEAR, 1)) {
            String k = DaySteps.key(cur.getTimeInMillis()); if (k.compareTo(today) > 0) break;
            Long v = totals.get(k); long n = v == null ? 0 : v;
            // Today is still going: it counts once it reaches the goal, and is never a missed day before that.
            boolean open = k.equals(today) && n < d.goal;
            daily.add(n); dayKeys.add(k); if (!open) d.days++; d.steps += n;
            if (n >= d.goal) { d.goalDays++; if (run++ == 0) runFrom = k; if (run > d.streak) { d.streak = run; d.streakFrom = runFrom; d.streakTo = k; } } else if (!open) run = 0;
            if (n >= 5000) d.activeDays++;
            if (n > d.bestSteps) { d.bestSteps = n; d.bestIndex = daily.size() - 1; }
            double[] h = DaySteps.hoursOn(c, k); if (h != null) for (int i = 0; i < 24; i++) hours[i] += h[i];
        }
        // Days count from the first one with any steps, so a year you started in October isn't measured from January.
        for (int i = 0; i < daily.size(); i++) if (daily.get(i) > 0) { d.days -= i; break; }
        // The period before, over the same span: all of it once this one is over, else just as many days as have
        // passed (1–15 Nov against 1–15 Dec), so a month that has only just begun isn't compared with a whole month.
        d.inProgress = end.getTimeInMillis() > System.currentTimeMillis();
        Calendar prevEnd = (Calendar) prev.clone();
        if (d.inProgress) { int elapsed = 0; for (Calendar cur = (Calendar) start.clone(); cur.before(end) && DaySteps.key(cur.getTimeInMillis()).compareTo(today) <= 0; cur.add(Calendar.DAY_OF_YEAR, 1)) elapsed++; prevEnd.add(Calendar.DAY_OF_YEAR, elapsed); if (prevEnd.after(start)) prevEnd = (Calendar) start.clone(); }
        else prevEnd = (Calendar) start.clone();
        String pFrom = DaySteps.key(prev.getTimeInMillis()), pTo = DaySteps.key(prevEnd.getTimeInMillis());
        for (Map.Entry<String, Long> e : totals.entrySet()) { String k = e.getKey(); if (k.compareTo(pFrom) >= 0 && k.compareTo(pTo) < 0) { long n = e.getValue(); d.prevSteps += n; if (n >= d.goal) d.prevGoalDays++; if (n >= 5000) d.prevActiveDays++; } }
        if (d.inProgress) { Calendar last = (Calendar) prevEnd.clone(); last.add(Calendar.DAY_OF_YEAR, -1);
            boolean oneDay = DaySteps.key(prev.getTimeInMillis()).equals(DaySteps.key(last.getTimeInMillis()));
            d.vsLabel = "vs " + (oneDay ? new SimpleDateFormat(d.year ? "d MMM yyyy" : "d MMM", Locale.getDefault()).format(prev.getTime()) : d.year ? new SimpleDateFormat("d MMM", Locale.getDefault()).format(prev.getTime()) + "–" + new SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(last.getTime())
                : new SimpleDateFormat("d", Locale.getDefault()).format(prev.getTime()) + "–" + new SimpleDateFormat("d MMM", Locale.getDefault()).format(last.getTime()));
            d.prevPhrase = "the same days of " + d.prevName; }
        else { d.vsLabel = "vs " + d.prevName; d.prevPhrase = d.prevName; }
        int[] startHours = new int[24];
        for (int i = 0; i < hist.length(); i++) {
            JSONObject o = hist.optJSONObject(i); if (o == null || Insights.vehicle(o)) continue; String day = o.optString("day", "");
            if (day.startsWith(period)) {
                d.sessions++; d.longestKm = Math.max(d.longestKm, o.optDouble("distanceKm", 0)); d.km += o.optDouble("distanceKm", 0); d.ms += o.optLong("durationMs", 0); d.climb += o.optDouble("elevGainM", 0);
                long st = o.optLong("startTimeMs", o.optLong("id", 0)); if (st > 0) { Calendar cal = Calendar.getInstance(); cal.setTimeInMillis(st); startHours[cal.get(Calendar.HOUR_OF_DAY)]++; }
                if ("Run".equals(o.optString("type")) || o.optDouble("runDistanceKm", 0) > o.optDouble("distanceKm", 0) * .5) d.runSessions++;
            } else if (day.compareTo(pFrom) >= 0 && day.compareTo(pTo) < 0) { d.prevKm += o.optDouble("distanceKm", 0); d.prevSessions++; d.prevMs += o.optLong("durationMs", 0); }
        }
        d.name = LocalAccount.name(c); routes(d, hist, period);
        if (d.bestIndex >= 0) {
            try { java.util.Date bd = DaySteps.parseDay(dayKeys.get(d.bestIndex));
                d.bestText = new SimpleDateFormat(d.year ? "d MMM" : "EEE d", Locale.getDefault()).format(bd); } catch (Exception ignored) {}
        }
        // Series: each day of a month, or each month of a year.
        if (d.year) {
            d.series = new long[12]; d.seriesLabels = new String[12];
            for (int i = 0; i < dayKeys.size(); i++) d.series[Integer.parseInt(dayKeys.get(i).substring(5, 7)) - 1] += daily.get(i);
            Calendar mc = Calendar.getInstance(); mc.clear();
            for (int i = 0; i < 12; i++) { mc.set(y, i, 1); d.seriesLabels[i] = new SimpleDateFormat("MMM", Locale.getDefault()).format(mc.getTime()); }
            d.groups = d.series; d.groupLabels = d.seriesLabels;
        } else {
            // Today is still going: it's in the totals but not on the line, where its half-day would look like a fall.
            int upto = daily.size() - (dayKeys.size() > 0 && dayKeys.get(dayKeys.size() - 1).equals(today) && daily.size() > 1 ? 1 : 0);
            d.series = new long[upto]; d.seriesLabels = new String[upto];
            for (int i = 0; i < upto; i++) { d.series[i] = daily.get(i); d.seriesLabels[i] = String.valueOf(i + 1); }
            // Weeks of the month, Monday to Sunday.
            List<Long> wk = new ArrayList<>(); long cur = 0; int count = 0;
            Calendar cal = (Calendar) start.clone();
            for (int i = 0; i < daily.size(); i++) {
                cur += daily.get(i); count++;
                boolean sunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY; cal.add(Calendar.DAY_OF_YEAR, 1);
                if (sunday || i == daily.size() - 1) { wk.add(cur); cur = 0; count = 0; }
            }
            d.groups = new long[wk.size()]; d.groupLabels = new String[wk.size()];
            for (int i = 0; i < wk.size(); i++) { d.groups[i] = wk.get(i); d.groupLabels[i] = "Week " + (i + 1); }
        }
        long bg = -1; for (int i = 0; i < d.groups.length; i++) if (d.groups[i] > bg) { bg = d.groups[i]; d.bestGroup = i; }
        if (d.year && d.bestIndex < 0) d.bestIndex = -1;
        // When you walk: the busiest two hours of the phone's hour-by-hour steps, else of session starts.
        double best = 0; int at = -1; double sum = 0; for (double v : hours) sum += v;
        if (sum > 0) { for (int i = 5; i < 23; i++) { double v = hours[i] + hours[i + 1]; if (v > best) { best = v; at = i; } } }
        else { int bs = 0; for (int i = 0; i < 24; i++) if (startHours[i] > bs) { bs = startHours[i]; at = i; } }
        if (at >= 0) {
            String who = at < 9 ? "An early walker" : at < 12 ? "A morning walker" : at < 17 ? "An afternoon walker" : at < 21 ? "An evening walker" : "A night walker";
            d.personality = who + ": most steps " + hour(at) + "–" + hour(at + 2) + "."; d.walkHours = hour(at) + "–" + hour(at + 2);
        }
        d.comparison = compare(d.km);
        // Strongest weekday: the highest average over days that had steps.
        double[] wsum = new double[8]; int[] wn = new int[8]; Calendar wc = (Calendar) start.clone();
        for (int i = 0; i < daily.size(); i++) { if (daily.get(i) > 0) { int dw = wc.get(Calendar.DAY_OF_WEEK); wsum[dw] += daily.get(i); wn[dw]++; } wc.add(Calendar.DAY_OF_YEAR, 1); }
        int bw = -1; double bv = 0; for (int i = 1; i <= 7; i++) if (wn[i] >= 2 && wsum[i] / wn[i] > bv) { bv = wsum[i] / wn[i]; bw = i; }
        if (bw > 0) { Calendar t = Calendar.getInstance(); t.set(Calendar.DAY_OF_WEEK, bw); d.strongestDay = new SimpleDateFormat("EEEE", Locale.getDefault()).format(t.getTime()) + "s"; }
        lines(d); d.thought = thoughtFor(d, 0); highlights(d);
        return d;
    }

    /**
     * Every thought the period's numbers support, by angle. Each design picks a different angle, so a month's six
     * cards don't repeat one line, and a year has its own lines.
     */
    private static void lines(Data d) {
        Map<String, String> l = d.lines; int pct = d.changePct(); boolean up = pct != Integer.MIN_VALUE && d.prevSteps > 0 && pct >= 10, down = pct != Integer.MIN_VALUE && d.prevSteps > 0 && pct < 0;
        if (d.year) {
            l.put("start", "You turned 0 into " + String.format(Locale.US, "%,d", d.steps) + " steps. Next year, start from here.");
            if (d.bestGroup >= 0 && d.groups[d.bestGroup] > 0) l.put("peak", d.groupLabels[d.bestGroup] + " was your peak. Now you know what you're capable of.");
            if (d.goalDays > 0) l.put("goals", d.goalDays + " goal days this year. Small steps, kept, became a habit.");
            if (d.streak >= 3) l.put("streak", "Your longest run on goal was " + d.streak + " days. Next year, beat it by one.");
            if (d.km >= 1) l.put("km", String.format(Locale.US, "%s on your own feet this year. ", km(d.km)) + (d.comparison.isEmpty() ? "Every one of them chosen." : d.comparison));
            if (d.sessions > 0) l.put("show", d.sessions + (d.sessions == 1 ? " session" : " sessions") + ". Every one of them started with deciding to go.");
            if (up) l.put("change", pct + "% more steps than " + d.prevPhrase + ". This was the year you moved more.");
            l.put("paid", "A year paid in full, one step at a time. No refunds on progress.");
            l.put("every", "Every step this year was a choice for yourself. Keep choosing it.");
            return;
        }
        if (up) l.put("change", pct + "% more steps than " + d.prevPhrase + ". You didn't find time to move. You made it.");
        if (down) l.put("quiet", "Quieter than " + d.prevPhrase + ", and that's alright. Rest is part of the road. The next step is still yours.");
        if (d.streak >= 7) l.put("streak", d.streak + " days in a row on goal. That isn't luck any more. That's who you are now.");
        if (d.goalDays > 0) l.put("goals", d.goalDays + (d.goalDays == 1 ? " day" : " days") + " you beat your goal. Every one of them was a promise kept.");
        if (d.km >= 1) l.put("km", km(d.km) + " on your own feet. " + (d.comparison.isEmpty() ? "Every one of them chosen." : d.comparison));
        if (d.groups.length >= 3) { int last = d.groups.length - 1; boolean lastFull = d.days >= 28;
            if (d.bestGroup == last || (lastFull && d.bestGroup == last - 1 && d.groups[last] < d.groups[last - 1] / 2)) l.put("finish", "Your best week came at the end. You're finishing stronger than you start.");
            else if (d.bestGroup >= 0) l.put("finish", "Week " + (d.bestGroup + 1) + " was your best. That version of you is still here. Bring them back."); }
        if (!d.walkHours.isEmpty()) l.put("time", "Most of your steps came " + d.walkHours + ". That's your hour. Protect it.");
        if (d.days > 0 && d.activeDays > 0) l.put("show", "You showed up on " + d.activeDays + " of " + d.days + " days. Showing up is the whole secret.");
        if (d.bestSteps > 0) l.put("best", String.format(Locale.US, "Your best day was %,d steps. You can do that again, on purpose.", d.bestSteps));
        l.put("paid", "Paid in full, one step at a time. No refunds on progress.");
        l.put("every", "Every step this month was a choice for yourself. Keep choosing it.");
    }
    private static final String[][] MONTH_ANGLES = {
        {"change", "streak", "goals", "quiet", "show", "every"}, {"km", "goals", "show", "every"}, {"finish", "goals", "streak", "every"},
        {"time", "best", "show", "every"}, {"paid"}, {"show", "goals", "streak", "quiet", "every"}, {"best", "change", "quiet", "km", "every"}, {"show", "best", "change", "every"}, {"km", "show", "every"}, {"paid", "goals", "every"}};
    private static final String[][] YEAR_ANGLES = {
        {"change", "peak", "goals", "every"}, {"km", "show", "every"}, {"peak", "goals", "every"}, {"streak", "goals", "show", "every"}, {"paid"}, {"start", "every"}, {"km", "change", "peak", "every"}, {"start", "goals", "every"}, {"km", "show", "every"}, {"paid", "start", "every"}};
    /** The thought for one design: its own angle when the numbers support it, else the next that isn't taken. */
    static String thoughtFor(Data d, int style) {
        for (String k : (d.year ? YEAR_ANGLES : MONTH_ANGLES)[style]) { String t = d.lines.get(k); if (t != null) return t; }
        return d.lines.get("every");
    }
    /** The design a period opens with: a different one each month and each year, unless you picked one for it. */
    static int styleFor(Context c, String period) {
        int saved = c.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).getInt("wrapStyle_" + period, -1); if (saved >= 0 && saved < STYLES.length) return saved;
        if (period.length() == 4) return new int[]{5, 3, 0, 1}[Integer.parseInt(period) % 4];
        int i = Integer.parseInt(period.substring(0, 4)) * 12 + Integer.parseInt(period.substring(5, 7)); return i % STYLES.length;
    }
    /** What went well, best first: up to three short lines. */
    private static void highlights(Data d) {
        List<String> h = d.highlights;
        if (d.year && d.bestGroup >= 0 && d.groups[d.bestGroup] > 0) h.add("Best month: " + d.groupLabels[d.bestGroup] + ", " + compact(d.groups[d.bestGroup]) + " steps");
        if (d.streak >= 3) h.add(d.streak + "-day goal streak");
        if (d.bestIndex >= 0 && d.bestSteps > 0) h.add("Best day: " + d.bestText + ", " + String.format(Locale.US, "%,d", d.bestSteps) + " steps");
        if (d.longestKm >= 1) h.add(String.format(Locale.US, "Longest session: %.1f km", d.longestKm));
        if (!d.strongestDay.isEmpty()) h.add(d.strongestDay + " were your strongest days");
        if (d.climb >= 30) h.add(String.format(Locale.US, "Climbed %,d m", Math.round(d.climb)));
        if (d.activeDays > 0) h.add(d.activeDays + " active days (5,000+ steps)");
        while (h.size() > 3) h.remove(h.size() - 1);
    }
    private static String hour(int h) { h = ((h % 24) + 24) % 24; return (h % 12 == 0 ? 12 : h % 12) + (h < 12 ? " am" : " pm"); }

    /** Road distances, rounded, for "that's about ..." lines. */
    private static final Object[][] TRIPS = {
        {"Ahmedabad to Vadodara", 110}, {"Mumbai to Pune", 150}, {"Delhi to Agra", 230}, {"Delhi to Jaipur", 280},
        {"Chennai to Bengaluru", 345}, {"Ahmedabad to Mumbai", 525}, {"Mumbai to Goa", 590}, {"Delhi to Mumbai", 1400}};
    static String compare(double km) {
        if (km <= 0) return "";
        Object[] pick = null; for (Object[] t : TRIPS) if ((int) t[1] <= km) pick = t;
        if (pick != null) return "About " + pick[0] + (km >= (int) pick[1] * 1.15 ? ", and " + Math.round(km - (int) pick[1]) + " km more." : ".");
        if (km >= 42.2) return String.format(Locale.US, "%.1f marathons.", km / 42.195);
        return String.format(Locale.US, "%,d laps of a 400 m track.", Math.round(km / 0.4));
    }

    // ---- Drawing ----
    private static final int W = 1080, H = 1920;
    private static float U = W / 240f;
    private static final class Pal { int bgTop, bgBottom, surface, text, muted, line; int[] hues; boolean dark; }
    /** The chosen style's colours (Settings › Look), so a wrap matches the app: its background, glass and the colours of its figures. */
    private static Pal pal(boolean dark) {
        Pal p = new Pal(); p.dark = dark; com.stride.run.glass.Tone[] t = com.stride.run.glass.Tone.values();
        p.bgTop = com.stride.run.glass.ViewColors.background(dark); p.bgBottom = com.stride.run.glass.ViewColors.backgroundEnd(dark);
        int s = com.stride.run.glass.ViewColors.surface(dark); p.surface = Color.argb(dark ? 170 : 210, Color.red(s), Color.green(s), Color.blue(s));
        p.text = com.stride.run.glass.ViewColors.text(dark); p.muted = com.stride.run.glass.ViewColors.muted(dark); p.line = com.stride.run.glass.ViewColors.border(dark);
        p.hues = new int[]{com.stride.run.glass.ViewColors.metric(dark, com.stride.run.glass.Tone.Steps), com.stride.run.glass.ViewColors.metric(dark, com.stride.run.glass.Tone.Water),
            com.stride.run.glass.ViewColors.metric(dark, com.stride.run.glass.Tone.Distance), com.stride.run.glass.ViewColors.metric(dark, com.stride.run.glass.Tone.Calories),
            com.stride.run.glass.ViewColors.metric(dark, com.stride.run.glass.Tone.Goals), com.stride.run.glass.ViewColors.metric(dark, com.stride.run.glass.Tone.Heart)};
        return p;
    }
    private static int hue(Pal p, int i) { return p.hues[((i % p.hues.length) + p.hues.length) % p.hues.length]; }
    private static Typeface regular, medium, vibes, paris;
    private static void fonts(Context c) {
        if (regular != null) return;
        regular = Fonts.regular(); medium = Fonts.bold();
        try { vibes = c.getResources().getFont(R.font.great_vibes); paris = c.getResources().getFont(R.font.parisienne); } catch (Exception e) { vibes = paris = Typeface.SERIF; }
    }
    private static TextPaint tp(int color, float sizeU, boolean bold) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG); p.setColor(color); p.setTextSize(sizeU * U); p.setTypeface(bold ? medium : regular); return p;
    }
    private static void text(Canvas c, String s, float xU, float yU, int color, float sizeU, boolean bold) { c.drawText(s, xU * U, yU * U, tp(color, sizeU, bold)); }
    private static void textRight(Canvas c, String s, float xU, float yU, int color, float sizeU, boolean bold) { TextPaint p = tp(color, sizeU, bold); p.setTextAlign(Paint.Align.RIGHT); c.drawText(s, xU * U, yU * U, p); }
    private static void spaced(Canvas c, String s, float xU, float yU, int color, float sizeU, boolean right) { TextPaint p = tp(color, sizeU, false); p.setLetterSpacing(.14f); if (right) p.setTextAlign(Paint.Align.RIGHT); c.drawText(s, xU * U, yU * U, p); }
    /** Text filled with a colour sweep (blue into purple), for the one big number on a card. */
    private static void gradientText(Canvas c, String s, float xU, float yU, float sizeU, int from, int to) {
        TextPaint p = tp(from, sizeU, true); float w = p.measureText(s);
        p.setShader(new android.graphics.LinearGradient(xU * U, 0, xU * U + w, 0, from, to, android.graphics.Shader.TileMode.CLAMP)); c.drawText(s, xU * U, yU * U, p);
    }
    private static float height(String s, float wU, float sizeU) { if (s == null || s.isEmpty()) return 0; return StaticLayout.Builder.obtain(s, 0, s.length(), tp(0, sizeU, true), (int) (wU * U)).setLineSpacing(0, 1.12f).build().getHeight() / U; }
    /** Wrapped text from the top-left; returns its height in units. */
    private static float para(Canvas c, String s, float xU, float yU, float wU, int color, float sizeU, boolean bold) {
        if (s == null || s.isEmpty()) return 0;
        StaticLayout l = StaticLayout.Builder.obtain(s, 0, s.length(), tp(color, sizeU, bold), (int) (wU * U)).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0, 1.12f).build();
        c.save(); c.translate(xU * U, yU * U); l.draw(c); c.restore(); return l.getHeight() / U;
    }
    private static void round(Canvas c, float l, float t, float r, float b, float radU, int color) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(color); c.drawRoundRect(new RectF(l * U, t * U, r * U, b * U), radU * U, radU * U, p); }
    private static int alpha(int color, float a) { return Color.argb(Math.round(a * 255), Color.red(color), Color.green(color), Color.blue(color)); }
    static String big(long n) { return n >= 1_000_000 ? String.format(Locale.US, "%.2f million", n / 1e6) : String.format(Locale.US, "%,d", n); }
    static String compact(long n) { return n >= 1_000_000 ? String.format(Locale.US, "%.1fM", n / 1e6) : n >= 10_000 ? String.format(Locale.US, "%dk", Math.round(n / 1000.0)) : String.format(Locale.US, "%,d", n); }
    private static String km(double v) { return v >= 100 ? String.format(Locale.US, "%,d km", Math.round(v)) : String.format(Locale.US, "%.1f km", v); }
    /** "+18%" / "−7%" between two amounts, or "new" when there was nothing before. */
    static String pct(double now, double before) { if (before <= 0) return now > 0 ? "new" : "—"; long p = Math.round((now - before) * 100 / before); return (p >= 0 ? "+" : "−") + Math.abs(p) + "%"; }
    static String diff(long now, long before) { long x = now - before; return (x >= 0 ? "+" : "−") + Math.abs(x); }
    private static boolean up(String ch) { return ch.startsWith("+") || ch.equals("new"); }
    private static String change(Data d) { int p = d.changePct(); return p == Integer.MIN_VALUE ? "—" : (p >= 0 ? "+" : "") + p + "%"; }

    /** A soft page: a gentle top-to-bottom wash and two blurred colour glows in the corners. */
    private static void background(Canvas c, Pal p) {
        Paint g = new Paint(); g.setShader(new android.graphics.LinearGradient(0, 0, 0, H, p.bgTop, p.bgBottom, android.graphics.Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, g);
        float a = p.dark ? .22f : .16f;
        glow(c, W * .95f, H * .08f, W * .75f, alpha(hue(p, 1), a)); glow(c, W * .02f, H * .62f, W * .7f, alpha(hue(p, 2), a * .85f)); glow(c, W * .9f, H * .95f, W * .6f, alpha(hue(p, 0), a * .7f));
        glow(c, W * .1f, H * .05f, W * .45f, alpha(hue(p, 0), a * .55f));
        contours(c, W * .86f, H * .2f, alpha(p.text, p.dark ? .07f : .06f));
    }
    /** Faint height lines around a point, like a walking map: drawn the same each time, so a wrap never changes on its own. */
    private static void contours(Canvas c, float cx, float cy, int color) {
        Paint s = new Paint(Paint.ANTI_ALIAS_FLAG); s.setStyle(Paint.Style.STROKE); s.setStrokeWidth(U * .45f); s.setColor(color);
        for (int k = 1; k <= 11; k++) { Path ring = new Path(); float base = k * 15 * U;
            for (int i = 0; i <= 72; i++) { double t = i * Math.PI * 2 / 72; float r = base * (1 + .09f * (float) Math.sin(3 * t + k * .7) + .05f * (float) Math.sin(5 * t - k * .4));
                float x = cx + r * (float) Math.cos(t), y = cy + r * .82f * (float) Math.sin(t); if (i == 0) ring.moveTo(x, y); else ring.lineTo(x, y); }
            ring.close(); c.drawPath(ring, s); }
    }
    /** A fine film grain over the whole card, so the colours read as print rather than flat screen. */
    private static void grain(Canvas c, Pal p) {
        java.util.Random r = new java.util.Random(7); int n = 26000; float[] pts = new float[n * 2]; for (int i = 0; i < n * 2; i += 2) { pts[i] = r.nextFloat() * W; pts[i + 1] = r.nextFloat() * H; }
        Paint g = new Paint(); g.setStrokeWidth(2f); g.setColor(p.dark ? Color.argb(14, 255, 255, 255) : Color.argb(16, 0, 0, 0)); c.drawPoints(pts, 0, n, g);
        g.setColor(p.dark ? Color.argb(18, 0, 0, 0) : Color.argb(12, 255, 255, 255)); c.drawPoints(pts, n, n, g);
    }
    /** The one colour sweep every design uses: the style's accent into a lighter (dark) or deeper (light) shade of it, never through another hue. */
    private static int[] sweep(Pal p) { int a = hue(p, 0); return new int[]{a, mix(a, p.dark ? Color.WHITE : Color.BLACK, p.dark ? .38f : .3f)}; }
    /** The style's card colour, without its glass transparency. */
    private static int solid(Pal p) { return Color.rgb(Color.red(p.surface), Color.green(p.surface), Color.blue(p.surface)); }
    private static void glow(Canvas c, float x, float y, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setShader(new android.graphics.RadialGradient(x, y, r, color, alpha(color, 0), android.graphics.Shader.TileMode.CLAMP)); c.drawCircle(x, y, r, p);
    }
    private static void labelRow(Canvas c, Data d, Pal p) {
        spaced(c, d.year ? "YOUR YEAR" : d.label, 16, 30, p.muted, 10, false);
        spaced(c, d.year ? d.label : "WRAP", 224, 30, hue(p, 0), 10, true);
    }
    /** The thought, with a coloured bar beside it; returns its height. */
    private static float thoughtBlock(Canvas c, Data d, Pal p, float y, float sizeU) {
        float h = para(c, d.thought, 24, y, 200, p.text, sizeU, true);
        Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG); bar.setShader(new android.graphics.LinearGradient(0, y * U, 0, (y + h) * U, hue(p, 0), hue(p, 1), android.graphics.Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(16 * U, (y + 1) * U, 18.5f * U, (y + h - 1) * U), U, U, bar); return h;
    }
    /** "What went well": coloured dots, one line each; returns the height used. */
    private static float highlightsBlock(Canvas c, Data d, Pal p, float y) {
        if (d.highlights.isEmpty()) return 0;
        spaced(c, "WHAT WENT WELL", 16, y + 8, p.muted, 8.5f, false); float yy = y + 16;
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < d.highlights.size(); i++) {
            dot.setColor(hue(p, i + 2)); c.drawCircle(20 * U, (yy + 6.5f) * U, 3 * U, dot);
            text(c, d.highlights.get(i), 28, yy + 10, p.text, 11, false); yy += 17;
        }
        return yy - y;
    }
    /** Four small figures in a row on a frosted strip. */
    private static void statStrip(Canvas c, Data d, Pal p, float y) {
        round(c, 16, y, 224, y + 44, 12, p.surface);
        String[][] s = {{compact(d.steps), "steps"}, {d.goalDays + "/" + d.days, "goal days"}, {km(d.km), "in sessions"}, {change(d), "vs " + d.prevName}};
        for (int i = 0; i < 4; i++) { float x = 24 + i * 52; text(c, s[i][0], x, y + 20, i == 3 ? hue(p, 4) : p.text, 12.5f, true); text(c, s[i][1], x, y + 34, p.muted, 8.5f, false); }
    }

    /** "What went well", only as many lines as fit above maxY. */
    private static float highlightsFit(Canvas c, Data d, Pal p, float y, float maxY) {
        int fit = (int) ((maxY - y - 16) / 17); if (fit <= 0 || d.highlights.isEmpty()) return 0;
        List<String> keep = new ArrayList<>(d.highlights); while (d.highlights.size() > fit) d.highlights.remove(d.highlights.size() - 1);
        float h = highlightsBlock(c, d, p, y); d.highlights.clear(); d.highlights.addAll(keep); return h;
    }
    private static int upColor(Pal p, String ch) { return ch.equals("—") ? p.muted : up(ch) ? com.stride.run.glass.ViewColors.good(p.dark) : com.stride.run.glass.ViewColors.warning(p.dark); }
    private static String arrow(String ch) { return ch.equals("—") || ch.equals("new") ? ch : (up(ch) ? "▲ " : "▼ ") + ch.substring(1); }
    /** This period against the one before (the same days of it while this one is still going): four figures, each with its change. */
    private static void compareStrip(Canvas c, Data d, Pal p, float y) {
        spaced(c, d.vsLabel.toUpperCase(Locale.getDefault()), 16, y + 7, p.muted, 8.5f, false);
        round(c, 16, y + 12, 224, y + 64, 12, p.surface);
        String[][] s = {{compact(d.steps), pct(d.steps, d.prevSteps), "steps"}, {km(d.km), pct(d.km, d.prevKm), "distance"},
            {String.valueOf(d.goalDays), diff(d.goalDays, d.prevGoalDays), "goal days"}, {String.valueOf(d.sessions), diff(d.sessions, d.prevSessions), "sessions"}};
        for (int i = 0; i < 4; i++) { float x = 24 + i * 51;
            TextPaint v = tp(p.text, 12.5f, true); float sz = 12.5f; while (v.measureText(s[i][0]) > 47 * U && sz > 8) { sz -= .5f; v.setTextSize(sz * U); } c.drawText(s[i][0], x * U, (y + 29) * U, v);
            String ch = i < 2 ? s[i][1] : (s[i][1].equals("+0") || s[i][1].equals("−0") ? "same" : s[i][1]);
            text(c, i < 2 ? arrow(ch) : ch, x, y + 43, ch.equals("same") ? p.muted : upColor(p, ch), 10, true); text(c, s[i][2], x, y + 56, p.muted, 8.5f, false); }
    }

    /** The footer every card shares: the wordmark and the maker's signature. */
    private static void footer(Canvas c, Pal p) {
        Paint lp = new Paint(); lp.setColor(p.line); lp.setStrokeWidth(Math.max(1, U * .4f)); c.drawLine(16 * U, 405 * U, 224 * U, 405 * U, lp);
        spaced(c, "KADAMM", 16, 418, hue(p, 0), 10, false);
        TextPaint a = tp(p.muted, 14, false); a.setTypeface(vibes); TextPaint v = tp(p.muted, 15, false); v.setTypeface(paris);
        String by = Maker.by(), vv = Maker.v(); float wv = v.measureText(vv), x = 224 * U - wv;
        c.drawText(vv, x, 419 * U, v); a.setTextAlign(Paint.Align.RIGHT); c.drawText(by, x - U, 419 * U, a);
    }

    static Bitmap render(Context ctx, Data d, int style, boolean dark) {
        fonts(ctx); U = W / 240f;
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b);
        // Drawn in a 240 × 426.7 unit space (U = 4.5 px), so every style lays out the same at story size.
        Pal p = pal(dark); background(c, p);
        d.thought = thoughtFor(d, style);
        switch (style) { case 0: nightLine(c, d, p); break; case 1: editorial(c, d, p); break; case 2: capsule(c, d, p); break;
            case 3: bento(c, d, p); break; case 4: receipt(c, d, p); break; case 5: poster(c, d, p); break; case 6: statsCard(ctx, c, d, p); break; case 7: headline(c, d, p); break; case 8: route(c, d, p); break; default: bib(c, d, p); }
        footer(c, p); grain(c, p); return b;
    }

    // A: your period as one line in a colour sweep, the goal dotted across, the best point marked.
    private static void nightLine(Canvas c, Data d, Pal p) {
        labelRow(c, d, p);
        gradientText(c, d.year ? big(d.steps) : String.format(Locale.US, "%,d", d.steps), 16, 72, d.year && d.steps >= 1_000_000 ? 30 : 40, sweep(p)[0], sweep(p)[1]);
        text(c, d.year ? "steps this year" : "steps in " + d.shortLabel, 16, 86, p.muted, 11, false);
        float l = 16, r = 224, t = 98, btm = 176; long max = 1; for (long v : d.series) max = Math.max(max, v);
        long goalLine = d.year ? 0 : d.goal; max = Math.max(max, goalLine); int n = d.series.length;
        if (n >= 2) {
            Path line = new Path(), area = new Path(); float px = 0, py = 0;
            for (int i = 0; i < n; i++) {
                float x = (l + (r - l) * i / (n - 1f)) * U, y = (btm - (btm - t) * d.series[i] / (float) max) * U;
                if (i == 0) { line.moveTo(x, y); area.moveTo(x, btm * U); area.lineTo(x, y); }
                else { float mx = (px + x) / 2; line.cubicTo(mx, py, mx, y, x, y); area.cubicTo(mx, py, mx, y, x, y); }
                px = x; py = y;
            }
            area.lineTo(r * U, btm * U); area.close();
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG); fill.setShader(new android.graphics.LinearGradient(0, t * U, 0, btm * U, alpha(hue(p, 1), .22f), alpha(hue(p, 0), 0), android.graphics.Shader.TileMode.CLAMP)); c.drawPath(area, fill);
            if (goalLine > 0) { Paint g = new Paint(Paint.ANTI_ALIAS_FLAG); g.setColor(alpha(p.muted, .6f)); g.setStrokeWidth(U * .5f); g.setStyle(Paint.Style.STROKE); g.setPathEffect(new DashPathEffect(new float[]{3 * U, 4 * U}, 0)); float gy = (btm - (btm - t) * goalLine / (float) max) * U; c.drawLine(l * U, gy, r * U, gy, g); }
            Paint s = new Paint(Paint.ANTI_ALIAS_FLAG); s.setStyle(Paint.Style.STROKE); s.setStrokeWidth(2.4f * U); s.setStrokeCap(Paint.Cap.ROUND);
            s.setShader(new android.graphics.LinearGradient(l * U, 0, r * U, 0, sweep(p), null, android.graphics.Shader.TileMode.CLAMP)); c.drawPath(line, s);
            int bi = d.year ? d.bestGroup : d.bestIndex;
            if (bi >= 0 && bi < n) { float bx = (l + (r - l) * bi / (n - 1f)) * U, by = (btm - (btm - t) * d.series[bi] / (float) max) * U; Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG); dot.setColor(alpha(hue(p, 3), .3f)); c.drawCircle(bx, by, 8 * U, dot); dot.setColor(hue(p, 3)); c.drawCircle(bx, by, 4 * U, dot); }
        }
        if (d.series.length < 2) para(c, "Your line starts tomorrow: one point for every day of " + d.shortLabel + ".", 16, 128, 208, p.muted, 12, false);
        float y = 194; y += thoughtBlock(c, d, p, y, 13) + 10;
        highlightsFit(c, d, p, y, 334);
        compareStrip(c, d, p, 334);
    }

    // B: a magazine page: one headline fact on a soft colour panel, a thought, the figures and what went well.
    private static void editorial(Canvas c, Data d, Pal p) {
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG); float a = p.dark ? .3f : .14f;
        bp.setShader(new android.graphics.LinearGradient(0, 0, W, 170 * U, alpha(hue(p, 0), a), alpha(hue(p, 1), a), android.graphics.Shader.TileMode.CLAMP));
        Path blk = new Path(); blk.addRoundRect(new RectF(0, 0, W, 168 * U), new float[]{0, 0, 0, 0, 24 * U, 24 * U, 24 * U, 24 * U}, Path.Direction.CW); c.drawPath(blk, bp);
        labelRow(c, d, p);
        boolean useKm = d.km >= 1;
        text(c, useKm ? "You covered" : "You took", 16, 62, p.text, 15, false);
        gradientText(c, useKm ? km(d.km) : compact(d.steps), 16, 108, 46, sweep(p)[0], sweep(p)[1]);
        para(c, useKm ? (d.comparison.isEmpty() ? "in your Kadamm sessions." : "in sessions. " + d.comparison) : "steps, every one counted.", 16, 118, 208, p.muted, 11.5f, false);
        float y = 182; y += thoughtBlock(c, d, p, y, 14) + 10;
        y += highlightsFit(c, d, p, y, 316) + 2;
        if (y < 304) para(c, d.personality, 16, y, 208, p.muted, 10.5f, false);
        compareStrip(c, d, p, 334);
    }

    // C: each week (or month) as a capsule like the logo's, each in its own colour, filled by its steps.
    private static void capsule(Canvas c, Data d, Pal p) {
        labelRow(c, d, p);
        float y = 42; y += thoughtBlock(c, d, p, y, 14.5f) + 10;
        int n = d.groups.length; long max = 1; for (long v : d.groups) max = Math.max(max, v);
        float avail = 236 - y, rowH = Math.min(26, avail / Math.max(1, n)), capH = Math.min(16, rowH * .68f);
        for (int i = 0; i < n; i++) {
            float ry = y + i * rowH, cy = ry + capH / 2; int col = hue(p, i);
            text(c, d.year ? d.groupLabels[i] : "Week " + (i + 1), 16, cy + 3.5f, p.muted, d.year ? 9 : 10, false);
            float l = 54, r = 186; round(c, l, ry, r, ry + capH, capH / 2, alpha(col, p.dark ? .18f : .13f));
            if (d.groups[i] > 0) { float w = Math.max(capH, (r - l) * d.groups[i] / (float) max); round(c, l, ry, l + w, ry + capH, capH / 2, col);
                if (i == d.bestGroup) { Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG); dot.setColor(Color.WHITE); c.drawCircle((l + w - capH / 2) * U, cy * U, capH * .18f * U, dot); } }
            textRight(c, d.groups[i] > 0 ? compact(d.groups[i]) : "—", 224, cy + 3.5f, d.groups[i] > 0 ? p.text : p.muted, d.year ? 9 : 10, true);
        }
        y = y + n * rowH + 14;
        text(c, "Total", 16, y, p.muted, 9.5f, false); gradientText(c, d.year ? big(d.steps) : String.format(Locale.US, "%,d", d.steps), 16, y + 18, d.year && d.steps >= 1_000_000 ? 15 : 19, sweep(p)[0], sweep(p)[1]);
        textRight(c, d.year ? "Best month" : "Best week", 224, y, p.muted, 9.5f, false);
        textRight(c, d.bestGroup >= 0 ? (d.year ? d.groupLabels[d.bestGroup] : "Week " + (d.bestGroup + 1)) : "—", 224, y + 18, hue(p, d.bestGroup), 19, true);
        y += 28; highlightsFit(c, d, p, y, 334);
        compareStrip(c, d, p, 334);
    }

    // ---- The wrap as a notification: last month's on the 1st, last year's on 1 January ----
    static final String CHANNEL = "kadamm_wraps";
    static void notifyIfDue(Context c) {
        Calendar now = Calendar.getInstance(); if (now.get(Calendar.DAY_OF_MONTH) > 3 || now.get(Calendar.HOUR_OF_DAY) < 9) return;
        Calendar last = (Calendar) now.clone(); last.add(Calendar.MONTH, -1);
        post(c, new SimpleDateFormat("yyyy-MM", Locale.US).format(last.getTime()), 7601);
        if (now.get(Calendar.MONTH) == Calendar.JANUARY) post(c, String.valueOf(now.get(Calendar.YEAR) - 1), 7602);
    }
    private static void post(Context c, String period, int id) {
        android.content.SharedPreferences s = c.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE);
        if (s.getBoolean("wrapSent_" + period, false)) return;
        try {
            Data d = of(c, period); if (d.empty()) { s.edit().putBoolean("wrapSent_" + period, true).apply(); return; }
            int style = styleFor(c, period); Bitmap full = render(c, d, style, s.getBoolean("wrapDark", false));
            Bitmap pic = Bitmap.createScaledBitmap(full, 540, 960, true); full.recycle();
            android.app.NotificationManager nm = c.getSystemService(android.app.NotificationManager.class); if (nm == null) return;
            if (android.os.Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new android.app.NotificationChannel(CHANNEL, "Month and year wraps", android.app.NotificationManager.IMPORTANCE_DEFAULT));
            android.content.Intent open = Reminders.launch(c).putExtra("page", "Wraps").putExtra("wrapPeriod", period);
            android.content.Intent share = Reminders.launch(c).putExtra("page", "Wraps").putExtra("wrapPeriod", period).putExtra("wrapShare", true);
            int f = android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE;
            String title = d.year ? "Your " + d.label + " wrap is ready" : "Your " + d.shortLabel + " wrap is ready";
            String text = compact(d.steps) + " steps, " + d.goalDays + " goal days" + (d.km >= 1 ? ", " + km(d.km) + " in sessions" : "") + ". " + d.thought;
            android.app.Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26 ? new android.app.Notification.Builder(c, CHANNEL) : new android.app.Notification.Builder(c);
            b.setSmallIcon(R.drawable.ic_stat_kadamm).setColor(Color.rgb(26, 115, 232)).setContentTitle(title).setContentText(text)
                .setLargeIcon(pic).setStyle(new android.app.Notification.BigPictureStyle().bigPicture(pic).setSummaryText(text))
                .setContentIntent(android.app.PendingIntent.getActivity(c, id, open, f)).setAutoCancel(true)
                .addAction(new android.app.Notification.Action.Builder(null, "Share", android.app.PendingIntent.getActivity(c, id + 10, share, f)).build());
            nm.notify(id, b.build()); s.edit().putBoolean("wrapSent_" + period, true).apply();
        } catch (Exception ignored) {}
    }


    private static int mix(int a, int b, float t) { return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t), (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t)); }
    /** A pastel tile and the deep ink of the same hue that reads on it. */
    private static int[] tile(Pal p, int i) { int h = hue(p, i); return p.dark ? new int[]{alpha(h, .17f), h} : new int[]{mix(h, Color.WHITE, .8f), mix(h, Color.BLACK, .45f)}; }
    private static void tileBox(Canvas c, Pal p, int i, float l, float t, float r, float b, String label, String value, float valueSize, String note) {
        int[] k = tile(p, i); round(c, l, t, r, b, 14, k[0]);
        text(c, label, l + 9, t + 15, alpha(k[1], .8f), 9.5f, false);
        boolean tall = b - t > 70; float vy = tall ? (t + 22 + (b - t - 22 - (note == null ? 0 : 12)) / 2 + valueSize * .36f) : (note == null ? b - 10 : b - 20);
        TextPaint vp = tp(k[1], valueSize, true); float maxW = (r - l - 16) * U;
        float sz = valueSize; while (vp.measureText(value) > maxW && sz > 9) { sz -= .5f; vp.setTextSize(sz * U); }
        c.drawText(value, (l + 9) * U, vy * U, vp);
        if (note != null) text(c, note, l + 9, tall ? vy + 13 : b - 8, alpha(k[1], .8f), 9.5f, false);
    }

    // D: pastel tiles of different sizes, the big number leading.
    private static void bento(Canvas c, Data d, Pal p) {
        labelRow(c, d, p);
        float L = 16, R = 224, M = (L + R) / 2, g = 3.5f;
        tileBox(c, p, 0, L, 42, R, 152, "Steps", d.year ? big(d.steps) : String.format(Locale.US, "%,d", d.steps), d.year && d.steps >= 1_000_000 ? 26 : 34, change(d).equals("—") ? null : arrow(pct(d.steps, d.prevSteps)) + " " + d.vsLabel);
        tileBox(c, p, 1, L, 158, M - g, 210, "Goal days", d.goalDays + "/" + d.days, 17, diff(d.goalDays, d.prevGoalDays) + " " + d.vsLabel);
        tileBox(c, p, 2, M + g, 158, R, 210, "Distance", km(d.km), 17, arrow(pct(d.km, d.prevKm)) + " " + d.vsLabel);
        tileBox(c, p, 3, L, 216, M - g, 330, "Best streak", String.valueOf(d.streak), 44, d.streak == 1 ? "day on goal" : "days on goal");
        String best = d.year ? (d.bestGroup >= 0 ? d.groupLabels[d.bestGroup] + " · " + compact(d.groups[d.bestGroup]) : "—") : (d.bestIndex >= 0 ? compact(d.bestSteps) + " · " + d.bestText : "—");
        tileBox(c, p, 4, M + g, 216, R, 270, d.year ? "Best month" : "Best day", best, 14, null);
        tileBox(c, p, 5, M + g, 276, R, 330, d.walkHours.isEmpty() ? "Sessions" : "You walk", d.walkHours.isEmpty() ? String.valueOf(d.sessions) : d.walkHours, 14, null);
        para(c, d.thought, 16, 340, 208, p.text, 13, true);
    }

    // E: the period itemised like a till receipt, with a barcode drawn from your own days.
    private static void receipt(Canvas c, Data d, Pal p) {
        int paper = solid(p), ink = p.text, faint = p.muted;
        float l = 22, r = 218, t = 36, b = 394;
        Path paperPath = new Path(); paperPath.moveTo(l * U, t * U);
        for (float x = l; x < r; x += 8) { paperPath.lineTo((x + 4) * U, (t - 4) * U); paperPath.lineTo(Math.min(r, x + 8) * U, t * U); }
        paperPath.lineTo(r * U, b * U);
        for (float x = r; x > l; x -= 8) { paperPath.lineTo((x - 4) * U, (b + 4) * U); paperPath.lineTo(Math.max(l, x - 8) * U, b * U); }
        paperPath.close();
        Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG); sh.setColor(alpha(Color.BLACK, p.dark ? .4f : .08f)); c.save(); c.translate(0, 2 * U); c.drawPath(paperPath, sh); c.restore();
        Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG); pp.setColor(paper); c.drawPath(paperPath, pp);
        Typeface mono = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL), monoB = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        TextPaint h = tp(hue(p, 0), 13, false); h.setTypeface(monoB); h.setLetterSpacing(.3f); h.setTextAlign(Paint.Align.CENTER); c.drawText("KADAMM", 120 * U, 58 * U, h);
        TextPaint sub = tp(faint, 8.5f, false); sub.setTypeface(mono); sub.setTextAlign(Paint.Align.CENTER); c.drawText("RECEIPT · " + d.label, 120 * U, 70 * U, sub);
        Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG); dash.setColor(faint); dash.setStrokeWidth(U * .5f); dash.setPathEffect(new DashPathEffect(new float[]{3 * U, 2.5f * U}, 0));
        float y = 80; c.drawLine((l + 10) * U, y * U, (r - 10) * U, y * U, dash); y += 14;
        List<String[]> items = new ArrayList<>();
        items.add(new String[]{"STEPS", String.format(Locale.US, "%,d", d.steps)}); items.add(new String[]{"DISTANCE", km(d.km).toUpperCase(Locale.US)});
        items.add(new String[]{"SESSIONS", String.valueOf(d.sessions)}); items.add(new String[]{"GOAL DAYS", d.goalDays + " / " + d.days});
        items.add(new String[]{"BEST STREAK", d.streak + (d.streak == 1 ? " DAY" : " DAYS")});
        if (d.year && d.bestGroup >= 0) items.add(new String[]{"BEST MONTH", d.groupLabels[d.bestGroup].toUpperCase(Locale.getDefault())});
        if (d.bestIndex >= 0) items.add(new String[]{"BEST DAY · " + d.bestText.toUpperCase(Locale.getDefault()), String.format(Locale.US, "%,d", d.bestSteps)});
        if (d.climb >= 1) items.add(new String[]{"CLIMBED", String.format(Locale.US, "%,d M", Math.round(d.climb))});
        if (d.ms > 0) items.add(new String[]{"TIME MOVING", String.format(Locale.US, "%dH %02dM", d.ms / 3600000, (d.ms / 60000) % 60)});
        TextPaint il = tp(ink, 10, false); il.setTypeface(mono); TextPaint ir = tp(ink, 10, false); ir.setTypeface(mono); ir.setTextAlign(Paint.Align.RIGHT);
        float step = Math.min(15, 120f / Math.max(1, items.size()));
        for (String[] it : items) { c.drawText(it[0], (l + 12) * U, y * U, il); c.drawText(it[1], (r - 12) * U, y * U, ir); y += step; }
        y -= 4; c.drawLine((l + 10) * U, y * U, (r - 10) * U, y * U, dash); y += 16;
        TextPaint tl = tp(ink, 11, true); tl.setTypeface(monoB);
        TextPaint vh = tp(faint, 8.5f, false); vh.setTypeface(mono); c.drawText(d.vsLabel.toUpperCase(Locale.getDefault()), (l + 12) * U, (y - 4) * U, vh); y += 10;
        String[][] vs = {{"STEPS", pct(d.steps, d.prevSteps)}, {"DISTANCE", pct(d.km, d.prevKm)}, {"GOAL DAYS", diff(d.goalDays, d.prevGoalDays)}};
        for (String[] v : vs) { TextPaint vr = tp(upColor(p, v[1]), 11, true); vr.setTypeface(monoB); vr.setTextAlign(Paint.Align.RIGHT); c.drawText(v[0], (l + 12) * U, y * U, tl); c.drawText(v[1], (r - 12) * U, y * U, vr); y += 14; }
        y -= 6;
        c.drawLine((l + 10) * U, y * U, (r - 10) * U, y * U, dash); y += 8;
        TextPaint q = tp(ink, 11, true); StaticLayout ql = StaticLayout.Builder.obtain(d.thought, 0, d.thought.length(), q, (int) ((r - l - 28) * U)).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0, 1.1f).build();
        c.save(); c.translate((l + 14) * U, y * U); ql.draw(c); c.restore(); y += ql.getHeight() / U + 8;
        // Barcode: one bar per day (or month), thicker as it had more steps.
        float bt = y + 4, bb = Math.min(bt + 36, 352); long max = 1; for (long v : d.series) max = Math.max(max, v);
        int n = Math.max(1, d.series.length); float span = (r - l - 28) / n; Paint bar = new Paint(); bar.setColor(ink);
        for (int i = 0; i < d.series.length; i++) { float w = Math.max(.4f, span * (.15f + .7f * d.series[i] / (float) max)); float x = l + 14 + i * span; c.drawRect(x * U, bt * U, (x + w) * U, bb * U, bar); }
        TextPaint bc = tp(faint, 7.5f, false); bc.setTypeface(mono); bc.setTextAlign(Paint.Align.CENTER); c.drawText("ONE BAR FOR EVERY " + (d.year ? "MONTH" : "DAY"), 120 * U, (bb + 9) * U, bc);
        TextPaint ty = tp(ink, 9.5f, true); ty.setTypeface(monoB); ty.setTextAlign(Paint.Align.CENTER); ty.setLetterSpacing(.12f);
        c.drawText("* THANK YOU FOR EVERY STEP *", 120 * U, Math.min(bb + 26, 384) * U, ty);
    }

    // F: a poster: the period in big colour type, its own thought, a bar for each day or month, and its records.
    private static void poster(Canvas c, Data d, Pal p) {
        spaced(c, d.year ? "KADAMM · YEAR WRAP" : "KADAMM · MONTH WRAP", 16, 30, p.muted, 10, false);
        String big = d.year ? d.label : d.shortLabel.substring(0, Math.min(3, d.shortLabel.length())).toUpperCase(Locale.getDefault());
        TextPaint bp = tp(hue(p, 0), 78, true); float w = bp.measureText(big);
        bp.setShader(new android.graphics.LinearGradient(16 * U, 0, 16 * U + w, 0, sweep(p), null, android.graphics.Shader.TileMode.CLAMP));
        c.drawText(big, 16 * U, 100 * U, bp);
        if (!d.year) text(c, d.label.substring(d.label.lastIndexOf(' ') + 1), 16 + w / U + 6, 100, p.muted, 16, true);
        float y = 112; y += para(c, d.thought, 16, y, 208, p.text, 15, true) + 12;
        float bt = y, bb = y + 70; long max = 1; for (long v : d.series) max = Math.max(max, v); int n = Math.max(1, d.series.length);
        float gap = d.year ? 3 : 1.2f, bw = (208 - gap * (n - 1)) / n;
        for (int i = 0; i < d.series.length; i++) {
            float hh = d.series[i] > 0 ? Math.max(3, 70 * d.series[i] / (float) max) : 2.5f; float x = 16 + i * (bw + gap);
            round(c, x, bb - hh, x + bw, bb, Math.min(bw / 2, 3), d.series[i] > 0 ? hue(p, d.year ? i : i / 7) : p.line);
        }
        if (d.year) { TextPaint ml = tp(p.muted, 8, false); ml.setTextAlign(Paint.Align.CENTER); for (int i = 0; i < 12; i++) c.drawText(d.groupLabels[i].substring(0, 1), (16 + i * (bw + gap) + bw / 2) * U, (bb + 10) * U, ml); }
        y = bb + 18;
        String[][] t = {{d.year ? "Best month" : "Best day", d.year ? (d.bestGroup >= 0 ? d.groupLabels[d.bestGroup] : "—") : (d.bestIndex >= 0 ? String.format(Locale.US, "%,d", d.bestSteps) : "—")},
            {"Sessions", String.valueOf(d.sessions)}, {"Longest streak", d.streak + (d.streak == 1 ? " day" : " days")}, {d.year ? "Steps" : "Distance", d.year ? big(d.steps) : km(d.km)}};
        String[] ch = {d.year ? "" : "", diff(d.sessions, d.prevSessions), "", d.year ? arrow(pct(d.steps, d.prevSteps)) : arrow(pct(d.km, d.prevKm))};
        for (int i = 0; i < 4; i++) { float x = 16 + (i % 2) * 106, yy = y + (i / 2) * 44; round(c, x, yy, x + 102, yy + 38, 10, p.surface); text(c, t[i][0], x + 9, yy + 14, p.muted, 9, false); text(c, t[i][1], x + 9, yy + 30, p.text, 13, true);
            if (!ch[i].isEmpty()) textRight(c, ch[i], x + 95, yy + 30, upColor(p, ch[i].replace("▲ ", "+").replace("▼ ", "−")), 10, true); }
        text(c, d.vsLabel + ": " + arrow(pct(d.steps, d.prevSteps)) + " steps, " + diff(d.goalDays, d.prevGoalDays) + " goal days", 16, y + 98, p.muted, 10, false);
        y += 104; int fit = (int) ((398 - (y - 4) - 16) / 17); if (fit > 0) { List<String> keep = new ArrayList<>(d.highlights); d.highlights.removeIf(x -> x.startsWith("Best month")); while (d.highlights.size() > fit) d.highlights.remove(d.highlights.size() - 1); highlightsBlock(c, d, p, y - 4); d.highlights.clear(); d.highlights.addAll(keep); }
    }

    // G: one big card: your top activity, your photo on a badge, four figures each against the period before, and a ribbon.
    private static void statsCard(Context ctx, Canvas c, Data d, Pal p) {
        spaced(c, "KADAMM", 16, 30, hue(p, 0), 10, false); spaced(c, d.year ? d.label + " · YEAR" : d.label, 224, 30, p.muted, 10, true);
        float L = 16, RR = 224, T = 40, B = 350;
        Paint card = new Paint(Paint.ANTI_ALIAS_FLAG); card.setColor(solid(p)); c.drawRoundRect(new RectF(L * U, T * U, RR * U, B * U), 18 * U, 18 * U, card);
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG); edge.setStyle(Paint.Style.STROKE); edge.setStrokeWidth(U * .6f); edge.setColor(p.line); c.drawRoundRect(new RectF(L * U, T * U, RR * U, B * U), 18 * U, 18 * U, edge);
        // Top activity
        boolean run = d.runSessions * 2 > d.sessions && d.sessions > 0;
        text(c, "Top activity", L + 12, T + 18, p.muted, 10, false);
        android.graphics.drawable.Drawable ic = ctx.getDrawable(run ? R.drawable.ic_run : R.drawable.ic_walk);
        if (ic != null) { ic = ic.mutate(); ic.setTint(hue(p, 0)); ic.setBounds((int) ((L + 10) * U), (int) ((T + 24) * U), (int) ((L + 38) * U), (int) ((T + 52) * U)); ic.draw(c); }
        text(c, run ? "Running" : "Walking", L + 12, T + 66, p.text, 13, true);
        // Badge: your photo (or initials) in a shield, ringed in a colour sweep.
        float bx = RR - 52, by = T + 10, bw = 40, bh = 46;
        Path shield = new Path(); shield.moveTo(bx * U, by * U); shield.lineTo((bx + bw) * U, by * U); shield.lineTo((bx + bw) * U, (by + bh * .7f) * U); shield.lineTo((bx + bw / 2) * U, (by + bh) * U); shield.lineTo(bx * U, (by + bh * .7f) * U); shield.close();
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG); sp.setShader(new android.graphics.LinearGradient(bx * U, by * U, (bx + bw) * U, (by + bh) * U, hue(p, 0), hue(p, 1), android.graphics.Shader.TileMode.CLAMP)); c.drawPath(shield, sp);
        float in = 2.5f; Path inner = new Path(); inner.moveTo((bx + in) * U, (by + in) * U); inner.lineTo((bx + bw - in) * U, (by + in) * U); inner.lineTo((bx + bw - in) * U, (by + bh * .7f - in * .4f) * U); inner.lineTo((bx + bw / 2) * U, (by + bh - in * 1.6f) * U); inner.lineTo((bx + in) * U, (by + bh * .7f - in * .4f) * U); inner.close();
        java.io.File ph = LocalAccount.photo(ctx); Bitmap face = null;
        try { if (ph != null) { android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options(); o.inSampleSize = 2; face = android.graphics.BitmapFactory.decodeFile(ph.getPath(), o); } } catch (Exception ignored) {}
        c.save(); c.clipPath(inner);
        if (face != null) { float side = Math.min(face.getWidth(), face.getHeight()); android.graphics.Rect src = new android.graphics.Rect((int) ((face.getWidth() - side) / 2), (int) ((face.getHeight() - side) / 2), (int) ((face.getWidth() + side) / 2), (int) ((face.getHeight() + side) / 2));
            c.drawBitmap(face, src, new RectF(bx * U, by * U, (bx + bw) * U, (by + bw + 6) * U), new Paint(Paint.FILTER_BITMAP_FLAG)); }
        else { Paint f = new Paint(); f.setColor(mix(solid(p), hue(p, 0), .14f)); c.drawRect(bx * U, by * U, (bx + bw) * U, (by + bh) * U, f);
            String n = LocalAccount.name(ctx), ini = "K"; if (n != null && !n.trim().isEmpty()) { String[] w = n.trim().split("\\s+"); ini = (w[0].substring(0, 1) + (w.length > 1 ? w[w.length - 1].substring(0, 1) : "")).toUpperCase(Locale.getDefault()); }
            TextPaint it = tp(hue(p, 0), 15, true); it.setTextAlign(Paint.Align.CENTER); c.drawText(ini, (bx + bw / 2) * U, (by + bh * .55f) * U, it); }
        c.restore();
        // Four figures, each with its change against the period before.
        String[][] rows = {{"Total steps", d.year ? big(d.steps) : String.format(Locale.US, "%,d", d.steps), pct(d.steps, d.prevSteps)},
            {"Distance", km(d.km), pct(d.km, d.prevKm)}, {"Goal days", d.goalDays + " of " + d.days, diff(d.goalDays, d.prevGoalDays)},
            {"Time moving", String.format(Locale.US, "%dh %02dm", d.ms / 3600000, (d.ms / 60000) % 60), pct(d.ms, d.prevMs)}};
        float y = T + 86;
        for (String[] r : rows) {
            text(c, r[0], L + 12, y, p.muted, 10, false); text(c, r[1], L + 12, y + 22, p.text, 21, true);
            boolean count = r[0].equals("Goal days"); String ch = count ? (r[2].equals("+0") || r[2].equals("−0") ? "same" : r[2]) : arrow(r[2]);
            textRight(c, ch, RR - 12, y + 12, count && ch.equals("same") ? p.muted : upColor(p, r[2]), 12, true); textRight(c, d.vsLabel, RR - 12, y + 24, p.muted, 8.5f, false);
            y += 42;
        }
        // The thought fills the space left; it shrinks to fit, and the chips step aside if it still needs their room.
        float room = B - 31 - (y - 4), tw0 = RR - L - 24, size = 11.5f; while (size > 9.5f && height(d.thought, tw0, size) > room) size -= .5f;
        boolean chipsFit = height(d.thought, tw0, size) <= room;
        para(c, d.thought, L + 12, y - 4, tw0, p.text, size, true);
        // Chips
        List<String> chips = new ArrayList<>(); if (d.streak >= 2) chips.add(d.streak + "-day streak"); if (d.activeDays > 0) chips.add(d.activeDays + " active days"); if (d.climb >= 30) chips.add(String.format(Locale.US, "%,d m climbed", Math.round(d.climb)));
        if (!chipsFit) chips.clear();
        float cx = L + 12; for (int i = 0; i < Math.min(3, chips.size()); i++) { TextPaint cp = tp(hue(p, i + 2), 9.5f, true); float w = cp.measureText(chips.get(i)) / U + 14; if (cx + w > RR - 10) break;
            round(c, cx, B - 26, cx + w, B - 10, 8, alpha(hue(p, i + 2), p.dark ? .2f : .12f)); c.drawText(chips.get(i), (cx + 7) * U, (B - 15) * U, cp); cx += w + 6; }
        // Ribbon
        float rt = 360, rb = 384; Paint rib = new Paint(Paint.ANTI_ALIAS_FLAG); rib.setShader(new android.graphics.LinearGradient(L * U, 0, RR * U, 0, sweep(p), null, android.graphics.Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(L * U, rt * U, RR * U, rb * U), 10 * U, 10 * U, rib);
        c.save(); c.clipRect(L * U, rt * U, RR * U, rb * U); TextPaint rp = tp(Color.WHITE, 10, true); rp.setLetterSpacing(.18f);
        String tag = "KADAMM " + (d.year ? d.label + " WRAPPED" : d.label) + "  ·  "; float tw = rp.measureText(tag); for (float x = L * U + 8 * U; x < RR * U; x += tw) c.drawText(tag, x, (rt + 15.5f) * U, rp); c.restore();
    }

    // H: one huge number across the card, three tilted stickers, and a dot for every day (or month), filled on goal.
    private static void headline(Canvas c, Data d, Pal p) {
        labelRow(c, d, p);
        spaced(c, d.year ? "THIS YEAR YOU TOOK" : "THIS MONTH YOU TOOK", 16, 60, p.muted, 9.5f, false);
        String n = d.steps >= 100_000 ? compact(d.steps) : String.format(Locale.US, "%,d", d.steps);
        TextPaint big = tp(hue(p, 0), 120, true); big.setLetterSpacing(-.03f); float size = 120; while (big.measureText(n) > 210 * U && size > 40) { size -= 2; big.setTextSize(size * U); }
        float w = big.measureText(n); big.setShader(new android.graphics.LinearGradient(16 * U, 0, 16 * U + w, 0, sweep(p), null, android.graphics.Shader.TileMode.CLAMP));
        float base = 62 + size * .78f; c.drawText(n, 14 * U, base * U, big);
        text(c, d.steps >= 100_000 ? String.format(Locale.US, "steps · %,d exactly", d.steps) : "steps", 17, base + 15, p.text, 13, true);
        // Stickers: solid colour capsules at small angles, as if stuck on by hand.
        // Only figures worth showing: never a sticker that says 0.
        List<String> st = new ArrayList<>();
        if (d.goalDays > 0) st.add(d.goalDays + (d.goalDays == 1 ? " goal day" : " goal days"));
        if (d.km >= 1) st.add(km(d.km) + " walked"); else if (d.sessions > 0) st.add(d.sessions + (d.sessions == 1 ? " session" : " sessions"));
        if (d.streak >= 2) st.add(d.streak + "-day streak");
        if (st.size() < 3 && d.bestSteps > 0) st.add(String.format(Locale.US, "best day %,d", d.bestSteps));
        if (st.size() < 3 && d.activeDays > 0) st.add(d.activeDays + " active days");
        while (st.size() > 3) st.remove(st.size() - 1);
        float[] rot = {-5, 3.5f, -2.5f}, xs = {16, 92, 40}, ys = {base + 34, base + 52, base + 82};
        for (int i = 0; i < st.size(); i++) { int col = hue(p, i == 0 ? 4 : i == 1 ? 2 : 3); TextPaint t = tp(p.dark ? Color.rgb(8, 14, 22) : Color.WHITE, 13, true); float tw = t.measureText(st.get(i)) / U + 22;
            float x = Math.min(xs[i], 224 - tw), y = ys[i];
            c.save(); c.rotate(rot[i], (x + tw / 2) * U, (y + 11) * U);
            Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG); sh.setColor(alpha(Color.BLACK, p.dark ? .35f : .12f)); c.drawRoundRect(new RectF(x * U, (y + 1.6f) * U, (x + tw) * U, (y + 23.6f) * U), 11 * U, 11 * U, sh);
            round(c, x, y, x + tw, y + 22, 11, p.dark ? col : mix(col, Color.BLACK, .18f)); c.drawText(st.get(i), (x + 11) * U, (y + 15.5f) * U, t); c.restore(); }
        // A dot for every day (or month): bigger with more steps, filled where the goal was met.
        float top = base + 120; int count = d.series.length; long max = 1; for (long v : d.series) max = Math.max(max, v);
        spaced(c, d.year ? "ONE DOT FOR EVERY MONTH · FILLED: YOUR BEST" : "ONE DOT FOR EVERY DAY · FILLED ON GOAL", 16, top, p.muted, 8, false);
        int cols = d.year ? 6 : 7; float cell = d.year ? 34.6f : 29.7f, r0 = d.year ? 13 : 10.5f;
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG); ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(U * .8f);
        float y0 = top + 8; int rows = (count + cols - 1) / cols; float maxRows = (334 - y0) / cell; if (rows > maxRows) { cell = (334 - y0) / rows; r0 = cell * .36f; }
        for (int i = 0; i < count; i++) { float cx = 16 + cell * (i % cols) + cell / 2, cy = y0 + cell * (i / cols) + cell / 2; long v = d.series[i];
            boolean met = d.year ? v > 0 && d.bestGroup == i : d.goal > 0 && v >= d.goal; float rr = v <= 0 ? r0 * .28f : r0 * (.45f + .55f * (float) Math.sqrt(v / (double) max));
            if (met) { dot.setColor(hue(p, 0)); c.drawCircle(cx * U, cy * U, rr * U, dot); }
            else { ring.setColor(v > 0 ? alpha(hue(p, 1), .9f) : p.line); c.drawCircle(cx * U, cy * U, rr * U, ring); }
            if (d.year && i < d.groupLabels.length) { TextPaint ml = tp(p.muted, 7.5f, false); ml.setTextAlign(Paint.Align.CENTER); c.drawText(d.groupLabels[i].substring(0, Math.min(3, d.groupLabels[i].length())), cx * U, (cy + r0 + 8) * U, ml); } }
        float h = height(d.thought, 208, 13); para(c, d.thought, 16, Math.max(y0 + rows * cell + 8, 396 - h), 208, p.text, 13, true);
    }

    /**
     * The routes of the period's GPS sessions around the longest one (within 25 km of it, so a trip elsewhere doesn't
     * shrink your streets to a dot), at most 40 of them and 240 points each, fitted into a unit square.
     */
    private static void routes(Data d, JSONArray hist, String period) {
        List<double[]> raw = new ArrayList<>(); List<Double> kms = new ArrayList<>();
        for (int i = hist.length() - 1; i >= 0 && raw.size() < 40; i--) {
            JSONObject o = hist.optJSONObject(i); if (o == null || !o.optString("day", "").startsWith(period) || Insights.vehicle(o) || Sessions.size(o, "route") < 3) continue;
            try { JSONArray a = new JSONArray(o.optString("route", "[]")); int n = a.length(), step = Math.max(1, n / 240); List<Double> pts = new ArrayList<>();
                for (int k = 0; k < n; k += step) { JSONObject q = a.optJSONObject(k); if (q == null || !q.has("lat")) continue; pts.add(q.optDouble("lat")); pts.add(q.optDouble("lon")); }
                if (pts.size() < 6) continue; double[] r = new double[pts.size()]; for (int k = 0; k < r.length; k++) r[k] = pts.get(k); raw.add(r); kms.add(o.optDouble("distanceKm", 0));
            } catch (Exception ignored) {}
        }
        if (raw.isEmpty()) return;
        int longest = 0; for (int i = 1; i < kms.size(); i++) if (kms.get(i) > kms.get(longest)) longest = i;
        double[] c0 = centre(raw.get(longest)); double lat0 = c0[0], cos = Math.cos(Math.toRadians(lat0));
        List<double[]> keep = new ArrayList<>(); double minX = 1e18, minY = 1e18, maxX = -1e18, maxY = -1e18;
        for (int i = 0; i < raw.size(); i++) { double[] c1 = centre(raw.get(i)); double dx = (c1[1] - c0[1]) * 111.32 * cos, dy = (c1[0] - c0[0]) * 110.57; if (Math.hypot(dx, dy) > 25) continue;
            double[] r = raw.get(i), xy = new double[r.length]; for (int k = 0; k < r.length; k += 2) { xy[k] = r[k + 1] * cos; xy[k + 1] = -r[k]; minX = Math.min(minX, xy[k]); maxX = Math.max(maxX, xy[k]); minY = Math.min(minY, xy[k + 1]); maxY = Math.max(maxY, xy[k + 1]); }
            keep.add(xy); d.routeWalks++; d.routeKm += kms.get(i); }
        double span = Math.max(maxX - minX, maxY - minY); if (span <= 0) return; double ox = (span - (maxX - minX)) / 2, oy = (span - (maxY - minY)) / 2;
        for (double[] xy : keep) { float[] f = new float[xy.length]; for (int k = 0; k < xy.length; k += 2) { f[k] = (float) ((xy[k] - minX + ox) / span); f[k + 1] = (float) ((xy[k + 1] - minY + oy) / span); } d.shapes.add(f); }
    }
    private static double[] centre(double[] r) { double a = 0, b = 0; int n = r.length / 2; for (int k = 0; k < r.length; k += 2) { a += r[k]; b += r[k + 1]; } return new double[]{a / n, b / n}; }

    // I: every GPS walk of the period drawn over each other, brighter where you walk most, like a hand-drawn map of your streets.
    private static void route(Canvas c, Data d, Pal p) {
        labelRow(c, d, p);
        spaced(c, "WHERE YOU WALKED", 16, 60, p.muted, 9.5f, false);
        float l = 20, t = 72, sz = 200;
        if (d.shapes.isEmpty()) {
            round(c, 16, t, 224, t + sz + 8, 18, p.surface);
            para(c, "No outdoor walks with GPS in " + d.shortLabel + ". Record one outdoors and your streets are drawn here.", 32, t + 80, 176, p.muted, 12, false);
        } else {
            Paint glowP = new Paint(Paint.ANTI_ALIAS_FLAG); glowP.setStyle(Paint.Style.STROKE); glowP.setStrokeCap(Paint.Cap.ROUND); glowP.setStrokeJoin(Paint.Join.ROUND);
            float alpha = Math.max(.35f, Math.min(.9f, 3f / d.shapes.size()));
            for (int pass = 0; pass < 2; pass++) {
                glowP.setStrokeWidth((pass == 0 ? 5.5f : 1.8f) * U); glowP.setColor(alpha(pass == 0 ? hue(p, 0) : (p.dark ? Color.WHITE : mix(hue(p, 0), Color.BLACK, .35f)), pass == 0 ? alpha * .28f : Math.min(1, alpha + .15f)));
                for (float[] f : d.shapes) { Path path = new Path(); for (int k = 0; k < f.length; k += 2) { float x = (l + f[k] * sz) * U, y = (t + f[k + 1] * sz) * U; if (k == 0) path.moveTo(x, y); else path.lineTo(x, y); } c.drawPath(path, glowP); }
            }
            // Start of the longest walk, as a pin.
            float[] f0 = d.shapes.get(0); Paint pin = new Paint(Paint.ANTI_ALIAS_FLAG); pin.setColor(hue(p, 3)); c.drawCircle((l + f0[0] * sz) * U, (t + f0[1] * sz) * U, 3.2f * U, pin);
            pin.setColor(Color.WHITE); c.drawCircle((l + f0[0] * sz) * U, (t + f0[1] * sz) * U, 1.3f * U, pin);
        }
        float y = t + sz + 30;
        String[][] s = {{String.valueOf(d.routeWalks), d.routeWalks == 1 ? "walk mapped" : "walks mapped"}, {km(d.routeKm), "on the map"}, {String.valueOf(d.activeDays), "active days"}};
        for (int i = 0; i < 3; i++) { float x = 16 + i * 70; text(c, s[i][0], x, y, i == 0 ? hue(p, 0) : p.text, 17, true); text(c, s[i][1], x, y + 13, p.muted, 9, false); }
        para(c, d.thought, 16, y + 30, 208, p.text, 12.5f, true);
    }

    // J: a race bib: your total as the number, your name, the period as the event, and a tear-off strip of figures.
    private static void bib(Canvas c, Data d, Pal p) {
        labelRow(c, d, p);
        float l = 24, r = 216, t = 64, b = 330; int face = p.dark ? mix(hue(p, 0), Color.WHITE, .08f) : hue(p, 0), ink = Color.rgb(10, 16, 24);
        if (!p.dark) ink = Color.WHITE; else if (luma(face) < .5f) ink = Color.WHITE;
        c.save(); c.rotate(-3f, 120 * U, 200 * U);
        Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG); sh.setColor(alpha(Color.BLACK, p.dark ? .45f : .18f)); c.drawRoundRect(new RectF(l * U, (t + 4) * U, r * U, (b + 4) * U), 12 * U, 12 * U, sh);
        round(c, l, t, r, b, 12, face);
        // Pin holes in the corners, with a light rim.
        Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG); for (float[] h : new float[][]{{l + 11, t + 11}, {r - 11, t + 11}, {l + 11, b - 11}, {r - 11, b - 11}}) { hole.setColor(alpha(Color.WHITE, .5f)); c.drawCircle(h[0] * U, h[1] * U, 4.4f * U, hole); hole.setColor(p.bgTop); c.drawCircle(h[0] * U, h[1] * U, 3f * U, hole); }
        TextPaint ev = tp(ink, 9.5f, true); ev.setLetterSpacing(.22f); ev.setTextAlign(Paint.Align.CENTER); String evt = "KADAMM WALK · " + d.label; float es = 9.5f; while (ev.measureText(evt) > (r - l - 44) * U && es > 6) { es -= .25f; ev.setTextSize(es * U); } c.drawText(evt, 120 * U, (t + 26) * U, ev);
        Paint rule = new Paint(); rule.setColor(alpha(ink, .35f)); rule.setStrokeWidth(U * .6f); c.drawLine((l + 22) * U, (t + 34) * U, (r - 22) * U, (t + 34) * U, rule);
        String num = d.steps >= 1_000_000 ? compact(d.steps) : String.valueOf(d.steps);
        TextPaint n = tp(ink, 76, true); n.setLetterSpacing(-.04f); n.setTextAlign(Paint.Align.CENTER); float size = 76; while (n.measureText(num) > (r - l - 26) * U && size > 30) { size -= 2; n.setTextSize(size * U); }
        c.drawText(num, 120 * U, (t + 46 + size * .72f) * U, n);
        TextPaint st = tp(alpha(ink, .8f), 10, true); st.setLetterSpacing(.3f); st.setTextAlign(Paint.Align.CENTER); float ny = t + 46 + size * .72f; c.drawText("STEPS", 120 * U, (ny + 14) * U, st);
        TextPaint nm = tp(ink, 15, true); nm.setTextAlign(Paint.Align.CENTER); c.drawText((d.name == null || d.name.trim().isEmpty() ? "Kadamm athlete" : d.name).toUpperCase(Locale.getDefault()), 120 * U, (ny + 36) * U, nm);
        // Tear-off strip: dashed line, then three figures.
        float ty = b - 58; Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG); dash.setColor(alpha(ink, .5f)); dash.setStrokeWidth(U * .7f); dash.setPathEffect(new DashPathEffect(new float[]{3 * U, 3 * U}, 0)); c.drawLine((l + 6) * U, ty * U, (r - 6) * U, ty * U, dash);
        String[][] f = {{km(d.km), "DISTANCE"}, {String.valueOf(d.goalDays), "GOAL DAYS"}, {d.streak + (d.streak == 1 ? " DAY" : " DAYS"), "BEST STREAK"}};
        for (int i = 0; i < 3; i++) { float x = l + 32 + i * 64; TextPaint v = tp(ink, 12.5f, true); v.setTextAlign(Paint.Align.CENTER); c.drawText(f[i][0], x * U, (ty + 20) * U, v); TextPaint k = tp(alpha(ink, .75f), 7.5f, true); k.setLetterSpacing(.14f); k.setTextAlign(Paint.Align.CENTER); c.drawText(f[i][1], x * U, (ty + 31) * U, k); }
        // A timing-chip stripe along the bottom.
        Paint chip = new Paint(); chip.setColor(alpha(ink, .55f)); for (int i = 0; i < 46; i++) { float x = l + 22 + i * 3.4f; float w = (i * 7 % 5 == 0) ? 1.6f : .7f; c.drawRect(x * U, (b - 16) * U, (x + w) * U, (b - 9) * U, chip); }
        c.restore();
        para(c, d.thought, 16, 350, 208, p.text, 12.5f, true);
    }
    private static float luma(int c) { return (.299f * Color.red(c) + .587f * Color.green(c) + .114f * Color.blue(c)) / 255f; }

    /** Periods worth a wrap, newest first: months with data, then years with data. */
    static List<String> periods(Context c) {
        java.util.TreeSet<String> months = new java.util.TreeSet<>(java.util.Collections.reverseOrder()), years = new java.util.TreeSet<>(java.util.Collections.reverseOrder());
        for (Map.Entry<String, Long> e : DaySteps.allDayTotals(c).entrySet()) if (e.getValue() > 0 && e.getKey().length() >= 7) { months.add(e.getKey().substring(0, 7)); years.add(e.getKey().substring(0, 4)); }
        JSONArray h = DaySteps.sessions(c);
        for (int i = 0; i < h.length(); i++) { JSONObject o = h.optJSONObject(i); String d = o == null ? "" : o.optString("day", ""); if (d.length() >= 7) { months.add(d.substring(0, 7)); years.add(d.substring(0, 4)); } }
        List<String> out = new ArrayList<>(years); int k = 0; for (String m : months) { if (k++ >= 18) break; out.add(m); }
        return out;
    }
}
