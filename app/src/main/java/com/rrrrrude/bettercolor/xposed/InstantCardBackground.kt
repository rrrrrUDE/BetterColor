package com.rrrrrude.bettercolor.xposed

import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting.LiveAlert
import java.lang.reflect.Method
import java.util.WeakHashMap

internal class InstantCardBackground(
    private val hooks: CardBackgroundHooks,
    private val onCardDrawn: (View) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val originalAlphas = WeakHashMap<Drawable, Int>()
    private val alphaSetters = mutableSetOf<Method>()
    private var closed = false
    private val refresh = Runnable {
        val enabled = hooks.isEnabled(LiveAlert)
        val backgrounds = synchronized(originalAlphas) { originalAlphas.toList() }
        for ((background, original) in backgrounds) {
            applyAlpha(background, original, enabled)
        }
    }
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == LiveAlert.key) {
            main.removeCallbacks(refresh)
            main.post(refresh)
        }
    }

    init {
        hooks.preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    fun install(loader: ClassLoader): Boolean {
        val container = hooks.findClass(loader, "com.oplus.systemui.plugins.seedling.card.ui.view.InstantContainer")
            ?: return false
        val viewRootManager = hooks.findClass(loader, "com.oplus.view.ViewRootManager") ?: return false
        // BackgroundUtils.b installs the stock material or solid drawable after the card is laid out.
        return hooks.intercept(loader, "p5.e", "b", Context::class.java, View::class.java, viewRootManager) { chain ->
            val result = chain.proceed()
            val view = chain.getArg(1) as? View
            if (view != null && container.isInstance(view.parent)) view.background?.let(::bind)
            if (view != null) onCardDrawn(view)
            result
        }
    }

    private fun bind(background: Drawable) {
        val setter = background.javaClass.getMethod("setAlpha", Int::class.javaPrimitiveType!!)
        if (setter !in alphaSetters) {
            val installed = hooks.intercept(setter) { chain ->
                val drawable = chain.thisObject as Drawable
                val requested = chain.getArg(0) as Int
                val tracked = synchronized(originalAlphas) { originalAlphas.replace(drawable, requested) != null }
                if (tracked && hooks.isEnabled(LiveAlert)) chain.proceed(arrayOf(translucentAlpha(requested)))
                else chain.proceed()
            }
            if (!installed) return
            alphaSetters.add(setter)
        }
        val original = synchronized(originalAlphas) {
            if (closed) return
            originalAlphas.getOrPut(background) { background.alpha }
        }
        applyAlpha(background, original, hooks.isEnabled(LiveAlert))
    }

    private fun applyAlpha(background: Drawable, original: Int, enabled: Boolean) {
        val expected = if (enabled) translucentAlpha(original) else original
        if (background.alpha != expected) background.alpha = original
    }

    fun close() {
        hooks.preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        main.removeCallbacks(refresh)
        val backgrounds = synchronized(originalAlphas) {
            closed = true
            originalAlphas.toList().also { originalAlphas.clear() }
        }
        val restore = Runnable {
            for ((background, original) in backgrounds) {
                if (background.alpha == translucentAlpha(original)) background.alpha = original
            }
        }
        if (Looper.myLooper() == main.looper) restore.run() else main.post(restore)
    }
}
