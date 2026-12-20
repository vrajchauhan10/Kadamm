package com.stride.run;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

/**
 * Results that are slow to work out (each session's analysis, places explored, records) saved to the app's cache, so
 * they survive the app being closed instead of being recomputed on every start. Each entry carries a signature of
 * what it was worked out from, plus the app version; anything that doesn't match is simply worked out again.
 * Android may clear the cache at any time, which only means one slower start.
 */
final class DiskCache {
    private DiskCache() {}
    private static File dir(Context c, String group) { File d = new File(c.getCacheDir(), "kc/" + group); d.mkdirs(); return d; }
    private static String version(Context c) { try { android.content.pm.PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0); return String.valueOf(android.os.Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode); } catch (Exception e) { return "0"; } }
    private static String ver;

    @SuppressWarnings("unchecked")
    static <T> T get(Context c, String group, String name, String sig) {
        File f = new File(dir(c, group), name); if (!f.exists()) return null;
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(new FileInputStream(f)))) {
            String s = (String) in.readObject(); if (!s.equals(full(c, sig))) return null; return (T) in.readObject();
        } catch (Throwable e) { f.delete(); return null; }
    }
    static void put(Context c, String group, String name, String sig, java.io.Serializable value) {
        File f = new File(dir(c, group), name), tmp = new File(f.getPath() + ".tmp");
        try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))) {
            out.writeObject(full(c, sig)); out.writeObject(value);
        } catch (Throwable e) { tmp.delete(); return; }
        if (!tmp.renameTo(f)) tmp.delete();
    }
    private static String full(Context c, String sig) { if (ver == null) ver = version(c); return ver + "|" + sig; }
}
