package com.rrrrrude.bettercolor.xposed

import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.HotReloadedParam
import io.github.libxposed.api.XposedModuleInterface.HotReloadingParam
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

class BetterColorModule : XposedModule() {
    private var systemUiLoader: ClassLoader? = null
    private var cardHooks: CardBackgroundHooks? = null
    private var notificationMenuReveal: NotificationMenuReveal? = null
    private var liveAlert: LiveAlertCardBackground? = null
    private var forceDockOnStartup = false

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        log(Log.INFO, "BetterColor", "Module loaded in ${param.processName}")
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (!param.isFirstPackage) return
        when (param.packageName) {
            SYSTEM_UI -> install(param.classLoader)
            ForceDock.PACKAGE -> {
                forceDockOnStartup = runCatching {
                    getRemotePreferences(FeatureSetting.GROUP).getBoolean(FeatureSetting.ForceDock.key, false)
                }.onFailure { log(Log.WARN, "BetterColor", "Unable to read the Dock preference", it) }
                    .getOrDefault(false)
                if (forceDockOnStartup) ForceDock.install(this, param.classLoader)
            }
        }
    }

    override fun onHotReloading(param: HotReloadingParam): Boolean {
        if (forceDockOnStartup) param.setSavedInstanceState(true)
        systemUiLoader?.let { loader ->
            param.setSavedInstanceState((listOf(loader) + liveAlert?.pluginLoaders().orEmpty()).toTypedArray())
        }
        liveAlert?.close()
        notificationMenuReveal?.close()
        cardHooks?.close()
        return true
    }

    override fun onHotReloaded(param: HotReloadedParam) {
        super.onHotReloaded(param)
        if (param.processName == ForceDock.PACKAGE && param.savedInstanceState == true) {
            // The Launcher builds the hotseat at startup, so retain its startup configuration.
            forceDockOnStartup = true
            currentApplicationLoader()?.let { ForceDock.install(this, it) }
        }
        if (param.processName == SYSTEM_UI) {
            val loaders = (param.savedInstanceState as? Array<*>)?.filterIsInstance<ClassLoader>().orEmpty()
            val loader = loaders.firstOrNull() ?: currentApplicationLoader()
            if (loader != null) {
                install(loader)
                loaders.drop(1).forEach { liveAlert?.installPlugin(it) }
            }
        }
        log(Log.INFO, "BetterColor", "Module hot reloaded in ${param.processName}")
    }

    private fun install(loader: ClassLoader) {
        if (systemUiLoader != null) return
        val hooks = runCatching { CardBackgroundHooks(this, loader) }.getOrElse {
            log(Log.WARN, "BetterColor", "Unable to read feature preferences", it)
            return
        }
        systemUiLoader = loader
        cardHooks = hooks
        NotificationCardBackground.install(loader, hooks)
        notificationMenuReveal = NotificationMenuReveal.install(this, loader, hooks)
        NotificationSwipeDismissal.install(this, loader, hooks)
        liveAlert = LiveAlertCardBackground(hooks).also { it.installHost(loader) }
    }

    private fun currentApplicationLoader(): ClassLoader? = runCatching {
        val activityThread = Class.forName("android.app.ActivityThread")
        val application = activityThread.getMethod("currentApplication").invoke(null) as? android.app.Application
        application?.classLoader
    }.getOrNull()

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
    }
}
