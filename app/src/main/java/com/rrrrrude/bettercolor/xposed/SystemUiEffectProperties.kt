package com.rrrrrude.bettercolor.xposed

import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting
import com.rrrrrude.bettercolor.data.SystemUiEffects
import java.util.concurrent.atomic.AtomicBoolean

internal object SystemUiEffectProperties {
    private var installed = false

    @Synchronized
    fun install(module: BetterColorModule, processName: String) {
        if (processName != "com.android.systemui" || installed) return
        runCatching {
            val preferences = module.getRemotePreferences(FeatureSetting.GROUP)
            val keys = SystemUiEffects.properties + "persist.sys.oplus.anim_level"
            val reported = AtomicBoolean()
            // Public get/getInt wrappers are inlined; intercept their JNI entry before OEM class initialization.
            val getters = Class.forName("android.os.SystemProperties").declaredMethods.filter {
                it.name in setOf("native_get", "native_get_int", "native_get_long", "native_get_boolean") &&
                    it.parameterTypes.firstOrNull() == String::class.java
            }
            check(getters.any { it.name == "native_get_int" }) { "Native property getter is unavailable" }
            getters.forEach { getter ->
                module.hook(getter).setId("systemui-effects#${getter.toGenericString()}").intercept { chain ->
                    if (chain.getArg(0) !in keys ||
                        !preferences.getBoolean(FeatureSetting.FullSystemUiEffects.key, false)
                    ) return@intercept chain.proceed()
                    if (reported.compareAndSet(false, true)) {
                        module.log(Log.INFO, "BetterColor", "SystemUI effect property override reached JNI")
                    }
                    when (getter.returnType) {
                        Int::class.javaPrimitiveType -> 1
                        Long::class.javaPrimitiveType -> 1L
                        Boolean::class.javaPrimitiveType -> true
                        else -> "1"
                    }
                }
            }
            installed = true
            module.log(Log.INFO, "BetterColor", "Installed ${getters.size} SystemUI process property hooks")
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to install SystemUI effect property hooks", it) }
    }
}
