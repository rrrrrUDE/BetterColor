package com.rrrrrude.bettercolor.data

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import com.rrrrrude.bettercolor.R
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val ROOT_UNAVAILABLE = 10
private const val RESTART_FAILED = 20
private const val REQUIRE_ROOT = "[ \"\$(/system/bin/id -u)\" = 0 ] || exit $ROOT_UNAVAILABLE"

internal enum class RestartTarget(
    val packageName: String,
    val waitsForRelaunch: Boolean,
) {
    SystemUi("com.android.systemui", true),
    Launcher("com.android.launcher", false),
}

private enum class RootCommandResult { Success, RootUnavailable, CommandFailed, TimedOut }

internal class AppRestarter(private val context: Context, private val logs: AppLogs) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val rootLock = Mutex()
    private val restartInProgress = MutableStateFlow(false)
    val restarting = restartInProgress.asStateFlow()

    suspend fun hasRootAccess(): Boolean =
        runRootCommand("Root check", REQUIRE_ROOT) == RootCommandResult.Success

    suspend fun restoreLegacySystemUiEffects(): Boolean {
        val success = runCatching {
            SystemUiEffects.restoreLegacyProperties(context) { command ->
                runRootCommand("Restore legacy System UI properties", "$REQUIRE_ROOT\n$command") == RootCommandResult.Success
            }
        }.onFailure { logs.info("Unable to change System UI effects: ${it.javaClass.simpleName}") }.getOrDefault(false)
        if (!success) Toast.makeText(context, R.string.full_systemui_effects_failed, Toast.LENGTH_SHORT).show()
        return success
    }

    fun restart(target: RestartTarget, @StringRes targetName: Int) {
        if (!restartInProgress.compareAndSet(false, true)) return
        scope.launch {
            try {
                val result = runRootCommand("Restart $target", restartCommand(target))
                val message = when (result) {
                    RootCommandResult.Success -> R.string.restart_stopped
                    RootCommandResult.RootUnavailable -> R.string.restart_without_root
                    RootCommandResult.CommandFailed -> R.string.restart_failed
                    RootCommandResult.TimedOut -> R.string.restart_timeout
                }
                Toast.makeText(
                    context,
                    context.getString(message, context.getString(targetName)),
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                restartInProgress.value = false
            }
        }
    }

    private fun restartCommand(target: RestartTarget): String = """
        $REQUIRE_ROOT
        old_pid=${'$'}(/system/bin/pidof -s ${target.packageName}) || exit $RESTART_FAILED
        kill -KILL "${'$'}old_pid" || exit $RESTART_FAILED
        for attempt in 1 2 3 4 5 6 7 8 9 10; do
            /system/bin/sleep 1
            new_pid=${'$'}(/system/bin/pidof -s ${target.packageName})
            if [ "${'$'}new_pid" != "${'$'}old_pid" ]; then
                if [ "${target.waitsForRelaunch}" = false ] || [ -n "${'$'}new_pid" ]; then
                    exit 0
                fi
            fi
        done
        exit $RESTART_FAILED
    """.trimIndent()

    private suspend fun runRootCommand(operation: String, command: String): RootCommandResult =
        rootLock.withLock { runInterruptible(Dispatchers.IO) { execute(operation, command) } }

    private fun execute(operation: String, command: String): RootCommandResult {
        val process = try {
            ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .redirectOutput(File("/dev/null"))
                .start()
        } catch (error: IOException) {
            logs.info("Unable to launch su: ${error.javaClass.simpleName}")
            return RootCommandResult.RootUnavailable
        } catch (error: SecurityException) {
            logs.info("Unable to launch su: ${error.javaClass.simpleName}")
            return RootCommandResult.RootUnavailable
        }

        try {
            if (!process.waitFor(45, TimeUnit.SECONDS)) {
                logs.info("$operation timed out")
                return RootCommandResult.TimedOut
            }
            val exitCode = process.exitValue()
            logs.info("$operation exited with status $exitCode")
            return when (exitCode) {
                0 -> RootCommandResult.Success
                RESTART_FAILED -> RootCommandResult.CommandFailed
                else -> RootCommandResult.RootUnavailable
            }
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }
}
