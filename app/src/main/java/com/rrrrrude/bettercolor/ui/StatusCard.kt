package com.rrrrrude.bettercolor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rrrrrude.bettercolor.BuildConfig
import com.rrrrrude.bettercolor.R
import com.rrrrrude.bettercolor.data.FrameworkStatus
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun StatusCard(status: FrameworkStatus?, dark: Boolean, monet: Boolean) {
    val active = status != null
    val useMonetColors = monet && active
    val colors = MiuixTheme.colorScheme
    val background = when {
        useMonetColors -> colors.secondaryContainer
        active && dark -> Color(0xFF1A3825)
        active -> Color(0xFFDFFAE4)
        dark -> Color(0xFF442B1A)
        else -> Color(0xFFFFE9CF)
    }
    val textColor = when {
        useMonetColors -> colors.onSecondaryContainer
        dark -> Color(0xFFF7F5F1)
        else -> Color(0xFF24211D)
    }
    val iconColor = when {
        useMonetColors -> textColor
        active -> Color(0xFF36D167)
        else -> Color(0xFFF39A38)
    }
    GlassCard(
        colors = CardDefaults.defaultColors(color = background),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(if (active) R.drawable.ic_status_check else R.drawable.ic_status_warning),
                contentDescription = null,
                modifier = Modifier.align(Alignment.BottomEnd).offset(27.dp, 31.dp).size(110.dp),
                tint = iconColor,
            )
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp)
                    .padding(start = 16.dp, top = 14.dp, end = 88.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(if (active) R.string.active else R.string.inactive),
                    color = textColor,
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                )
                if (status != null) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            stringResource(R.string.version, BuildConfig.VERSION_NAME),
                            color = textColor,
                            style = MiuixTheme.textStyles.body2,
                        )
                        Text(
                            stringResource(R.string.activation_detail, status.name, status.version, status.api),
                            color = textColor,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                }
            }
        }
    }
}
