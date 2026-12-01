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
    @Override public void onReceive(Context c, Intent i) {
        String period = i.getStringExtra("period"); if (period == null) return;
        PendingResult r = goAsync();
        new Thread(() -> {
            try {
                VehicleSteps.importLedger(c); Wrap.Data d = Wrap.of(c, period); java.io.File dir = new java.io.File(c.getCacheDir(), "wrap-preview"); dir.mkdirs();
                for (int s = 0; s < Wrap.STYLES.length; s++) for (int k = 0; k < 2; k++) {
                    android.graphics.Bitmap b = Wrap.render(c, d, s, k == 1);
                    try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(dir, period + "-" + s + (k == 1 ? "-dark" : "-light") + ".png"))) { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
                    b.recycle();
                }
            } catch (Exception ex) { android.util.Log.w("KadammWrap", "preview failed", ex); } finally { r.finish(); }
        }).start();
    }
}
