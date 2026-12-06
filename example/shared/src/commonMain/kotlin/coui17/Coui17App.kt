// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package coui17

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import appstate.AppState
import appstate.LocalAppState
import appstate.LocalNavigator
import appstate.LocalUpdateAppState
import i18n.LocalAppStrings
import i18n.LocalLanguageSwitchEnabled
import i18n.str
import interop.DefaultHostBackend
import interop.LocalNativeHostBackend
import interop.LocalNativeViewControllerSlot
import interop.LocalNativeViewSlot
import interop.NativeHostBackend
import io.github.suqi8.coui.kmp.anim.folmeSpring
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.LocalPlatformBottomBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.SnackbarHost
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBlurEnabled
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.squircle.LocalSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.COUIPopupUtils.Companion.COUIPopupHost
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import navigation3.Route
import pages.ColorPage
import pages.IconsPage
import pages.NativeInteropPage
import pages.SecondaryPagesNavHost
import pages.SettingsPage
import pages.SystemAlignmentPage
import pages.TextStylePage
import ui.AppTheme
import ui.keyColorFor
import utils.FPSMonitor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The pages the accessory capsule carries, in pager order: the only ones a horizontal swipe moves
 * between.
 *
 * [title] is the English source string the bar renders; `str` resolves it for the language the user
 * picked, so nothing here has to know which language is selected.
 */
enum class Coui17Page(val title: String) {
    Home("COUI"),
    Icons("Icons"),
    Color("Color"),
}

/**
 * The second-level pages the overflow panel opens. They are pushed over the capsule pages rather
 * than sitting in the pager, so a swipe never reaches them and they carry a back key instead.
 */
enum class Coui17PanelPage(val title: String) {
    TextStyle("Text style"),
    Settings("Settings items"),
    SystemAlignment("System alignment"),
    NativeInterop("Swift / UIKit Interop"),
    ;

    val route: Route.Panel get() = Route.Panel(name)

    companion object {
        fun of(route: Route.Panel): Coui17PanelPage? = entries.firstOrNull { it.name == route.page }
    }
}

private enum class Coui17PanelAnchor { TopBar, BottomBar }

/**
 * The cross-fade a capsule tap runs instead of scrolling, after Gallery's
 * `PageClickSwitchAlphaAnimator`. Swiping still drags the pages as a strip; only a tap fades: the
 * pager jumps straight to [to], both pages are pinned in place, [from] fades out while [to] fades
 * in, and every page in between stays at zero alpha, so neither the content nor the capsule ever
 * shows the tabs the jump skips over.
 */
@Stable
private class Coui17PageFade(val from: Int, val to: Int) {
    val fromAlpha = Animatable(1f)
    val toAlpha = Animatable(0f)
}

// Gallery's springs: bounce 0, response 0.15s for the page leaving and 0.2s for the page arriving,
// both started together. Its `setMinimumVisibleChange(0.1f)` settles within 0.75 of that change.
private val PageFadeOutSpec = folmeSpring(damping = 1f, response = 0.15f, visibilityThreshold = 0.075f)
private val PageFadeInSpec = folmeSpring(damping = 1f, response = 0.2f, visibilityThreshold = 0.075f)

/**
 * COUI 17 — the component gallery wearing ColorOS 17's clothes.
 *
 * The content is the coui16 gallery's, one-for-one; the layout is the system Settings app's: a bar
 * per page carrying the gradient-blur material, and an accessory bar along the bottom.
 */
