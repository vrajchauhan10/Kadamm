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
    static final String[] STYLES = {"Night line", "Editorial", "Capsule"};

    /** One period's figures. */
    static final class Data {
        String label, shortLabel, prevName; boolean year;
        long steps, prevSteps, bestSteps; double km, prevKm, climb; long ms;
        int days, goalDays, activeDays, streak, sessions, bestIndex = -1, goal;
        String bestText = "", personality = "", comparison = "", thought = "", strongestDay = "";
        double longestKm; List<String> highlights = new ArrayList<>();
        long[] series = new long[0]; String[] seriesLabels = new String[0];
        long[] groups = new long[0]; String[] groupLabels = new String[0]; int bestGroup = -1;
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
        int run = 0; double[] hours = new double[24];
        for (Calendar cur = (Calendar) start.clone(); cur.before(end); cur.add(Calendar.DAY_OF_YEAR, 1)) {
            String k = DaySteps.key(cur.getTimeInMillis()); if (k.compareTo(today) > 0) break;
            Long v = totals.get(k); long n = v == null ? 0 : v;
            daily.add(n); dayKeys.add(k); d.days++; d.steps += n;
            if (n >= d.goal) { d.goalDays++; run++; d.streak = Math.max(d.streak, run); } else run = 0;
            if (n >= 5000) d.activeDays++;
            if (n > d.bestSteps) { d.bestSteps = n; d.bestIndex = daily.size() - 1; }
            double[] h = DaySteps.hoursOn(c, k); if (h != null) for (int i = 0; i < 24; i++) hours[i] += h[i];
        }
        for (Map.Entry<String, Long> e : totals.entrySet()) if (e.getKey().startsWith(prevKey)) d.prevSteps += e.getValue();
        int[] startHours = new int[24];
        for (int i = 0; i < hist.length(); i++) {
            JSONObject o = hist.optJSONObject(i); if (o == null || Insights.vehicle(o)) continue; String day = o.optString("day", "");
            if (day.startsWith(period)) {
                d.sessions++; d.longestKm = Math.max(d.longestKm, o.optDouble("distanceKm", 0)); d.km += o.optDouble("distanceKm", 0); d.ms += o.optLong("durationMs", 0); d.climb += o.optDouble("elevGainM", 0);
                long st = o.optLong("startTimeMs", o.optLong("id", 0)); if (st > 0) { Calendar cal = Calendar.getInstance(); cal.setTimeInMillis(st); startHours[cal.get(Calendar.HOUR_OF_DAY)]++; }
            } else if (day.startsWith(prevKey)) d.prevKm += o.optDouble("distanceKm", 0);
        }
        if (d.bestIndex >= 0) {
            try { java.util.Date bd = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dayKeys.get(d.bestIndex));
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
            d.personality = who + ": most steps " + hour(at) + "–" + hour(at + 2) + ".";
        }
        d.comparison = compare(d.km);
        // Strongest weekday: the highest average over days that had steps.
        double[] wsum = new double[8]; int[] wn = new int[8]; Calendar wc = (Calendar) start.clone();
        for (int i = 0; i < daily.size(); i++) { if (daily.get(i) > 0) { int dw = wc.get(Calendar.DAY_OF_WEEK); wsum[dw] += daily.get(i); wn[dw]++; } wc.add(Calendar.DAY_OF_YEAR, 1); }
        int bw = -1; double bv = 0; for (int i = 1; i <= 7; i++) if (wn[i] >= 2 && wsum[i] / wn[i] > bv) { bv = wsum[i] / wn[i]; bw = i; }
        if (bw > 0) { Calendar t = Calendar.getInstance(); t.set(Calendar.DAY_OF_WEEK, bw); d.strongestDay = new SimpleDateFormat("EEEE", Locale.getDefault()).format(t.getTime()) + "s"; }
        d.thought = thought(d); highlights(d);
        return d;
    }

    /** One line written from the period's own numbers: the most remarkable thing about it, said to keep you going. */
    static String thought(Data d) {
        String span = d.year ? "this year" : "this month"; int pct = d.changePct(); double rate = d.days > 0 ? d.goalDays / (double) d.days : 0;
        if (d.streak >= 14) return d.streak + " days in a row on goal. That isn't luck any more. That's who you are now.";
        if (pct != Integer.MIN_VALUE && pct >= 15 && d.prevSteps > 0) return pct + "% more steps than " + d.prevName + ". You didn't find time to move. You made it.";
        if (rate >= .7) return d.goalDays + " of " + d.days + " days on goal. Small steps, kept every day, become big change.";
        if (d.km >= 42.2) return String.format(Locale.US, "%.0f km on your own feet: %.1f marathons, one ordinary day at a time.", d.km, d.km / 42.195);
        if (d.days > 0 && d.activeDays >= d.days / 2) return "You showed up on " + d.activeDays + " of " + d.days + " days. Showing up is the whole secret.";
        if (pct != Integer.MIN_VALUE && pct < 0 && d.prevSteps > 0) return "Quieter than " + d.prevName + ", and that's alright. Rest is part of the road. The next step is still yours.";
        return "Every step " + span + " was a choice for yourself. Keep choosing it.";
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
    /** Soft, many-coloured: Kadamm's blue with the purple, teal, orange, green and pink of its tiles, never a wall of one colour. */
    private static Pal pal(boolean dark) {
        Pal p = new Pal(); p.dark = dark;
        if (dark) { p.bgTop = Color.rgb(11, 11, 13); p.bgBottom = Color.rgb(21, 19, 40); p.surface = Color.argb(150, 32, 32, 40); p.text = Color.rgb(245, 245, 247); p.muted = Color.rgb(154, 160, 166); p.line = Color.rgb(48, 48, 56);
            p.hues = new int[]{Color.rgb(138, 180, 248), Color.rgb(197, 138, 249), Color.rgb(120, 217, 236), Color.rgb(252, 173, 112), Color.rgb(129, 201, 149), Color.rgb(255, 139, 203)}; }
        else { p.bgTop = Color.rgb(244, 247, 255); p.bgBottom = Color.rgb(251, 245, 255); p.surface = Color.argb(200, 255, 255, 255); p.text = Color.rgb(11, 11, 13); p.muted = Color.rgb(95, 99, 104); p.line = Color.rgb(227, 227, 233);
            p.hues = new int[]{Color.rgb(26, 115, 232), Color.rgb(147, 52, 230), Color.rgb(18, 158, 175), Color.rgb(232, 113, 10), Color.rgb(30, 142, 62), Color.rgb(208, 24, 132)}; }
        return p;
    }
    private static int hue(Pal p, int i) { return p.hues[((i % p.hues.length) + p.hues.length) % p.hues.length]; }
    private static Typeface regular, medium, vibes, paris;
    private static void fonts(Context c) {
        if (regular != null) return;
        regular = Typeface.create("sans-serif", Typeface.NORMAL); medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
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
    private static String change(Data d) { int p = d.changePct(); return p == Integer.MIN_VALUE ? "—" : (p >= 0 ? "+" : "") + p + "%"; }

    /** A soft page: a gentle top-to-bottom wash and two blurred colour glows in the corners. */
    private static void background(Canvas c, Pal p) {
        Paint g = new Paint(); g.setShader(new android.graphics.LinearGradient(0, 0, 0, H, p.bgTop, p.bgBottom, android.graphics.Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, g);
        float a = p.dark ? .22f : .16f;
        glow(c, W * .95f, H * .08f, W * .75f, alpha(hue(p, 1), a)); glow(c, W * .02f, H * .62f, W * .7f, alpha(hue(p, 2), a * .85f)); glow(c, W * .9f, H * .95f, W * .6f, alpha(hue(p, 0), a * .7f));
    }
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
        if (style == 0) nightLine(c, d, p); else if (style == 1) editorial(c, d, p); else capsule(c, d, p);
        footer(c, p); return b;
    }

    // A: your period as one line in a colour sweep, the goal dotted across, the best point marked.
    private static void nightLine(Canvas c, Data d, Pal p) {
        labelRow(c, d, p);
        gradientText(c, d.year ? big(d.steps) : String.format(Locale.US, "%,d", d.steps), 16, 72, d.year && d.steps >= 1_000_000 ? 30 : 40, hue(p, 0), hue(p, 1));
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
            s.setShader(new android.graphics.LinearGradient(l * U, 0, r * U, 0, new int[]{hue(p, 0), hue(p, 1), hue(p, 5)}, null, android.graphics.Shader.TileMode.CLAMP)); c.drawPath(line, s);
            int bi = d.year ? d.bestGroup : d.bestIndex;
            if (bi >= 0 && bi < n) { float bx = (l + (r - l) * bi / (n - 1f)) * U, by = (btm - (btm - t) * d.series[bi] / (float) max) * U; Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG); dot.setColor(alpha(hue(p, 3), .3f)); c.drawCircle(bx, by, 8 * U, dot); dot.setColor(hue(p, 3)); c.drawCircle(bx, by, 4 * U, dot); }
        }
        float y = 194; y += thoughtBlock(c, d, p, y, 13) + 10;
        y += highlightsBlock(c, d, p, y) + 6;
        statStrip(c, d, p, Math.min(y, 352));
    }

    // B: a magazine page: one headline fact on a soft colour panel, a thought, the figures and what went well.
    private static void editorial(Canvas c, Data d, Pal p) {
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG); float a = p.dark ? .3f : .14f;
        bp.setShader(new android.graphics.LinearGradient(0, 0, W, 170 * U, alpha(hue(p, 0), a), alpha(hue(p, 1), a), android.graphics.Shader.TileMode.CLAMP));
        Path blk = new Path(); blk.addRoundRect(new RectF(0, 0, W, 168 * U), new float[]{0, 0, 0, 0, 24 * U, 24 * U, 24 * U, 24 * U}, Path.Direction.CW); c.drawPath(blk, bp);
        labelRow(c, d, p);
        boolean useKm = d.km >= 1;
        text(c, useKm ? "You covered" : "You took", 16, 62, p.text, 15, false);
        gradientText(c, useKm ? km(d.km) : compact(d.steps), 16, 108, 46, hue(p, 0), hue(p, 1));
        para(c, useKm ? (d.comparison.isEmpty() ? "in your Kadamm sessions." : "in sessions. " + d.comparison) : "steps, every one counted.", 16, 118, 208, p.muted, 11.5f, false);
        float y = 182; y += thoughtBlock(c, d, p, y, 14) + 12;
        String[][] g = {{compact(d.steps), "steps"}, {String.valueOf(d.goalDays), "goal days"}, {String.valueOf(d.streak), "best streak"}, {change(d), "vs " + d.prevName}};
        for (int i = 0; i < 4; i++) { float x = 16 + i * 53; text(c, g[i][0], x, y + 18, hue(p, i == 3 ? 4 : i), 17, true); text(c, g[i][1], x, y + 31, p.muted, 9, false); }
        y += 40; Paint lp = new Paint(); lp.setColor(p.line); lp.setStrokeWidth(Math.max(1, U * .4f)); c.drawLine(16 * U, y * U, 224 * U, y * U, lp);
        y += 4; y += highlightsBlock(c, d, p, y) + 4;
        if (y < 386) para(c, d.personality, 16, y, 208, p.muted, 10.5f, false);
    }

    // C: each week (or month) as a capsule like the logo's, each in its own colour, filled by its steps.
    private static void capsule(Canvas c, Data d, Pal p) {
        labelRow(c, d, p);
        float y = 42; y += thoughtBlock(c, d, p, y, 14.5f) + 10;
        int n = d.groups.length; long max = 1; for (long v : d.groups) max = Math.max(max, v);
        float avail = 268 - y, rowH = Math.min(26, avail / Math.max(1, n)), capH = Math.min(16, rowH * .68f);
        for (int i = 0; i < n; i++) {
            float ry = y + i * rowH, cy = ry + capH / 2; int col = hue(p, i);
            text(c, d.year ? d.groupLabels[i] : "Week " + (i + 1), 16, cy + 3.5f, p.muted, d.year ? 9 : 10, false);
            float l = 54, r = 186; round(c, l, ry, r, ry + capH, capH / 2, alpha(col, p.dark ? .18f : .13f));
            if (d.groups[i] > 0) { float w = Math.max(capH, (r - l) * d.groups[i] / (float) max); round(c, l, ry, l + w, ry + capH, capH / 2, col);
                if (i == d.bestGroup) { Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG); dot.setColor(Color.WHITE); c.drawCircle((l + w - capH / 2) * U, cy * U, capH * .18f * U, dot); } }
            textRight(c, d.groups[i] > 0 ? compact(d.groups[i]) : "—", 224, cy + 3.5f, d.groups[i] > 0 ? p.text : p.muted, d.year ? 9 : 10, true);
        }
        y = y + n * rowH + 14;
        text(c, "Total", 16, y, p.muted, 9.5f, false); gradientText(c, d.year ? big(d.steps) : String.format(Locale.US, "%,d", d.steps), 16, y + 18, d.year && d.steps >= 1_000_000 ? 15 : 19, hue(p, 0), hue(p, 1));
        textRight(c, d.year ? "Best month" : "Best week", 224, y, p.muted, 9.5f, false);
        textRight(c, d.bestGroup >= 0 ? (d.year ? d.groupLabels[d.bestGroup] : "Week " + (d.bestGroup + 1)) : "—", 224, y + 18, hue(p, d.bestGroup), 19, true);
        y += 28; y += highlightsBlock(c, d, p, y) + 4;
        if (y < 384) para(c, d.personality, 16, y, 208, p.muted, 10.5f, false);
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
            Bitmap full = render(c, d, s.getInt("wrapStyle", 2), s.getBoolean("wrapDark", false));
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
