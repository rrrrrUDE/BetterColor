package com.rrrrrude.bettercolor.ui

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.rrrrrude.bettercolor.BetterColorApplication
import com.rrrrrude.bettercolor.R
import com.rrrrrude.bettercolor.data.AppSettings
import com.rrrrrude.bettercolor.data.FrameworkStatus
import com.rrrrrude.bettercolor.data.MonetAccent
import com.rrrrrude.bettercolor.data.MonetPaletteStyles
import com.rrrrrude.bettercolor.data.ReloadFeedback
import io.github.libxposed.service.XposedService
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Composable
fun SettingsScreen(
    app: BetterColorApplication,
    status: FrameworkStatus?,
    padding: PaddingValues,
    backdrop: Backdrop?,
    onAbout: () -> Unit,
) {
    val settings = app.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.share_logs)
    var showExport by rememberSaveable { mutableStateOf(false) }
    var exportInProgress by remember { mutableStateOf(false) }
    var pendingArchive by rememberSaveable { mutableStateOf<String?>(null) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    var debugLog by remember { mutableStateOf<String?>(null) }
    var reloading by remember { mutableStateOf(false) }
    var reloadFeedback by remember { mutableStateOf<ReloadFeedback?>(null) }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val name = pendingArchive
        pendingArchive = null
        if (uri != null && name != null) {
            scope.launch {
                exportInProgress = true
                try {
                    withContext(Dispatchers.IO) {
                        val output = checkNotNull(context.contentResolver.openOutputStream(uri))
                        output.use { stream -> app.logs.cachedArchive(name).inputStream().use { it.copyTo(stream) } }
                    }
                    message = R.string.export_ok
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    message = R.string.export_failed
                } finally {
                    exportInProgress = false
                }
            }
        }
    }

    fun exportArchive(deliver: (File) -> Unit) {
        showExport = false
        exportInProgress = true
        scope.launch {
            try {
                deliver(app.logs.archive())
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                pendingArchive = null
                message = R.string.export_failed
            } finally {
                exportInProgress = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = padding.calculateTopPadding() + 4.dp,
            end = 16.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item {
            SmallTitle(text = stringResource(R.string.appearance))
            GlassCard(colors = CardDefaults.defaultColors()) { AppearancePreferences(settings, backdrop) }
        }
        item {
            SmallTitle(text = stringResource(R.string.developer), modifier = Modifier.padding(top = 12.dp))
            GlassCard(colors = CardDefaults.defaultColors()) {
                SwitchPreference(
                    title = stringResource(R.string.debug_mode),
                    checked = settings.debugMode,
                    onCheckedChange = settings::changeDebugMode,
                )
                ExpandablePreferences(visible = settings.debugMode) {
                    Column {
                        ArrowPreference(
                            title = stringResource(R.string.debug_output),
                            onClick = {
                                scope.launch {
                                    debugLog = app.logs.recentDebug()
                                }
                            },
                        )
                        val supported = (status?.api ?: 0) >= XposedService.API_102
                        val result = reloadFeedback
                        ArrowPreference(
                            title = stringResource(R.string.reload),
                            enabled = supported && !reloading,
                            summary = when {
                                !supported -> stringResource(R.string.reload_disconnected)
                                reloading -> stringResource(R.string.reload_running)
                                result?.message == R.string.reload_done ->
                                    stringResource(result.message, result.succeeded, result.failed)
                                result != null -> stringResource(result.message)
                                else -> null
                            },
                            onClick = {
                                reloading = true
                                scope.launch {
                                    try {
                                        reloadFeedback = app.framework.reload()
                                    } finally {
                                        reloading = false
                                    }
                                }
                            },
                        )
                    }
                }
                ArrowPreference(
                    title = stringResource(R.string.export_logs),
                    enabled = !exportInProgress && pendingArchive == null,
                    onClick = { showExport = true },
                )
            }
        }
        item {
            GlassCard(
                modifier = Modifier.padding(top = 16.dp),
                colors = CardDefaults.defaultColors(),
            ) {
                ArrowPreference(
                    title = stringResource(R.string.about),
                    modifier = Modifier.navTransitionSource(
                        route = ScreenRoute.About,
                        containerColor = MiuixTheme.colorScheme.surfaceContainer,
                        sourceKey = "about",
                    ),
                    onClick = onAbout,
                )
            }
        }
    }

    GlassDialog(
        backdrop = backdrop,
        material = overlayGlassMaterial(),
        stroke = glassSurfaceStroke(),
        show = showExport,
        title = stringResource(R.string.export_logs),
        summary = stringResource(R.string.export_prompt),
        onDismissRequest = { showExport = false },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassDialogButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    exportArchive { archive ->
                        pendingArchive = archive.name
                        saveLauncher.launch("BetterColor-logs.zip")
                    }
                },
            ) { Text(stringResource(R.string.save_logs)) }
            GlassDialogButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    exportArchive { archive ->
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.logs", archive)
                        context.startActivity(Intent.createChooser(shareIntent(uri), shareTitle))
                    }
                },
            ) { Text(shareTitle) }
        }
    }
    GlassDialog(
        backdrop = backdrop,
        material = overlayGlassMaterial(),
        stroke = glassSurfaceStroke(),
        show = message != null,
        title = stringResource(R.string.export_logs),
        summary = message?.let { stringResource(it) },
        onDismissRequest = { message = null },
    ) {
        GlassDialogButton(onClick = { message = null }) { Text(stringResource(android.R.string.ok)) }
    }
    GlassDialog(
        backdrop = backdrop,
        material = overlayGlassMaterial(),
        stroke = glassSurfaceStroke(),
        show = settings.debugMode && debugLog != null,
        title = stringResource(R.string.debug_output),
        onDismissRequest = { debugLog = null },
    ) {
        Text(
            text = debugLog.orEmpty().ifBlank { stringResource(R.string.debug_empty) },
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
            style = MiuixTheme.textStyles.body2,
        )
    }
}

