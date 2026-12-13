package com.rrrrrude.bettercolor.xposed

import android.graphics.Canvas
import android.graphics.Paint
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import com.rrrrrude.bettercolor.data.FeatureSetting

internal object FullScreenBannerBackground {
    private const val PACKAGE = "com.oplus.systemui.notification.interruption.fullscreenbanner"
    private const val HELPER = "$PACKAGE.FullScreenBannerHelper"
    private const val CONTAINER = "$PACKAGE.view.FullScreenBannerContainer"
    private const val BACKGROUND = "$PACKAGE.view.FullScreenBackgroundView"
    private const val ENTRY = "com.android.systemui.statusbar.notification.collection.NotificationEntry"
    private const val LOW_BATTERY_ID = 0x2717
    private const val LOW_BATTERY_CHANNEL = "ALR"

    fun install(loader: ClassLoader, hooks: CardBackgroundHooks) {
        val container = hooks.findClass(loader, CONTAINER) ?: return
        val bannerField = hooks.findField(container, "mFullScreenBanner") ?: return
        val usesBlur = hooks.findField(container, "mUseBlurBannerBg")
        val helperField = hooks.findField(container, "mHelper")
        val helper = hooks.findClass(loader, HELPER)
        val entryField = helper?.let { hooks.findField(it, "mLastNotificationEntry") }
        val getSbn = hooks.findClass(loader, ENTRY)?.let { runCatching { it.getMethod("getSbn") }.getOrNull() }

        fun isLowBatteryBanner(containerView: View?): Boolean {
            if (containerView == null) return false
            val bannerHelper = helperField?.get(containerView) ?: return false
            val entry = entryField?.get(bannerHelper) ?: return false
            val sbn = getSbn?.invoke(entry) as? StatusBarNotification ?: return false
            return sbn.packageName == "com.android.systemui" &&
                sbn.id == LOW_BATTERY_ID && sbn.notification.channelId == LOW_BATTERY_CHANNEL
        }

        hooks.intercept(
            loader, CONTAINER, "drawChild", Canvas::class.java, View::class.java, Long::class.javaPrimitiveType!!,
        ) { chain ->
            val parent = chain.thisObject as View
            val child = chain.getArg(1) as View
            if (child === bannerField.get(parent) && usesBlur?.getBoolean(parent) == false) {
                val additionalFeature = FeatureSetting.LiveAlert.takeIf { isLowBatteryBanner(parent) }
                hooks.trackPlainBackground(child, FeatureSetting.Notification, additionalFeature)
            }
            chain.proceed()
        }

        val background = hooks.findClass(loader, BACKGROUND) ?: return
        val paintField = hooks.findField(background, "mBackgroundPaint") ?: return
        hooks.intercept(loader, BACKGROUND, "onDraw", Canvas::class.java) { chain ->
            val view = chain.thisObject as View
            hooks.track(view)
            // The transition background and banner container are siblings in the window root.
            val root = view.parent as? ViewGroup
            val bannerContainer = root?.let { parent ->
                (0 until parent.childCount).asSequence().map(parent::getChildAt).firstOrNull(container::isInstance)
            }
            val enabled = hooks.isEnabled(FeatureSetting.Notification) ||
                (hooks.isEnabled(FeatureSetting.LiveAlert) && isLowBatteryBanner(bannerContainer))
            if (!enabled) return@intercept chain.proceed()
            val paint = paintField.get(view) as? Paint ?: return@intercept chain.proceed()
            val original = paint.alpha
            paint.alpha = translucentAlpha(original)
            try {
                chain.proceed()
            } finally {
                paint.alpha = original
            }
        }
    }
}
