package com.rrrrrude.bettercolor.xposed

import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting

internal object WifiStandardIndicator {
    fun install(module: BetterColorModule, loader: ClassLoader, hooks: CardBackgroundHooks) {
        runCatching {
            val type = loader.loadClass(
                "com.oplus.systemui.statusbar.pipeline.wifi.ui.viewmodel.OplusWifiViewModel\$wifiLeftResId\$1",
            )
            val showStandard = type.getDeclaredField("Z\$0").apply { isAccessible = true }
            var reported = false
            check(hooks.intercept(type.getDeclaredMethod("invokeSuspend", Any::class.java)) { chain ->
                if (!hooks.isEnabled(FeatureSetting.ForceWifiStandard)) return@intercept chain.proceed()
                if (!reported) {
                    reported = true
                    module.log(Log.INFO, "BetterColor", "Forced Wi-Fi standard icon computation")
                }
                val instance = chain.thisObject
                val original = showStandard.getBoolean(instance)
                showStandard.setBoolean(instance, true)
                try {
                    chain.proceed()
                } finally {
                    showStandard.setBoolean(instance, original)
                }
            }) { "Unable to hook Wi-Fi standard computation" }
            module.deoptimize(type.getDeclaredMethod("invoke", Any::class.java, Any::class.java, Any::class.java))
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to force Wi-Fi standard indicator", it) }
    }
}
