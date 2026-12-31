package com.infer.adguardhome.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.infer.adguardhome.data.api.StatsDto
import com.infer.adguardhome.ui.oneui.OneUiDivider
import com.infer.adguardhome.ui.oneui.LocalOneUiWindow
import com.infer.adguardhome.ui.oneui.OneUiGroupCard
import com.infer.adguardhome.ui.oneui.OneUiHorizontalBarItem
import com.infer.adguardhome.ui.oneui.OneUiSectionHeader
import com.infer.adguardhome.ui.oneui.OneUiSegmentedControl
import com.infer.adguardhome.ui.oneui.OneUiTheme
import com.infer.adguardhome.ui.oneui.formatCompactCount

internal const val TOP_PREVIEW_SIZE = 4

internal enum class ActivityCategory(val tabLabel: String, val sheetTitle: String) {
    REQUESTS("Запросы", "Популярные запросы"),
    BLOCKED("Блоки", "Заблокированные домены"),
    CLIENTS("Клиенты", "Активные клиенты"),
    UPSTREAMS("Апстримы", "DNS-апстримы");

    fun rows(stats: StatsDto): List<Pair<String, Long>> {
        val data = when (this) {
            REQUESTS -> stats.topQueriedDomains
            BLOCKED -> stats.topBlockedDomains
            CLIENTS -> stats.topClients
            UPSTREAMS -> stats.topUpstreamsResponses
        }
        return data.flatMap { it.entries }.map { it.toPair() }.sortedByDescending { it.second }
    }
}

// A fixed number of slots prevents the parent LazyColumn from clamping its scroll
// offset when the selected category contains fewer entries than the previous one.
internal fun activityPreviewSlots(rows: List<Pair<String, Long>>): List<Pair<String, Long>?> =
    List(TOP_PREVIEW_SIZE) { rows.getOrNull(it) }

internal fun dnsPeriodLabel(count: Int, unit: String): String = when {
    count <= 0 -> "За выбранный период"
    unit == "days" -> "За $count дн."
    count % 24 == 0 -> "За ${count / 24} дн."
    else -> "За $count ч"
}

