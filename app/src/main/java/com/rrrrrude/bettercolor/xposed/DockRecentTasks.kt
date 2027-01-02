package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting
import com.rrrrrude.bettercolor.data.DockStyle

internal class DockRecentTasks(
    private val module: BetterColorModule,
    private val preferences: SharedPreferences,
) {
    @Volatile private var count: Int? = null

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == DockStyle.KEY || key == FeatureSetting.ForceDock.key ||
            key == FeatureSetting.CustomDockRecentTasks.key ||
            key == FeatureSetting.DOCK_RECENT_TASK_COUNT
        ) updateCount()
    }

    fun install(loader: ClassLoader) {
        updateCount()
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        runCatching {
            val implementation = loader.loadClass("com.android.quickstep.OplusRecentTasksListTaskBarImpl")
            val loadTasks = implementation.getDeclaredMethod(
                "loadTasksInBackground",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
            )
            module.hook(loadTasks).setId("dock-recent-task-count").intercept { chain ->
                val limit = count
                if (limit != null && chain.getArg(0) == Int.MAX_VALUE) {
                    chain.proceed(arrayOf(limit, chain.getArg(1), chain.getArg(2)))
                } else {
                    chain.proceed()
                }
            }
        }.onFailure {
            close()
            module.log(Log.WARN, "BetterColor", "Unable to set the Dock recent task count", it)
        }
    }

    fun close() = preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)

    private fun updateCount() {
        if (!preferences.getBoolean(FeatureSetting.ForceDock.key, false) || DockStyle.read(preferences) != DockStyle.Tablet) {
            count = null
            return
        }
        count = if (preferences.getBoolean(FeatureSetting.CustomDockRecentTasks.key, false)) {
            preferences.getInt(FeatureSetting.DOCK_RECENT_TASK_COUNT, 1).coerceAtLeast(1)
        } else {
            1
        }
    }
}
