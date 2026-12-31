package com.infer.adguardhome.ui.oneui

import top.yukonga.miuix.kmp.anim.folmeSpring
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * High-performance Samsung One UI 9 Reachability Scaffold:
 * - Scroll alpha transitions happen purely in graphicsLayer (draw phase) -> ZERO recompositions on scroll.
 * - Supports true LazyColumn virtualization via oneUiGroupedItems().
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneUiCollapsingScaffold(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onNavigateBack: (() -> Unit)? = null,
    headerBadge: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    pinnedSubHeader: (@Composable ColumnScope.() -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    bottomPadding: Dp = 104.dp,
    floatingActionButton: (@Composable () -> Unit)? = null,
    fixedHeader: Boolean = false,
    animatedTabKey: Int? = null,
    tabContent: (LazyListScope.(Int) -> Unit)? = null,
    content: LazyListScope.() -> Unit = {},
) {
    val colors = OneUiTheme.colors
    val window = LocalOneUiWindow.current
    val compact = fixedHeader || window.compactHeader
    val inlineSubtitle = compact && !subtitle.isNullOrBlank()
    val tabStateHolder = rememberSaveableStateHolder()
    val effectiveBottom = if (window.sideNavigation) minOf(bottomPadding, 16.dp) else bottomPadding

    val collapseDistance = with(LocalDensity.current) { 96.dp.toPx() }
    fun collapseProgress(): Float = if (listState.firstVisibleItemIndex > 0) {
        1f
    } else {
        (listState.firstVisibleItemScrollOffset / collapseDistance).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .background(Brush.verticalGradient(
                0f to colors.accent.copy(alpha = if (colors.isDark) 0.11f else 0.075f),
                0.38f to Color.Transparent,
            ))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky compact top bar (alpha evaluated in draw phase only)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(if (inlineSubtitle) { if (window.compactHeight) 54.dp else 62.dp } else if (compact) 48.dp else 54.dp)
                    .padding(horizontal = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.textPrimary,
                            )
                        }
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }

                    if (inlineSubtitle) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(subtitle.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).graphicsLayer {
                                alpha = if (compact) 1f else ((collapseProgress() - 0.55f) / 0.45f).coerceIn(0f, 1f)
                            },
                        )
                    }

                    if (window.inlineHeaderBadge && headerBadge != null) {
                        Box(Modifier.widthIn(max = 160.dp).padding(end = 4.dp)) { headerBadge() }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        content = actions,
                    )
                }
            }

            if (pinnedSubHeader != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 2.dp else 4.dp),
                    content = pinnedSubHeader,
                )
            }

            @Composable
            fun RenderList(targetListState: LazyListState, listContent: LazyListScope.() -> Unit) {
                LazyColumn(
                    state = targetListState,
                    modifier = Modifier.fillMaxSize().clipToBounds().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
                    contentPadding = PaddingValues(
                        start = if (compact) 12.dp else 16.dp,
                        end = if (compact) 12.dp else 16.dp,
                        top = 0.dp,
                        bottom = effectiveBottom,
                    ),
                ) {
                    // One UI Expandable Viewing Area (item 0)
                    item(key = "__oneui_expanded_header__", contentType = "header") {
                        if (compact) {
                            if ((!inlineSubtitle && !subtitle.isNullOrBlank()) || (headerBadge != null && !window.inlineHeaderBadge)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!inlineSubtitle && !subtitle.isNullOrBlank()) {
                                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
                                            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    } else Spacer(Modifier.weight(1f))
                                    headerBadge?.let { badge ->
                                        Box(Modifier.widthIn(max = 180.dp)) { badge() }
                                    }
                                }
                            } else Spacer(Modifier.height(2.dp))
                        } else Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 28.dp, bottom = 26.dp)
                                .graphicsLayer {
                                    val prog = if (targetListState.firstVisibleItemIndex > 0) 1f
                                    else (targetListState.firstVisibleItemScrollOffset / collapseDistance).coerceIn(0f, 1f)
                                    scaleX = 1f - 0.12f * prog
                                    scaleY = scaleX
                                    alpha = (1f - prog * 1.35f).coerceIn(0f, 1f)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.displaySmall,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (headerBadge != null) {
                                Spacer(Modifier.height(12.dp))
                                headerBadge()
                            }
                        }
                    }

                    listContent()
                }
            }

            val bodyComposable: @Composable () -> Unit = {
                if (animatedTabKey != null && tabContent != null) {
                    AnimatedContent(
                        targetState = animatedTabKey,
                        transitionSpec = {
                            val dir = if (targetState >= initialState) 1 else -1
                            if (window.landscape) fadeIn(tween(110)) togetherWith fadeOut(tween(80))
                            else (slideInHorizontally(folmeSpring(1f, 0.32f)) { (it * 0.22f * dir).toInt() } +
                                fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(folmeSpring(1f, 0.32f)) { (-it * 0.16f * dir).toInt() } +
                                    fadeOut(tween(150)))
                        },
                        label = "oneUiScaffoldTabTransition",
                        modifier = Modifier.fillMaxSize().clipToBounds(),
                    ) { tabKey ->
                        tabStateHolder.SaveableStateProvider(tabKey) {
                            val tabListState = rememberLazyListState()
                            RenderList(tabListState) { tabContent(tabKey) }
                        }
                    }
                } else {
                    RenderList(listState, content)
                }
            }

            if (onRefresh != null) {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.weight(1f),
                ) {
                    bodyComposable()
                }
            } else {
                Box(modifier = Modifier.weight(1f).clipToBounds()) {
                    bodyComposable()
                }
            }
        }

        if (!window.sideNavigation) Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(34.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, colors.background.copy(alpha = 0.85f))
                    )
                )
        )

        if (floatingActionButton != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = (effectiveBottom - 8.dp).coerceAtLeast(8.dp))
            ) {
                floatingActionButton()
            }
        }
    }
}
