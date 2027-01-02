package com.rrrrrude.bettercolor.data

import androidx.annotation.StringRes
import com.rrrrrude.bettercolor.R

internal enum class FeatureSetting(
    val key: String,
    @param:StringRes val title: Int,
    val requiresCardAnimation: Boolean = true,
) {
    Notification("translucent_notifications", R.string.translucent_notifications),
    PreventNotificationSwipeDismiss(
        "prevent_notification_swipe_dismiss",
        R.string.prevent_notification_swipe_dismiss,
        requiresCardAnimation = false,
    ),
    LiveAlert("translucent_live_alert_cards", R.string.translucent_live_alert_cards),
    VolumeRealtimeBlur(
        "volume_realtime_blur",
        R.string.volume_realtime_blur,
        requiresCardAnimation = false,
    ),
    FullSystemUiEffects("full_systemui_effects", R.string.full_systemui_effects, requiresCardAnimation = false),
    HideWifiActivity("hide_wifi_activity", R.string.hide_wifi_activity, requiresCardAnimation = false),
    ForceWifiStandard("force_wifi_standard", R.string.force_wifi_standard, requiresCardAnimation = false),
    HideMobileActivityAndType("hide_mobile_activity_and_type", R.string.hide_mobile_activity_and_type, requiresCardAnimation = false),
    HideNonDataSim("hide_non_data_sim", R.string.hide_non_data_sim, requiresCardAnimation = false),
    HideDisconnectedBluetooth("hide_disconnected_bluetooth", R.string.hide_disconnected_bluetooth, requiresCardAnimation = false),
    KeepLiveAlertWithNotification(
        "keep_live_alert_with_notification",
        R.string.keep_live_alert_with_notification,
        requiresCardAnimation = false,
    ),
    ForceDock("force_dock", R.string.force_dock, requiresCardAnimation = false),
    CustomDockRecentTasks(
        "custom_dock_recent_tasks",
        R.string.custom_dock_recent_tasks,
        requiresCardAnimation = false,
    );

    companion object {
        const val GROUP = "systemui_features"
        const val DOCK_RECENT_TASK_COUNT = "dock_recent_task_count"
    }
}

internal object AnimationLevel {
    private const val PROPERTY = "persist.sys.oplus.anim_level"
    private const val OVERRIDE = "debug.systemui.gaussblur_level"
    const val LOW = 3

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
