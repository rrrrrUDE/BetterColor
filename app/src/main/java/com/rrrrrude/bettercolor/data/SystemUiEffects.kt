package com.rrrrrude.bettercolor.data

import android.content.Context
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object SystemUiEffects {
    val properties = listOf("debug.systemui.anim_level", "debug.systemui.gaussblur_level")

    suspend fun apply(context: Context, enabled: Boolean, execute: suspend (String) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val backup = context.getSharedPreferences("systemui_effects", Context.MODE_PRIVATE)
            fun read(key: String): String {
                val process = ProcessBuilder("/system/bin/getprop", key).start()
                try {
                    check(process.waitFor(2, TimeUnit.SECONDS))
                    check(process.exitValue() == 0)
                    val value = process.inputStream.bufferedReader().use { it.readText().trim() }
                    require(value.isEmpty() || value.toIntOrNull()?.toString() == value)
                    return value
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
            val previous = properties.associateWith(::read)
            if (enabled) {
                val editor = backup.edit()
                previous.forEach { (key, value) -> if (!backup.contains(key)) editor.putString(key, value) }
                check(editor.commit())
            }
            val requested = properties.associateWith { key ->
                if (enabled) "1" else backup.getString(key, "-1").orEmpty().also {
                    require(it.isEmpty() || it.toIntOrNull()?.toString() == it)
                }
            }
            fun Map<String, String>.commands(): String = entries.joinToString(" && ") { (key, value) ->
                "/system/bin/setprop $key '$value' && [ \"\$(/system/bin/getprop $key)\" = '$value' ]"
            }
            val success = execute("${requested.commands()} || { ${previous.commands()}; exit 20; }")
            if (success && !enabled) check(backup.edit().clear().commit())
            success
        }
}
