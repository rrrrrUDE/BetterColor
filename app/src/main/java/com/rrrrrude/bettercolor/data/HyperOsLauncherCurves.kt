package com.rrrrrude.bettercolor.data

import kotlin.math.PI

internal object HyperOsLauncherCurves {
    data class Spring(val damping: Float, val response: Float) {
        val stiffness: Float = ((2 * PI / response) * (2 * PI / response)).toFloat()
    }

    // HyperOS 4.0.29 SpringParamsProvider default branch, with speed and duration ratios of 1.
    fun spring(scene: LauncherAnimationScene, channel: LauncherAnimationChannel): Spring = when (scene) {
        // The requested reverse presets retain the closing spring and let the OEM choose endpoints and velocity.
        LauncherAnimationScene.GestureInterrupt,
        LauncherAnimationScene.Open,
        LauncherAnimationScene.Reopen,
        LauncherAnimationScene.RemoteReopen,
        LauncherAnimationScene.DockOpen,
        LauncherAnimationScene.DockHome,
        LauncherAnimationScene.FolderOpen,
        LauncherAnimationScene.FolderHome,
        LauncherAnimationScene.DrawerOpen,
        LauncherAnimationScene.DrawerHome,
        // shortcut: use the default endpoint until HyperOS CLOSE_TO_HOME rect coordinates are verified.
        LauncherAnimationScene.GestureHome -> when (channel) {
            LauncherAnimationChannel.CenterX,
            LauncherAnimationChannel.CenterY -> Spring(0.95f, 0.45f)
            LauncherAnimationChannel.Width -> Spring(0.9f, 0.45f)
            LauncherAnimationChannel.Ratio,
            LauncherAnimationChannel.Radius -> Spring(1f, 0.375f)
            LauncherAnimationChannel.Alpha -> Spring(1f, 0.45f)
        }

        // shortcut: reuse analogous HyperOS types for these scenes until their original routing is verified.
        LauncherAnimationScene.WidgetOpen,
        LauncherAnimationScene.WidgetHome,
        LauncherAnimationScene.Back -> when (channel) {
            LauncherAnimationChannel.CenterX -> Spring(0.8f, 0.6f)
            LauncherAnimationChannel.CenterY -> Spring(0.9f, 0.5f)
            LauncherAnimationChannel.Width -> Spring(0.95f, 0.35f)
            LauncherAnimationChannel.Ratio,
            LauncherAnimationChannel.Radius -> Spring(1f, 0.37f)
            LauncherAnimationChannel.Alpha -> Spring(1f, 0.45f)
        }

        LauncherAnimationScene.RemoteHome -> if (channel == LauncherAnimationChannel.Alpha) Spring(1f, 0.25f) else Spring(0.9f, 0.3f)
        LauncherAnimationScene.AssistantHome,
        LauncherAnimationScene.AssistantRemote -> when (channel) {
            LauncherAnimationChannel.CenterX,
            LauncherAnimationChannel.CenterY,
            LauncherAnimationChannel.Width -> Spring(1.1f, 0.35f)
            LauncherAnimationChannel.Ratio,
            LauncherAnimationChannel.Radius -> Spring(1f, 0.35f)
            LauncherAnimationChannel.Alpha -> Spring(1f, 0.25f)
        }
    }
}
