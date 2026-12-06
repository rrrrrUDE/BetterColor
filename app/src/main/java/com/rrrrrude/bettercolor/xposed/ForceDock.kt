package com.rrrrrude.bettercolor.xposed

import android.util.Log
import io.github.libxposed.api.XposedInterface.HookHandle

internal object ForceDock {
    const val PACKAGE = "com.android.launcher"

    fun install(module: BetterColorModule, loader: ClassLoader) {
        runCatching {
            val featureOption = loader.loadClass("com.android.common.config.FeatureOption")
            val screenUtils = loader.loadClass("com.android.common.util.ScreenUtils")
            val launcher = loader.loadClass("com.android.launcher3.Launcher")
            val settings = loader.loadClass("com.android.launcher3.taskbar.TaskbarSettingsConfig")
            val gates = listOf(
                featureOption.getDeclaredMethod("getSIsSupportDockerExpandDevice"),
                screenUtils.getDeclaredMethod("isSupportDockerExpandScreen"),
                screenUtils.getDeclaredMethod("isSupportDockerExpandScreenByActivity", launcher),
                settings.getDeclaredMethod("isTaskbarExpandAreaSettingEnable"),
            )
            require(gates.all { it.returnType == Boolean::class.javaPrimitiveType })

            val installed = mutableListOf<HookHandle>()
            try {
                for (gate in gates) {
                    installed += module.hook(gate).setId("force-dock:${gate.name}").intercept { true }
                }
            } catch (error: Throwable) {
                installed.forEach { it.unhook() }
                throw error
            }
            DockBlur.install(module, loader)
        }.onFailure {
            module.log(Log.WARN, "BetterColor", "Unable to force-enable the Launcher Dock", it)
        }
    }
}
