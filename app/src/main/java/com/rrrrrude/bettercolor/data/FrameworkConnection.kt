package com.rrrrrude.bettercolor.data

import com.rrrrrude.bettercolor.R
import io.github.libxposed.service.HookedTarget
import io.github.libxposed.service.HotReloadResult
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class FrameworkStatus(val name: String, val version: String, val api: Int)

data class ReloadFeedback(val message: Int, val succeeded: Int = 0, val failed: Int = 0)

class FrameworkConnection(private val logs: AppLogs, private val settings: AppSettings) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connection = MutableStateFlow<FrameworkStatus?>(null)
    val status = connection.asStateFlow()
    private var service: XposedService? = null
    private val reloadLock = Mutex()

    fun connect() {
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(bound: XposedService) {
                scope.launch {
                    service = bound
                    connection.value = null
                    val framework = withContext(Dispatchers.IO) {
                        runCatching { FrameworkStatus(bound.frameworkName, bound.frameworkVersion, bound.apiVersion) }
                    }
                    if (service !== bound) return@launch
                    connection.value = framework.getOrNull()
                    framework.onSuccess {
                        logs.info("Framework connected: ${it.name} ${it.version} (API ${it.api})")
                    }.onFailure { logs.info("Framework status failed: ${it.javaClass.simpleName}") }
                }
            }

            override fun onServiceDied(bound: XposedService) {
                scope.launch {
                    if (service === bound) {
                        service = null
                        connection.value = null
                        logs.info("Framework disconnected")
                    }
                }
            }
        })
    }

    suspend fun reload(): ReloadFeedback = reloadLock.withLock {
        val bound = service
        if (bound == null || (status.value?.api ?: 0) < XposedService.API_102) {
            return@withLock ReloadFeedback(R.string.reload_disconnected)
        }
        try {
            withContext(Dispatchers.IO) {
                val running = bound.runningTargets
                if (running.isEmpty()) return@withContext ReloadFeedback(R.string.reload_no_targets)
                val pending = running.filter {
                    it.state == HookedTarget.State.STALE || it.state == HookedTarget.State.FAILED
                }
                if (pending.isEmpty()) return@withContext ReloadFeedback(R.string.reload_current)
                val results = coroutineScope {
                    pending.map { target -> async { reloadTarget(bound, target) } }.awaitAll()
                }
                val succeeded = results.count { it }
                val failed = results.size - succeeded
                logs.info("Hot reload completed: $succeeded succeeded, $failed failed")
                ReloadFeedback(R.string.reload_done, succeeded, failed)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logs.info("Hot reload failed: ${error.javaClass.simpleName}")
            ReloadFeedback(R.string.reload_failed)
        }
    }

    private suspend fun reloadTarget(bound: XposedService, target: HookedTarget): Boolean {
        val result = CompletableDeferred<Boolean>()
        try {
            bound.hotReloadModule(target, null) { _, update ->
                if (update.status() != HotReloadResult.Status.IN_PROGRESS) {
                    settings.debug("Hot reload ${target.processName}: ${update.status()}")
                    result.complete(update.status() == HotReloadResult.Status.SUCCEEDED)
                }
            }
        } catch (error: Exception) {
            settings.debug("Hot reload ${target.processName}: ${error.javaClass.simpleName}")
            return false
        }
        return withTimeoutOrNull(30_000) { result.await() } ?: false
    }
}
