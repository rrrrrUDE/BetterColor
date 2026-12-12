package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting
import java.util.WeakHashMap
import kotlin.math.ceil
import kotlin.math.floor

internal class NotificationMenuReveal private constructor(private val hooks: CardBackgroundHooks) {
    private data class MenuClip(val original: Rect?, val applied: Rect)

    private val menuClips = WeakHashMap<View, MenuClip>()
    private val preferences = hooks.preferences
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == FeatureSetting.Notification.key ||
            key == FeatureSetting.PreventNotificationSwipeDismiss.key
        ) {
            onMain { if (!isEnabled()) restoreMenus() }
        }
    }

    fun close() {
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        onMain(::restoreMenus)
    }

    private fun isEnabled(): Boolean =
        hooks.isEnabled(FeatureSetting.Notification) ||
            preferences.getBoolean(FeatureSetting.PreventNotificationSwipeDismiss.key, false)

    private fun updateClip(menu: View, stackClass: Class<*>, translation: Float) {
        if (!isEnabled()) return restoreMenu(menu)
        val row = menu.parent as? View ?: return restoreMenu(menu)
        var ancestor = row.parent
        while (ancestor is View && !stackClass.isInstance(ancestor)) ancestor = ancestor.parent
        if (!stackClass.isInstance(ancestor) || row.width <= 0 || menu.width <= 0 || menu.height <= 0) {
            return restoreMenu(menu)
        }

        // The menu sits behind the translating card. Draw only the strip uncovered by the card.
        val rowWidth = row.width.toFloat()
        val left = if (translation < 0f) (rowWidth + translation).coerceAtLeast(0f) else 0f
        val right = if (translation < 0f) rowWidth else translation.coerceAtMost(rowWidth)
        val clipLeft = ceil(left - menu.x).toInt().coerceIn(0, menu.width)
        val clipRight = floor(right - menu.x).toInt().coerceIn(clipLeft, menu.width)
        val current = menu.clipBounds
        val previous = menuClips[menu]
        val original = if (previous != null && current == previous.applied) previous.original else current
        val clip = Rect(clipLeft, 0, clipRight, menu.height)
        if (original != null && !clip.intersect(original)) clip.setEmpty()
        if (current != clip) {
            menuClips[menu] = MenuClip(original, clip)
            menu.clipBounds = clip
        } else if (previous != null && current != previous.applied) {
            menuClips.remove(menu)
        }
    }

    private fun restoreMenu(menu: View) {
        val clip = menuClips.remove(menu) ?: return
        if (menu.clipBounds == clip.applied) menu.clipBounds = clip.original
    }

    private fun restoreMenus() = menuClips.keys.toList().forEach(::restoreMenu)

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action()
        else Handler(Looper.getMainLooper()).post { action() }
    }

    companion object {
        fun install(module: BetterColorModule, loader: ClassLoader, hooks: CardBackgroundHooks): NotificationMenuReveal? =
            runCatching {
                val menuClass = loader.loadClass("com.android.systemui.statusbar.notification.row.NotificationMenuRow")
                val stackClass = loader.loadClass("com.android.systemui.statusbar.notification.stack.NotificationStackScrollLayout")
                val getMenuView = menuClass.getMethod("getMenuView")
                val onTranslationUpdate = menuClass.getDeclaredMethod(
                    "onParentTranslationUpdate", Float::class.javaPrimitiveType,
                )
                val reveal = NotificationMenuReveal(hooks)
                if (!hooks.intercept(onTranslationUpdate) { chain ->
                        val result = chain.proceed()
                        val menu = getMenuView.invoke(chain.thisObject) as? View
                        if (menu != null) reveal.updateClip(menu, stackClass, chain.getArg(0) as Float)
                        result
                    }
                ) return null
                reveal.preferences.registerOnSharedPreferenceChangeListener(reveal.preferenceListener)
                reveal
            }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to install notification menu clipping", it) }
                .getOrNull()
    }
}
