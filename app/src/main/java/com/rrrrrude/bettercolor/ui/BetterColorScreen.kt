package com.rrrrrude.bettercolor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.rrrrrude.bettercolor.BetterColorApplication
import com.rrrrrude.bettercolor.BuildConfig
import com.rrrrrude.bettercolor.R
import com.rrrrrude.bettercolor.data.FrameworkStatus
import com.rrrrrude.bettercolor.ui.liquid.FloatingBottomBar
import com.rrrrrude.bettercolor.ui.liquid.FloatingBottomBarItem
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavController
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

private enum class MainPage(val label: Int) {
    Home(R.string.home),
    Features(R.string.features),
    Settings(R.string.settings),
}

private class PageRequest(val index: Int)

@Serializable
internal sealed interface ScreenRoute : NavKey {
    @Serializable
    data object Main : ScreenRoute

    @Serializable
    data object About : ScreenRoute

    @Serializable
    data class Feature(val page: FeaturePage) : ScreenRoute
}

@Composable
fun BetterColorScreen(app: BetterColorApplication, dark: Boolean) {
    val status by app.framework.status.collectAsState()
    val active = status != null
    val navigator = rememberNavController<ScreenRoute>(ScreenRoute.Main)
    LaunchedEffect(navigator, active) {
        if (!active) navigator.popUntil { it !is ScreenRoute.Feature }
    }
    NavDisplay(navController = navigator, modifier = Modifier.fillMaxSize()) {
        entry<ScreenRoute.Main> {
            MainTabs(
                app,
                dark,
                status,
                isCurrent = navigator.backStack.lastOrNull() == ScreenRoute.Main,
                onFeature = { page ->
                    if (active && navigator.backStack.lastOrNull() == ScreenRoute.Main) {
                        navigator.push(ScreenRoute.Feature(page))
                    }
                },
                onAbout = {
                    if (navigator.backStack.lastOrNull() == ScreenRoute.Main) {
                        navigator.push(ScreenRoute.About)
                    }
                },
            )
        }
        entry<ScreenRoute.About>(transition = NavTransitions.Expansion) {
            // Handle only completion when the app's return preview is disabled.
            NavigationBackHandler(
                state = rememberNavigationEventState(NavigationEventInfo.None),
                isBackEnabled = !app.settings.predictiveBack,
                onBackCompleted = { navigator.pop() },
            )
            AboutScreen(dark = dark, blur = app.settings.blur, onBack = { navigator.pop() })
        }
        entry<ScreenRoute.Feature>(transition = NavTransitions.Expansion) { route ->
            if (!active) return@entry
            val isCurrent = navigator.backStack.lastOrNull() == route
            NavigationBackHandler(
                state = rememberNavigationEventState(NavigationEventInfo.None),
                isBackEnabled = isCurrent && !app.settings.predictiveBack,
                onBackCompleted = { navigator.pop() },
            )
            FeatureDetailScreen(
                route.page,
                app.framework,
                app.appRestarter,
                open = { page -> if (isCurrent) navigator.push(ScreenRoute.Feature(page)) },
                onBack = { if (isCurrent) navigator.pop() },
            )
        }
    }
}

