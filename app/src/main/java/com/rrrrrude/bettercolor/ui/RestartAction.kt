package com.rrrrrude.bettercolor.ui

import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.rrrrrude.bettercolor.R
import com.rrrrrude.bettercolor.data.AppRestarter
import com.rrrrrude.bettercolor.data.RestartTarget
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.symbol.toImageVector

@Composable
internal fun RestartAction(target: RestartTarget, @StringRes titleRes: Int, restarter: AppRestarter, backdrop: Backdrop?) {
    var showConfirmation by rememberSaveable(target) { mutableStateOf(false) }
    val restarting by restarter.restarting.collectAsState()
    val targetName = stringResource(titleRes)
    val actionName = stringResource(R.string.restart_target, targetName)
    val dismiss = { showConfirmation = false }
    val windowSize = LocalWindowInfo.current.containerDpSize
    val wide = windowSize.width > windowSize.height && windowSize.width >= 560.dp

    GlassIconButton(
        onClick = { if (!restarting) showConfirmation = true },
        inheritTopBarMaterial = false,
        backdrop = backdrop,
        material = headerGlassMaterial(),
        size = HeaderGlassButtonSize,
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
            contentDescription = actionName,
            modifier = Modifier.size(HeaderGlassIconSize),
        )
    }
    GlassDialog(
        backdrop = backdrop,
        material = overlayGlassMaterial(),
        stroke = glassSurfaceStroke(),
        show = showConfirmation && !restarting,
        maxWidth = if (wide) 560.dp else DialogDefaults.MaxWidth,
        title = stringResource(R.string.restart_confirmation_title),
        onDismissRequest = dismiss,
    ) {
        val confirm = {
            dismiss()
            restarter.restart(target, titleRes)
        }
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RestartTargetItem(target, targetName, Modifier.weight(1f))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RestartButtons(onCancel = dismiss, onConfirm = confirm)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RestartTargetItem(target, targetName, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RestartButtons(onCancel = dismiss, onConfirm = confirm)
                }
            }
        }
    }
}

@Composable
private fun RestartTargetItem(target: RestartTarget, fallbackName: String, modifier: Modifier) {
    val packageManager = LocalContext.current.packageManager
    val name = target.packageName
    val (label, icon) = remember(packageManager, target, fallbackName) {
        val info = try {
            packageManager.getApplicationInfo(name, PackageManager.ApplicationInfoFlags.of(0))
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        val icon = info?.loadIcon(packageManager) ?: packageManager.defaultActivityIcon
        (info?.loadLabel(packageManager)?.toString() ?: fallbackName) to icon.toBitmap(128, 128).asImageBitmap()
    }
    BasicComponent(
        modifier = modifier,
        title = label,
        summary = name,
        insideMargin = PaddingValues(vertical = 8.dp),
        startAction = {
            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(40.dp))
        },
    )
}

@Composable
private fun RowScope.RestartButtons(onCancel: () -> Unit, onConfirm: () -> Unit) {
    GlassDialogButton(
        modifier = Modifier.weight(1f),
        onClick = onCancel,
    ) { Text(stringResource(android.R.string.cancel)) }
    GlassDialogButton(
        role = GlassDialogButtonRole.Primary,
        modifier = Modifier.weight(1f),
        onClick = onConfirm,
    ) { Text(stringResource(R.string.restart_confirm)) }
}
