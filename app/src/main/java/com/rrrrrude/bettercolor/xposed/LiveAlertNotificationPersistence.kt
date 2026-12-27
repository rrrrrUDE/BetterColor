package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting
import io.github.libxposed.api.XposedInterface.HookHandle

internal class LiveAlertNotificationPersistence(
    private val module: BetterColorModule,
    private val preferences: SharedPreferences,
) {
    @Volatile private var enabled = preferences.getBoolean(FeatureSetting.KeepLiveAlertWithNotification.key, false)
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == FeatureSetting.KeepLiveAlertWithNotification.key) {
            enabled = preferences.getBoolean(FeatureSetting.KeepLiveAlertWithNotification.key, false)
        }
    }

    fun close() = preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)

    fun install(loader: ClassLoader) {
        runCatching {
            val entry = loader.loadClass("com.android.systemui.statusbar.notification.collection.NotificationEntry")
            val interactor = "com.oplus.systemui.statusbar.notification.livealert.data.interactor.OplusLiveAlertNotificationsInteractor"
            val hunFilter = loader.loadClass("$interactor\$hunFilter\$1")
                .getDeclaredMethod("shouldSuppress", entry)
            val groupFilter = loader.loadClass("$interactor\$preGroupFilter\$1")
                .getDeclaredMethod("shouldFilterOut", entry, Long::class.javaPrimitiveType)
            val manager = "com.oplus.systemui.statusbar.seeding.SeedlingPluginManager"
            val headsUpChanged = loader.loadClass(manager).getDeclaredMethod(
                "onHeadsUpPinnedOrUnPinned", Boolean::class.javaPrimitiveType, entry,
            )
            val hostCall = loader.loadClass("$manager\$SeedlingHost").getDeclaredMethod("call", Bundle::class.java)
            require(hunFilter.returnType == Boolean::class.javaPrimitiveType)
            require(groupFilter.returnType == Boolean::class.javaPrimitiveType)
            require(hostCall.returnType == Bundle::class.java)

            val installed = mutableListOf<HookHandle>()
            try {
                installed += module.hook(hunFilter).setId("keep-live-alert:show-heads-up").intercept { chain ->
                    if (enabled) false else chain.proceed()
                }
                installed += module.hook(groupFilter).setId("keep-live-alert:show-in-shade").intercept { chain ->
                    if (enabled) false else chain.proceed()
                }
                installed += module.hook(headsUpChanged).setId("keep-live-alert:preserve-card").intercept { chain ->
                    if (enabled) null else chain.proceed()
                }
                installed += module.hook(hostCall).setId("keep-live-alert:preserve-notification").intercept { chain ->
                    val request = chain.getArg(0) as? Bundle
                    if (!enabled || request == null) {
                        chain.proceed()
                    } else {
                        when (request.getString("method")) {
                            "onShowSeedlingCard" -> Bundle()
                            "setProcessUx" -> {
                                // Keep notification inflation running while the card animates.
                                val copy = Bundle(request).apply { putBoolean("suppressNotification", false) }
                                chain.proceed(arrayOf(copy))
                            }
                            else -> chain.proceed()
                        }
                    }
                }
            } catch (error: Throwable) {
                installed.forEach { it.unhook() }
                throw error
            }
            preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        }.onFailure {
            module.log(Log.WARN, "BetterColor", "Unable to install persistent Live Alert notifications", it)
        }
    }
}
