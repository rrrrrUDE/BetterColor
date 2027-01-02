package com.rrrrrude.bettercolor.data

import android.content.SharedPreferences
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
    private data class FeatureSnapshot(
        val preferences: SharedPreferences,
        val enabled: Set<FeatureSetting>,
        val recentTaskCount: Int,
        val animations: LauncherAnimationSettings,
        val dockStyle: DockStyle,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connection = MutableStateFlow<FrameworkStatus?>(null)
    val status = connection.asStateFlow()
    private val featureState = MutableStateFlow<Set<FeatureSetting>?>(null)
    internal val features = featureState.asStateFlow()
    private val recentTaskCountState = MutableStateFlow(1)
    internal val recentTaskCount = recentTaskCountState.asStateFlow()
    private val dockStyleState = MutableStateFlow(DockStyle.Tablet)
    internal val dockStyle = dockStyleState.asStateFlow()
    private val launcherAnimationState = MutableStateFlow(LauncherAnimationSettings())
    internal val launcherAnimations = launcherAnimationState.asStateFlow()
    private val animationLevelState = MutableStateFlow<Int?>(null)
    internal val animationLevel = animationLevelState.asStateFlow()
    private var service: XposedService? = null
    private var featurePreferences: SharedPreferences? = null
    private val reloadLock = Mutex()
    private val featureLock = Mutex()

    internal fun refreshAnimationLevel() {
        scope.launch {
            val level = withContext(Dispatchers.IO) { AnimationLevel.readFromApp() }
            animationLevelState.value = if (featureState.value?.contains(FeatureSetting.FullSystemUiEffects) == true) 1 else level
        }
    }

    internal fun changeFeature(feature: FeatureSetting, enabled: Boolean) {
        scope.launch {
            featureLock.withLock {
                val preferences = featurePreferences ?: return@withLock
                val level = animationLevelState.value
                if (feature.requiresCardAnimation && (level == null || level >= AnimationLevel.LOW)) {
                    return@withLock
                }
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        check(preferences.edit().putBoolean(feature.key, enabled).commit())
                        preferences.readFeatures()
                    }
                }
                if (featurePreferences !== preferences) return@withLock
                result.onSuccess {
                    featureState.value = it
                    if (feature == FeatureSetting.FullSystemUiEffects) refreshAnimationLevel()
                }
                    .onFailure { logs.info("Unable to change ${feature.key}: ${it.javaClass.simpleName}") }
            }
        }
    }

    internal fun changeDockStyle(style: DockStyle) {
        scope.launch {
            featureLock.withLock {
                val preferences = featurePreferences ?: return@withLock
                val result = withContext(Dispatchers.IO) {
                    runCatching { check(preferences.edit().putString(DockStyle.KEY, style.name).commit()) }
                }
                if (featurePreferences === preferences) {
                    result.onSuccess { dockStyleState.value = style }
                        .onFailure { logs.info("Unable to change Dock style: ${it.javaClass.simpleName}") }
                }
            }
        }
    }

    internal fun changeRecentTaskCount(count: Int) {
        val next = count.coerceAtLeast(1)
        scope.launch {
            featureLock.withLock {
                val preferences = featurePreferences ?: return@withLock
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        check(preferences.edit().putInt(FeatureSetting.DOCK_RECENT_TASK_COUNT, next).commit())
                    }
                }
                if (featurePreferences === preferences) {
                    result.onSuccess { recentTaskCountState.value = next }
                        .onFailure { logs.info("Unable to change Dock recent task count: ${it.javaClass.simpleName}") }
                }
            }
        }
    }

    private fun SharedPreferences.readFeatures(): Set<FeatureSetting> =
        FeatureSetting.entries.filterTo(mutableSetOf()) { getBoolean(it.key, false) }

    internal fun changeLauncherDuration(value: Float) {
        if (!value.isFinite() || value !in LauncherAnimationSettings.MIN_DURATION..LauncherAnimationSettings.MAX_DURATION) return
        updateLauncherAnimations { putFloat(LauncherAnimationSettings.DURATION_KEY, value) }
    }

    private fun updateLauncherAnimations(edit: SharedPreferences.Editor.() -> Unit) {
        scope.launch {
            featureLock.withLock {
                val preferences = featurePreferences ?: return@withLock
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        check(preferences.edit().apply(edit).commit())
                        LauncherAnimationSettings.read(preferences)
                    }
                }
                if (featurePreferences !== preferences) return@withLock
                result.onSuccess { launcherAnimationState.value = it }
                    .onFailure { logs.info("Unable to change Launcher animation settings: ${it.javaClass.simpleName}") }
            }
        }
    }

    fun connect() {
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(bound: XposedService) {
                scope.launch {
                    service = bound
                    connection.value = null
                    featurePreferences = null
                    featureState.value = null
                    recentTaskCountState.value = 1
                    val framework = withContext(Dispatchers.IO) {
                        runCatching { FrameworkStatus(bound.frameworkName, bound.frameworkVersion, bound.apiVersion) }
                    }
                    if (service !== bound) return@launch
                    connection.value = framework.getOrNull()
                    framework.onSuccess {
                        logs.info("Framework connected: ${it.name} ${it.version} (API ${it.api})")
                    }.onFailure { logs.info("Framework status failed: ${it.javaClass.simpleName}") }
                    if ((framework.getOrNull()?.api ?: 0) >= XposedService.API_102) {
                        val features = withContext(Dispatchers.IO) {
                            runCatching {
                                val preferences = bound.getRemotePreferences(FeatureSetting.GROUP)
                                FeatureSnapshot(
                                    preferences,
                                    preferences.readFeatures(),
                                    preferences.getInt(FeatureSetting.DOCK_RECENT_TASK_COUNT, 1).coerceAtLeast(1),
                                    LauncherAnimationSettings.read(preferences),
                                    DockStyle.read(preferences),
                                )
                            }
                        }
                        if (service !== bound) return@launch
                        features.onSuccess { (preferences, enabled, recentTaskCount, animations, dockStyle) ->
                            featurePreferences = preferences
                            featureState.value = enabled
                            recentTaskCountState.value = recentTaskCount
                            launcherAnimationState.value = animations
                            dockStyleState.value = dockStyle
                            refreshAnimationLevel()
                        }.onFailure { logs.info("Feature preferences unavailable: ${it.javaClass.simpleName}") }
                    }
                }
            }

            override fun onServiceDied(bound: XposedService) {
                scope.launch {
                    if (service === bound) {
                        service = null
                        connection.value = null
                        featurePreferences = null
                        featureState.value = null
                        recentTaskCountState.value = 1
                        launcherAnimationState.value = LauncherAnimationSettings()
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
