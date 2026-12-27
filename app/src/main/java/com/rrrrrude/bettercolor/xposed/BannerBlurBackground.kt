package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting
import java.lang.reflect.Method
import java.util.WeakHashMap

internal class BannerBlurBackground(private val hooks: CardBackgroundHooks) {
    private val main = Handler(Looper.getMainLooper())
    private val amounts = WeakHashMap<Any, Float>()
    private var setter: Method? = null
    private var closed = false
    private val refresh = Runnable {
        val snapshot = synchronized(amounts) { amounts.toList() }
        snapshot.forEach { (proxy, amount) ->
            runCatching { setter?.invoke(proxy, amount) }
                .onFailure { Log.w("BetterColor", "Unable to refresh banner material", it) }
        }
    }
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == FeatureSetting.Notification.key) {
            main.removeCallbacks(refresh)
            main.post(refresh)
        }
    }

    fun install(loader: ClassLoader) {
        val proxy = hooks.findClass(loader, "com.oplusos.systemui.common.blurability.ViewBlurProxy") ?: return
        val getView = proxy.getDeclaredMethod("getView")
        val blurAmount = hooks.findField(proxy, "blurAmount") ?: return
        val setAmount = proxy.getDeclaredMethod("setBlurAmount", Float::class.javaPrimitiveType)
        setter = setAmount
        fun isBanner(instance: Any?): Boolean =
            (getView.invoke(instance) as? View)?.javaClass?.name ==
                "com.oplus.systemui.notification.interruption.fullscreenbanner.view.FullScreenBanner"

        if (!hooks.intercept(setAmount) { chain ->
                val instance = chain.thisObject
                if (instance == null || !isBanner(instance)) return@intercept chain.proceed()
                val requested = chain.getArg(0) as Float
                synchronized(amounts) { amounts[instance] = requested }
                val adjusted = if (!closed && hooks.isEnabled(FeatureSetting.Notification)) {
                    requested * CARD_BACKGROUND_ALPHA
                } else {
                    requested
                }
                chain.proceed(arrayOf(adjusted))
            }
        ) return

        // Configuration can recreate the blur drawable without changing its requested amount.
        for (name in listOf("applyConfigToMotionBlur", "applyConfigToStaticBlur", "applyConfigToPlatformBlur")) {
            val method = proxy.getDeclaredMethod(name)
            hooks.intercept(method) { chain ->
                val result = chain.proceed()
                val instance = chain.thisObject
                if (!closed && instance != null && isBanner(instance)) {
                    val requested = synchronized(amounts) { amounts[instance] } ?: blurAmount.getFloat(instance)
                    setAmount.invoke(instance, requested)
                }
                result
            }
        }
        hooks.preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    fun close() {
        closed = true
        hooks.preferences.unregisterOnSharedPreferenceChangeListener(listener)
        main.removeCallbacks(refresh)
        if (Looper.myLooper() == main.looper) refresh.run() else main.post(refresh)
    }
}
