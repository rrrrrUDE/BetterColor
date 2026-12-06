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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rrrrrude.bettercolor.BetterColorApplication
import com.rrrrrude.bettercolor.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.window.WindowDialog

private enum class RootStartup { Pending, Warning, Proceed }

@Composable
internal fun RootStartupWarning(app: BetterColorApplication, dark: Boolean, onExit: () -> Unit) {
    var startup by rememberSaveable { mutableStateOf(RootStartup.Pending) }
    LaunchedEffect(app) {
        if (startup == RootStartup.Pending) {
            startup = if (app.settings.rootWarningSuppressed || app.appRestarter.hasRootAccess()) {
                RootStartup.Proceed
            } else {
                RootStartup.Warning
            }
        }
    }

    WindowDialog(
        show = startup == RootStartup.Warning,
        title = stringResource(R.string.root_warning_title),
        summary = stringResource(R.string.root_warning_message),
        largeScreen = true,
    ) {
        val secondaryColors = ButtonDefaults.textButtonColors(
            color = if (dark) Color(0xFF383838) else Color(0xFFE9E9E9),
            textColor = if (dark) Color.White else Color(0xFF222222),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                text = stringResource(R.string.root_warning_continue),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColorsPrimary(
                    color = Color(0xFF1464D2),
                    textColor = Color.White,
                ),
                onClick = { startup = RootStartup.Proceed },
            )
            TextButton(
                text = stringResource(R.string.root_warning_suppress),
                modifier = Modifier.fillMaxWidth(),
                colors = secondaryColors,
                onClick = {
                    app.settings.suppressRootWarning()
                    startup = RootStartup.Proceed
                },
            )
            TextButton(
                text = stringResource(R.string.root_warning_exit),
                modifier = Modifier.fillMaxWidth(),
                colors = secondaryColors,
                onClick = onExit,
            )
        }
    }
}
