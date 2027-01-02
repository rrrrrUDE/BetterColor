package com.rrrrrude.bettercolor.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rrrrrude.bettercolor.R
import com.rrrrrude.bettercolor.data.AnimationLevel
import com.rrrrrude.bettercolor.data.AppRestarter
import com.rrrrrude.bettercolor.data.FeatureSetting
import com.rrrrrude.bettercolor.data.FrameworkConnection
import com.rrrrrude.bettercolor.data.DockStyle
import com.rrrrrude.bettercolor.data.RestartTarget
import kotlinx.serialization.Serializable
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.symbol.toImageVector

@Serializable
internal enum class FeaturePage(
    @param:StringRes val title: Int,
    val restartTarget: RestartTarget? = null,
) {
    LiquidGlass(R.string.feature_liquid_glass),
    SystemUi(R.string.feature_system_ui, RestartTarget.SystemUi),
    Launcher(R.string.feature_launcher, RestartTarget.Launcher),
    LiveAlert(R.string.feature_live_alert),
    Notifications(R.string.feature_notifications),
    Dock(R.string.feature_dock),
    AnimationCurves(R.string.launcher_curves),
    StatusBarIcons(R.string.status_bar_icons),
}

@Composable
internal fun FeaturesScreen(padding: PaddingValues, open: (FeaturePage) -> Unit) {
    FeatureList(padding) {
        SmallTitle(text = stringResource(R.string.feature_global))
        GlassCard(colors = CardDefaults.defaultColors()) {
            FeatureLink(FeaturePage.LiquidGlass, open)
        }
        SmallTitle(text = stringResource(R.string.feature_local))
        GlassCard(colors = CardDefaults.defaultColors()) {
            FeatureLink(FeaturePage.SystemUi, open)
            FeatureLink(FeaturePage.Launcher, open)
        }
    }
}

@Composable
internal fun FeatureDetailScreen(
    page: FeaturePage,
    framework: FrameworkConnection,
    restarter: AppRestarter,
    blur: Boolean,
    open: (FeaturePage) -> Unit,
    onBack: () -> Unit,
) {
    val scroll = MiuixScrollBehavior()
    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = stringResource(page.title),
                isContentScrolled = true,
                scrollBehavior = scroll,
                backdrop = backdrop,
                progressiveBlur = blur,
                fill = legacyHeaderButtonFill(),
                navigationIcon = {
                    GlassIconButton(
                        onClick = onBack,
                        inheritTopBarMaterial = false,
                        backdrop = backdrop,
                        material = headerGlassMaterial(),
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    page.restartTarget?.let { RestartAction(it, page.title, restarter, backdrop) }
                },
            )
        },
    ) { padding ->
        val capture = Modifier.layerBackdrop(backdrop)
        FeatureList(padding, capture.nestedScroll(scroll.nestedScrollConnection)) {
            when (page) {
                FeaturePage.SystemUi -> GlassCard(colors = CardDefaults.defaultColors()) {
                    FullSystemUiEffectsPreference(framework, restarter)
                    FeatureLink(FeaturePage.LiveAlert, open)
                    FeatureLink(FeaturePage.Notifications, open)
                    FeatureLink(FeaturePage.StatusBarIcons, open)
                    FeatureSwitch(FeatureSetting.VolumeRealtimeBlur, framework)
                }
                FeaturePage.Launcher -> GlassCard(colors = CardDefaults.defaultColors()) {
                    FeatureLink(FeaturePage.Dock, open)
                    FeatureLink(FeaturePage.AnimationCurves, open)
                }
                FeaturePage.LiveAlert -> GlassCard(colors = CardDefaults.defaultColors()) {
                    FeatureSwitch(FeatureSetting.LiveAlert, framework)
                    FeatureSwitch(FeatureSetting.KeepLiveAlertWithNotification, framework)
                }
                FeaturePage.Notifications -> GlassCard(colors = CardDefaults.defaultColors()) {
                    FeatureSwitch(FeatureSetting.Notification, framework)
                    FeatureSwitch(FeatureSetting.PreventNotificationSwipeDismiss, framework)
                }
                FeaturePage.StatusBarIcons -> GlassCard(colors = CardDefaults.defaultColors()) {
                    FeatureSwitch(FeatureSetting.HideWifiActivity, framework)
                    FeatureSwitch(FeatureSetting.ForceWifiStandard, framework)
                    FeatureSwitch(FeatureSetting.HideMobileActivityAndType, framework)
                    FeatureSwitch(FeatureSetting.HideNonDataSim, framework)
                    FeatureSwitch(FeatureSetting.HideDisconnectedBluetooth, framework)
                }
                FeaturePage.Dock -> DockPreferences(framework)
                FeaturePage.LiquidGlass -> Unit
                FeaturePage.AnimationCurves -> LauncherAnimationPreferences(framework, backdrop)
            }
        }
    }
}

@Composable
private fun FeatureList(padding: PaddingValues, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val direction = LocalLayoutDirection.current
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            end = padding.calculateEndPadding(direction) + 16.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        ),
    ) {
        item { content() }
    }
}

