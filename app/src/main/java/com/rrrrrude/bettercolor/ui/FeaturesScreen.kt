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
import com.rrrrrude.bettercolor.data.CardFeature
import com.rrrrrude.bettercolor.data.FrameworkConnection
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
internal enum class FeaturePage(@param:StringRes val title: Int) {
    LiquidGlass(R.string.feature_liquid_glass),
    SystemUi(R.string.feature_system_ui),
    Launcher(R.string.feature_launcher),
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
                FeaturePage.LiveAlert -> Card { CardBackgroundSwitch(CardFeature.LiveAlert, framework) }
                FeaturePage.Notifications -> Card { CardBackgroundSwitch(CardFeature.Notification, framework) }
                FeaturePage.LiquidGlass, FeaturePage.Dock -> Unit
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
private fun CardBackgroundSwitch(feature: CardFeature, framework: FrameworkConnection) {
    val features by framework.cardFeatures.collectAsState()
    val level by framework.animationLevel.collectAsState()
    val summary = when {
        level == AnimationLevel.LOW -> stringResource(R.string.feature_animation_low)
        features == null -> stringResource(R.string.feature_framework_required)
        else -> null
    }
    SwitchPreference(
        title = stringResource(feature.title),
        summary = summary,
        enabled = level != null && level != AnimationLevel.LOW && features != null,
        checked = level != AnimationLevel.LOW && features?.contains(feature) == true,
        onCheckedChange = { framework.changeCardFeature(feature, it) },
    )
}
