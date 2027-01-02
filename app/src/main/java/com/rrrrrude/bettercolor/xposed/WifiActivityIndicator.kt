package com.rrrrrude.bettercolor.xposed

import com.rrrrrude.bettercolor.data.FeatureSetting

internal object WifiActivityIndicator {
    fun install(loader: ClassLoader, hooks: CardBackgroundHooks) {
        hooks.intercept(
            loader, "com.oplus.systemui.statusbar.pipeline.wifi.ui.viewmodel.OplusWifiViewModel\$wifiActivityResId\$1",
            "invoke", Any::class.java, Any::class.java, Any::class.java,
        ) { chain ->
            val result = chain.proceed()
            if (hooks.isEnabled(FeatureSetting.HideWifiActivity)) 0 else result
        }
    }
}
