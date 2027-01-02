package com.rrrrrude.bettercolor.xposed

import com.rrrrrude.bettercolor.data.FeatureSetting

internal object WifiStandardIndicator {
    fun install(loader: ClassLoader, hooks: CardBackgroundHooks) {
        hooks.intercept(
            loader, "com.oplus.systemui.statusbar.pipeline.wifi.ui.viewmodel.OplusWifiViewModel\$wifiLeftResId\$1",
            "invoke", Any::class.java, Any::class.java, Any::class.java,
        ) { chain ->
            if (hooks.isEnabled(FeatureSetting.ForceWifiStandard)) {
                chain.proceed(arrayOf(chain.getArg(0), true, chain.getArg(2)))
            } else {
                chain.proceed()
            }
        }
    }
}
