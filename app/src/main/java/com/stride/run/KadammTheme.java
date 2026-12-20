package com.stride.run;

import android.content.Context;
import android.content.res.Configuration;
import com.stride.run.glass.Tone;
import com.stride.run.glass.ViewColors;

/** Shared semantic palette for the native Kadamm UI. */
final class KadammTheme {
    final boolean dark;
    final int background, surface, surfaceRaised, accent, accentSecondary, accentOn, text, textMuted, border, focus, positive, warning, critical;

    private KadammTheme(boolean dark) {
        this.dark=dark;
        // Everything comes from glass/Tokens.kt, so old and new pages change together.
        background=ViewColors.background(dark);surface=ViewColors.surface(dark);surfaceRaised=ViewColors.raised(dark);border=ViewColors.border(dark);
        accent=ViewColors.metric(dark,Tone.Steps);accentSecondary=ViewColors.metric(dark,Tone.Sleep);accentOn=ViewColors.accentOn(dark);focus=accent;
        text=ViewColors.text(dark);textMuted=ViewColors.muted(dark);positive=ViewColors.good(dark);warning=ViewColors.warning(dark);critical=ViewColors.bad(dark);
    }
    static KadammTheme resolve(Context context,String mode){
        boolean dark="dark".equals(mode);
        if("system".equals(mode)||mode==null){int ui=context.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK;dark=ui==Configuration.UI_MODE_NIGHT_YES;}
        return new KadammTheme(dark);
    }
}
