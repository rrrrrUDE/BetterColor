package com.rrrrrude.bettercolor.data

import android.content.SharedPreferences
import androidx.annotation.StringRes
import com.rrrrrude.bettercolor.R

internal enum class DockStyle(@param:StringRes val title: Int, @param:StringRes val summary: Int) {
    Phone(R.string.dock_style_phone, R.string.dock_style_phone_summary),
    Tablet(R.string.dock_style_tablet, R.string.dock_style_tablet_summary);

    companion object {
        const val KEY = "dock_style"

        fun read(preferences: SharedPreferences): DockStyle =
            entries.firstOrNull { it.name == preferences.getString(KEY, null) } ?: Tablet
    }
}
