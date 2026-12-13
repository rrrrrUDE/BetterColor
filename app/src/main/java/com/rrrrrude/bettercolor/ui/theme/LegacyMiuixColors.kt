package com.rrrrrude.bettercolor.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeCmf
import com.materialkolor.scheme.SchemeContent
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFidelity
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

// Reconstructs the dynamic role mapping used before the Miuix Monet palette update.
private data class LegacyRoles(
    val primary: Color,
    val onPrimary: Color,
    val primaryFixed: Color,
    val onPrimaryFixed: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val outline: Color,
    val outlineVariant: Color,
    val onSurfaceVariant: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
)

internal fun legacyMiuixColors(
    seed: Color,
    colorSpec: ThemeColorSpec,
    paletteStyle: ThemePaletteStyle,
    dark: Boolean,
): Colors {
    val supportsSpec2025 = paletteStyle in setOf(
        ThemePaletteStyle.TonalSpot,
        ThemePaletteStyle.Neutral,
        ThemePaletteStyle.Vibrant,
        ThemePaletteStyle.Expressive,
    )
    val spec = when {
        paletteStyle == ThemePaletteStyle.Cmf -> ColorSpec.SpecVersion.SPEC_2026
        colorSpec == ThemeColorSpec.Spec2025 && supportsSpec2025 -> ColorSpec.SpecVersion.SPEC_2025
        else -> ColorSpec.SpecVersion.SPEC_2021
    }
    val source = Hct.fromInt(seed.toArgb())
    val scheme: DynamicScheme = when (paletteStyle) {
        ThemePaletteStyle.TonalSpot -> SchemeTonalSpot(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.Neutral -> SchemeNeutral(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.Vibrant -> SchemeVibrant(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.Expressive -> SchemeExpressive(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.Rainbow -> SchemeRainbow(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.FruitSalad -> SchemeFruitSalad(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.Monochrome -> SchemeMonochrome(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.Fidelity -> SchemeFidelity(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.Content -> SchemeContent(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
        ThemePaletteStyle.Cmf -> SchemeCmf(source, dark, 0.0, spec, DynamicScheme.Platform.PHONE)
    }
    val roles = LegacyRoles(
        primary = Color(scheme.primary),
        onPrimary = Color(scheme.onPrimary),
        primaryFixed = Color(scheme.primaryFixed),
        onPrimaryFixed = Color(scheme.onPrimaryFixed),
        error = Color(scheme.error),
        onError = Color(scheme.onError),
        errorContainer = Color(scheme.errorContainer),
        onErrorContainer = Color(scheme.onErrorContainer),
        primaryContainer = Color(scheme.primaryContainer),
        onPrimaryContainer = Color(scheme.onPrimaryContainer),
        tertiaryContainer = Color(scheme.tertiaryContainer),
        onTertiaryContainer = Color(scheme.onTertiaryContainer),
        background = Color(scheme.background),
        onBackground = Color(scheme.onBackground),
        surface = Color(scheme.surface),
        onSurface = Color(scheme.onSurface),
        surfaceVariant = Color(scheme.surfaceVariant),
        surfaceContainer = Color(scheme.surfaceContainer),
        surfaceContainerHigh = Color(scheme.surfaceContainerHigh),
        surfaceContainerHighest = Color(scheme.surfaceContainerHighest),
        outline = Color(scheme.outline),
        outlineVariant = Color(scheme.outlineVariant),
        onSurfaceVariant = Color(scheme.onSurfaceVariant),
        secondaryContainer = Color(scheme.secondaryContainer),
        onSecondaryContainer = Color(scheme.onSecondaryContainer),
    )
    return mapLegacyRoles(roles, dark)
}

private fun mapLegacyRoles(roles: LegacyRoles, dark: Boolean): Colors {
    val surface = roles.surface
    val surfaceContainerHigh = roles.surfaceContainerHigh
    val onSurfaceSecondary = opaqueOver(roles.onSurface.copy(alpha = 0.8f), surface)
    val onSurfaceContainerHigh = opaqueOver(roles.onSurface.copy(alpha = 0.8f), surfaceContainerHigh)
    val sliderBackground = opaqueOver(roles.primary.copy(alpha = 0.2f), surface)
    val disabledPrimary = opaqueOver(roles.primary.copy(alpha = 0.38f), surface)
    val disabledOnPrimary = opaqueOver(roles.onPrimary.copy(alpha = 0.38f), disabledPrimary)
    val disabledPrimaryButton = disabledPrimary
    val disabledOnPrimaryButton = opaqueOver(roles.onPrimary.copy(alpha = 0.6f), disabledPrimaryButton)
    val disabledSecondary = opaqueOver(roles.outlineVariant.copy(alpha = 0.5f), surface)
    val disabledOnSecondary = opaqueOver(roles.onSurface.copy(alpha = 0.38f), disabledSecondary)
    val disabledSecondaryVariant = opaqueOver(surfaceContainerHigh.copy(alpha = 0.6f), surface)
    val disabledOnSecondaryVariant = opaqueOver(roles.onSurface.copy(alpha = 0.38f), disabledSecondaryVariant)

    return Colors(
        primary = roles.primary,
        onPrimary = roles.onPrimary,
        primaryVariant = roles.primaryFixed,
        onPrimaryVariant = roles.onPrimaryFixed,
        error = roles.error,
        onError = roles.onError,
        errorContainer = roles.errorContainer,
        onErrorContainer = roles.onErrorContainer,
        disabledPrimary = disabledPrimary,
        disabledOnPrimary = disabledOnPrimary,
        disabledPrimaryButton = disabledPrimaryButton,
        disabledOnPrimaryButton = disabledOnPrimaryButton,
        disabledPrimarySlider = disabledPrimary,
        primaryContainer = roles.primaryContainer,
        onPrimaryContainer = roles.onPrimaryContainer,
        secondary = roles.outlineVariant,
        onSecondary = roles.outline,
        secondaryVariant = surfaceContainerHigh,
        onSecondaryVariant = roles.onSurface,
        disabledSecondary = disabledSecondary,
        disabledOnSecondary = disabledOnSecondary,
        disabledSecondaryVariant = disabledSecondaryVariant,
        disabledOnSecondaryVariant = disabledOnSecondaryVariant,
        secondaryContainer = roles.secondaryContainer,
        onSecondaryContainer = roles.onSecondaryContainer,
        secondaryContainerVariant = roles.surfaceContainerHighest,
        onSecondaryContainerVariant = roles.onSurfaceVariant,
        tertiaryContainer = roles.tertiaryContainer,
        onTertiaryContainer = roles.onTertiaryContainer,
        tertiaryContainerVariant = roles.onTertiaryContainer,
        background = roles.background,
        onBackground = roles.onBackground,
        onBackgroundVariant = roles.primary,
        surface = surface,
        onSurface = roles.onSurface,
        surfaceVariant = roles.surfaceVariant,
        onSurfaceSecondary = onSurfaceSecondary,
        onSurfaceVariantSummary = roles.onSurfaceVariant,
        onSurfaceVariantActions = roles.onSurfaceVariant,
        disabledOnSurface = roles.onSurface,
        surfaceContainer = roles.surfaceContainer,
        onSurfaceContainer = roles.onSurface,
        onSurfaceContainerVariant = roles.onSurfaceVariant,
        surfaceContainerHigh = surfaceContainerHigh,
        onSurfaceContainerHigh = onSurfaceContainerHigh,
        surfaceContainerHighest = roles.surfaceContainerHighest,
        onSurfaceContainerHighest = roles.onSurface,
        outline = roles.outline,
        dividerLine = roles.outlineVariant,
        windowDimming = Color.Black.copy(alpha = if (dark) 0.6f else 0.3f),
        sliderKeyPoint = roles.primary,
        sliderKeyPointForeground = surfaceContainerHigh,
        sliderBackground = sliderBackground,
    )
}

private fun opaqueOver(foreground: Color, background: Color): Color {
    val alpha = foreground.alpha
    val inverseAlpha = 1f - alpha
    return Color(
        red = foreground.red * alpha + background.red * inverseAlpha,
        green = foreground.green * alpha + background.green * inverseAlpha,
        blue = foreground.blue * alpha + background.blue * inverseAlpha,
    )
}
