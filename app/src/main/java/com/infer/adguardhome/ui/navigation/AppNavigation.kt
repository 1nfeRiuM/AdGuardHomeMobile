package com.infer.adguardhome.ui.navigation

import top.yukonga.miuix.kmp.anim.folmeSpring
import com.infer.adguardhome.ui.oneui.DockBackdrop
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.infer.adguardhome.ui.clients.ClientsScreen
import com.infer.adguardhome.ui.dashboard.DashboardScreen
import com.infer.adguardhome.ui.filters.FiltersScreen
import com.infer.adguardhome.ui.oneui.OneUiFloatingNavBar
import com.infer.adguardhome.ui.oneui.OneUiSideNavRail
import com.infer.adguardhome.ui.oneui.OneUiWindow
import com.infer.adguardhome.ui.oneui.LocalOneUiWindow
import com.infer.adguardhome.ui.oneui.OneUiNavItem
import com.infer.adguardhome.ui.oneui.OneUiTheme
import com.infer.adguardhome.ui.querylog.QueryLogScreen
import com.infer.adguardhome.ui.servers.ServersScreen
import com.infer.adguardhome.ui.settings.DhcpSettingsScreen
import com.infer.adguardhome.ui.settings.DnsSettingsScreen
import com.infer.adguardhome.ui.settings.GeneralServerSettingsScreen
import com.infer.adguardhome.ui.settings.SettingsScreen
import com.infer.adguardhome.ui.settings.TlsSettingsScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

object Routes {
    const val MAIN = "main"
    const val SERVERS = "servers"
    const val SETTINGS_GENERAL = "settings/general"
    const val SETTINGS_DNS = "settings/dns"
    const val SETTINGS_DHCP = "settings/dhcp"
    const val SETTINGS_TLS = "settings/tls"
}

private val TopLevelNavItems = listOf(
    OneUiNavItem("dashboard", "Обзор", Icons.Outlined.Dashboard, Icons.Rounded.Dashboard),
    OneUiNavItem("query_log", "Журнал", Icons.Outlined.History, Icons.Rounded.History),
    OneUiNavItem("filters", "Фильтры", Icons.Outlined.FilterAlt, Icons.Rounded.FilterAlt),
    OneUiNavItem("clients", "Клиенты", Icons.Outlined.Devices, Icons.Rounded.Devices),
    OneUiNavItem("settings", "Настройки", Icons.Outlined.Settings, Icons.Rounded.Settings),
)

// MiuixDefault: full-width foreground slide over a quarter-width parallax.
private fun <T> pageMotion() = folmeSpring<T>(1f, 0.35f)

