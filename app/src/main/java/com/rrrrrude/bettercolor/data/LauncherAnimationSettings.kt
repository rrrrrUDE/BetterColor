package com.rrrrrude.bettercolor.data

import android.content.SharedPreferences
import androidx.annotation.StringRes
import com.rrrrrude.bettercolor.R

internal enum class LauncherCurveMode(@param:StringRes val title: Int) {
    System(R.string.curve_system), HyperOS(R.string.curve_hyperos), Custom(R.string.curve_custom),
}

internal enum class LauncherAnimationScene(@param:StringRes val title: Int, val type: String) {
    GestureInterrupt(R.string.curve_gesture_interrupt, "GESTURE_TO_DRAG"),
    Open(R.string.curve_open, "OPEN_FROM_HOME"),
    Reopen(R.string.curve_reopen, "REVERSE_TO_OPEN"),
    RemoteReopen(R.string.curve_remote_reopen, "REVERSE_TO_OPEN_REMOTE"),
    GestureHome(R.string.curve_gesture_home, "SWIPE_TO_HOME"),
    Back(R.string.curve_back, "SWIPE_TO_BACK"),
    RemoteHome(R.string.curve_remote_home, "REMOTE_CLOSE_TO_HOME"),
    AssistantHome(R.string.curve_assistant_home, "SWIPE_TO_HOME_ASSISTANT"),
    AssistantRemote(R.string.curve_assistant_remote, "REMOTE_CLOSE_TO_HOME_ASSISTANT");

    val modeKey: String get() = "${LauncherAnimationSettings.PREFIX}${name}_mode"
    fun valueKey(channel: LauncherAnimationChannel, stiffness: Boolean): String =
        "${LauncherAnimationSettings.PREFIX}${name}_${channel.name}_${if (stiffness) "stiffness" else "damping"}"
}

internal enum class LauncherAnimationChannel(@param:StringRes val title: Int, val fieldPrefix: String) {
    CenterX(R.string.curve_center_x, "mCenterX"),
    CenterY(R.string.curve_center_y, "mRectY"),
    Width(R.string.curve_width, "mWidth"),
    Ratio(R.string.curve_ratio, "mRadio"),
    Radius(R.string.curve_radius, "mRectRadius"),
    Alpha(R.string.curve_alpha, "mAlpha"),
}

internal data class LauncherAnimationSettings(
    val modes: Map<LauncherAnimationScene, LauncherCurveMode> = emptyMap(),
    val values: Map<String, Float> = emptyMap(),
    val durationScale: Float = 1f,
) {
    fun mode(scene: LauncherAnimationScene): LauncherCurveMode = modes[scene] ?: LauncherCurveMode.System
    fun value(scene: LauncherAnimationScene, channel: LauncherAnimationChannel, stiffness: Boolean): Float =
        values[scene.valueKey(channel, stiffness)] ?: -1f

    companion object {
        const val PREFIX = "launcher_curve_"
        const val DURATION_KEY = "${PREFIX}duration"
        const val MIN_DURATION = 0.25f
        const val MAX_DURATION = 3f

        fun read(preferences: SharedPreferences): LauncherAnimationSettings {
            val all = preferences.all
            val modes = LauncherAnimationScene.entries.associateWith { scene ->
                LauncherCurveMode.entries.firstOrNull { it.name == all[scene.modeKey] } ?: LauncherCurveMode.System
            }
            val values = buildMap {
                LauncherAnimationScene.entries.forEach { scene ->
                    LauncherAnimationChannel.entries.forEach { channel ->
                        for (stiffness in listOf(false, true)) {
                            val key = scene.valueKey(channel, stiffness)
                            val value = (all[key] as? Number)?.toFloat() ?: -1f
                            if (validValue(value, stiffness)) put(key, value)
                        }
                    }
                }
            }
            val duration = (all[DURATION_KEY] as? Number)?.toFloat()
                ?.takeIf { it.isFinite() && it in MIN_DURATION..MAX_DURATION } ?: 1f
            return LauncherAnimationSettings(modes, values, duration)
        }

        fun validValue(value: Float, stiffness: Boolean): Boolean =
            value.isFinite() && (value == -1f || value > 0f && value <= if (stiffness) 10000f else 4f)
    }
}
