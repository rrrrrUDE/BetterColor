package com.rrrrrude.bettercolor.xposed

import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting
import com.rrrrrude.bettercolor.data.SystemUiEffects

internal object FullSystemUiEffects {
    fun install(module: BetterColorModule) {
        runCatching {
            if (!module.getRemotePreferences(FeatureSetting.GROUP).getBoolean(FeatureSetting.FullSystemUiEffects.key, false)) return
            val getInt = Class.forName("android.os.SystemProperties").getDeclaredMethod(
                "getInt", String::class.java, Int::class.javaPrimitiveType,
            )
            module.hook(getInt).setId("full-systemui-effects").intercept { chain ->
                if (chain.getArg(0) in SystemUiEffects.properties) 1 else chain.proceed()
            }
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to enable full System UI effects", it) }
    }
}
