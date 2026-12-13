package com.rrrrrude.bettercolor.xposed

import android.content.Context
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting.LiveAlert

internal object InstantCardBackground {
    fun install(loader: ClassLoader, hooks: CardBackgroundHooks) {
        val container = hooks.findClass(loader, "com.oplus.systemui.plugins.seedling.card.ui.view.InstantContainer")
            ?: return
        val viewRootManager = hooks.findClass(loader, "com.oplus.view.ViewRootManager") ?: return
        // BackgroundUtils.b installs the stock material or solid drawable after the card is laid out.
        hooks.intercept(loader, "p5.e", "b", Context::class.java, View::class.java, viewRootManager) { chain ->
            val result = chain.proceed()
            val view = chain.getArg(1) as? View
            if (view != null && container.isInstance(view.parent)) hooks.trackPlainBackground(view, LiveAlert)
            result
        }
    }
}
