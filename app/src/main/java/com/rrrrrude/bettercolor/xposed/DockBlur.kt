package com.rrrrrude.bettercolor.xposed

import android.content.Context
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import io.github.libxposed.api.XposedInterface.HookHandle

internal object DockBlur {
    fun install(module: BetterColorModule, loader: ClassLoader, backgroundOnly: Boolean = false) {
        val installed = mutableListOf<HookHandle>()
        runCatching {
            val screenUtils = loader.loadClass("com.android.common.util.ScreenUtils")
            val largeDisplay = screenUtils.getDeclaredMethod("hasLargeDisplayFeatures")
            val launcher = loader.loadClass("com.android.launcher3.Launcher")
            val activityTracker = launcher.getField("ACTIVITY_TRACKER")
            val createdActivity = activityTracker.type.getMethod("getCreatedActivity")
            val getHotseat = launcher.getMethod("getHotseat")
            val hotseat = loader.loadClass("com.android.launcher3.OplusHotseat")
            val updateBackground = hotseat.getDeclaredMethod("setDockerBackground")
            val materialSettings = loader.loadClass(
                "com.android.launcher3.uioverrides.states.blurdrawable.OplusBlurProperties\$Companion",
            )
            val setBlurEnable = materialSettings.getDeclaredMethod(
                "setBlurEnable", Context::class.java, Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
            )

            val updatingDock = ThreadLocal<Boolean>()
            // This caller may inline the screen check on an already optimized Launcher.
            module.deoptimize(updateBackground)
            installed += module.hook(largeDisplay).setId("force-dock:blur-display").intercept { chain ->
                if (updatingDock.get() == true) true else chain.proceed()
            }
            installed += module.hook(updateBackground).setId("force-dock:blur-background").intercept { chain ->
                if (updatingDock.get() == true) return@intercept chain.proceed()
                updatingDock.set(true)
                try {
                    chain.proceed()
                } finally {
                    updatingDock.remove()
                }
            }
            if (backgroundOnly) {
                val children = hotseat.getMethod("getShortcutsAndWidgets")
                val measure = hotseat.getDeclaredMethod("onMeasure", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                installed += module.hook(measure).setId("force-dock:phone-background").intercept { chain ->
                    val result = chain.proceed()
                    runCatching {
                        val icons = children.invoke(chain.thisObject) as ViewGroup
                        if ((icons.childCount > 0) != (icons.background != null)) {
                            updateBackground.invoke(chain.thisObject)
                        }
                    }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to update phone Dock background", it) }
                    result
                }
            }
            installed += module.hook(setBlurEnable).setId("force-dock:blur-settings").intercept { chain ->
                val result = chain.proceed()
                if (chain.getArg(2) == true) {
                    runCatching {
                        // The original refresh only visits the hotseat on large displays.
                        if (largeDisplay.invoke(null) != true) {
                            val activity = createdActivity.invoke(activityTracker.get(null))
                            val hotseat = activity?.let { getHotseat.invoke(it) } as? View
                            if (hotseat?.isAttachedToWindow == true) {
                                val refresh = Runnable {
                                    runCatching { updateBackground.invoke(hotseat) }.onFailure {
                                        module.log(Log.WARN, "BetterColor", "Unable to refresh Dock background", it)
                                    }
                                }
                                if (Looper.myLooper() == Looper.getMainLooper()) refresh.run()
                                else hotseat.post(refresh)
                            }
                        }
                    }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to find the active Dock", it) }
                }
                result
            }
        }.onFailure {
            installed.forEach { handle -> handle.unhook() }
            module.log(Log.WARN, "BetterColor", "Unable to enable material blur for the forced Dock", it)
        }
    }
}
