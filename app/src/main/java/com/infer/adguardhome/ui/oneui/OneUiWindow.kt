package com.infer.adguardhome.ui.oneui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/** Window size rather than device orientation: works in split screen and on foldables. */
@Immutable
internal data class OneUiWindow(val widthDp: Int, val heightDp: Int) {
    val landscape: Boolean get() = widthDp >= 480 && widthDp > heightDp
    val compactHeight: Boolean get() = heightDp < 520
    val sideNavigation: Boolean get() = landscape
    val allowPageSwipes: Boolean get() = !sideNavigation
    val inlineHeaderBadge: Boolean get() = compactHeader && widthDp >= 620
    val inlineClientEditor: Boolean get() = landscape && widthDp >= 620
    val compactHeader: Boolean get() = landscape || compactHeight
    // Allow room for the navigation rail, insets, gutters and two readable cards.
    val twoColumnDashboard: Boolean get() = landscape && widthDp >= 760
    val inlineFilters: Boolean get() = landscape && widthDp >= 700
}

internal val LocalOneUiWindow = staticCompositionLocalOf { OneUiWindow(360, 800) }
