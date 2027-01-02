package com.rrrrrude.bettercolor.xposed

import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting
import com.rrrrrude.bettercolor.data.DockStyle
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.HotReloadedParam
import io.github.libxposed.api.XposedModuleInterface.HotReloadingParam
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

class BetterColorModule : XposedModule() {
    private var systemUiLoader: ClassLoader? = null
    private var cardHooks: CardBackgroundHooks? = null
    private var bannerBlur: BannerBlurBackground? = null
    private var notificationMenuReveal: NotificationMenuReveal? = null
    private var liveAlertNotificationPersistence: LiveAlertNotificationPersistence? = null
    private var liveAlertNotificationLayout: LiveAlertNotificationLayout? = null
    private var liveAlert: LiveAlertCardBackground? = null
    private var dockRecentTasks: DockRecentTasks? = null
    private var launcherDuration: LauncherAnimationDuration? = null
    private var nonDataSimIcon: NonDataSimIcon? = null
    private var forceDockOnStartup = false

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        SystemUiEffectProperties.install(this, param.processName)
        log(Log.INFO, "BetterColor", "Module loaded in ${param.processName}")
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (!param.isFirstPackage) return
        when (param.packageName) {
            SYSTEM_UI -> install(param.classLoader)
            ForceDock.PACKAGE -> installLauncher(param.classLoader)
        }
    }

    override fun onHotReloading(param: HotReloadingParam): Boolean {
        if (forceDockOnStartup || dockRecentTasks != null) {
            param.setSavedInstanceState(true)
        }
        dockRecentTasks?.close()
        launcherDuration?.close()
        launcherDuration = null
        dockRecentTasks = null
        systemUiLoader?.let { loader ->
            param.setSavedInstanceState((listOf(loader) + liveAlert?.pluginLoaders().orEmpty()).toTypedArray())
        }
        liveAlert?.close()
        bannerBlur?.close()
        bannerBlur = null
        liveAlertNotificationPersistence = null
        liveAlertNotificationLayout?.close()
        liveAlertNotificationLayout = null
        nonDataSimIcon?.close()
        nonDataSimIcon = null
        notificationMenuReveal?.close()
        cardHooks?.close()
        return true
    }

    override fun onHotReloaded(param: HotReloadedParam) {
        super.onHotReloaded(param)
        SystemUiEffectProperties.install(this, param.processName)
        if (param.processName == ForceDock.PACKAGE && param.savedInstanceState == true) {
            currentApplicationLoader()?.let(::installLauncher)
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
        val hooks = runCatching { CardBackgroundHooks(this) }.getOrElse {
            log(Log.WARN, "BetterColor", "Unable to read feature preferences", it)
            return
        }
        systemUiLoader = loader
        cardHooks = hooks
        NotificationCardBackground.install(loader, hooks)
        bannerBlur = BannerBlurBackground(hooks).also { banner ->
            runCatching { banner.install(loader) }
                .onFailure { log(Log.WARN, "BetterColor", "Unable to install banner material hook", it) }
        }
        notificationMenuReveal = NotificationMenuReveal.install(this, loader, hooks)
        NotificationSwipeDismissal.install(this, loader, hooks)
        val layout = LiveAlertNotificationLayout(this, hooks).also { it.install(loader) }
        liveAlertNotificationLayout = layout
        val persistence = LiveAlertNotificationPersistence(hooks).also { it.install(loader) }
        liveAlertNotificationPersistence = persistence
        VolumeRealtimeBlur.install(this, loader, hooks)
        WifiActivityIndicator.install(loader, hooks)
        WifiStandardIndicator.install(this, loader, hooks)
        MobileDataIndicator.install(loader, hooks)
        DisconnectedBluetoothIcon.install(this, loader, hooks)
        nonDataSimIcon = NonDataSimIcon(this, hooks).also { it.install(loader) }
        liveAlert = LiveAlertCardBackground(hooks, persistence::installPlugin, layout::observeCard).also { it.installHost(loader) }
    }

    private fun installLauncher(loader: ClassLoader) {
        val preferences = runCatching { getRemotePreferences(FeatureSetting.GROUP) }
            .onFailure { log(Log.WARN, "BetterColor", "Unable to read Launcher preferences", it) }
            .getOrNull() ?: return
        forceDockOnStartup = preferences.getBoolean(FeatureSetting.ForceDock.key, false)
        dockRecentTasks = DockRecentTasks(this, preferences).also { it.install(loader) }
        launcherDuration = LauncherAnimationDuration(this, preferences).also { it.install(loader) }
        if (forceDockOnStartup) {
            if (DockStyle.read(preferences) == DockStyle.Tablet) ForceDock.install(this, loader)
            else DockBlur.install(this, loader, backgroundOnly = true)
        }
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
