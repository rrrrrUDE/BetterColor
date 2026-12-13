package com.rrrrrude.bettercolor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.rrrrrude.bettercolor.ui.BetterColorScreen
import com.rrrrrude.bettercolor.ui.theme.legacyMiuixColors
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        (application as BetterColorApplication).framework.refreshAnimationLevel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        val app = application as BetterColorApplication
        setContent {
            val settings = app.settings
            val mode = ColorSchemeMode.entries[settings.theme]
            val dark = when (mode) {
                ColorSchemeMode.Light, ColorSchemeMode.MonetLight -> false
                ColorSchemeMode.Dark, ColorSchemeMode.MonetDark -> true
                else -> isSystemInDarkTheme()
            }
            val keyColor = if (settings.monetEnabled) {
                settings.monetAccent.color ?: colorResource(
                    if (dark) android.R.color.system_primary_dark else android.R.color.system_primary_light,
                )
            } else {
                null
            }
            val palette = settings.monetPalette
            val spec = settings.monetSpec
            val controller = remember(mode, keyColor, palette, spec) {
                ThemeController(mode, keyColor = keyColor, paletteStyle = palette, colorSpec = spec)
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            val systemDensity = LocalDensity.current
            val density = Density(systemDensity.density * settings.scale / 100f, systemDensity.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                MiuixTheme(controller = controller) {
                    val colors = if (settings.monetEnabled && keyColor != null) {
                        remember(keyColor, palette, spec, dark) {
                            legacyMiuixColors(keyColor, spec, palette, dark)
                        }
                    } else {
                        MiuixTheme.colorScheme
                    }
                    MiuixTheme(colors = colors) {
                        BetterColorScreen(app, dark, onExit = ::finishAndRemoveTask)
                    }
                }
            }
        }
    }
}