@Composable
fun Coui17App(
    onColorModeChange: ((Int) -> Unit)? = null,
    nativeHostBackend: NativeHostBackend = DefaultHostBackend,
    nativeViewSlot: (@Composable (Modifier) -> Unit)? = null,
    nativeViewControllerSlot: (@Composable (Modifier) -> Unit)? = null,
) {
    var appState by remember {
        mutableStateOf(AppState(showTopAppBar = false))
    }
    // The pages are the coui16 ones and would each draw their own app bar, so the flag is pinned
    // off: ColorOS 17 gives every page the bar built here instead.
    val updateAppState: ((AppState) -> AppState) -> Unit = remember {
        { transform -> appState = transform(appState).copy(showTopAppBar = false) }
    }

    // Reported to the host so it can follow the colour mode (e.g. the Android system bar style).
    // The first value is the initial mode, not a change, hence drop(1).
    val currentOnColorModeChange by rememberUpdatedState(onColorModeChange)
    LaunchedEffect(Unit) {
        snapshotFlow { appState.colorMode }
            .drop(1)
            .collect { currentOnColorModeChange?.invoke(it) }
    }
    // The "Other" entry's arrows push routes. The stack, the `LocalNavigator` and the pages that
    // answer those routes all live in `SecondaryPagesNavHost`, which wraps this root; the root
    // itself only has to stay inside it so the pushes resolve to a surface that draws them.
    AppTheme(
        colorMode = appState.colorMode,
        keyColor = keyColorFor(appState.seedIndex),
        paletteStyle = appState.paletteStyle,
        colorSpec = appState.colorSpec,
    ) {
        CompositionLocalProvider(
            LocalAppState provides appState,
            LocalUpdateAppState provides updateAppState,
            LocalSquircleEnabled provides appState.enableSquircle,
            LocalBlurEnabled provides appState.enableBlur,
            LocalPlatformBottomBarMaterialEnabled provides appState.enablePlatformBottomBarMaterial,
            // One provider for the whole app: every screen resolves its copy through this, so
            // changing the language in the settings page recomposes all of them at once.
            LocalAppStrings provides appState.language.strings,
            LocalLanguageSwitchEnabled provides true,
            LocalNativeHostBackend provides nativeHostBackend,
            LocalNativeViewSlot provides nativeViewSlot,
            LocalNativeViewControllerSlot provides nativeViewControllerSlot,
        ) {
            // The gallery root is the nav host's `Route.Main` entry, so the pages it pushes land in
            // the same window instead of on a stack nothing draws.
            Box(Modifier.fillMaxSize()) {
                SecondaryPagesNavHost(
                    padding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxSize(),
                    panelPage = { route -> Coui17PanelPage.of(route)?.let { Coui17PanelScreen(it) } },
                    categoryPage = { route ->
                        coui17CategoryOf(route.id)?.let { Coui17CategoryScreen(it) }
                    },
                    componentPage = { route ->
                        coui17ComponentOf(route.id)?.let { Coui17ComponentScreen(it) }
                    },
                    topBarPage = { Coui17TopBarShowcaseScreen() },
                ) {
                    Coui17Root()
                }
                if (appState.showFPSMonitor) {
                    FPSMonitor(Modifier.fillMaxSize().statusBarsPadding())
                }
            }
        }
    }
}