@Composable
private fun ActivityCategory.tint(): Color {
    val colors = OneUiTheme.colors
    return when (this) {
        ActivityCategory.REQUESTS -> colors.accent
        ActivityCategory.BLOCKED -> colors.danger
        ActivityCategory.CLIENTS -> colors.adGuardGreen
        ActivityCategory.UPSTREAMS -> colors.purple
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardTopActivity(
    stats: StatsDto,
    serverKey: Any?,
    onOpenQueryLogWithSearch: (String) -> Unit,
) {
    val colors = OneUiTheme.colors
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    // Never leave a sheet for the old server onscreen after switching.
    var showAll by remember(serverKey) { mutableStateOf(false) }
    val category = ActivityCategory.entries[tabIndex.coerceIn(0, ActivityCategory.entries.lastIndex)]
    val rows = remember(stats, category) { category.rows(stats) }
    val maxVal = (rows.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val barColor = category.tint()
    // The row height grows with the system font scale without changing on tab selection.
    val typography = MaterialTheme.typography
    val compact = LocalOneUiWindow.current.compactHeight
    val rowHeight = with(LocalDensity.current) {
        maxOf(if (compact) 40.dp else 48.dp, maxOf(typography.bodyMedium.lineHeight.toDp(), typography.labelLarge.lineHeight.toDp()) + if (compact) 20.dp else 26.dp)
    }

    val footerHeight = with(LocalDensity.current) { maxOf(if (compact) 40.dp else 48.dp, typography.labelLarge.lineHeight.toDp() + if (compact) 16.dp else 24.dp) }
    OneUiSectionHeader("Топ активности")
    OneUiGroupCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) {
        // Use the exact same sliding, draggable capsule as the Filters screen.
        OneUiSegmentedControl(
            options = ActivityCategory.entries.map { it.tabLabel },
            selectedIndex = tabIndex,
            onSelect = { next ->
                showAll = false
                tabIndex = next
            },
        )
        Spacer(Modifier.height(6.dp))
        // Both entering and leaving panels occupy identical dimensions, so even rapid
        // scrubbing between 100 domains and 3 resolvers cannot move the parent list.
        AnimatedContent(
            targetState = category,
            modifier = Modifier.fillMaxWidth().clipToBounds(),
            transitionSpec = {
                val dir = activityTabDirection(initialState, targetState)
                (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { (it * 0.22f * dir).toInt() } +
                    fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { (-it * 0.16f * dir).toInt() } +
                        fadeOut(tween(150)))
            },
            label = "topActivityPanelTransition",
        ) { displayed ->
            val displayedRows = remember(stats, displayed) { displayed.rows(stats) }
            ActivityPreviewPanel(
                category = displayed,
                rows = displayedRows,
                rowHeight = rowHeight,
                footerHeight = footerHeight,
                // Outgoing content can stay visible briefly but must never trigger navigation.
                isCurrent = displayed == category,
                onOpenQueryLogWithSearch = onOpenQueryLogWithSearch,
                onShowAll = { showAll = true },
            )
        }
    }

    if (showAll) {
        ModalBottomSheet(onDismissRequest = { showAll = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.card, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                Text(category.sheetTitle, style = typography.headlineSmall, color = colors.textPrimary)
                Text("Записей: ${rows.size}", style = typography.bodySmall, color = colors.textSecondary)
                LazyColumn(Modifier.heightIn(max = 520.dp), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)) {
                    itemsIndexed(rows) { index, (name, count) ->
                        OneUiHorizontalBarItem(label = name, valueText = formatCompactCount(count),
                            fraction = count.coerceAtLeast(0L).toFloat() / maxVal.toFloat(), barColor = barColor,
                            onClick = if (category != ActivityCategory.UPSTREAMS) ({ showAll = false; onOpenQueryLogWithSearch(name) }) else null)
                        if (index != rows.lastIndex) OneUiDivider()
                    }
                }
            }
        }
    }
}

internal fun activityTabDirection(initial: ActivityCategory, target: ActivityCategory): Int =
    if (target.ordinal >= initial.ordinal) 1 else -1

@Composable
private fun ActivityPreviewPanel(
    category: ActivityCategory,
    rows: List<Pair<String, Long>>,
    rowHeight: Dp,
    footerHeight: Dp,
    isCurrent: Boolean,
    onOpenQueryLogWithSearch: (String) -> Unit,
    onShowAll: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val typography = MaterialTheme.typography
    val slots = activityPreviewSlots(rows)
    val maxVal = (rows.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val barColor = category.tint()
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(rowHeight * TOP_PREVIEW_SIZE)) {
            if (rows.isEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Пока нет данных", style = typography.titleMedium, color = colors.textPrimary)
                    Text("Статистика появится после DNS-запросов", style = typography.bodySmall, color = colors.textSecondary,
                        textAlign = TextAlign.Center)
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    slots.forEachIndexed { index, row ->
                        if (row != null) {
                            val name = row.first
                            val count = row.second
                            Box(Modifier.fillMaxWidth().height(rowHeight), contentAlignment = Alignment.Center) {
                                OneUiHorizontalBarItem(
                                    label = name,
                                    valueText = formatCompactCount(count),
                                    fraction = count.coerceAtLeast(0L).toFloat() / maxVal.toFloat(),
                                    barColor = barColor,
                                    onClick = if (isCurrent && category != ActivityCategory.UPSTREAMS) ({ onOpenQueryLogWithSearch(name) }) else null,
                                )
                                if (index < rows.lastIndex && index < TOP_PREVIEW_SIZE - 1) {
                                    HorizontalDivider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp), thickness = 0.7.dp, color = colors.divider)
                                }
                            }
                        } else {
                            Spacer(Modifier.height(rowHeight))
                        }
                    }
                }
            }
        }
        OneUiDivider(startIndent = 8.dp, endIndent = 8.dp)
        Row(
            Modifier.fillMaxWidth().height(footerHeight).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = if (rows.size > TOP_PREVIEW_SIZE) "$TOP_PREVIEW_SIZE из ${rows.size}" else "Записей: ${rows.size}",
                style = typography.labelMedium, color = colors.textSecondary, modifier = Modifier.weight(1f))
            if (rows.size > TOP_PREVIEW_SIZE) {
                TextButton(onClick = onShowAll, enabled = isCurrent) {
                    Text("Все записи", style = typography.labelLarge, color = colors.accent)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.accent)
                }
            }
        }
    }
}
