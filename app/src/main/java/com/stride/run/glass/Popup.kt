package com.stride.run.glass

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.content.DialogInterface
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.TextView
import androidx.annotation.RequiresApi
import com.stride.run.Fonts
import com.stride.run.R

/**
 * Glass for pop-ups that are windows of their own (confirmations, lists, pickers, bottom sheets). Haze can't see through
 * to another window, and vivo says it blurs behind windows but doesn't, so the page itself is blurred while a pop-up is
 * open (Android 12+). Without blur the glass is nearly solid instead.
 */
object GlassPopup {
    private val RISKY = Regex("^(delete|remove|discard|erase|clear|reset|sign out|replace|stop)\\b", RegexOption.IGNORE_CASE)

    @JvmStatic fun theme(dark: Boolean) = if (dark) R.style.KadammPopup_Dark else R.style.KadammPopup_Light

    /** The glass itself. Call it before the pop-up shows. */
    @JvmStatic fun <T : Dialog> glass(d: T, dark: Boolean): T { d.window?.let { pane(it, dark) }; return d }

    private fun pane(w: Window, dark: Boolean) {
        val c = w.context; val m = c.resources.displayMetrics
        val page = owner(c)?.findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0)
        val blur = page != null && Build.VERSION.SDK_INT >= 31 && !c.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).getBoolean("reduceBlur", false)
        w.setBackgroundDrawable(GlassDrawable(dark, 28 * m.density, m.density, Tone.Steps, if (blur) GlassDrawable.Kind.Blurred else GlassDrawable.Kind.Solid))
        if (blur && Build.VERSION.SDK_INT >= 31) blurWhileOpen(w.decorView, page!!, m.density)
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); w.setDimAmount(if (dark) .38f else .08f)
    }

    private fun owner(c: Context): Activity? = generateSequence(c) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()

    private var open = 0
    /** Follows the window, not a dismiss listener, which callers replace with their own. One pop-up may open another. */
    @RequiresApi(31) private fun blurWhileOpen(popup: View, page: View, dp: Float) {
        val still = !ValueAnimator.areAnimatorsEnabled()
        fun to(from: Float, end: Float) {
            fun set(r: Float) = page.setRenderEffect(if (r < .5f) null else RenderEffect.createBlurEffect(r * dp, r * dp, Shader.TileMode.CLAMP))
            (page.getTag(R.id.popup_blur) as? ValueAnimator)?.cancel(); if (still) { set(end); return }
            page.setTag(R.id.popup_blur, ValueAnimator.ofFloat(from, end).apply { duration = 220; interpolator = DecelerateInterpolator(); addUpdateListener { set(it.animatedValue as Float) }; start() })
        }
        popup.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { if (open++ == 0) to(0f, 14f) }
            override fun onViewDetachedFromWindow(v: View) { if (--open == 0) to(14f, 0f) }
        })
    }

    /** A sheet that floats just above the bottom edge, like the dock. Call it after setContentView. */
    @JvmStatic fun sheet(d: Dialog, dark: Boolean) {
        val w = d.window ?: return; val m = w.context.resources.displayMetrics; pane(w, dark)
        w.setGravity(Gravity.BOTTOM); w.setLayout(minOf(m.widthPixels - (20 * m.density).toInt(), (520 * m.density).toInt()), ViewGroup.LayoutParams.WRAP_CONTENT)
        w.attributes = w.attributes.apply { y = (10 * m.density).toInt() }; w.setWindowAnimations(android.R.style.Animation_InputMethod)
    }

    /** A confirmation or list: glass, Outfit, and its main button as a pill, red when it destroys something. */
    @JvmStatic fun alert(d: AlertDialog, dark: Boolean) {
        d.create(); glass(d, dark); val c = d.context; val m = c.resources.displayMetrics; val dp = m.density
        d.window?.setLayout(minOf(m.widthPixels - (40 * dp).toInt(), (420 * dp).toInt()), ViewGroup.LayoutParams.WRAP_CONTENT)
        d.findViewById<TextView>(c.resources.getIdentifier("alertTitle", "id", "android"))?.apply { typeface = Fonts.bold(); textSize = 20f; setTextColor(ViewColors.text(dark)); maxLines = 3; isSingleLine = false }
        d.findViewById<TextView>(android.R.id.message)?.apply { typeface = Fonts.regular(); textSize = 14.5f; setTextColor(ViewColors.muted(dark)); setLineSpacing(0f, 1.12f) }
        for (which in intArrayOf(DialogInterface.BUTTON_NEUTRAL, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_POSITIVE)) pill(d.getButton(which) ?: continue, which == DialogInterface.BUTTON_POSITIVE, dark, dp)
    }

    private fun pill(b: Button, main: Boolean, dark: Boolean, dp: Float) {
        val text = ViewColors.text(dark); val risky = main && RISKY.containsMatchIn(b.text)
        val fill = if (!main) Color.argb(if (dark) 30 else 18, Color.red(text), Color.green(text), Color.blue(text)) else if (risky) ViewColors.bad(dark) else ViewColors.metric(dark, Tone.Steps)
        val shape = { c: Int -> GradientDrawable().apply { cornerRadius = 24 * dp; setColor(c) } }
        b.isAllCaps = false; b.typeface = Fonts.bold(); b.textSize = 14.5f; b.letterSpacing = 0f; b.setTextColor(if (main) ViewColors.accentOn(dark) else text); b.stateListAnimator = null
        b.background = RippleDrawable(ColorStateList.valueOf(0x33808080), shape(fill), shape(Color.WHITE)); b.minHeight = (48 * dp).toInt(); b.minimumHeight = b.minHeight; b.setPadding((20 * dp).toInt(), 0, (20 * dp).toInt(), 0)
        (b.layoutParams as? ViewGroup.MarginLayoutParams)?.let { it.marginStart = (8 * dp).toInt(); it.topMargin = 0; it.bottomMargin = 0; b.layoutParams = it }
        // Android's button row is only as tall as its own flat buttons.
        (b.parent as? ViewGroup)?.let { it.setPadding(it.paddingLeft, (6 * dp).toInt(), it.paddingRight, (14 * dp).toInt()); it.layoutParams = it.layoutParams.apply { height = ViewGroup.LayoutParams.WRAP_CONTENT } }
    }
}
