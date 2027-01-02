package com.rrrrrude.bettercolor.xposed

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting.LiveAlert
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.WeakHashMap

internal class InstantCardBackground(
    private val hooks: CardBackgroundHooks,
    private val onCardDrawn: (View) -> Unit,
) {
    private data class Background(val helper: Any, val context: Context?, val root: WeakReference<Any>)
    private val main = Handler(Looper.getMainLooper())
    private val backgrounds = WeakHashMap<View, Background>()
    private var setter: Method? = null
    private var closed = false
    private val refresh = Runnable {
        backgrounds.toList().forEach { (view, background) ->
            val helper = background.helper
            if (view.isAttachedToWindow) runCatching {
                setter?.invoke(helper, background.context, view, background.root.get())
            }.onFailure { Log.w("BetterColor", "Unable to refresh Live Alert background", it) }
        }
    }
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == LiveAlert.key) {
            main.removeCallbacks(refresh)
            main.post(refresh)
        }
    }

    fun install(loader: ClassLoader): Boolean {
        val root = hooks.findClass(loader, "com.oplus.view.ViewRootManager") ?: return false
        val helper = hooks.findClass(loader, "p5.e") ?: return false
        val method = helper.getDeclaredMethod("b", Context::class.java, View::class.java, root)
        setter = method
        val installed = hooks.intercept(method) { chain ->
            val view = chain.getArg(1) as? View ?: return@intercept chain.proceed()
            if (!closed) {
                backgrounds[view] = Background(requireNotNull(chain.thisObject),
                    chain.getArg(0) as? Context, WeakReference(chain.getArg(2)))
            }
            // A null root manager selects the OEM solid card background, with no compositor blur.
            val result = if (!closed && hooks.isEnabled(LiveAlert)) {
                chain.proceed(arrayOf(chain.getArg(0), view, null))
            } else chain.proceed()
            if (!closed) {
                hooks.trackPlainBackground(view, LiveAlert)
                onCardDrawn(view)
            }
            result
        }
        if (installed) hooks.preferences.registerOnSharedPreferenceChangeListener(listener)
        return installed
    }

    fun close() {
        closed = true
        hooks.preferences.unregisterOnSharedPreferenceChangeListener(listener)
        main.removeCallbacks(refresh)
        if (Looper.myLooper() == main.looper) { refresh.run(); backgrounds.clear() }
        else main.post { refresh.run(); backgrounds.clear() }
    }
}
