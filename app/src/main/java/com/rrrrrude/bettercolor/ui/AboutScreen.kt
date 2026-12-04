package com.rrrrrude.bettercolor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode as ComposeBlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.rrrrrude.bettercolor.BuildConfig
import com.rrrrrude.bettercolor.R
import com.rrrrrude.bettercolor.ui.effect.BgEffectBackground
import com.rrrrrude.bettercolor.ui.effect.ColorBlendToken
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AboutScreen(dark: Boolean, blur: Boolean, onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val colors = MiuixTheme.colorScheme
    val list = rememberLazyListState()
    val scroll = MiuixScrollBehavior()
    var logoHeightPx by remember { mutableIntStateOf(0) }
    val scrollProgress by remember {
        derivedStateOf {
            when {
                list.firstVisibleItemIndex > 0 -> 1f
                logoHeightPx == 0 -> 0f
                else -> (list.firstVisibleItemScrollOffset.toFloat() / logoHeightPx).coerceIn(0f, 1f)
            }
        }
    }
    val enableBlur = blur && isRuntimeShaderSupported()
    val barBackdrop = if (enableBlur) rememberLayerBackdrop(backgroundColor = colors.surface) else null
    val scrolled by remember { derivedStateOf { scrollProgress == 1f } }
    Scaffold(
        topBar = {
            Box(Modifier.barBlur(barBackdrop.takeIf { scrolled }, colors.surface)) {
                SmallTopAppBar(
                    title = stringResource(R.string.about),
                    color = if (scrolled && barBackdrop == null) colors.surface else Color.Transparent,
                    titleColor = colors.onSurface.copy(alpha = ((scrollProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)),
                    scrollBehavior = scroll,
                    navigationIcon = {
                        val direction = LocalLayoutDirection.current
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                contentDescription = stringResource(R.string.back),
                                modifier = Modifier.graphicsLayer {
                                    scaleX = if (direction == LayoutDirection.Rtl) -1f else 1f
                                },
                            )
                        }
                    },
                )
            }
        },
    ) { padding ->
        val direction = LocalLayoutDirection.current
        val backgroundBackdrop = if (enableBlur) rememberLayerBackdrop(backgroundColor = colors.surface) else null
        BgEffectBackground(
            dynamicBackground = enableBlur && !scrolled,
            isDarkTheme = dark,
            modifier = Modifier.fillMaxSize().then(
                if (barBackdrop == null) Modifier else Modifier.layerBackdrop(barBackdrop),
            ),
            bgModifier = if (backgroundBackdrop == null) Modifier else Modifier.layerBackdrop(backgroundBackdrop),
            isFullSize = true,
            effectBackground = enableBlur,
            alpha = { 1f - scrollProgress },
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val logoHeight = (maxHeight * 0.40f).coerceIn(156.dp, 320.dp)
                val spacerHeight = with(LocalDensity.current) { maxOf(logoHeight, logoHeightPx.toDp()) }
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = padding.calculateTopPadding())
                        .heightIn(min = logoHeight)
                        .onSizeChanged { logoHeightPx = it.height }
                        .then(if (scrolled) Modifier.clearAndSetSemantics {} else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    AboutIdentity(
                        scrollProgress = { scrollProgress },
                        backdrop = backgroundBackdrop,
                        dark = dark,
                    )
                }
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(direction) + 12.dp,
                        top = padding.calculateTopPadding(),
                        end = padding.calculateEndPadding(direction) + 12.dp,
                        bottom = padding.calculateBottomPadding() + 12.dp,
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item(key = "identity") {
                        Spacer(Modifier.height(spacerHeight))
                    }
                    item(key = "links") {
                        Box(Modifier.fillParentMaxHeight().widthIn(max = 640.dp).fillMaxWidth()) {
                            val cardBlur = if (backgroundBackdrop != null) {
                                Modifier.textureBlur(
                                    backdrop = backgroundBackdrop,
                                    shape = RoundedCornerShape(16.dp),
                                    blurRadius = 60f,
                                    colors = BlurColors(
                                        blendColors = if (dark) ColorBlendToken.Overlay_Thin_Light
                                            else ColorBlendToken.Pured_Regular_Light,
                                    ),
                                )
                            } else {
                                Modifier
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth().then(cardBlur),
                                colors = CardDefaults.defaultColors(
                                    color = if (backgroundBackdrop == null) colors.surfaceContainer else Color.Transparent,
                                ),
                            ) {
                                ArrowPreference(
                                    title = stringResource(R.string.about_view_source),
                                    endActions = {
                                        Text(
                                            text = stringResource(R.string.github),
                                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                                            color = colors.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = { uriHandler.openUri("https://github.com/rrrrrUDE") },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutIdentity(scrollProgress: () -> Float, backdrop: LayerBackdrop?, dark: Boolean) {
    val colors = MiuixTheme.colorScheme
    val titleBlendColors = remember(dark) {
        if (dark) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bettercolor),
            contentDescription = null,
            modifier = Modifier.size(88.dp).aboutLogoMotion(scrollProgress, start = 0.48f, end = 0.95f),
            tint = Color.Unspecified,
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MiuixTheme.textStyles.title1,
            modifier = Modifier.aboutLogoMotion(scrollProgress, start = 0.24f, end = 0.64f).then(
                if (backdrop != null) {
                    Modifier.textureBlur(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(16.dp),
                        blurRadius = 100f,
                        colors = BlurColors(blendColors = titleBlendColors),
                        contentBlendMode = ComposeBlendMode.DstIn,
                    )
                } else {
                    Modifier
                },
            ),
        )
        Text(
            text = stringResource(R.string.version, BuildConfig.VERSION_NAME),
            color = colors.onSurfaceVariantSummary,
            modifier = Modifier.aboutLogoMotion(scrollProgress, start = 0.08f, end = 0.42f),
        )
    }
}

private fun Modifier.aboutLogoMotion(scrollProgress: () -> Float, start: Float, end: Float): Modifier = graphicsLayer {
    val progress = ((scrollProgress() - start) / (end - start)).coerceIn(0f, 1f)
    alpha = 1f - progress
    scaleX = 1f - progress * 0.05f
    scaleY = scaleX
}
