package com.rrrrrude.bettercolor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rrrrrude.bettercolor.R
import com.rrrrrude.bettercolor.data.FrameworkConnection
import com.rrrrrude.bettercolor.data.LauncherAnimationChannel
import com.rrrrrude.bettercolor.data.LauncherAnimationScene
import com.rrrrrude.bettercolor.data.LauncherAnimationSettings
import com.rrrrrude.bettercolor.data.LauncherCurveMode
import java.util.Locale
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun LauncherAnimationPreferences(
    framework: FrameworkConnection,
    backdrop: Backdrop?,
    openScene: (LauncherAnimationScene) -> Unit,
) {
    val settings by framework.launcherAnimations.collectAsState()
    val features by framework.features.collectAsState()
    val enabled = features != null
    GlassCard(colors = CardDefaults.defaultColors()) {
        GlassDropdownPreference(
            title = stringResource(R.string.curve_template),
            summary = if (settings.mode == LauncherCurveMode.HyperOS) stringResource(R.string.curve_hyperos_summary) else null,
            items = LauncherCurveMode.entries.map { stringResource(it.title) },
            selectedIndex = settings.mode.ordinal,
            onSelectedIndexChange = { framework.changeLauncherCurveMode(LauncherCurveMode.entries[it]) },
            backdrop = backdrop,
            enabled = enabled,
            visuals = glassPopupVisuals(),
        )
    }
    GlassCard(modifier = Modifier.padding(top = 12.dp), colors = CardDefaults.defaultColors()) {
        EditableSliderPreference(
            title = stringResource(R.string.curve_duration),
            summary = stringResource(R.string.curve_duration_summary),
            value = settings.durationScale,
            defaultValue = 1f,
            range = LauncherAnimationSettings.MIN_DURATION..LauncherAnimationSettings.MAX_DURATION,
            suffix = "x",
            enabled = enabled,
            backdrop = backdrop,
            isValid = { it.isFinite() && it in LauncherAnimationSettings.MIN_DURATION..LauncherAnimationSettings.MAX_DURATION },
            onChange = framework::changeLauncherDuration,
        )
    }
    ExpandablePreferences(visible = settings.mode == LauncherCurveMode.Custom) {
        SmallTitle(stringResource(R.string.curve_scene_list))
        GlassCard(colors = CardDefaults.defaultColors()) {
            LauncherAnimationScene.entries.forEach { scene ->
                ArrowPreference(
                    title = stringResource(scene.title),
                    modifier = Modifier.navTransitionSource(
                        route = ScreenRoute.Feature(FeaturePage.AnimationCurves, scene),
                        containerColor = MiuixTheme.colorScheme.surfaceContainer,
                        sourceKey = scene.name,
                    ),
                    enabled = enabled && settings.mode == LauncherCurveMode.Custom,
                    onClick = { openScene(scene) },
                )
            }
        }
    }
}

@Composable
internal fun LauncherAnimationScenePreferences(
    scene: LauncherAnimationScene,
    framework: FrameworkConnection,
    backdrop: Backdrop?,
) {
    val settings by framework.launcherAnimations.collectAsState()
    val features by framework.features.collectAsState()
    if (settings.mode != LauncherCurveMode.Custom) return
    LauncherAnimationChannel.entries.forEach { channel ->
        val channelName = stringResource(channel.title)
        SmallTitle(channelName)
        GlassCard(colors = CardDefaults.defaultColors()) {
            for (stiffness in listOf(false, true)) {
                val name = stringResource(if (stiffness) R.string.curve_stiffness else R.string.curve_damping)
                EditableSliderPreference(
                    title = name,
                    editorTitle = "$channelName · $name",
                    summary = stringResource(R.string.curve_inherit_summary),
                    value = settings.value(scene, channel, stiffness),
                    defaultValue = -1f,
                    range = if (stiffness) 1f..10000f else 0.01f..4f,
                    suffix = "f",
                    enabled = features != null,
                    backdrop = backdrop,
                    isValid = { LauncherAnimationSettings.validValue(it, stiffness) },
                    onChange = { framework.changeLauncherCurveValue(scene, channel, stiffness, it) },
                )
            }
        }
    }
}

@Composable
private fun EditableSliderPreference(
    title: String,
    value: Float,
    defaultValue: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String,
    enabled: Boolean,
    backdrop: Backdrop?,
    isValid: (Float) -> Boolean,
    onChange: (Float) -> Unit,
    editorTitle: String = title,
    summary: String? = null,
) {
    var draft by remember(value) { mutableFloatStateOf(value) }
    var showEditor by remember { mutableStateOf(false) }
    fun display(number: Float): String = String.format(Locale.ROOT, "%.2f%s", number, suffix)
    SliderPreference(
        title = title,
        summary = summary,
        valueText = display(draft),
        value = draft.coerceIn(range),
        enabled = enabled,
        valueRange = range,
        onValueChange = { draft = (it * 100).roundToInt() / 100f },
        onValueChangeFinished = { if (isValid(draft)) onChange(draft) },
        onClick = { showEditor = true },
    )
    if (showEditor) {
        val input = rememberTextFieldState(value.toString())
        val parsed = input.text.toString().toFloatOrNull()
        GlassDialog(
            backdrop = backdrop,
            material = overlayGlassMaterial(),
            stroke = glassSurfaceStroke(),
            show = true,
            title = editorTitle,
            summary = summary,
            onDismissRequest = { showEditor = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassTextField(
                    state = input,
                    label = title,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                if (parsed == null || !isValid(parsed)) {
                    Text(stringResource(R.string.curve_invalid_value))
                }
                GlassDialogButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { input.setTextAndPlaceCursorAtEnd(defaultValue.toString()) },
                ) { Text(stringResource(R.string.curve_reset, display(defaultValue))) }
                GlassDialogButton(
                    modifier = Modifier.fillMaxWidth(),
                    role = GlassDialogButtonRole.Primary,
                    enabled = parsed != null && isValid(parsed),
                    onClick = {
                        if (parsed != null && isValid(parsed)) {
                            onChange(parsed)
                            showEditor = false
                        }
                    },
                ) { Text(stringResource(android.R.string.ok)) }
                GlassDialogButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showEditor = false },
                ) { Text(stringResource(android.R.string.cancel)) }
            }
        }
    }
}
