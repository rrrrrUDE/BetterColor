package com.rrrrrude.bettercolor.xposed

import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting

internal object NotificationCardBackground {
    private const val BACKGROUND = "com.android.systemui.statusbar.notification.row.NotificationBackgroundView"
    private const val OPLUS_BACKGROUND =
        "com.oplus.systemui.statusbar.notification.row.NotificationBackgroundViewExtImp"
    private const val SHELF_BACKGROUND =
        "com.android.systemui.statusbar.notification.shelf.NotificationShelfBackgroundView"

    fun install(loader: ClassLoader, hooks: CardBackgroundHooks) {
        hooks.intercept(loader, BACKGROUND, "onDraw", Canvas::class.java) { chain ->
            val view = chain.thisObject as View
            if (view.javaClass.name != SHELF_BACKGROUND) hooks.track(view)
            if (view.javaClass.name != SHELF_BACKGROUND && hooks.isEnabled(FeatureSetting.Notification)) {
                drawTranslucentBackground(chain.getArg(0) as Canvas, chain::proceed)
            } else {
                chain.proceed()
            }
        }
        val extension = hooks.findClass(loader, OPLUS_BACKGROUND) ?: return
        val blurProxy = hooks.findField(extension, "viewBlurProxy") ?: return
        hooks.intercept(loader, OPLUS_BACKGROUND, "draw", Canvas::class.java, Drawable::class.java) { chain ->
            if (!hooks.isEnabled(FeatureSetting.Notification)) return@intercept chain.proceed()
            // Use the original notification drawable instead of the compositor blur layer.
            val original = blurProxy.get(chain.thisObject)
            blurProxy.set(chain.thisObject, null)
            try {
                chain.proceed()
            } finally {
                blurProxy.set(chain.thisObject, original)
            }
        }

        FullScreenBannerBackground.install(loader, hooks)
    }
}
