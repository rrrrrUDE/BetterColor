package com.rrrrrude.bettercolor.xposed

import com.rrrrrude.bettercolor.data.FeatureSetting
import android.util.Log

internal object VolumeRealtimeBlur {
    fun install(module: BetterColorModule, loader: ClassLoader, hooks: CardBackgroundHooks) {
        hooks.intercept(loader, "com.oplusos.systemui.common.util.ScrimUtil", "isDynamicBlurVolumeForOld") { chain ->
            if (hooks.isEnabled(FeatureSetting.VolumeRealtimeBlur)) true else chain.proceed()
        }
        runCatching {
            val callers = loader.loadClass("com.oplus.systemui.volume.utils.VolumeBlurManager").declaredMethods.filter {
                it.name in setOf("getVolumeBarBackground", "getVolumePanelBackground", "tryTakeScreenshotForBlur")
            } + loader.loadClass("com.oplus.systemui.volume.view.OplusVolumeDialogView").declaredMethods.filter {
                it.name == "access\$invalidateVerticalContainerBg"
            }
            callers.forEach { module.deoptimize(it) }
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to refresh optimized volume blur callers", it) }
    }
}
