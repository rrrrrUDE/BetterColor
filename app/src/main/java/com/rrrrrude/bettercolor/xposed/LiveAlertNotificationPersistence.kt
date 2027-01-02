package com.rrrrrude.bettercolor.xposed

import android.os.Bundle
import com.rrrrrude.bettercolor.data.FeatureSetting

internal class LiveAlertNotificationPersistence(private val hooks: CardBackgroundHooks) {
    private val installedPlugins = mutableSetOf<ClassLoader>()
    private val enabled get() = hooks.isEnabled(FeatureSetting.KeepLiveAlertWithNotification)

    fun install(loader: ClassLoader) {
        val entry = hooks.findClass(loader, "com.android.systemui.statusbar.notification.collection.NotificationEntry")
        val interactor = "com.oplus.systemui.statusbar.notification.livealert.data.interactor.OplusLiveAlertNotificationsInteractor"
        if (entry != null) {
            hooks.intercept(loader, "$interactor\$hunFilter\$1", "shouldSuppress", entry) { chain ->
                if (enabled) false else chain.proceed()
            }
            hooks.intercept(loader, "$interactor\$preGroupFilter\$1", "shouldFilterOut", entry, Long::class.javaPrimitiveType!!) { chain ->
                if (enabled) false else chain.proceed()
            }
        }
        hooks.intercept(
            loader, "com.oplus.systemui.statusbar.seeding.SeedlingPluginManager\$SeedlingHost", "call", Bundle::class.java,
        ) { chain ->
            val request = chain.getArg(0) as? Bundle
            if (!enabled || request == null) return@intercept chain.proceed()
            when (request.getString("method")) {
                // An empty package also removes the plugin's 500 ms wait for a notification to hide.
                "onShowSeedlingCard" -> Bundle()
                "setProcessUx" -> chain.proceed(arrayOf(Bundle(request).apply { putBoolean("suppressNotification", false) }))
                else -> chain.proceed()
            }
        }
    }

    @Synchronized
    fun installPlugin(loader: ClassLoader) {
        if (loader in installedPlugins) return
        val installed = hooks.intercept(
            loader, "com.oplus.systemui.plugins.seedling.plugin.SeedlingPluginService", "onStateChange", Bundle::class.java,
        ) { chain ->
            val state = chain.getArg(0) as? Bundle
            val event = state?.getString("state")
            if (enabled && event in setOf("onShowHeadsUpNotification", "headsUpNotificationPinnedMode")) {
                // Both notifications reach the plugin; only their mutually exclusive presentation state changes.
                val copy = Bundle(state).apply { putBoolean(requireNotNull(event), false) }
                chain.proceed(arrayOf(copy))
            } else {
                chain.proceed()
            }
        }
        if (installed) installedPlugins.add(loader)
    }
}
