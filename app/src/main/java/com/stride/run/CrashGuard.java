package com.stride.run;

import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The same safety net on every phone, whatever its maker or Android version. Every unexpected error is saved as a
 * report with the phone's make, model and Android version, so a problem on one maker's phone can be found and fixed.
 * An error while handling a tap or drawing a screen doesn't close the app: the screen is drawn again and the
 * report is kept. Errors while the app or a screen is starting, or several in quick succession, still close it as
 * usual (recovering from those would leave a blank screen).
 */
public final class CrashGuard extends Application implements androidx.work.Configuration.Provider {
    /** WorkManager starts when first needed, not at every launch, and numbers its jobs away from {@link DriveSync}'s. */
    @Override public androidx.work.Configuration getWorkManagerConfiguration() { return new androidx.work.Configuration.Builder().setJobSchedulerJobIdRange(100000, 200000).build(); }
    /** Set by the screen that can recover (MainActivity): called on the main thread after an error it can survive. */
    static volatile Runnable recover;
    private static Context app;
    private static long[] recent = new long[3];

    @Override public void onCreate() { super.onCreate(); install(this); Fonts.load(this); Sessions.preload(this); }

    static void install(Context c) {
        if (app != null) return; app = c.getApplicationContext();
        Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> { record(e, "closed (" + t.getName() + ")"); if (prev != null) prev.uncaughtException(t, e); });
        new Handler(Looper.getMainLooper()).post(() -> {
            while (true) {
                try { Looper.loop(); return; }
                catch (Throwable e) {
                    if (!survivable(e)) throw e;
                    record(e, "recovered");
                    Runnable r = recover;
                    if (r != null) try { r.run(); } catch (Throwable again) { record(again, "closed (recovery failed)"); throw e; }
                }
            }
        });
    }

    /** True for an error in a tap or a redraw of a screen that is already showing, at most 3 in 30 seconds. */
    private static boolean survivable(Throwable e) {
        if (recover == null || e instanceof OutOfMemoryError) return false;
        StringWriter w = new StringWriter(); e.printStackTrace(new PrintWriter(w)); String s = w.toString();
        if (s.contains("performLaunchActivity") || s.contains("handleBindApplication") || s.contains("handleCreateService")
            || s.contains("handleReceiver") || s.contains("performResumeActivity") || s.contains("handleStartActivity")) return false;
        long now = System.currentTimeMillis();
        synchronized (CrashGuard.class) { System.arraycopy(recent, 1, recent, 0, 2); recent[2] = now; return now - recent[0] > 30000; }
    }

    static File file(Context c) { return new File(c.getFilesDir(), "problem-report.txt"); }

    /** Saves the latest report (the previous one is replaced). */
    static void record(Throwable e, String what) {
        Context c = app; if (c == null || e == null) return;
        try {
            StringWriter w = new StringWriter(); e.printStackTrace(new PrintWriter(w));
            String body = "Kadamm " + version(c) + " · " + what + " · " + new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date()) + "\n"
                + "Phone: " + Build.MANUFACTURER + " " + Build.MODEL + " (" + Build.DEVICE + ")\n"
                + "Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ") · " + Build.DISPLAY + "\n\n" + w;
            if (body.length() > 12000) body = body.substring(0, 12000);
            android.util.Log.e("KadammProblem", body);   // also in the log, so it can be read over USB
            try (FileOutputStream o = new FileOutputStream(file(c))) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            c.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).edit().putLong("problemAt", System.currentTimeMillis()).commit();
        } catch (Throwable ignored) {}
    }

    /** The saved report, or null. */
    static String report(Context c) {
        try { File f = file(c); if (!f.exists()) return null; return new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); } catch (Throwable e) { return null; }
    }

    private static String version(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; } }
}
