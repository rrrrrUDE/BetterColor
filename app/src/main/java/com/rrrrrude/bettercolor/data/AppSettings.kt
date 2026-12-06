package com.rrrrrude.bettercolor.data

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import com.rrrrrude.bettercolor.R
import java.util.concurrent.atomic.AtomicBoolean
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

enum class MonetAccent(@param:StringRes val label: Int, val color: Color? = null) {
    System(R.string.accent_default),
    Pink(R.string.accent_pink, Color(0xFFB94073)),
    Red(R.string.accent_red, Color(0xFFBA1A1A)),
    Orange(R.string.accent_orange, Color(0xFF944A00)),
    Amber(R.string.accent_amber, Color(0xFF8C5300)),
    Yellow(R.string.accent_yellow, Color(0xFF795900)),
    Lime(R.string.accent_lime, Color(0xFF5E6400)),
    Green(R.string.accent_green, Color(0xFF006D39)),
    Cyan(R.string.accent_cyan, Color(0xFF006A64)),
    Teal(R.string.accent_teal, Color(0xFF006874)),
    LightBlue(R.string.accent_light_blue, Color(0xFF00639B)),
    Blue(R.string.accent_blue, Color(0xFF335BBC)),
    Indigo(R.string.accent_indigo, Color(0xFF5355A9)),
    Purple(R.string.accent_purple, Color(0xFF6750A4)),
    DeepPurple(R.string.accent_deep_purple, Color(0xFF7E42A4)),
    BlueGrey(R.string.accent_blue_grey, Color(0xFF575D7E)),
    Brown(R.string.accent_brown, Color(0xFF7D524A)),
}

val MonetPaletteStyles = listOf(
    ThemePaletteStyle.TonalSpot,
    ThemePaletteStyle.Neutral,
    ThemePaletteStyle.Vibrant,
    ThemePaletteStyle.Expressive,
    ThemePaletteStyle.Rainbow,
    ThemePaletteStyle.FruitSalad,
    ThemePaletteStyle.Monochrome,
    ThemePaletteStyle.Fidelity,
    ThemePaletteStyle.Content,
)

class AppSettings(context: Context, private val logs: AppLogs) {
    private val preferences = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val debugEnabled = AtomicBoolean(preferences.getBoolean("debug", false))

    internal val rootWarningSuppressed: Boolean
        get() = preferences.getBoolean("root_warning_suppressed", false)

    var theme by mutableIntStateOf(preferences.getInt("theme", 0).coerceIn(0, 5))
        private set
    val monetEnabled: Boolean get() = theme >= ColorSchemeMode.MonetSystem.ordinal
    var monetAccent by mutableStateOf(
        MonetAccent.entries.firstOrNull { it.name == preferences.getString("monet_accent", null) } ?: MonetAccent.System,
    )
        private set
    var monetPalette by mutableStateOf(
        MonetPaletteStyles.firstOrNull { it.name == preferences.getString("monet_palette", null) }
            ?: MonetPaletteStyles.first(),
    )
        private set
    var monetSpec by mutableStateOf(
        ThemeColorSpec.entries.firstOrNull { it.name == preferences.getString("monet_spec", null) }
            ?: ThemeColorSpec.Spec2025,
    )
        private set
    var blur by mutableStateOf(preferences.getBoolean("blur", true))
        private set
    var floatingBar by mutableStateOf(preferences.getBoolean("floating_bar", true))
        private set
    var scale by mutableIntStateOf(preferences.getInt("scale", 100).coerceIn(ScaleMin, ScaleMax))
        private set
    var predictiveBack by mutableStateOf(preferences.getBoolean("predictive_back", true))
        private set
    var debugMode by mutableStateOf(debugEnabled.get())
        private set

    fun selectTheme(index: Int) {
        theme = index
        preferences.edit { putInt("theme", index) }
        debug("Theme selected: $index")
    }

    fun selectMonetAccent(accent: MonetAccent) {
        monetAccent = accent
        preferences.edit { putString("monet_accent", accent.name) }
    }

    fun selectMonetPalette(palette: ThemePaletteStyle) {
        monetPalette = palette
        preferences.edit { putString("monet_palette", palette.name) }
    }

    fun selectMonetSpec(spec: ThemeColorSpec) {
        monetSpec = spec
        preferences.edit { putString("monet_spec", spec.name) }
    }

    fun changeBlur(enabled: Boolean) {
        blur = enabled
        preferences.edit { putBoolean("blur", enabled) }
        debug("Blur: $enabled")
    }

    fun changeFloatingBar(enabled: Boolean) {
        floatingBar = enabled
        preferences.edit { putBoolean("floating_bar", enabled) }
        debug("Floating bar: $enabled")
    }

    fun selectScale(percent: Int) {
        val next = percent.coerceIn(ScaleMin, ScaleMax)
        if (next == scale) return
        scale = next
        preferences.edit { putInt("scale", next) }
        debug("Interface scale: $next%")
    }

    fun changePredictiveBack(enabled: Boolean) {
        predictiveBack = enabled
        preferences.edit { putBoolean("predictive_back", enabled) }
    }

    fun changeDebugMode(enabled: Boolean) {
        debugMode = enabled
        debugEnabled.set(enabled)
        preferences.edit { putBoolean("debug", enabled) }
        logs.info("Debug mode: $enabled")
    }

    internal fun suppressRootWarning() {
        preferences.edit { putBoolean("root_warning_suppressed", true) }
    }

    fun debug(message: String) {
        if (debugEnabled.get()) logs.write("DEBUG", message)
    }

    companion object {
        const val ScaleMin = 80
        const val ScaleMax = 120
    }
}
