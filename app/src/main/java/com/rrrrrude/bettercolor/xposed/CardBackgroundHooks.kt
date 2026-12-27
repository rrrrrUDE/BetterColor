package com.rrrrrude.bettercolor.xposed

import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.util.Log
import android.view.View
import com.rrrrrude.bettercolor.data.AnimationLevel
import com.rrrrrude.bettercolor.data.FeatureSetting
import io.github.libxposed.api.XposedInterface
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.WeakHashMap
import kotlin.math.roundToInt

internal class CardBackgroundHooks(private val module: BetterColorModule, systemUiLoader: ClassLoader) {
    private data class PlainBackground(
        val view: WeakReference<View>,
        val feature: FeatureSetting,
        val additionalFeature: FeatureSetting?,
    )

    val preferences = module.getRemotePreferences(FeatureSetting.GROUP)
    @Volatile private var enabledFeatures: Set<FeatureSetting> = emptySet()
    private val enabledFeaturesLock = Any()
    val animationLevel = runCatching {
        Class.forName(
            "com.oplusos.systemui.common.util.ScrimUtil", false, systemUiLoader,
        ).getDeclaredMethod("getAnimLevel").invoke(null) as Int
    }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to read the SystemUI animation level", it) }
        .getOrNull()
    private val canChangeBackgrounds = animationLevel != null && animationLevel != AnimationLevel.LOW
    private val backgrounds = WeakHashMap<View, Unit>()
    private val plainBackgrounds = WeakHashMap<Drawable, PlainBackground>()
    private val preferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        val changed = FeatureSetting.entries.filter { key == null || it.key == key }
        if (changed.isNotEmpty()) {
            synchronized(enabledFeaturesLock) {
                enabledFeatures = if (key == null) {
                    readEnabledFeatures()
                } else {
                    val feature = changed.single()
                    if (preferences.getBoolean(feature.key, false)) enabledFeatures + feature
                    else enabledFeatures - feature
                }
            }
            if (key == null || changed.any { it.requiresCardAnimation }) invalidateBackgrounds()
        }
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        synchronized(enabledFeaturesLock) { enabledFeatures = readEnabledFeatures() }
        if (canChangeBackgrounds) {
            for (type in listOf(GradientDrawable::class.java, LayerDrawable::class.java)) {
                intercept(type.getDeclaredMethod("draw", Canvas::class.java)) { chain ->
                    val drawable = chain.thisObject as Drawable
                    val background = synchronized(plainBackgrounds) { plainBackgrounds[drawable] }
                    val view = background?.view?.get()
                    if (background != null && view?.isAttachedToWindow == true && view.background === drawable &&
                        (isEnabled(background.feature) || background.additionalFeature?.let(::isEnabled) == true)
                    ) {
                        drawTranslucentBackground(chain.getArg(0) as Canvas, chain::proceed, drawable.bounds)
                    } else {
                        chain.proceed()
                    }
                }
            }
        }
    }

    fun isEnabled(feature: FeatureSetting): Boolean =
        feature in enabledFeatures && (!feature.requiresCardAnimation || canChangeBackgrounds)

    private fun readEnabledFeatures(): Set<FeatureSetting> =
        FeatureSetting.entries.filterTo(mutableSetOf()) { preferences.getBoolean(it.key, false) }

    fun track(view: View) {
        synchronized(backgrounds) { backgrounds[view] = Unit }
    }

    fun trackPlainBackground(view: View, feature: FeatureSetting, additionalFeature: FeatureSetting? = null) {
        if (!canChangeBackgrounds) return
        val drawable = view.background ?: return
        // The OEM blur drawable owns its opacity and compositor state during transitions.
        if (drawable.javaClass != GradientDrawable::class.java && drawable.javaClass != LayerDrawable::class.java) return
        track(view)
        synchronized(plainBackgrounds) {
            val previous = plainBackgrounds[drawable]
            if (previous == null || previous.view.get() !== view ||
                previous.feature != feature || previous.additionalFeature != additionalFeature
            ) {
                plainBackgrounds[drawable] = PlainBackground(WeakReference(view), feature, additionalFeature)
            }
        }
    }

    fun close() {
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        synchronized(plainBackgrounds) { plainBackgrounds.clear() }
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

internal inline fun drawTranslucentBackground(canvas: Canvas, draw: () -> Any?, bounds: Rect? = null): Any? {
    val alpha = (255 * CARD_BACKGROUND_ALPHA).toInt()
    val layer = if (bounds == null) {
        canvas.saveLayerAlpha(null, alpha)
    } else {
        canvas.saveLayerAlpha(
            bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), alpha,
        )
    }
    return try {
        draw()
    } finally {
        canvas.restoreToCount(layer)
    }
}
