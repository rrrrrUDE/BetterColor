package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.util.Log
import com.rrrrrude.bettercolor.data.LauncherAnimationSettings

internal class LauncherAnimationDuration(
    private val module: BetterColorModule,
    private val preferences: SharedPreferences,
) {
    @Volatile private var duration = LauncherAnimationSettings.read(preferences).durationScale
    @Volatile private var failed = false
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == LauncherAnimationSettings.DURATION_KEY) {
            duration = LauncherAnimationSettings.read(preferences).durationScale
        }
    }

    fun install(loader: ClassLoader) {
        runCatching {
            val type = loader.loadClass("com.android.quickstep.util.animation.CustomRectFSpringAnim")
            val setParameters = type.declaredMethods.single { it.name == "setAnimParamByType" && it.parameterCount == 1 }
            val update = type.getDeclaredMethod("updateSpringParam").apply { isAccessible = true }
            val fields = listOf("mCenterX", "mRectY", "mWidth", "mRadio", "mRectRadius", "mAlpha").map {
                type.getDeclaredField("${it}Stiffness").apply { isAccessible = true }
            }
            module.hook(setParameters).setId("launcher-animation-duration").intercept { chain ->
                val result = chain.proceed()
                val scale = duration
                // Follow-the-finger motion must not be slowed by playback duration.
                if (failed || scale == 1f || (chain.getArg(0) as? Enum<*>)?.name == "GESTURE_TO_DRAG") {
                    return@intercept result
                }
                val instance = chain.thisObject
                val originals = fields.map { it.getFloat(instance) }
                runCatching {
                    val adjusted = originals.map { original ->
                        (original / (scale * scale)).also { check(it.isFinite() && it > 0f) }
                    }
                    fields.forEachIndexed { index, field -> field.setFloat(instance, adjusted[index]) }
                    update.invoke(instance)
                }.onFailure { error ->
                    failed = true
                    fields.forEachIndexed { index, field -> field.setFloat(instance, originals[index]) }
                    runCatching { update.invoke(instance) }
                        .onFailure { module.log(Log.WARN, "BetterColor", "Unable to restore Launcher duration", it) }
                    module.log(Log.WARN, "BetterColor", "Unable to apply Launcher duration", error)
                }
                result
            }
            preferences.registerOnSharedPreferenceChangeListener(listener)
        }.onFailure {
            module.log(Log.WARN, "BetterColor", "Unable to install Launcher duration", it)
        }
    }

    fun close() = preferences.unregisterOnSharedPreferenceChangeListener(listener)
}
