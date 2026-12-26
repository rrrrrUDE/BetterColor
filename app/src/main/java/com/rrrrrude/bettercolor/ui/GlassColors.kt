package com.rrrrrude.bettercolor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val HeaderGlassButtonSize = 56.dp
internal val HeaderGlassIconSize = 28.dp

@Composable
internal fun legacyHeaderButtonFill(): Color = when {
    MiuixTheme.isDynamicColor -> MiuixTheme.colorScheme.surfaceContainerHigh
    MiuixTheme.colorScheme.background.luminance() < 0.5f -> Color(0xFF2C2C2C)
    else -> Color.White
}

@Composable
internal fun headerGlassMaterial(): GlassMaterial = translucentGlassMaterial(overlay = true)

@Composable
internal fun overlayGlassMaterial(): GlassMaterial = translucentGlassMaterial(overlay = true)

@Composable
private fun translucentGlassMaterial(overlay: Boolean): GlassMaterial {
    val scheme = MiuixTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val dynamic = MiuixTheme.isDynamicColor
    val tint = scheme.surfaceContainer
    return remember(overlay, dark, dynamic, tint) {
        val base = if (overlay) GlassMaterials.popupViewGlass(dark) else GlassMaterials.puredThinGlass(dark)
        base.copy(
            blurRadius = if (overlay) 36.dp else 24.dp,
            first = base.first.copy(color = base.first.color.copy(alpha = base.first.color.alpha * 0.8f)),
            second = base.second?.let { it.copy(color = it.color.copy(alpha = it.color.alpha * 0.7f)) },
            third = if (dynamic) {
                GlassColorLayer(tint.copy(alpha = if (dark) 0.16f else 0.24f), GlassColorBlendMode.SrcOver)
            } else {
                base.third?.let { it.copy(color = it.color.copy(alpha = it.color.alpha * 0.7f)) }
            },
        )
    }
}

@Composable
internal fun glassSurfaceStroke() = GlassEdgeStrokes.forTheme(
    isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f,
    light = GlassEdgeStrokes.MiddleLight,
    dark = GlassEdgeStrokes.MiddleDark,
)

@Composable
internal fun glassPopupVisuals(): GlassPopupVisuals = GlassPopupDefaults.visuals(
    material = overlayGlassMaterial(),
    stroke = glassSurfaceStroke(),
    containerColor = when {
        MiuixTheme.isDynamicColor -> MiuixTheme.colorScheme.surfaceContainer
        MiuixTheme.colorScheme.background.luminance() < 0.5f -> Color(0xFF2C2C2C)
        else -> Color.White
    },
)
