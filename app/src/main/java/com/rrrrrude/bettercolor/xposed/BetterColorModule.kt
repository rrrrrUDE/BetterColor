package com.rrrrrude.bettercolor.xposed

import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.HotReloadedParam
import io.github.libxposed.api.XposedModuleInterface.HotReloadingParam
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

class BetterColorModule : XposedModule() {
    private var systemUiLoader: ClassLoader? = null
    private var cardHooks: CardBackgroundHooks? = null
    private var liveAlert: LiveAlertCardBackground? = null

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        log(Log.INFO, "BetterColor", "Module loaded in ${param.processName}")
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (param.packageName == SYSTEM_UI && param.isFirstPackage) install(param.classLoader)
    }

    override fun onHotReloading(param: HotReloadingParam): Boolean {
        systemUiLoader?.let { loader ->
            param.setSavedInstanceState((listOf(loader) + liveAlert?.pluginLoaders().orEmpty()).toTypedArray())
        }
        liveAlert?.close()
        cardHooks?.close()
        return true
    }

    override fun onHotReloaded(param: HotReloadedParam) {
        super.onHotReloaded(param)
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