@Composable
fun AdGuardAppNavHost() {
    val navController = rememberNavController()
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val colors = OneUiTheme.colors

    // Keep the navigation tree in the same composition when the window rotates.
    val configuration = LocalConfiguration.current
    val window = OneUiWindow(configuration.screenWidthDp, configuration.screenHeightDp)
    CompositionLocalProvider(LocalOneUiWindow provides window) {
        NavHost(
            navController = navController,
            startDestination = Routes.MAIN,
            enterTransition = { if (window.landscape) fadeIn(tween(110)) else slideInHorizontally(pageMotion()) { it * direction } },
            exitTransition = { if (window.landscape) ExitTransition.None else slideOutHorizontally(pageMotion()) { -it * direction / 4 } + fadeOut(pageMotion(), targetAlpha = 0.9f) },
            popEnterTransition = { if (window.landscape) fadeIn(tween(110)) else slideInHorizontally(pageMotion()) { -it * direction / 4 } + fadeIn(pageMotion(), initialAlpha = 0.9f) },
            popExitTransition = { if (window.landscape) ExitTransition.None else slideOutHorizontally(pageMotion()) { it * direction } },
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .clipToBounds()
                .then(if (window.landscape) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)) else Modifier),
        ) {
            composable(Routes.MAIN) {
                MainTabsShell(
                    onOpenServers = { navController.navigate(Routes.SERVERS) },
                    onOpenGeneralSettings = { navController.navigate(Routes.SETTINGS_GENERAL) },
                    onOpenDnsSettings = { navController.navigate(Routes.SETTINGS_DNS) },
                    onOpenDhcpSettings = { navController.navigate(Routes.SETTINGS_DHCP) },
                    onOpenTlsSettings = { navController.navigate(Routes.SETTINGS_TLS) },
                )
            }
            composable(Routes.SERVERS) {
                ServersScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_GENERAL) {
                GeneralServerSettingsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_DNS) {
                DnsSettingsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_DHCP) {
                DhcpSettingsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_TLS) {
                TlsSettingsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun MainTabsShell(
    onOpenServers: () -> Unit,
    onOpenGeneralSettings: () -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenDhcpSettings: () -> Unit,
    onOpenTlsSettings: () -> Unit,
) {
    val window = LocalOneUiWindow.current
    val sideNav = window.sideNavigation
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { TopLevelNavItems.size })
    val coroutineScope = rememberCoroutineScope()
    var pendingQueryLogSearch by rememberSaveable { mutableStateOf("") }
    var showQuickActions by rememberSaveable { mutableStateOf(false) }
    var tabAnimJob by remember { mutableStateOf<Job?>(null) }
    val scrubProgress = remember { MutableStateFlow<Float?>(null) }

    LaunchedEffect(Unit) {
        scrubProgress.collectLatest { progress ->
            if (progress != null) {
                tabAnimJob?.cancel()
                val clamped = progress.coerceIn(0f, TopLevelNavItems.lastIndex.toFloat())
                val page = clamped.roundToInt().coerceIn(0, TopLevelNavItems.lastIndex)
                val offset = (clamped - page).coerceIn(-0.5f, 0.5f)
                pagerState.scrollToPage(page, offset)
            }
        }
    }

    fun animateToTab(index: Int) {
        val target = index.coerceIn(0, TopLevelNavItems.lastIndex)
        scrubProgress.value = null
        tabAnimJob?.cancel()
        if (target == pagerState.currentPage && abs(pagerState.currentPageOffsetFraction) < 0.001f) return
        tabAnimJob = coroutineScope.launch {
            if (sideNav) {
                pagerState.scrollToPage(target)
                return@launch
            }
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = folmeSpring(0.95f, 0.35f),
            )
        }
    }

    LaunchedEffect(sideNav) {
        if (sideNav) {
            scrubProgress.value = null
            tabAnimJob?.cancel()
            pagerState.scrollToPage(pagerState.currentPage)
        }
    }

    // Back gesture from secondary tabs smoothly slides back to Overview
    BackHandler(enabled = pagerState.currentPage != 0) {
        animateToTab(0)
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (sideNav) {
            OneUiSideNavRail(TopLevelNavItems, pagerState.currentPage, ::animateToTab)
        }
        // The pager remains the same child in both orientations; only the dock changes.
        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            val backdrop = if (!sideNav && DockBackdrop.supported) {
                val layer = rememberGraphicsLayer()
                remember(layer) { DockBackdrop(layer) }
            } else null
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 4, // Preserve each tab's scroll and draft state.
                userScrollEnabled = window.allowPageSwipes, // Horizontal controls must never move the landscape screen.
                key = { TopLevelNavItems[it].route },
                modifier = backdrop?.capture(Modifier.fillMaxSize()) ?: Modifier.fillMaxSize(),
            ) { page ->
                when (page) {
                    0 -> DashboardScreen(
                        onOpenServers = onOpenServers,
                        onOpenQuickActions = { showQuickActions = true },
                        onOpenQueryLogWithSearch = { query ->
                            pendingQueryLogSearch = query
                            animateToTab(1)
                        },
                    )
                    1 -> QueryLogScreen(
                        initialSearch = pendingQueryLogSearch,
                        onClearInitialSearch = { pendingQueryLogSearch = "" },
                    )
                    2 -> FiltersScreen()
                    3 -> ClientsScreen()
                    else -> SettingsScreen(
                        onOpenServers = onOpenServers,
                        onOpenGeneralSettings = onOpenGeneralSettings,
                        onOpenDnsSettings = onOpenDnsSettings,
                        onOpenDhcpSettings = onOpenDhcpSettings,
                        onOpenTlsSettings = onOpenTlsSettings,
                    )
                }
            }

            if (showQuickActions) {
                QuickActionsSheet(
                    onDismiss = { showQuickActions = false },
                    onOpen = { action ->
                        showQuickActions = false
                        when (action) {
                            QuickDestination.DASHBOARD -> animateToTab(0)
                            QuickDestination.QUERY_LOG -> animateToTab(1)
                            QuickDestination.FILTERS -> animateToTab(2)
                            QuickDestination.CLIENTS -> animateToTab(3)
                            QuickDestination.SETTINGS -> animateToTab(4)
                            QuickDestination.SERVERS -> onOpenServers()
                            QuickDestination.GENERAL -> onOpenGeneralSettings()
                            QuickDestination.DNS -> onOpenDnsSettings()
                            QuickDestination.DHCP -> onOpenDhcpSettings()
                            QuickDestination.TLS -> onOpenTlsSettings()
                        }
                    },
                )
            }

            if (!sideNav) OneUiFloatingNavBar(
                backdrop = backdrop,
                items = TopLevelNavItems,
                selectedIndex = pagerState.currentPage,
                pageProgress = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                onSelectIndex = ::animateToTab,
                onScrubProgress = { scrubProgress.value = it },
                onScrubEnd = ::animateToTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
