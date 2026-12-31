package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.util.Log
import com.rrrrrude.bettercolor.data.HyperOsLauncherCurves
import com.rrrrrude.bettercolor.data.LauncherAnimationChannel
import com.rrrrrude.bettercolor.data.LauncherAnimationScene
import com.rrrrrude.bettercolor.data.LauncherAnimationSettings
import com.rrrrrude.bettercolor.data.LauncherCurveMode
import java.lang.reflect.Field

internal class LauncherAnimationCurves(
    private val module: BetterColorModule,
    private val preferences: SharedPreferences,
) {
    private data class ChannelFields(val stiffness: Field, val damping: Field)
    @Volatile private var settings = LauncherAnimationSettings.read(preferences)
    @Volatile private var failed = false
    private val sources = LauncherAnimationSources(module)
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key.startsWith(LauncherAnimationSettings.PREFIX)) {
            runCatching { LauncherAnimationSettings.read(preferences) }
                .onSuccess { settings = it }
                .onFailure { module.log(Log.WARN, "BetterColor", "Unable to read Launcher curves", it) }
        }
    }

    fun install(loader: ClassLoader) {
        runCatching {
            val type = loader.loadClass("com.android.quickstep.util.animation.CustomRectFSpringAnim")
            val setParameters = type.declaredMethods.single { it.name == "setAnimParamByType" && it.parameterCount == 1 }
            val update = type.getDeclaredMethod("updateSpringParam").apply { isAccessible = true }
            val rateStiffness = type.getDeclaredMethod("getRateStiffness", Float::class.javaPrimitiveType)
                .apply { isAccessible = true }
            val getType = type.getDeclaredMethod("getMAnimType")
            val isRunning = type.getDeclaredMethod("isRunning")
            val fields = LauncherAnimationChannel.entries.associateWith { channel ->
                ChannelFields(
                    type.getDeclaredField("${channel.fieldPrefix}Stiffness").apply { isAccessible = true },
                    type.getDeclaredField("${channel.fieldPrefix}Damping").apply { isAccessible = true },
                )
            }
            module.hook(setParameters).setId("launcher-animation-curves").intercept { chain ->
                val result = chain.proceed()
                val sceneName = (chain.getArg(0) as? Enum<*>)?.name
                val scene = sceneName?.let { LauncherAnimationScene.resolve(it, sources.source(chain.thisObject)) }
                    ?: return@intercept result
                val config = settings
                val mode = config.mode
                val duration = if (scene == LauncherAnimationScene.GestureInterrupt) 1f else config.durationScale
                if (failed || mode == LauncherCurveMode.System && duration == 1f) return@intercept result
                val instance = chain.thisObject
                val originals = fields.mapValues { (_, pair) ->
                    pair.stiffness.getFloat(instance) to pair.damping.getFloat(instance)
                }
                runCatching {
                    val adjusted = fields.mapValues { (channel, _) ->
                        val original = originals.getValue(channel)
                        val preset = if (mode == LauncherCurveMode.HyperOS) HyperOsLauncherCurves.spring(scene, channel) else null
                        val requestedStiffness = preset?.stiffness ?: config.value(scene, channel, true)
                        val requestedDamping = preset?.damping ?: config.value(scene, channel, false)
                        val stiffness = if (mode != LauncherCurveMode.System && requestedStiffness > 0f) {
                            if (scene == LauncherAnimationScene.GestureInterrupt) requestedStiffness
                            else rateStiffness.invoke(instance, requestedStiffness) as Float
                        } else {
                            original.first
                        }
                        val damping = if (mode != LauncherCurveMode.System && requestedDamping > 0f) requestedDamping else original.second
                        val scaledStiffness = stiffness / (duration * duration)
                        check(scaledStiffness.isFinite() && scaledStiffness > 0f && damping.isFinite() && damping > 0f)
                        scaledStiffness to damping
                    }
                    for ((channel, pair) in fields) {
                        val values = adjusted.getValue(channel)
                        pair.stiffness.setFloat(instance, values.first)
                        pair.damping.setFloat(instance, values.second)
                    }
                    update.invoke(instance)
                }.onFailure { error ->
                    failed = true
                    for ((channel, pair) in fields) {
                        val values = originals.getValue(channel)
                        pair.stiffness.setFloat(instance, values.first)
                        pair.damping.setFloat(instance, values.second)
                    }
                    runCatching { update.invoke(instance) }
                        .onFailure { module.log(Log.WARN, "BetterColor", "Unable to restore Launcher curves", it) }
                    module.log(Log.WARN, "BetterColor", "Unable to apply Launcher curves", error)
                }
                result
            }
            sources.install(loader, type) { instance ->
                if (isRunning.invoke(instance) != true) {
                    setParameters.invoke(instance, getType.invoke(instance))
                }
            }
            preferences.registerOnSharedPreferenceChangeListener(listener)
        }.onFailure {
            module.log(Log.WARN, "BetterColor", "Unable to install Launcher animation curves", it)
        }
    }

    fun close() {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
        sources.clear()
    }
}
