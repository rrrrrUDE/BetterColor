package com.rrrrrude.bettercolor.data

import kotlin.math.min

internal object LauncherWindowTransition {
    fun windowAlpha(width: Float, height: Float, iconWidth: Float, iconHeight: Float): Float? {
        if (!width.isFinite() || !height.isFinite() || !iconWidth.isFinite() || !iconHeight.isFinite() ||
            width <= 0f || height <= 0f || iconWidth <= 0f || iconHeight <= 0f
        ) return null
        // Fit the handoff to icon geometry so opening and interruption use the same continuous state.
        val progress = (min(width / iconWidth, height / iconHeight) - 1f).coerceIn(0f, 1f)
        return progress * progress * (3f - 2f * progress)
    }

    fun iconAlpha(windowAlpha: Float, originalAlpha: Float): Float {
        if (!windowAlpha.isFinite() || !originalAlpha.isFinite()) return originalAlpha
        return originalAlpha * (1f - windowAlpha.coerceIn(0f, 1f))
    }
}
