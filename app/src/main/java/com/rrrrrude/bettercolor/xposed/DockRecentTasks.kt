package com.rrrrrude.bettercolor.xposed

import android.content.SharedPreferences
import android.util.Log
import com.rrrrrude.bettercolor.data.FeatureSetting

internal class DockRecentTasks(
    private val module: BetterColorModule,
    private val preferences: SharedPreferences,
) {
    @Volatile private var count = 1

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == FeatureSetting.CustomDockRecentTasks.key ||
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
                if (chain.getArg(0) == Int.MAX_VALUE) {
                    chain.proceed(arrayOf(count, chain.getArg(1), chain.getArg(2)))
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
        count = if (preferences.getBoolean(FeatureSetting.CustomDockRecentTasks.key, false)) {
            preferences.getInt(FeatureSetting.DOCK_RECENT_TASK_COUNT, 1).coerceAtLeast(1)
        } else {
            1
        }
    }
}
