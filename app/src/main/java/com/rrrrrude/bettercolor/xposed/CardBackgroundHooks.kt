package com.rrrrrude.bettercolor.xposed

import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import com.rrrrrude.bettercolor.data.AnimationLevel
import com.rrrrrude.bettercolor.data.FeatureSetting
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.WeakHashMap
import kotlin.math.roundToInt

internal class CardBackgroundHooks(private val module: BetterColorModule, systemUiLoader: ClassLoader) {
    val preferences = module.getRemotePreferences(FeatureSetting.GROUP)
    private val canChangeBackgrounds = runCatching {
        val level = Class.forName(
            "com.oplusos.systemui.common.util.ScrimUtil", false, systemUiLoader,
        ).getDeclaredMethod("getAnimLevel").invoke(null) as Int
        level != AnimationLevel.LOW
    }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to read the SystemUI animation level", it) }
        .getOrDefault(false)
    private val backgrounds = WeakHashMap<View, Unit>()
    // Keep the last platform alpha so a toggle can restore stock rendering.
    private val drawableAlphas = WeakHashMap<Drawable, Int>()
    private val preferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || FeatureSetting.entries.any { it.requiresCardAnimation && it.key == key }) {
            invalidateBackgrounds()
        }
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    fun isEnabled(feature: FeatureSetting): Boolean =
        canChangeBackgrounds && preferences.getBoolean(feature.key, false)

    fun track(view: View) {
        synchronized(backgrounds) { backgrounds[view] = Unit }
    }

    fun setBackgroundOpacity(view: View, enabled: Boolean) {
        val drawable = view.background ?: return
        val alpha = drawable.alpha
        val previous = drawableAlphas[drawable]
        val original = if (previous != null && alpha == translucentAlpha(previous)) previous else alpha
        val target = if (enabled) {
            drawableAlphas[drawable] = original
            translucentAlpha(original)
        } else {
            drawableAlphas.remove(drawable)
            original
        }
        if (alpha != target) drawable.alpha = target
    }

    fun close() {
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        val restore = Runnable {
            drawableAlphas.forEach { (drawable, original) ->
                if (drawable.alpha == translucentAlpha(original)) drawable.alpha = original
            }
            drawableAlphas.clear()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) restore.run()
        else Handler(Looper.getMainLooper()).post(restore)
        invalidateBackgrounds()
    }

    private fun invalidateBackgrounds() {
        val views = synchronized(backgrounds) { backgrounds.keys.toList() }
        views.forEach(View::postInvalidate)
    }

    fun findClass(loader: ClassLoader, name: String): Class<*>? = runCatching {
        Class.forName(name, false, loader)
    }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to find $name", it) }.getOrNull()

    fun findField(owner: Class<*>, name: String): Field? = runCatching {
        owner.getDeclaredField(name).apply { isAccessible = true }
    }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to find ${owner.name}.$name", it) }.getOrNull()

    fun intercept(
        loader: ClassLoader,
        owner: String,
        method: String,
        vararg parameters: Class<*>,
        hooker: XposedInterface.Hooker,
    ): Boolean = runCatching {
        val target = Class.forName(owner, false, loader).getDeclaredMethod(method, *parameters)
        module.hook(target).setId("$owner#$method").intercept(hooker)
        true
    }.getOrElse {
        module.log(Log.WARN, "BetterColor", "Unable to hook $owner.$method", it)
        false
    }

    fun intercept(method: Method, hooker: XposedInterface.Hooker): Boolean = runCatching {
        module.hook(method).setId("${method.declaringClass.name}#${method.name}").intercept(hooker)
        true
    }.getOrElse {
        module.log(Log.WARN, "BetterColor", "Unable to hook $method", it)
        false
    }
}

internal const val CARD_BACKGROUND_ALPHA = 0.65f

internal fun translucentAlpha(alpha: Int): Int = (alpha * CARD_BACKGROUND_ALPHA).roundToInt()

internal inline fun drawTranslucentBackground(canvas: Canvas, draw: () -> Any?): Any? {
    val alpha = (255 * CARD_BACKGROUND_ALPHA).toInt()
    val layer = canvas.saveLayerAlpha(null, alpha)
    return try {
        draw()
    } finally {
        canvas.restoreToCount(layer)
    }
}
