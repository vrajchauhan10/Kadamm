package com.stride.run;

import android.content.Context;
import android.graphics.Typeface;

/** Outfit for the pages and charts that still draw with Android views (Compose pages use glass/Theme.kt). */
public final class Fonts {
    private Fonts() {}
    private static Typeface regular = Typeface.DEFAULT, bold = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static void load(Context c) {
        // Android 8 can't set a variable font's weight from a resource and would show its thinnest, so it's set on a copy.
        if (android.os.Build.VERSION.SDK_INT < 28) {
            java.io.File f = new java.io.File(c.getCodeCacheDir(), "outfit.ttf");
            try (java.io.InputStream in = c.getResources().openRawResource(R.font.outfit)) {
                java.nio.file.Files.copy(in, f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Typeface r = new Typeface.Builder(f).setFontVariationSettings("'wght' 400").build(), b = new Typeface.Builder(f).setFontVariationSettings("'wght' 600").build();
                if (r != null && b != null) { regular = r; bold = b; }
            } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("Kadamm", "font not loaded, using the phone's", e); }
            return;
        }
        try { regular = c.getResources().getFont(R.font.outfit_regular); bold = c.getResources().getFont(R.font.outfit_semibold); }
        catch (RuntimeException e) { android.util.Log.w("Kadamm", "font not loaded, using the phone's", e); }
    }
    public static Typeface regular() { return regular; }
    public static Typeface bold() { return bold; }
}
