package com.rrrrrude.bettercolor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rrrrrude.bettercolor.BetterColorApplication
import com.rrrrrude.bettercolor.R
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

private enum class RootStartup { Pending, Warning, Proceed }

@Composable
internal fun RootStartupWarning(app: BetterColorApplication, backdrop: Backdrop?, onExit: () -> Unit) {
    var startup by rememberSaveable { mutableStateOf(RootStartup.Pending) }
    LaunchedEffect(app) {
        app.appRestarter.restoreLegacySystemUiEffects()
        if (startup == RootStartup.Pending) {
            startup = if (app.settings.rootWarningSuppressed || app.appRestarter.hasRootAccess()) {
                RootStartup.Proceed
            } else {
                RootStartup.Warning
            }
        }
    }

    GlassDialog(
        backdrop = backdrop,
        material = overlayGlassMaterial(),
        stroke = glassSurfaceStroke(),
        onDismissRequest = {},
        show = startup == RootStartup.Warning,
        title = stringResource(R.string.root_warning_title),
        summary = stringResource(R.string.root_warning_message),
        largeScreen = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassDialogButton(
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
                onClick = { startup = RootStartup.Proceed },
            ) { Text(stringResource(R.string.root_warning_continue)) }
            GlassDialogButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    app.settings.suppressRootWarning()
                    startup = RootStartup.Proceed
                },
            ) { Text(stringResource(R.string.root_warning_suppress)) }
            GlassDialogButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onExit,
            ) { Text(stringResource(R.string.root_warning_exit)) }
        }
    }
}
