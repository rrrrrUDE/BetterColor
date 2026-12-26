package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting
import io.github.libxposed.api.XposedInterface.HookHandle
import java.lang.reflect.Field
import java.lang.reflect.Method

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
            val interactor = loader.loadClass(
                "com.oplus.systemui.statusbar.notification.livealert.data.interactor.OplusLiveAlertNotificationsInteractor",
            )
            val isLiveAlertMethod = interactor.getMethod("isLiveAlert", entry)
            val filterOwner = "this\$0"
            val hunFilter = loader.loadClass(
                "com.oplus.systemui.statusbar.notification.livealert.data.interactor.OplusLiveAlertNotificationsInteractor\$hunFilter\$1",
            )
            val preGroupFilter = loader.loadClass(
                "com.oplus.systemui.statusbar.notification.livealert.data.interactor.OplusLiveAlertNotificationsInteractor\$preGroupFilter\$1",
            )
            val manager = loader.loadClass("com.oplus.systemui.statusbar.seeding.SeedlingPluginManager")
            val hunOwnerField = hunFilter.getDeclaredField(filterOwner).apply { isAccessible = true }
            val preGroupOwnerField = preGroupFilter.getDeclaredField(filterOwner).apply { isAccessible = true }
            val managerInteractorField = manager.getDeclaredField("notificationLiveAlertInteractor").apply { isAccessible = true }
            val shouldSuppress = hunFilter.getDeclaredMethod("shouldSuppress", entry)
            val shouldFilterOut = preGroupFilter.getDeclaredMethod(
                "shouldFilterOut",
                entry,
                Long::class.javaPrimitiveType,
            )
            val headsUpChanged = manager.getDeclaredMethod(
                "onHeadsUpPinnedOrUnPinned",
                Boolean::class.javaPrimitiveType,
                entry,
            )
            require(shouldSuppress.returnType == Boolean::class.javaPrimitiveType)
            require(shouldFilterOut.returnType == Boolean::class.javaPrimitiveType)

            val installed = mutableListOf<HookHandle>()
            try {
                installed += module.hook(shouldSuppress).setId("keep-live-alert:show-heads-up")
                    .intercept { chain ->
                        if (enabled && isLiveAlert(isLiveAlertMethod, hunOwnerField.get(chain.thisObject), chain.getArg(0))) {
                            false
                        } else {
                            chain.proceed()
                        }
                    }
                installed += module.hook(shouldFilterOut).setId("keep-live-alert:keep-notification")
                    .intercept { chain ->
                        if (enabled && isLiveAlert(isLiveAlertMethod, preGroupOwnerField.get(chain.thisObject), chain.getArg(0))) {
                            false
                        } else {
                            chain.proceed()
                        }
                    }
                installed += module.hook(headsUpChanged).setId("keep-live-alert:preserve-seedling")
                    .intercept { chain ->
                        val managerInstance = chain.thisObject
                        val entryInstance = chain.getArg(1)
                        if (enabled && chain.getArg(0) == true &&
                            isLiveAlert(isLiveAlertMethod, managerInteractorField.get(managerInstance), entryInstance)
                        ) {
                            null
                        } else {
                            chain.proceed()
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

    private fun isLiveAlert(isLiveAlert: Method, interactor: Any?, entry: Any?): Boolean = runCatching {
        interactor != null && entry != null && isLiveAlert.invoke(interactor, entry) == true
    }.getOrDefault(false)
}
