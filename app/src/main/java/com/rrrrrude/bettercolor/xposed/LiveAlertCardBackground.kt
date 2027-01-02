package com.rrrrrude.bettercolor.xposed

import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting.LiveAlert

internal class LiveAlertCardBackground(
    private val hooks: CardBackgroundHooks,
    private val onPluginReady: (ClassLoader) -> Unit,
    private val onCardDrawn: (View) -> Unit,
) {
    private val installedLoaders = linkedSetOf<ClassLoader>()
    private val instantCard = InstantCardBackground(hooks, onCardDrawn)

    fun installHost(loader: ClassLoader) {
        val plugin = runCatching {
            Class.forName("com.android.systemui.plugins.statusbar.SeedlingPlugin", false, loader)
        }.getOrNull() ?: return
        hooks.intercept(
            loader,
            "com.oplus.systemui.statusbar.seeding.SeedlingPluginManager",
            "onPluginConnected",
            plugin,
            Context::class.java,
        ) { chain ->
            chain.getArg(0)?.javaClass?.classLoader?.let(::installPlugin)
            chain.proceed()
        }
    }

    @Synchronized
    fun installPlugin(loader: ClassLoader) {
        if (loader in installedLoaders) return
        onPluginReady(loader)
        val installed = hooks.intercept(
            loader,
            "com.oplus.systemui.plugins.seedling.card.ui.view.CardBackgroundView",
            "draw",
            Canvas::class.java,
        ) { chain ->
            val view = chain.thisObject as View
            onCardDrawn(view)
            hooks.trackPlainBackground(view, LiveAlert)
            chain.proceed()
        }
        if (installed) {
            installedLoaders.add(loader)
            instantCard.install(loader)
        }
    }

    fun close() = instantCard.close()

    @Synchronized
    fun pluginLoaders(): List<ClassLoader> = installedLoaders.toList()
}
