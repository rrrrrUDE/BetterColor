package com.rrrrrude.bettercolor.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rrrrrude.bettercolor.R
import com.rrrrrude.bettercolor.data.AnimationLevel
import com.rrrrrude.bettercolor.data.AppRestarter
import com.rrrrrude.bettercolor.data.FeatureSetting
import com.rrrrrude.bettercolor.data.FrameworkConnection
import com.rrrrrude.bettercolor.data.RestartTarget
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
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
}

@Composable
internal fun FeaturesScreen(padding: PaddingValues, open: (FeaturePage) -> Unit) {
    FeatureList(padding) {
        SmallTitle(text = stringResource(R.string.feature_global))
        Card {
            FeatureLink(FeaturePage.LiquidGlass, open)
        }
        SmallTitle(text = stringResource(R.string.feature_local))
        Card {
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
    open: (FeaturePage) -> Unit,
    onBack: () -> Unit,
) {
    val scroll = MiuixScrollBehavior()
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(page.title),
                scrollBehavior = scroll,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    page.restartTarget?.let { RestartAction(it, page.title, restarter) }
                },
            )
        },
    ) { padding ->
        FeatureList(padding, Modifier.nestedScroll(scroll.nestedScrollConnection)) {
            when (page) {
                FeaturePage.SystemUi -> Card {
                    FeatureLink(FeaturePage.LiveAlert, open)
                    FeatureLink(FeaturePage.Notifications, open)
                }
                FeaturePage.Launcher -> Card { FeatureLink(FeaturePage.Dock, open) }
                FeaturePage.LiveAlert -> Card { FeatureSwitch(FeatureSetting.LiveAlert, framework) }
                FeaturePage.Notifications -> Card {
                    FeatureSwitch(FeatureSetting.Notification, framework)
                    FeatureSwitch(FeatureSetting.PreventNotificationSwipeDismiss, framework)
                }
                FeaturePage.Dock -> Card { FeatureSwitch(FeatureSetting.ForceDock, framework) }
                FeaturePage.LiquidGlass -> Unit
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
    ArrowPreference(title = stringResource(page.title), onClick = { open(page) })
}

@Composable
private fun FeatureSwitch(feature: FeatureSetting, framework: FrameworkConnection) {
    val features by framework.features.collectAsState()
    val level by framework.animationLevel.collectAsState()
    val lowAnimation = feature.requiresCardAnimation && level == AnimationLevel.LOW
    val summary = when {
        lowAnimation -> stringResource(R.string.feature_animation_low)
        features == null -> stringResource(R.string.feature_framework_required)
        feature == FeatureSetting.ForceDock -> stringResource(R.string.force_dock_summary)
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
