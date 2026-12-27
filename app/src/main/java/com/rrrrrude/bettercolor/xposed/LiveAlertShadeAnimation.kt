package com.rrrrrude.bettercolor.xposed

import android.content.Context
import com.rrrrrude.bettercolor.data.FeatureSetting

internal class LiveAlertShadeAnimation(private val hooks: CardBackgroundHooks) {
    private val installed = mutableSetOf<ClassLoader>()

    fun installPlugin(loader: ClassLoader) {
        if (hooks.animationLevel != 2 || !installed.add(loader)) return
        val enabledOnStartup = hooks.isEnabled(FeatureSetting.LiveAlertShadeAnimation)
        if (!enabledOnStartup) return
        // These classes create the shade transition; other callers control blur materials.
        val transitionCallers = setOf("y3.c", "y3.n0", "y3.s")
        hooks.intercept(loader, "p5.c", "a", Context::class.java) { chain ->
            if (Thread.currentThread().stackTrace.any { it.className in transitionCallers }) true
            else chain.proceed()
        }
    }
}
