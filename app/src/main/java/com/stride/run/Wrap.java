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
        String bestText = "", personality = "", comparison = "";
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
                d.sessions++; d.km += o.optDouble("distanceKm", 0); d.ms += o.optLong("durationMs", 0); d.climb += o.optDouble("elevGainM", 0);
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
            d.series = new long[daily.size()]; d.seriesLabels = new String[daily.size()];
            for (int i = 0; i < daily.size(); i++) { d.series[i] = daily.get(i); d.seriesLabels[i] = String.valueOf(i + 1); }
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
        return d;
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
    private static final class Pal { int bg, surface, raised, accent, accent2, text, muted, line; }
    private static Pal pal(boolean dark) {
        Pal p = new Pal();
        if (dark) { p.bg = Color.rgb(11, 11, 13); p.surface = Color.rgb(22, 22, 25); p.raised = Color.rgb(36, 36, 40); p.accent = Color.rgb(77, 144, 254); p.accent2 = Color.rgb(168, 199, 250); p.text = Color.rgb(245, 245, 247); p.muted = Color.rgb(154, 160, 166); p.line = Color.rgb(44, 44, 48); }
        else { p.bg = Color.rgb(247, 247, 248); p.surface = Color.WHITE; p.raised = Color.rgb(239, 239, 241); p.accent = Color.rgb(26, 115, 232); p.accent2 = Color.rgb(94, 151, 246); p.text = Color.rgb(11, 11, 13); p.muted = Color.rgb(95, 99, 104); p.line = Color.rgb(227, 227, 230); }
        return p;
    }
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
    /** Wrapped text from the top-left; returns its height in units. */
    private static float para(Canvas c, String s, float xU, float yU, float wU, int color, float sizeU, boolean bold) {
        if (s == null || s.isEmpty()) return 0;
        StaticLayout l = StaticLayout.Builder.obtain(s, 0, s.length(), tp(color, sizeU, bold), (int) (wU * U)).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0, 1.1f).build();
        c.save(); c.translate(xU * U, yU * U); l.draw(c); c.restore(); return l.getHeight() / U;
    }
    private static void round(Canvas c, float l, float t, float r, float b, float radU, int color) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(color); c.drawRoundRect(new RectF(l * U, t * U, r * U, b * U), radU * U, radU * U, p); }
    private static int alpha(int color, float a) { return Color.argb(Math.round(a * 255), Color.red(color), Color.green(color), Color.blue(color)); }
    static String big(long n) { return n >= 1_000_000 ? String.format(Locale.US, "%.2f million", n / 1e6) : String.format(Locale.US, "%,d", n); }
    static String compact(long n) { return n >= 1_000_000 ? String.format(Locale.US, "%.1fM", n / 1e6) : n >= 10_000 ? String.format(Locale.US, "%dk", Math.round(n / 1000.0)) : String.format(Locale.US, "%,d", n); }
    private static String km(double v) { return v >= 100 ? String.format(Locale.US, "%,d km", Math.round(v)) : String.format(Locale.US, "%.1f km", v); }
    private static String change(Data d) { int p = d.changePct(); return p == Integer.MIN_VALUE ? "—" : (p >= 0 ? "+" : "") + p + "%"; }

    /** The footer every card shares: the wordmark and the maker's signature. */
    private static void footer(Canvas c, int wordmark, int sig, int rule) {
        Paint lp = new Paint(); lp.setColor(rule); lp.setStrokeWidth(Math.max(1, U * .4f)); c.drawLine(16 * U, 405 * U, 224 * U, 405 * U, lp);
        spaced(c, "KADAMM", 16, 418, wordmark, 10, false);
        TextPaint a = tp(sig, 14, false); a.setTypeface(vibes); TextPaint v = tp(sig, 15, false); v.setTypeface(paris);
        String by = Maker.by(), vv = Maker.v(); float wv = v.measureText(vv), x = 224 * U - wv;
        c.drawText(vv, x, 419 * U, v); a.setTextAlign(Paint.Align.RIGHT); c.drawText(by, x - U, 419 * U, a);
    }

    static Bitmap render(Context ctx, Data d, int style, boolean dark) {
        fonts(ctx); U = W / 240f;
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b);
        // Drawn in a 240 × 426.7 unit space (U = 4.5 px), so every style lays out the same at story size.
        if (style == 0) nightLine(c, d, pal(dark));
        else if (style == 1) editorial(c, d, pal(dark), dark);
        else capsule(c, d, pal(dark), dark);
        return b;
    }

    // A: your period as one line, with the goal dotted across and the best point marked.
    private static void nightLine(Canvas c, Data d, Pal p) {
        c.drawColor(p.bg);
        spaced(c, d.year ? "YOUR YEAR" : d.shortLabel.toUpperCase(Locale.getDefault()), 16, 30, p.muted, 10, false);
        spaced(c, d.year ? d.label : d.label.substring(d.label.lastIndexOf(' ') + 1), 224, 30, p.muted, 10, true);
        text(c, d.year ? big(d.steps) : String.format(Locale.US, "%,d", d.steps), 16, 78, p.text, d.year && d.steps >= 1_000_000 ? 30 : 42, true);
        text(c, d.year ? "steps this year" : "steps this month", 16, 94, p.muted, 11, false);
        // The line
        float l = 16, r = 224, t = 112, btm = 222; long max = 1; for (long v : d.series) max = Math.max(max, v);
        long goalLine = d.year ? 0 : d.goal; max = Math.max(max, goalLine);
        int n = d.series.length;
        if (n >= 2) {
            Path line = new Path(), area = new Path(); float px = 0, py = 0;
            for (int i = 0; i < n; i++) {
                float x = (l + (r - l) * i / (n - 1f)) * U, y = (btm - (btm - t) * d.series[i] / (float) max) * U;
                if (i == 0) { line.moveTo(x, y); area.moveTo(x, btm * U); area.lineTo(x, y); }
                else { float mx = (px + x) / 2; line.cubicTo(mx, py, mx, y, x, y); area.cubicTo(mx, py, mx, y, x, y); }
                px = x; py = y;
            }
            area.lineTo(r * U, btm * U); area.close();
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG); fill.setColor(alpha(p.accent, .14f)); c.drawPath(area, fill);
            if (goalLine > 0) { Paint g = new Paint(Paint.ANTI_ALIAS_FLAG); g.setColor(alpha(p.accent2, .7f)); g.setStrokeWidth(U * .5f); g.setStyle(Paint.Style.STROKE); g.setPathEffect(new DashPathEffect(new float[]{3 * U, 4 * U}, 0)); float gy = (btm - (btm - t) * goalLine / (float) max) * U; c.drawLine(l * U, gy, r * U, gy, g); }
            Paint s = new Paint(Paint.ANTI_ALIAS_FLAG); s.setColor(p.accent); s.setStyle(Paint.Style.STROKE); s.setStrokeWidth(2.4f * U); s.setStrokeCap(Paint.Cap.ROUND); c.drawPath(line, s);
            int bi = d.year ? d.bestGroup : d.bestIndex;
            if (bi >= 0 && bi < n) { Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG); dot.setColor(p.accent2); c.drawCircle((l + (r - l) * bi / (n - 1f)) * U, (btm - (btm - t) * d.series[bi] / (float) max) * U, 4.5f * U, dot); }
        }
        String peak = d.year ? (d.bestGroup >= 0 ? "Best month: " + d.seriesLabels[d.bestGroup] + " · " + compact(d.groups[d.bestGroup]) + " steps" : "")
                : (d.bestIndex >= 0 ? "Best day: " + d.bestText + " · " + String.format(Locale.US, "%,d", d.bestSteps) + " steps" : "");
        text(c, peak, 16, 236, p.accent2, 11, false);
        // Tiles
        String[][] tiles = {{"Goal days", d.goalDays + " of " + d.days}, {"Distance", km(d.km)}, {"Sessions", String.valueOf(d.sessions)}, {"vs " + d.prevName, change(d)}};
        for (int i = 0; i < 4; i++) {
            float x = 16 + (i % 2) * 106, y = 248 + (i / 2) * 46; round(c, x, y, x + 102, y + 40, 10, p.surface);
            text(c, tiles[i][0], x + 9, y + 15, p.muted, 9.5f, false); text(c, tiles[i][1], x + 9, y + 32, i == 3 ? p.accent : p.text, 14, true);
        }
        float h = para(c, d.personality, 16, 348, 208, p.muted, 11, false);
        para(c, d.comparison.isEmpty() ? "" : "Sessions covered " + km(d.km) + ". " + d.comparison, 16, 350 + h, 208, p.muted, 11, false);
        footer(c, p.accent, p.muted, p.line);
    }

    // B: a magazine page: one headline fact in a blue block, the rest set clean beneath it.
    private static void editorial(Canvas c, Data d, Pal p, boolean dark) {
        c.drawColor(p.bg); int blue = Color.rgb(26, 115, 232), onBlue = Color.WHITE, onBlueMuted = Color.rgb(210, 227, 252);
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG); bp.setColor(blue); Path blk = new Path();
        blk.addRoundRect(new RectF(0, 0, W, 196 * U), new float[]{0, 0, 0, 0, 22 * U, 22 * U, 22 * U, 22 * U}, Path.Direction.CW); c.drawPath(blk, bp);
        spaced(c, "KADAMM · " + d.label, 16, 30, onBlueMuted, 10, false);
        boolean useKm = d.km >= 1;
        text(c, useKm ? "You covered" : "You took", 16, 70, onBlue, 15, false);
        text(c, useKm ? km(d.km) : compact(d.steps), 16, 122, onBlue, 50, true);
        para(c, useKm ? (d.comparison.isEmpty() ? "in your Kadamm sessions." : "in sessions. " + d.comparison) : "steps, every one counted.", 16, 134, 208, onBlueMuted, 12, false);
        String[][] g = {{compact(d.steps), "steps"}, {String.valueOf(d.goalDays), "goal days"}, {String.valueOf(d.streak), d.streak == 1 ? "day streak" : "day streak, longest"}, {change(d), "vs " + d.prevName}};
        for (int i = 0; i < 4; i++) {
            float x = 16 + (i % 2) * 108, y = 236 + (i / 2) * 58;
            text(c, g[i][0], x, y, i == 3 ? p.accent : p.text, 24, true); text(c, g[i][1], x, y + 16, p.muted, 11, false);
        }
        Paint lp = new Paint(); lp.setColor(p.line); lp.setStrokeWidth(Math.max(1, U * .4f)); c.drawLine(16 * U, 330 * U, 224 * U, 330 * U, lp);
        float h = para(c, d.personality, 16, 338, 208, p.muted, 11, false);
        String bestLine = d.year ? (d.bestGroup >= 0 ? "Best month: " + d.seriesLabels[d.bestGroup] + "." : "") : (d.bestIndex >= 0 ? "Best day: " + d.bestText + ", " + String.format(Locale.US, "%,d", d.bestSteps) + " steps." : "");
        para(c, bestLine, 16, 342 + h, 208, p.muted, 11, false);
        footer(c, p.accent, p.muted, p.line);
    }

    // C: each week (or month) as a capsule like the one in the Kadamm logo, filled by its steps.
    private static void capsule(Canvas c, Data d, Pal p, boolean dark) {
        int bg = dark ? p.bg : Color.rgb(26, 115, 232), ink = Color.WHITE, soft = dark ? p.muted : Color.rgb(210, 227, 252);
        int track = dark ? p.raised : alpha(Color.WHITE, .2f), fill = dark ? p.accent : Color.WHITE, mark = dark ? p.accent2 : Color.rgb(11, 11, 13);
        c.drawColor(bg);
        spaced(c, d.label, 16, 30, soft, 10, false);
        int n = d.groups.length; String[] words = {"Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Eleven", "Twelve"};
        String head = d.year ? "Twelve months, twelve capsules." : (n <= 12 ? words[n] : String.valueOf(n)) + " weeks, " + (n <= 12 ? words[n].toLowerCase(Locale.US) : String.valueOf(n)) + " capsules.";
        float hh = para(c, head, 16, 42, 208, ink, 24, true);
        long max = 1; for (long v : d.groups) max = Math.max(max, v);
        float top = 50 + hh, avail = 300 - top, rowH = Math.min(30, avail / Math.max(1, n)), capH = Math.min(20, rowH * .7f);
        for (int i = 0; i < n; i++) {
            float y = top + i * rowH, cy = y + capH / 2;
            text(c, d.year ? d.groupLabels[i] : "Week " + (i + 1), 16, cy + 3.5f, soft, d.year ? 9.5f : 10.5f, false);
            float l = 56, r = 182; round(c, l, y, r, y + capH, capH / 2, track);
            float w = Math.max(capH, (r - l) * d.groups[i] / (float) max); round(c, l, y, l + w, y + capH, capH / 2, fill);
            if (i == d.bestGroup) { Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG); dot.setColor(mark); c.drawCircle((l + w - capH / 2) * U, cy * U, capH * .16f * U, dot); }
            textRight(c, compact(d.groups[i]), 224, cy + 3.5f, ink, d.year ? 9.5f : 10.5f, true);
        }
        float by = 330;
        text(c, "Total", 16, by, soft, 10, false); text(c, d.year ? big(d.steps) : String.format(Locale.US, "%,d", d.steps), 16, by + 20, ink, d.year && d.steps >= 1_000_000 ? 16 : 20, true);
        textRight(c, d.year ? "Best month" : "Best week", 224, by, soft, 10, false);
        textRight(c, d.bestGroup >= 0 ? (d.year ? d.groupLabels[d.bestGroup] : "Week " + (d.bestGroup + 1)) : "—", 224, by + 20, ink, 20, true);
        para(c, d.goalDays + " goal days · " + km(d.km) + " in " + d.sessions + (d.sessions == 1 ? " session" : " sessions") + " · " + change(d) + " vs " + d.prevName, 16, by + 32, 208, soft, 10.5f, false);
        footer(c, ink, soft, dark ? p.line : alpha(Color.WHITE, .25f));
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
