package com.rrrrrude.bettercolor.xposed

import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting

internal object DisconnectedBluetoothIcon {
    fun install(module: BetterColorModule, loader: ClassLoader, hooks: CardBackgroundHooks) {
        runCatching {
            val type = loader.loadClass("com.oplus.systemui.statusbar.phone.OplusPhoneStatusBarPolicyExImpl")
            val connected = type.getDeclaredField("bluetoothConnected").apply { isAccessible = true }
            val controller = type.getDeclaredField("statusBarIconController").apply { isAccessible = true }
            val slot = type.getDeclaredField("slotBluetooth").apply { isAccessible = true }
            val visibility = loader.loadClass("com.android.systemui.statusbar.phone.StatusBarIconControllerImpl")
                .getDeclaredMethod("setIconVisibility", String::class.java, Boolean::class.javaPrimitiveType)
            hooks.intercept(type.getDeclaredMethod("updateBluetooth\$1")) { chain ->
                val result = chain.proceed()
                if (hooks.isEnabled(FeatureSetting.HideDisconnectedBluetooth)) {
                    runCatching {
                        if (!connected.getBoolean(chain.thisObject)) {
                            visibility.invoke(controller.get(chain.thisObject), slot.get(chain.thisObject), false)
                        }
                    }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to hide disconnected Bluetooth icon", it) }
                }
                result
            }
        }.onFailure { module.log(Log.WARN, "BetterColor", "Unable to install Bluetooth icon option", it) }
    }
}
