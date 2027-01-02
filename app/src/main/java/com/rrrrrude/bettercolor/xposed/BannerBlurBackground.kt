package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.util.WeakHashMap

internal class BannerBlurBackground(private val hooks: CardBackgroundHooks) {
    private data class Material(val banner: WeakReference<View>, val original: Drawable?, val plain: Drawable)
    private val main = Handler(Looper.getMainLooper())
    private val materials = WeakHashMap<View, Material>()
    private var background: Field? = null
    private var closed = false
    private val refresh = Runnable { materials.keys.toList().forEach(View::invalidate) }
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in setOf(FeatureSetting.Notification.key, FeatureSetting.LiveAlert.key)) main.post(refresh)
    }

    fun install(loader: ClassLoader) {
        val type = loader.loadClass("com.oplus.systemui.notification.interruption.fullscreenbanner.view.FullScreenBannerContainer")
        val bannerField = type.getDeclaredField("mFullScreenBanner")
        val backgroundField = type.getDeclaredField("mFullScreenBannerBg")
        background = backgroundField
        val helperField = type.getDeclaredField("mHelper")
        val entryField = loader.loadClass("com.oplus.systemui.notification.interruption.fullscreenbanner.FullScreenBannerHelper")
            .getDeclaredField("mLastNotificationEntry")
        val getSbn = loader.loadClass("com.android.systemui.statusbar.notification.collection.NotificationEntry").getMethod("getSbn")
        hooks.intercept(type.getDeclaredMethod("drawChild", Canvas::class.java, View::class.java, Long::class.javaPrimitiveType)) { chain ->
            if (closed) return@intercept chain.proceed()
            val container = chain.thisObject as View
            val banner = chain.getArg(1) as View
            runCatching { if (banner === bannerField.get(container)) {
                val entry = entryField.get(helperField.get(container))
                val sbn = entry?.let { getSbn.invoke(it) as? StatusBarNotification }
                val lowBattery = sbn?.packageName == "com.android.systemui" && sbn.id == 0x2717 && sbn.notification.channelId == "ALR"
                val enabled = !closed && (hooks.isEnabled(FeatureSetting.Notification) ||
                    (lowBattery && hooks.isEnabled(FeatureSetting.LiveAlert)))
                if (enabled) {
                    var material = materials[container]
                    val current = backgroundField.get(container) as? Drawable
                    if (material == null || current !== material.plain) {
                        val resource = banner.resources.getIdentifier("simple_banner_send_button_background", "drawable", "com.android.systemui")
                        check(resource != 0) { "System banner background resource is unavailable" }
                        val plain = requireNotNull(banner.context.getDrawable(resource))
                        material = Material(WeakReference(banner), current, plain)
                        materials[container] = material
                        backgroundField.set(container, plain)
                        banner.background = plain
                    }
                    hooks.trackPlainBackground(banner, FeatureSetting.Notification, FeatureSetting.LiveAlert.takeIf { lowBattery })
                } else restore(container)
            } }.onFailure {
                Log.w("BetterColor", "Unable to replace banner material", it)
                close()
            }
            chain.proceed()
        }
        hooks.preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun restore(container: View) {
        val material = materials.remove(container) ?: return
        val banner = material.banner.get() ?: return
        if (background?.get(container) === material.plain) background?.set(container, material.original)
        if (banner.background === material.plain) banner.background = material.original
    }

    fun close() {
        closed = true
        hooks.preferences.unregisterOnSharedPreferenceChangeListener(listener)
        main.removeCallbacks(refresh)
        val restore = Runnable {
            materials.keys.toList().forEach { container ->
                runCatching { restore(container) }.onFailure { Log.w("BetterColor", "Unable to restore banner material", it) }
            }
        }
        if (Looper.myLooper() == main.looper) restore.run() else main.post(restore)
    }
}
