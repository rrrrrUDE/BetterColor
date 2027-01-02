package com.rrrrrude.bettercolor.data

import android.content.SharedPreferences

internal data class LauncherAnimationSettings(val durationScale: Float = 1f) {
    companion object {
        const val DURATION_KEY = "launcher_curve_duration"
        const val MIN_DURATION = 0.25f
        const val MAX_DURATION = 3f

        fun read(preferences: SharedPreferences): LauncherAnimationSettings = LauncherAnimationSettings(
            (preferences.all[DURATION_KEY] as? Number)?.toFloat()
                ?.takeIf { it.isFinite() && it in MIN_DURATION..MAX_DURATION } ?: 1f,
        )
    }
}
