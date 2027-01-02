package com.rrrrrude.bettercolor.data

import androidx.annotation.StringRes
import com.rrrrrude.bettercolor.R

internal enum class FeatureSetting(
    val key: String,
    @param:StringRes val title: Int,
) {
    Notification("translucent_notifications", R.string.translucent_notifications),
    PreventNotificationSwipeDismiss(
        "prevent_notification_swipe_dismiss",
        R.string.prevent_notification_swipe_dismiss,
    ),
    LiveAlert("translucent_live_alert_cards", R.string.translucent_live_alert_cards),
    VolumeRealtimeBlur(
        "volume_realtime_blur",
        R.string.volume_realtime_blur,
    ),
    FullSystemUiEffects("full_systemui_effects", R.string.full_systemui_effects),
    HideWifiActivity("hide_wifi_activity", R.string.hide_wifi_activity),
    ForceWifiStandard("force_wifi_standard", R.string.force_wifi_standard),
    HideMobileActivityAndType("hide_mobile_activity_and_type", R.string.hide_mobile_activity_and_type),
    HideNonDataSim("hide_non_data_sim", R.string.hide_non_data_sim),
    HideDisconnectedBluetooth("hide_disconnected_bluetooth", R.string.hide_disconnected_bluetooth),
    KeepLiveAlertWithNotification(
        "keep_live_alert_with_notification",
        R.string.keep_live_alert_with_notification,
    ),
    ForceDock("force_dock", R.string.force_dock),
    CustomDockRecentTasks(
        "custom_dock_recent_tasks",
        R.string.custom_dock_recent_tasks,
    );

    companion object {
        const val GROUP = "systemui_features"
        const val DOCK_RECENT_TASK_COUNT = "dock_recent_task_count"
    }
}
