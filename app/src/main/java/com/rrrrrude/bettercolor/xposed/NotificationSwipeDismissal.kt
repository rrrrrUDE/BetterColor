package com.rrrrrude.bettercolor.xposed

import android.util.Log
import android.view.MotionEvent
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting
import kotlin.math.abs

internal object NotificationSwipeDismissal {
    private const val STACK_PACKAGE = "com.android.systemui.statusbar.notification.stack"
    private const val SWIPE_HELPER = "com.android.systemui.SwipeHelper"
    private const val ROW = "com.android.systemui.statusbar.notification.row.ExpandableNotificationRow"
    private const val MENU = "com.android.systemui.statusbar.notification.row.NotificationMenuRow"
    private const val MENU_PLUGIN = "com.android.systemui.plugins.statusbar.NotificationMenuRowPlugin"

    private class MenuRelease(val helper: Any, val row: View, val menu: Any) {
        var bounced = false
    }

    fun install(module: BetterColorModule, loader: ClassLoader, hooks: CardBackgroundHooks) {
        runCatching {
            installHooks(module, loader, hooks)
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to install notification swipe protection", it) }
    }

    private fun installHooks(module: BetterColorModule, loader: ClassLoader, hooks: CardBackgroundHooks) {
        val swipeHelper = Class.forName(SWIPE_HELPER, false, loader)
        val notificationHelper = Class.forName("$STACK_PACKAGE.NotificationSwipeHelper", false, loader)
        val stackLayout = Class.forName("$STACK_PACKAGE.NotificationStackScrollLayout", false, loader)
        val rowClass = Class.forName(ROW, false, loader)
        val menuClass = Class.forName(MENU, false, loader)
        val menuPlugin = Class.forName(MENU_PLUGIN, false, loader)
        val floatType = Float::class.javaPrimitiveType
        val touchedView = swipeHelper.getDeclaredField("mTouchedView").apply { isAccessible = true }
        val expanded = notificationHelper.getDeclaredField("mIsExpanded").apply { isAccessible = true }
        val onKeyguard = stackLayout.getMethod("onKeyguard")
        val getExposedMenuView = notificationHelper.getMethod("getExposedMenuView")
        val setExposedMenuView = notificationHelper.getMethod("setExposedMenuView", View::class.java)
        val handleMenuSwipe = notificationHelper.getMethod(
            "handleMenuRowSwipe", MotionEvent::class.java, View::class.java, floatType, menuPlugin,
        )
        val dismiss = notificationHelper.getDeclaredMethod("dismiss", View::class.java, floatType)
        val snapClosed = notificationHelper.getMethod("snapClosed", View::class.java, floatType)
        val onSnapClosed = menuPlugin.getMethod("onSnapClosed")
        val onDismiss = menuClass.getDeclaredMethod("onDismiss")
        val isDismissGesture = swipeHelper.getDeclaredMethod("isDismissGesture", MotionEvent::class.java)
        val onChildSnappedBack = notificationHelper.getDeclaredMethod("onChildSnappedBack", floatType, View::class.java)
        val getTranslation = notificationHelper.getMethod("getTranslation", View::class.java)
        val getSwipedView = swipeHelper.getMethod("getSwipedView")
        val getProvider = rowClass.getMethod("getProvider")
        val resetMenu = menuClass.getMethod("resetState", Boolean::class.javaPrimitiveType)
        val isMenuVisible = menuPlugin.getMethod("isMenuVisible")
        val menuRelease = ThreadLocal<MenuRelease>()
        val handlingMenu = ThreadLocal<Any>()

        fun isProtectedRow(helper: Any, view: View?): Boolean {
            if (!hooks.preferences.getBoolean(FeatureSetting.PreventNotificationSwipeDismiss.key, false)) return false
            if (view == null || !rowClass.isInstance(view)) return false
            var parent = view.parent
            while (parent is View) {
                if (stackLayout.isInstance(parent)) {
                    return expanded.getBoolean(helper) || onKeyguard.invoke(parent) == true
                }
                parent = parent.parent
            }
            return false
        }

        val dismissalCallbackHooked = hooks.intercept(onDismiss) { chain ->
            val release = menuRelease.get()
            if (release?.bounced == true && release.menu === chain.thisObject) null else chain.proceed()
        }
        val dismissalHooked = dismissalCallbackHooked && hooks.intercept(dismiss) { chain ->
            val release = menuRelease.get()
            if (release != null && release.helper === chain.thisObject && release.row === chain.getArg(0)) {
                onSnapClosed.invoke(release.menu)
                snapClosed.invoke(release.helper, release.row, chain.getArg(1))
                release.bounced = true
                null
            } else {
                chain.proceed()
            }
        }
        // A swipe on an already exposed menu is an explicit delete gesture.
        val menuHooked = hooks.intercept(handleMenuSwipe) { chain ->
            val helper = chain.thisObject ?: return@intercept chain.proceed()
            val event = chain.getArg(0) as MotionEvent
            val row = chain.getArg(1) as View
            val menu = chain.getArg(3)
            val velocity = chain.getArg(2) as Float
            if (dismissalHooked && event.actionMasked == MotionEvent.ACTION_UP &&
                menuClass.isInstance(menu) && isProtectedRow(helper, row) &&
                getExposedMenuView.invoke(helper) === row && velocity > 0f
            ) {
                onSnapClosed.invoke(menu)
                snapClosed.invoke(helper, row, velocity)
                return@intercept null
            }
            val previousHelper = handlingMenu.get()
            val previousRelease = menuRelease.get()
            val protect = dismissalHooked && event.actionMasked == MotionEvent.ACTION_UP &&
                menuClass.isInstance(menu) && isProtectedRow(helper, row) && getExposedMenuView.invoke(helper) !== row
            handlingMenu.set(helper)
            menuRelease.set(if (protect && menu != null) MenuRelease(helper, row, menu) else null)
            try {
                chain.proceed()
            } finally {
                if (previousHelper == null) handlingMenu.remove() else handlingMenu.set(previousHelper)
                if (previousRelease == null) menuRelease.remove() else menuRelease.set(previousRelease)
            }
        }
        if (menuHooked) hooks.intercept(isDismissGesture) { chain ->
            val helper = chain.thisObject ?: return@intercept chain.proceed()
            if (notificationHelper.isInstance(helper) && handlingMenu.get() !== helper) {
                val row = touchedView.get(helper) as? View
                if (isProtectedRow(helper, row) && getExposedMenuView.invoke(helper) !== row) {
                    return@intercept false
                }
            }
            chain.proceed()
        }

        // Translucent cards expose a menu whose alpha was left set when the row returned to zero.
        hooks.intercept(onChildSnappedBack) { chain ->
            val result = chain.proceed()
            val helper = chain.thisObject
            val row = chain.getArg(1) as? View
            if (chain.getArg(0) == 0f && helper != null && row != null && isProtectedRow(helper, row) &&
                getSwipedView.invoke(helper) !== row && abs(getTranslation.invoke(helper, row) as Float) <= 0.5f
            ) {
                val menu = getProvider.invoke(row)
                if (menuClass.isInstance(menu) && isMenuVisible.invoke(menu) == true) {
                    resetMenu.invoke(menu, false)
                    if (getExposedMenuView.invoke(helper) === row) setExposedMenuView.invoke(helper, null)
                }
            }
            result
        }
    }
}