@Composable
private fun FeatureLink(page: FeaturePage, open: (FeaturePage) -> Unit) {
    ArrowPreference(
        title = stringResource(page.title),
        modifier = Modifier.navTransitionSource(
            route = ScreenRoute.Feature(page),
            containerColor = MiuixTheme.colorScheme.surfaceContainer,
            sourceKey = page.name,
        ),
        onClick = { open(page) },
    )
}

@Composable
private fun FeatureSwitch(feature: FeatureSetting, framework: FrameworkConnection) {
    val features by framework.features.collectAsState()
    val level by framework.animationLevel.collectAsState()
    val lowAnimation = feature.requiresCardAnimation && (level ?: -1) >= AnimationLevel.LOW
    val summary = when {
        lowAnimation -> stringResource(R.string.feature_animation_low)
        features == null -> stringResource(R.string.feature_framework_required)
        feature == FeatureSetting.CustomDockRecentTasks -> stringResource(R.string.custom_dock_recent_tasks_summary)
        feature == FeatureSetting.KeepLiveAlertWithNotification ->
            stringResource(R.string.keep_live_alert_with_notification_summary)
        feature == FeatureSetting.VolumeRealtimeBlur -> stringResource(R.string.volume_realtime_blur_summary)
        feature in setOf(
            FeatureSetting.HideWifiActivity, FeatureSetting.ForceWifiStandard, FeatureSetting.HideMobileActivityAndType,
            FeatureSetting.HideNonDataSim, FeatureSetting.HideDisconnectedBluetooth,
        ) -> stringResource(R.string.status_bar_icons_summary)
        else -> null
    }
    SwitchPreference(
        title = stringResource(feature.title),
        summary = summary,
        enabled = features != null && !lowAnimation && (!feature.requiresCardAnimation || level != null),
        checked = !lowAnimation && features?.contains(feature) == true,
        onCheckedChange = { framework.changeFeature(feature, it) },
    )
}

@Composable
private fun FullSystemUiEffectsPreference(framework: FrameworkConnection, restarter: AppRestarter) {
    val features by framework.features.collectAsState()
    val scope = rememberCoroutineScope()
    var applying by remember { mutableStateOf(false) }
    SwitchPreference(
        title = stringResource(R.string.full_systemui_effects),
        summary = stringResource(R.string.full_systemui_effects_summary),
        checked = features?.contains(FeatureSetting.FullSystemUiEffects) == true,
        enabled = features != null && !applying,
        onCheckedChange = { enabled ->
            applying = true
            scope.launch {
                try {
                    if (restarter.setFullSystemUiEffects(enabled)) {
                        framework.changeFeature(FeatureSetting.FullSystemUiEffects, enabled)
                        framework.refreshAnimationLevel()
                    }
                } finally {
                    applying = false
                }
            }
        },
    )
}

@Composable
private fun DockPreferences(framework: FrameworkConnection) {
    val features by framework.features.collectAsState()
    val style by framework.dockStyle.collectAsState()
    GlassCard(colors = CardDefaults.defaultColors()) {
        FeatureSwitch(FeatureSetting.ForceDock, framework)
    }
    ExpandablePreferences(visible = features?.contains(FeatureSetting.ForceDock) == true) {
        SmallTitle(stringResource(R.string.dock_style))
        GlassCard(colors = CardDefaults.defaultColors()) {
            DockStyle.entries.forEach { option ->
                CheckboxPreference(
                    title = stringResource(option.title),
                    summary = stringResource(option.summary),
                    checkboxLocation = CheckboxLocation.Start,
                    checked = style == option,
                    onCheckedChange = { if (it) framework.changeDockStyle(option) },
                )
            }
        }
        ExpandablePreferences(visible = style == DockStyle.Tablet) {
            GlassCard(modifier = Modifier.padding(top = 12.dp), colors = CardDefaults.defaultColors()) {
                FeatureSwitch(FeatureSetting.CustomDockRecentTasks, framework)
                DockRecentTaskCount(framework)
            }
        }
    }
}

@Composable
private fun DockRecentTaskCount(framework: FrameworkConnection) {
    val features by framework.features.collectAsState()
    val count by framework.recentTaskCount.collectAsState()
    val textState = rememberTextFieldState(initialText = count.toString())
    LaunchedEffect(count) {
        if (textState.text.toString().toIntOrNull() != count) {
            textState.setTextAndPlaceCursorAtEnd(count.toString())
        }
    }
    LaunchedEffect(textState) {
        androidx.compose.runtime.snapshotFlow { textState.text.toString() }.collect { text ->
            text.toIntOrNull()?.takeIf { it > 0 }?.let(framework::changeRecentTaskCount)
        }
    }
    ExpandablePreferences(visible = features?.contains(FeatureSetting.CustomDockRecentTasks) == true) {
        GlassTextField(
            state = textState,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            label = stringResource(R.string.dock_recent_task_count),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            lineLimits = TextFieldLineLimits.SingleLine,
        )
    }
}
