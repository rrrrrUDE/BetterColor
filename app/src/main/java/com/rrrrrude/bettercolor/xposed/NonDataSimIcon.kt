package com.rrrrrude.bettercolor.xposed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import android.view.View
import com.rrrrrude.bettercolor.data.FeatureSetting
import java.util.WeakHashMap

internal class NonDataSimIcon(private val module: BetterColorModule, private val hooks: CardBackgroundHooks) {
    private data class IconState(val subscriptionId: Int, var requestedVisibility: Int)
    private val icons = WeakHashMap<View, IconState>()
    private val main = Handler(Looper.getMainLooper())
    private val refreshing = ThreadLocal<Boolean>()
    @Volatile private var dataSubscription = SubscriptionManager.INVALID_SUBSCRIPTION_ID
    private var context: Context? = null
    private var telephony: TelephonyManager? = null
    private var receiverRegistered = false
    private val callback = object : TelephonyCallback(), TelephonyCallback.ActiveDataSubscriptionIdListener {
        override fun onActiveDataSubscriptionIdChanged(subId: Int) = updateDataSubscription()
    }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = updateDataSubscription()
    }
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == FeatureSetting.HideNonDataSim.key) main.post { refresh() }
    }

    fun install(loader: ClassLoader) {
        runCatching {
            val mobileView = loader.loadClass("com.android.systemui.statusbar.pipeline.mobile.ui.view.ModernStatusBarMobileView")
            val model = loader.loadClass("com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.LocationBasedMobileViewModel")
            val subscription = model.getDeclaredMethod("getSubscriptionId")
            val bind = loader.loadClass("com.oplus.systemui.statusbar.pipeline.OplusMobileSignalExImpl")
                .declaredMethods.single { it.name == "bindEx" && it.parameterCount == 5 }
            hooks.intercept(View::class.java.getDeclaredMethod("setVisibility", Int::class.javaPrimitiveType)) { chain ->
                val view = chain.thisObject as View
                if (!mobileView.isInstance(view)) return@intercept chain.proceed()
                val requested = chain.getArg(0) as Int
                val visibility = if (refreshing.get() == true) requested else synchronized(icons) {
                    icons[view]?.let { state ->
                        state.requestedVisibility = requested
                        effectiveVisibility(state)
                    } ?: requested
                }
                if (visibility == requested) chain.proceed() else chain.proceed(arrayOf(visibility))
            }
            hooks.intercept(bind) { chain ->
                val view = chain.getArg(1) as? View
                if (view != null && mobileView.isInstance(view)) {
                    runCatching {
                        val id = subscription.invoke(chain.getArg(0)) as Int
                        synchronized(icons) {
                            icons[view] = IconState(id, icons[view]?.requestedVisibility ?: view.visibility)
                        }
                        observe(view.context.applicationContext)
                    }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to track mobile status icon", it) }
                }
                val result = chain.proceed()
                refresh()
                result
            }
            hooks.preferences.registerOnSharedPreferenceChangeListener(listener)
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to install data SIM icon option", it) }
    }

    private fun observe(appContext: Context) {
        if (context != null) return
        context = appContext
        updateDataSubscription()
        runCatching {
            appContext.registerReceiver(
                receiver, IntentFilter("android.intent.action.ACTION_DEFAULT_DATA_SUBSCRIPTION_CHANGED"), Context.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to observe default data SIM", it) }
        runCatching {
            val manager = appContext.getSystemService(TelephonyManager::class.java)
            manager.registerTelephonyCallback(appContext.mainExecutor, callback)
            telephony = manager
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to observe active data SIM", it) }
    }

    private fun updateDataSubscription() {
        dataSubscription = runCatching {
            SubscriptionManager.getActiveDataSubscriptionId().takeIf(SubscriptionManager::isValidSubscriptionId)
                ?: SubscriptionManager.getDefaultDataSubscriptionId()
        }.getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        refresh()
    }

    private fun effectiveVisibility(state: IconState): Int =
        if (hooks.isEnabled(FeatureSetting.HideNonDataSim) && SubscriptionManager.isValidSubscriptionId(dataSubscription) &&
            state.subscriptionId != dataSubscription
        ) View.GONE else state.requestedVisibility

    private fun refresh() {
        if (Looper.myLooper() != main.looper) {
            main.post { refresh() }
            return
        }
        val updates = synchronized(icons) { icons.map { (view, state) -> view to effectiveVisibility(state) } }
        applyVisibility(updates)
    }

    private fun applyVisibility(updates: List<Pair<View, Int>>) {
        refreshing.set(true)
        try {
            updates.forEach { (view, visibility) -> if (view.visibility != visibility) view.visibility = visibility }
        } finally {
            refreshing.remove()
        }
    }

    fun close() {
        hooks.preferences.unregisterOnSharedPreferenceChangeListener(listener)
        runCatching { telephony?.unregisterTelephonyCallback(callback) }
            .onFailure { module.log(Log.WARN, "BetterColor", "Unable to stop observing active data SIM", it) }
        if (receiverRegistered) runCatching { context?.unregisterReceiver(receiver) }
            .onFailure { module.log(Log.WARN, "BetterColor", "Unable to stop observing default data SIM", it) }
        val originals = synchronized(icons) {
            icons.map { (view, state) -> view to state.requestedVisibility }.also { icons.clear() }
        }
        if (Looper.myLooper() == main.looper) applyVisibility(originals) else main.post { applyVisibility(originals) }
    }
}