@Composable
private fun AppearancePreferences(settings: AppSettings, backdrop: Backdrop?) {
    val popupVisuals = glassPopupVisuals()
    GlassDropdownPreference(
        backdrop = backdrop,
        items = listOf(
            stringResource(R.string.theme_system),
            stringResource(R.string.theme_light),
            stringResource(R.string.theme_dark),
            stringResource(R.string.theme_monet_system),
            stringResource(R.string.theme_monet_light),
            stringResource(R.string.theme_monet_dark),
        ),
        selectedIndex = settings.theme,
        title = stringResource(R.string.theme),
        visuals = popupVisuals,
        onSelectedIndexChange = settings::selectTheme,
    )
    ExpandablePreferences(visible = settings.monetEnabled) {
        MonetPreferences(settings, backdrop, popupVisuals)
    }
    SwitchPreference(
        title = stringResource(R.string.blur),
        checked = settings.blur,
        onCheckedChange = settings::changeBlur,
    )
    SwitchPreference(
        title = stringResource(R.string.floating_bar),
        checked = settings.floatingBar,
        onCheckedChange = settings::changeFloatingBar,
    )
    ScalePreference(settings)
    SwitchPreference(
        title = stringResource(R.string.predictive_back),
        checked = settings.predictiveBack,
        onCheckedChange = settings::changePredictiveBack,
    )
}

@Composable
internal fun ExpandablePreferences(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(
            animationSpec = folmeSpring(damping = 1f, response = 0.3f),
            expandFrom = Alignment.Top,
        ),
        exit = shrinkVertically(
            animationSpec = folmeSpring(damping = 1f, response = 0.3f),
            shrinkTowards = Alignment.Top,
        ),
    ) {
        Column { content() }
    }
}

@Composable
private fun MonetPreferences(settings: AppSettings, backdrop: Backdrop?, popupVisuals: GlassPopupVisuals) {
    GlassDropdownPreference(
        backdrop = backdrop,
        items = MonetAccent.entries.map { stringResource(it.label) },
        selectedIndex = settings.monetAccent.ordinal,
        title = stringResource(R.string.monet_accent),
        visuals = popupVisuals,
        onSelectedIndexChange = { settings.selectMonetAccent(MonetAccent.entries[it]) },
    )
    GlassDropdownPreference(
        backdrop = backdrop,
        items = MonetPaletteStyles.map {
            if (it == ThemePaletteStyle.TonalSpot) "Tonal Spot" else it.name
        },
        selectedIndex = MonetPaletteStyles.indexOf(settings.monetPalette),
        title = stringResource(R.string.monet_palette),
        visuals = popupVisuals,
        onSelectedIndexChange = { settings.selectMonetPalette(MonetPaletteStyles[it]) },
    )
    GlassDropdownPreference(
        backdrop = backdrop,
        items = listOf(stringResource(R.string.color_spec_2021), stringResource(R.string.color_spec_2025)),
        selectedIndex = settings.monetSpec.ordinal,
        title = stringResource(R.string.monet_color_spec),
        visuals = popupVisuals,
        onSelectedIndexChange = { settings.selectMonetSpec(ThemeColorSpec.entries[it]) },
    )
}

private val ScaleKeyPoints = listOf(80f, 90f, 100f, 110f, 120f)

@Composable
private fun ScalePreference(settings: AppSettings) {
    var draft by remember(settings.scale) { mutableFloatStateOf(settings.scale.toFloat()) }
    SliderPreference(
        title = stringResource(R.string.ui_scale),
        valueText = stringResource(R.string.scale_percent, draft.roundToInt()),
        value = draft,
        onValueChange = { draft = it },
        onValueChangeFinished = { settings.selectScale(draft.roundToInt()) },
        valueRange = AppSettings.ScaleMin.toFloat()..AppSettings.ScaleMax.toFloat(),
        steps = AppSettings.ScaleMax - AppSettings.ScaleMin - 1,
        showKeyPoints = true,
        keyPoints = ScaleKeyPoints,
        magnetThreshold = 0.01f,
        hapticEffect = SliderDefaults.SliderHapticEffect.Step,
    )
}

private fun shareIntent(uri: Uri) = Intent(Intent.ACTION_SEND).apply {
    type = "application/zip"
    putExtra(Intent.EXTRA_STREAM, uri)
    clipData = ClipData.newRawUri("BetterColor logs", uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
