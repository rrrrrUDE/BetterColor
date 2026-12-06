package com.rrrrrude.bettercolor.data

import androidx.annotation.StringRes
import com.rrrrrude.bettercolor.R

internal enum class CardFeature(val key: String, @param:StringRes val title: Int) {
    Notification("translucent_notifications", R.string.translucent_notifications),
    LiveAlert("translucent_live_alert_cards", R.string.translucent_live_alert_cards);

    companion object {
        const val GROUP = "systemui_features"
    }
}

internal object AnimationLevel {
    private const val PROPERTY = "persist.sys.oplus.anim_level"
    private const val OVERRIDE = "debug.systemui.gaussblur_level"
    const val LOW = 1

    fun readFromApp(): Int {
        fun read(key: String): Int? = runCatching {
            val process = ProcessBuilder("/system/bin/getprop", key).start()
            try {
                process.inputStream.bufferedReader().use { it.readLine()?.trim()?.toIntOrNull() }
            } finally {
                process.destroy()
            }
        }.getOrNull()

        return read(OVERRIDE)?.takeUnless { it == -1 } ?: read(PROPERTY) ?: -1
    }
}
