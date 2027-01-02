package com.rrrrrude.bettercolor.xposed

import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting
import com.rrrrrude.bettercolor.data.SystemUiEffects

internal object FullSystemUiEffects {
    private var installed = false

    @Synchronized
    fun install(module: BetterColorModule, processName: String) {
        if (processName != "com.android.systemui" || installed) return
        runCatching {
            val preferences = module.getRemotePreferences(FeatureSetting.GROUP)
            val getInt = Class.forName("android.os.SystemProperties").getDeclaredMethod(
                "getInt", String::class.java, Int::class.javaPrimitiveType,
            )
            module.hook(getInt).setId("full-systemui-effects").intercept { chain ->
                if (chain.getArg(0) in SystemUiEffects.properties &&
                    preferences.getBoolean(FeatureSetting.FullSystemUiEffects.key, false)
                ) 1 else chain.proceed()
            }
            installed = true
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to enable full System UI effects", it) }
    }
}