@Composable
private fun Coui17Root() {
    val navigator = LocalNavigator.current
    val snackbarHostState = remember { SnackbarHostState() }
    val pagerState = rememberPagerState(pageCount = { Coui17Page.entries.size })
    val coroutineScope = rememberCoroutineScope()
    // One bar state per page, kept for as long as the gallery lives. The bar follows the page in
    // view, so swiping to a page that is scrolled down keeps the bar collapsed and the material on,
    // and swiping back finds the first page exactly as it was left; a single shared state had to be
    // reset to expanded on every page change, which dropped the material mid-list.
    val topBarScrollBehaviors = Coui17Page.entries.map { page ->
        key(page) { COUIScrollBehavior(state = rememberTopAppBarState()) }
    }
    val currentPage = Coui17Page.entries[pagerState.currentPage]
    val topBarScrollBehavior = topBarScrollBehaviors[pagerState.currentPage]
    val searchLabel = str("Search settings")
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var panelOpen by remember { mutableStateOf(false) }
    var panelAnchor by remember { mutableStateOf(Coui17PanelAnchor.BottomBar) }
    val bottomSpace = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        Coui17Dimens.BottomBarSpace
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val expandedTopBarHeight = statusBar + TopAppBarDefaults.ExpandedHeight
    val onPanelSelect = { page: Coui17PanelPage ->
        panelOpen = false
        navigator.push(page.route)
    }
    LaunchedEffect(currentPage) {
        panelOpen = false
        if (currentPage != Coui17Page.Home) {
            searchExpanded = false
            searchQuery = ""
        }
    }
    val pageUserScroll = LocalAppState.current.enablePageUserScroll
    var pageFade by remember { mutableStateOf<Coui17PageFade?>(null) }
    var pageSwitchJob by remember { mutableStateOf<Job?>(null) }
    val onSelectPage = { page: Int ->
        val from = pagerState.currentPage
        if (page != from) {
            pageSwitchJob?.cancel()
            val fade = Coui17PageFade(from = from, to = page)
            pageFade = fade
            pageSwitchJob = coroutineScope.launch {
                try {
                    // The page being left has to stay composed after the jump, so wait for a pass
                    // that keeps every page around before moving.
                    snapshotFlow { pagerState.layoutInfo.beyondViewportPageCount }
                        .first { it >= Coui17Page.entries.size - 1 }
                    pagerState.scrollToPage(page)
                    coroutineScope {
                        launch { fade.fromAlpha.animateTo(0f, PageFadeOutSpec) }
                        fade.toAlpha.animateTo(1f, PageFadeInSpec)
                    }
                } finally {
                    if (pageFade === fade) pageFade = null
                }
            }
        }
    }
    val onSearch = {
        panelOpen = false
        if (pagerState.currentPage == Coui17Page.Home.ordinal) {
            searchExpanded = true
        } else {
            onSelectPage(Coui17Page.Home.ordinal)
            coroutineScope.launch {
                snapshotFlow { pagerState.currentPage }
                    .first { it == Coui17Page.Home.ordinal }
                withFrameNanos { }
                searchExpanded = true
            }
        }
        Unit
    }

    Coui17Frame(
        snackbarHostState = snackbarHostState,
        pages = {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = if (pageFade != null) {
                    Coui17Page.entries.size - 1
                } else {
                    PagerDefaults.BeyondViewportPageCount
                },
                // Gallery also locks the pager while a tap's fade runs (`setUserInputEnabled(... &&
                // !alphaAnimator.isRunning)`).
                userScrollEnabled = pageUserScroll &&
                    !searchExpanded &&
                    pageFade == null,
            ) { page ->
                val layoutDirection = LocalLayoutDirection.current
                Coui17PageContent(
                    modifier = Modifier.graphicsLayer {
                        // Read in the draw phase only, so a running fade never recomposes the pages.
                        val fade = pageFade ?: return@graphicsLayer
                        val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
                        val direction = if (layoutDirection == LayoutDirection.Rtl) 1f else -1f
                        translationX = direction * (page - position) * size.width
                        alpha = when (page) {
                            fade.from -> fade.fromAlpha.value
                            fade.to -> fade.toAlpha.value
                            else -> 0f
                        }
                    },
                    scrollBehavior = topBarScrollBehaviors[page],
                    contentTop = expandedTopBarHeight,
                    contentBottom = bottomSpace,
                ) { pagePadding ->
                    when (Coui17Page.entries[page]) {
                        Coui17Page.Home -> Coui17HomePage(
                            contentPadding = pagePadding,
                            modifier = Modifier.fillMaxSize(),
                            searchQuery = searchQuery,
                            onAtTopAfterSearchClear = {
                                topBarScrollBehaviors[Coui17Page.Home.ordinal].state.contentOffset = 0f
                            },
                        )

                        Coui17Page.Icons -> IconsPage(padding = pagePadding)

                        Coui17Page.Color -> ColorPage(padding = pagePadding)
                    }
                }
            }
        },
        bars = {
            Coui17TopAppBar(
                title = str(currentPage.title),
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                searchExpanded = searchExpanded,
                onSearchExpandedChange = { expanded ->
                    if (expanded) panelOpen = false
                    if (expanded && pagerState.currentPage != Coui17Page.Home.ordinal) {
                        onSearch()
                    } else {
                        searchExpanded = expanded
                        if (!expanded) searchQuery = ""
                    }
                },
                searchPlaceholder = searchLabel,
                showSearchButton = currentPage == Coui17Page.Home,
                panelOpen = panelOpen && panelAnchor == Coui17PanelAnchor.TopBar,
                onOpenPanel = {
                    panelAnchor = Coui17PanelAnchor.TopBar
                    panelOpen = true
                },
                onPanelSelect = onPanelSelect,
                onPanelDismiss = { panelOpen = false },
                scrollBehavior = topBarScrollBehavior,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            Coui17AccessoryBar(
                currentPage = pagerState.currentPage,
                panelOpen = panelOpen && panelAnchor == Coui17PanelAnchor.BottomBar,
                onSelectPage = onSelectPage,
                onSearch = onSearch,
                onOpenPanel = {
                    panelAnchor = Coui17PanelAnchor.BottomBar
                    panelOpen = true
                },
                onPanelSelect = onPanelSelect,
                onPanelDismiss = { panelOpen = false },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        },
    )
}

/**
 * A second-level page the overflow panel pushes: the page under a pinned toolbar with a back key, a
 * centred 18dp title and the overflow key, so the panel can still switch to its other entry.
 */
@Composable
private fun Coui17PanelScreen(page: Coui17PanelPage) {
    val navigator = LocalNavigator.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = COUIScrollBehavior()
    var panelOpen by remember { mutableStateOf(false) }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Coui17Frame(
        snackbarHostState = snackbarHostState,
        pages = {
            Coui17PageContent(
                scrollBehavior = scrollBehavior,
                contentTop = statusBar + TopAppBarDefaults.SmallTopAppBarCenterHeight,
                contentBottom = navigationBar,
            ) { pagePadding ->
                when (page) {
                    Coui17PanelPage.TextStyle -> TextStylePage(padding = pagePadding)
                    Coui17PanelPage.Settings -> SettingsPage(padding = pagePadding)
                    Coui17PanelPage.SystemAlignment -> SystemAlignmentPage(padding = pagePadding)
                    Coui17PanelPage.NativeInterop -> NativeInteropPage(padding = pagePadding)
                }
            }
        },
        bars = {
            Coui17SecondaryTopAppBar(
                title = str(page.title),
                onBack = { navigator.pop() },
                panelOpen = panelOpen,
                onOpenPanel = { panelOpen = true },
                onPanelSelect = { target ->
                    panelOpen = false
                    if (target != page) navigator.replace(target.route)
                },
                onPanelDismiss = { panelOpen = false },
                scrollBehavior = scrollBehavior,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
    )
}

/**
 * A category's page, pushed from its home row: the components it groups under the same pinned
 * toolbar the panel and component pages wear, so a page is left with the back key and the overflow
 * panel still reaches its entries.
 */
@Composable
private fun Coui17CategoryScreen(category: Coui17Category) {
    val navigator = LocalNavigator.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = COUIScrollBehavior()
    var panelOpen by remember { mutableStateOf(false) }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Coui17Frame(
        snackbarHostState = snackbarHostState,
        pages = {
            Coui17PageContent(
                scrollBehavior = scrollBehavior,
                contentTop = statusBar + TopAppBarDefaults.SmallTopAppBarCenterHeight,
                contentBottom = navigationBar,
            ) { pagePadding ->
                Coui17CategoryPage(
                    category = category,
                    contentPadding = pagePadding,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        bars = {
            Coui17SecondaryTopAppBar(
                title = str(category.title),
                onBack = { navigator.pop() },
                panelOpen = panelOpen,
                onOpenPanel = { panelOpen = true },
                onPanelSelect = { target ->
                    panelOpen = false
                    navigator.push(target.route)
                },
                onPanelDismiss = { panelOpen = false },
                scrollBehavior = scrollBehavior,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
    )
}

/**
 * A component's page, pushed from its home row: the demos under the same pinned toolbar the panel
 * pages wear, so a page is left with the back key and the overflow panel still reaches its entries.
 */
@Composable
private fun Coui17ComponentScreen(component: Coui17Component) {
    val navigator = LocalNavigator.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = COUIScrollBehavior()
    var panelOpen by remember { mutableStateOf(false) }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Coui17Frame(
        snackbarHostState = snackbarHostState,
        pages = {
            Coui17PageContent(
                scrollBehavior = scrollBehavior,
                contentTop = statusBar + TopAppBarDefaults.SmallTopAppBarCenterHeight,
                contentBottom = navigationBar,
            ) { pagePadding ->
                Coui17ComponentPage(
                    component = component,
                    snackbarHostState = snackbarHostState,
                    contentPadding = pagePadding,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        bars = {
            Coui17SecondaryTopAppBar(
                title = str(component.title),
                onBack = { navigator.pop() },
                panelOpen = panelOpen,
                onOpenPanel = { panelOpen = true },
                onPanelSelect = { target ->
                    panelOpen = false
                    navigator.push(target.route)
                },
                onPanelDismiss = { panelOpen = false },
                scrollBehavior = scrollBehavior,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
    )
}

/**
 * The window every gallery screen draws in: the page layers the bar material and the glass sample,
 * the scaffold that hosts the overlays, and the bars floating over the page.
 *
 * @param pages the page content. It is recorded into the backdrops, so nothing that samples them may
 *   be drawn inside it.
 * @param bars the floating bars. They sample the page layer, never the wallpaper one.
 * @param overlays drawn over both, outside every recorded layer.
 */
@Composable
internal fun Coui17Frame(
    snackbarHostState: SnackbarHostState,
    pages: @Composable () -> Unit,
    bars: @Composable BoxScope.() -> Unit,
    overlays: @Composable BoxScope.() -> Unit = {},
) {
    val wallpaper = rememberWallpaper()
    val surfaceColor = COUITheme.colorScheme.surface
    // The page's own background, and the colour the app bar material is drawn in. The device resolves
    // the material's base colour from the page background (`resolvePageFallbackBackgroundColor`), so
    // the two are one colour and the material never shows as a band of its own — measured on the
    // device, the material's full-strength patch (y=0, alpha 1) is the page background's own
    // (240,240,241) over an identical (240,240,241) page.
    val pageColor = AppBarBlurOverlayDefaults.containerColor()
    // The page content on its own, with no background of its own, so the wallpaper shows through it.
    val pageBackdrop = rememberLayerBackdrop { drawContent() }
    // What the bars sample: the page, opaque. The device's page has a background behind the bar, and
    // the material blurs that — never the wallpaper, never empty space. A layer with a transparent
    // background cannot stand in for it: the blur reads the layer's clear colour, which washes the
    // bar out to near-white as soon as the ramp lets the blur through. The light ramp hides that
    // (its top alpha is 1, so only the base colour shows) but the dark one does not (0.4), and there
    // the bar came out at ~175 over the device's 48.
    val barBackdrop = rememberLayerBackdrop(upstream = pageBackdrop) {
        drawRect(pageColor)
        drawLayer(pageBackdrop.graphicsLayer)
    }
    // What the page's own glass samples: the wallpaper with the page over it. Every surface that
    // reads it is a sibling of the recorded node, never a child, or the blur would sample a backdrop
    // that already has the blur baked into it.
    //
    // The three modifiers sit on the same node and draw outside in, so the page layer is recorded
    // before either of the two that blit it, and neither blit costs a second `drawContent()` — a
    // second call would draw the whole pager again for every layer on every frame.
    val backdrop = rememberLayerBackdrop(upstream = pageBackdrop) {
        drawWallpaper(surfaceColor, wallpaper.image)
        drawLayer(pageBackdrop.graphicsLayer)
    }
    // What dialogs and bottom sheets sample: the screen exactly as the user sees it — the page on
    // its own background with both bars over it. The native panel blurs the window behind it, and
    // that window never shows the wallpaper; handing the overlays [backdrop] instead made a white
    // page frost into the wallpaper's cyan and yellow.
    val screenBackdrop = rememberLayerBackdrop {
        drawRect(pageColor)
        drawContent()
    }

    // The gallery lays out at the platform density, the one ColorOS gives its own Settings: on the
    // reference PLK110 both Settings and third-party apps report the system's 620 dpi (sw328dp), so
    // the replicas match the screens they copy there and scale with the display-size setting on
    // every other device instead of pinning one phone's px/dp.
    CompositionLocalProvider(
        LocalBackdrop provides backdrop,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = pageColor,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            // The pages fill the window and every bar floats over them, so the app bar material has
            // content to sample.
            edgeToEdge = true,
            snackbarHost = { SnackbarHost(state = snackbarHostState) },
            // The overlay host is a sibling of the recorded screen, so a panel never samples itself.
            popupHost = {
                CompositionLocalProvider(LocalBackdrop provides screenBackdrop) {
                    COUIPopupHost()
                }
            },
        ) {
            Box(modifier = Modifier.fillMaxSize().layerBackdrop(screenBackdrop)) {
                // Only the page content is recorded into the backdrop.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(backdrop)
                        .layerBackdrop(barBackdrop)
                        .layerBackdrop(pageBackdrop),
                ) {
                    // Prevent demos rendered inside pages() from sampling the backdrop that records them.
                    CompositionLocalProvider(LocalBackdrop provides null) {
                        pages()
                    }
                }
                // Every floating bar reads the page layer, not the wallpaper one: the device's material
                // blurs the page behind the bar and shows no wallpaper there. Both the top material and
                // the bottom accessory bar sit inside this provider — the bottom bar was left on the
                // wallpaper layer, where the page has no content of its own the blur read straight
                // through to the wallpaper the user cannot see behind the bar, so its capsules and
                // accessory balls came out at the wallpaper's own brightness instead of the page's.
                CompositionLocalProvider(LocalBackdrop provides barBackdrop) {
                    bars()
                }
                overlays()
            }
        }
    }
}

/** One page's content. Its app bar is drawn by the caller, as a sibling of the recorded layer. */
@Composable
internal fun Coui17PageContent(
    scrollBehavior: ScrollBehavior,
    contentTop: Dp,
    contentBottom: Dp,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val imeInsets = WindowInsets.ime
    val density = LocalDensity.current
    val pagePadding = remember(contentTop, contentBottom, imeInsets, density) {
        object : PaddingValues {
            override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = 0.dp
            override fun calculateTopPadding(): Dp = contentTop
            override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = 0.dp
            override fun calculateBottomPadding(): Dp {
                val imeBottom = with(density) { imeInsets.getBottom(this).toDp() }
                return (contentBottom - imeBottom).coerceAtLeast(0.dp)
            }
        }
    }

    // The list rides up with the bar instead of waiting for it to finish collapsing. The bar's live
    // height is `expandedHeight + heightOffset`, so shifting the content by that same offset keeps the
    // two locked frame-for-frame — the native `COUIFloatingScrollingViewBehavior` reaches the same
    // coupling by writing the bar's height into the content view's top padding.
    //
    // The lambda overload is deliberate: it is read in the layout phase only, so a scrolling page
    // re-lays out without recomposing the list. `Modifier.offset(y = dp)` would recompose every frame.
    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            // Keep the content's bottom edge attached to the viewport while the top follows
            // the collapsing app bar. A plain offset on a fillMaxSize node leaves a gap at the
            // bottom once heightOffset becomes negative, exposing the Scaffold's base colour.
            .layout { measurable, constraints ->
                val offsetY = scrollBehavior.state.heightOffset.roundToInt()
                val extraHeight = (-offsetY).coerceAtLeast(0)
                val expandedConstraints = constraints.copy(
                    minHeight = constraints.minHeight + extraHeight,
                    maxHeight = if (constraints.hasBoundedHeight) {
                        constraints.maxHeight + extraHeight
                    } else {
                        constraints.maxHeight
                    },
                )
                val placeable = measurable.measure(expandedConstraints)
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(0, offsetY)
                }
            }
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        content(pagePadding)
    }
}

/**
 * Paints the wallpaper into the backdrop layer, cover-fitted and centred, so the glass above it
 * refracts the same picture the user sees.
 */
private fun ContentDrawScope.drawWallpaper(
    surfaceColor: Color,
    wallpaper: ImageBitmap,
) {
    drawRect(surfaceColor)
    if (wallpaper.width <= 1 || wallpaper.height <= 1) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF16223B), Color(0xFF3B4F7D), Color(0xFF9AAECF)),
            ),
        )
        return
    }
    val targetSize = IntSize(size.width.toInt(), size.height.toInt())
    val scale = max(
        targetSize.width.toFloat() / wallpaper.width,
        targetSize.height.toFloat() / wallpaper.height,
    )
    val sourceSize = IntSize(
        width = (targetSize.width / scale).toInt().coerceAtLeast(1),
        height = (targetSize.height / scale).toInt().coerceAtLeast(1),
    )
    val sourceOffset = IntOffset(
        x = ((wallpaper.width - sourceSize.width) / 2).coerceAtLeast(0),
        y = ((wallpaper.height - sourceSize.height) / 2).coerceAtLeast(0),
    )
    drawImage(
        image = wallpaper,
        srcOffset = sourceOffset,
        srcSize = sourceSize,
        dstSize = targetSize,
    )
}
