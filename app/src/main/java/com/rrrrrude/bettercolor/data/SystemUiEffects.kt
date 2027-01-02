package com.rrrrrude.bettercolor.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object SystemUiEffects {
    val properties = setOf("debug.systemui.anim_level", "debug.systemui.gaussblur_level")

    suspend fun restoreLegacyProperties(context: Context, execute: suspend (String) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val backup = context.getSharedPreferences("systemui_effects", Context.MODE_PRIVATE)
            val originals = properties.filter(backup::contains).associateWith { key ->
                backup.getString(key, null).orEmpty().also {
                    require(it.isEmpty() || it.toIntOrNull()?.toString() == it)
                }
            }
            if (originals.isEmpty()) return@withContext true
            // Only undo values written by the old version; preserve subsequent external changes.
            val commands = originals.entries.joinToString("\n") { (key, value) ->
                """
                if [ "${'$'}(/system/bin/getprop $key)" = 1 ]; then
                    /system/bin/setprop $key '$value' || migration_failed=1
                    [ "${'$'}(/system/bin/getprop $key)" = '$value' ] || migration_failed=1
                fi
                """.trimIndent()
            }
            val success = execute("migration_failed=0\n$commands\n[ \"${'$'}migration_failed\" = 0 ]")
            if (success) check(backup.edit().clear().commit())
            success
        }
}