@Composable
private fun MainTabs(
    app: BetterColorApplication,
    dark: Boolean,
    status: FrameworkStatus?,
    isCurrent: Boolean,
    onFeature: (FeaturePage) -> Unit,
    onAbout: () -> Unit,
) {
    val settings = app.settings
    val pages = if (status == null) listOf(MainPage.Home, MainPage.Settings) else MainPage.entries
    var selectedPage by rememberSaveable { mutableStateOf(MainPage.Home) }
    val pager = remember(pages) {
        PagerState(currentPage = pages.indexOf(selectedPage).coerceAtLeast(0), pageCount = { pages.size })
    }
    var request by remember(pager) { mutableStateOf<PageRequest?>(null) }
    val activeRequest = request
    val selectedIndex = activeRequest?.index ?: pager.currentPage
    LaunchedEffect(pager, activeRequest) {
        if (activeRequest == null) return@LaunchedEffect
        try {
            pager.springAnimateToPage(activeRequest.index)
        } finally {
            if (request === activeRequest) request = null
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow {
            pager.settledPage.takeIf { request == null && !pager.isScrollInProgress }
        }.filterNotNull().collect { settled ->
            selectedPage = pages[settled]
        }
    }
    fun selectPage(page: MainPage) {
        val index = pages.indexOf(page)
        if (request?.index == index) return
        if (request == null && !pager.isScrollInProgress && pager.currentPage == index) return
        request = PageRequest(index)
    }

    val surface = MiuixTheme.colorScheme.surface
    val backdrop = if (settings.blur) rememberLayerBackdrop(backgroundColor = surface) else null
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = isCurrent && pages[selectedIndex] != MainPage.Home,
        onBackCompleted = { selectPage(MainPage.Home) },
    )

    val tabs = pages.map { page ->
        val icon = when (page) {
            MainPage.Home -> MiuixIcons.Symbol.HomeScreen.toImageVector()
            MainPage.Features -> MiuixIcons.Symbol.GridView.toImageVector()
            MainPage.Settings -> MiuixIcons.Symbol.Settings.toImageVector()
        }
        NavigationItem(label = stringResource(page.label), icon = icon)
    }
    Scaffold(
        bottomBar = {
            key(pages) {
                BottomBar(
                    tabs,
                    selectedIndex,
                    pagePosition = { pager.currentPage + pager.currentPageOffsetFraction },
                    requestedPage = { request?.index },
                    floating = settings.floatingBar,
                    backdrop = backdrop,
                    dark = dark,
                ) { index ->
                    pages.getOrNull(index)?.let(::selectPage)
                }
            }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize()
                .then(if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop))
                .background(surface),
        ) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = PagerNavigationSpringSpec),
                key = { pages[it] },
            ) { index ->
                val page = pages[index]
                TabPage(
                    title = if (page == MainPage.Home) stringResource(R.string.app_name) else tabs[index].label,
                    subtitle = if (page == MainPage.Settings) stringResource(R.string.version, BuildConfig.VERSION_NAME) else "",
                    bottomPadding = padding.calculateBottomPadding(),
                    blur = settings.blur && page == MainPage.Settings,
                ) { pagePadding ->
                    when (page) {
                        MainPage.Home -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = pagePadding.calculateTopPadding() + 8.dp,
                                end = 16.dp,
                                bottom = pagePadding.calculateBottomPadding() + 16.dp,
                            ),
                        ) {
                            item { StatusCard(status, dark, monet = settings.monetEnabled) }
                        }
                        MainPage.Features -> FeaturesScreen(pagePadding, onFeature)
                        MainPage.Settings -> SettingsScreen(app, status, pagePadding, onAbout = onAbout)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPage(
    title: String,
    subtitle: String,
    bottomPadding: Dp,
    blur: Boolean,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = MiuixScrollBehavior()
    val surface = MiuixTheme.colorScheme.surface
    val backdrop = if (blur) rememberLayerBackdrop(backgroundColor = surface) else null
    val direction = LocalLayoutDirection.current
    Scaffold(
        topBar = {
            Box(Modifier.barBlur(backdrop, surface)) {
                TopAppBar(
                    title = title,
                    subtitle = subtitle,
                    color = if (backdrop == null) surface else Color.Transparent,
                    scrollBehavior = scroll,
                )
            }
        },
    ) { insets ->
        Box(
            Modifier.fillMaxSize()
                .then(if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop))
                .nestedScroll(scroll.nestedScrollConnection)
                .padding(start = insets.calculateStartPadding(direction), end = insets.calculateEndPadding(direction)),
        ) {
            content(PaddingValues(top = insets.calculateTopPadding(), bottom = bottomPadding))
        }
    }
}

@Composable
private fun BottomBar(
    tabs: List<NavigationItem>,
    selected: Int,
    pagePosition: () -> Float,
    requestedPage: () -> Int?,
    floating: Boolean,
    backdrop: LayerBackdrop?,
    dark: Boolean,
    onSelect: (Int) -> Unit,
) {
    if (floating) {
        val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val bottomPadding = if (inset > 0.dp) inset + 8.dp else 28.dp
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            FloatingBottomBar(
                selectedIndex = selected,
                pagePosition = pagePosition,
                requestedPage = requestedPage,
                onSelected = onSelect,
                backdrop = backdrop,
                tabsCount = tabs.size,
                isInDark = dark,
                modifier = Modifier.padding(start = 28.dp, end = 28.dp, bottom = bottomPadding),
            ) { activateTab, interactive ->
                tabs.forEachIndexed { index, item ->
                    FloatingBottomBarItem(
                        selected = selected == index,
                        onClick = { activateTab(index) },
                        modifier = Modifier.defaultMinSize(minWidth = 76.dp),
                        interactive = interactive,
                    ) {
                        Icon(imageVector = item.icon, contentDescription = null)
                        Text(
                            text = item.label,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    } else {
        val surface = MiuixTheme.colorScheme.surface
        Box(Modifier.barBlur(backdrop, surface)) {
            NavigationBar(color = if (backdrop == null) surface else Color.Transparent) {
                tabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        modifier = Modifier.weight(1f),
                        icon = item.icon,
                        label = item.label,
                        selected = selected == index,
                        onClick = { onSelect(index) },
                    )
                }
            }
        }
    }
}

internal fun Modifier.barBlur(backdrop: LayerBackdrop?, surface: Color): Modifier =
    if (backdrop == null) this else textureBlur(
        backdrop = backdrop,
        shape = RectangleShape,
        blurRadius = 25f,
        colors = BlurColors(blendColors = listOf(BlendColorEntry(color = surface.copy(alpha = 0.87f)))),
    )
