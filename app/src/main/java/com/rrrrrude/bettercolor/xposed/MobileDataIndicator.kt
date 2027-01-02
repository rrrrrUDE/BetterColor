package com.rrrrrude.bettercolor.xposed

import com.rrrrrude.bettercolor.data.FeatureSetting

internal object MobileDataIndicator {
    fun install(loader: ClassLoader, hooks: CardBackgroundHooks) {
        val model = "com.oplus.systemui.statusbar.pipeline.mobile.ui.viewmodel.OplusCellularIconViewModelImpl"
        hooks.intercept(
            loader, "$model\$mobileActivityResId\$1", "invoke",
            *Array(6) { Any::class.java },
        ) { chain ->
            val result = chain.proceed()
            if (hooks.isEnabled(FeatureSetting.HideMobileActivityAndType)) 0 else result
        }
        hooks.intercept(
            loader, "$model\$networkTypeIcon\$1", "invoke",
            *Array(4) { Any::class.java },
        ) { chain ->
            val result = chain.proceed()
            if (hooks.isEnabled(FeatureSetting.HideMobileActivityAndType)) null else result
        }
    }
}
