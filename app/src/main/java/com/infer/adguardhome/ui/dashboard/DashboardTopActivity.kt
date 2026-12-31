package com.infer.adguardhome.ui.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.infer.adguardhome.data.api.StatsDto
import com.infer.adguardhome.ui.oneui.OneUiDivider
import com.infer.adguardhome.ui.oneui.OneUiGroupCard
import com.infer.adguardhome.ui.oneui.OneUiHorizontalBarItem
import com.infer.adguardhome.ui.oneui.OneUiSectionHeader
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
    val slots = activityPreviewSlots(rows)
    val maxVal = (rows.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val barColor = category.tint()
    // The row height grows with the system font scale without changing on tab selection.
    val typography = MaterialTheme.typography
    val rowHeight = with(LocalDensity.current) {
        maxOf(48.dp, maxOf(typography.bodyMedium.lineHeight.toDp(), typography.labelLarge.lineHeight.toDp()) + 26.dp)
    }

    OneUiSectionHeader("Топ активности")
    OneUiGroupCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) {
        ActivityTabs(tabIndex) { tabIndex = it }
        Spacer(Modifier.height(6.dp))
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
                        if (row == null) {
                            // Keep the common card height, without rendering fake activity.
                            Spacer(Modifier.height(rowHeight))
                        } else {
                            val (name, count) = row
                            Box(Modifier.fillMaxWidth().height(rowHeight), contentAlignment = Alignment.Center) {
                                OneUiHorizontalBarItem(
                                    label = name,
                                    valueText = formatCompactCount(count),
                                    fraction = count.coerceAtLeast(0L).toFloat() / maxVal.toFloat(),
                                    barColor = barColor,
                                    onClick = if (category != ActivityCategory.UPSTREAMS) ({ onOpenQueryLogWithSearch(name) }) else null,
                                )
                                if (index < rows.lastIndex && index < TOP_PREVIEW_SIZE - 1) {
                                    HorizontalDivider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp), thickness = 0.7.dp, color = colors.divider)
                                }
                            }
                        }
                    }
                }
            }
        }
        OneUiDivider(startIndent = 8.dp, endIndent = 8.dp)
        // Fixed-height footer. For longer lists, a sheet provides every entry without moving the overview.
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (rows.size > TOP_PREVIEW_SIZE) "${TOP_PREVIEW_SIZE} из ${rows.size}" else "Записей: ${rows.size}",
                style = typography.labelMedium, color = colors.textSecondary, modifier = Modifier.weight(1f),
            )
            if (rows.size > TOP_PREVIEW_SIZE) {
                TextButton(onClick = { showAll = true }) {
                    Text("Все записи", style = typography.labelLarge, color = colors.accent)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.accent)
                }
            }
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

@Composable
private fun ActivityTabs(selectedIndex: Int, onSelect: (Int) -> Unit) {
    val colors = OneUiTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val tabLineHeight = MaterialTheme.typography.labelMedium.lineHeight
    val tabHeight = with(LocalDensity.current) { maxOf(48.dp, tabLineHeight.toDp() * 2 + 8.dp) }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.cardElevated).padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActivityCategory.entries.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            val background by animateColorAsState(if (selected) colors.card else Color.Transparent, label = "activityTab_$index")
            val textColor by animateColorAsState(if (selected) tab.tint() else colors.textSecondary, label = "activityTabText_$index")
            Box(
                Modifier.weight(1f).height(tabHeight).clip(RoundedCornerShape(15.dp)).background(background)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(tab.tabLabel, style = MaterialTheme.typography.labelMedium, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = textColor)
            }
        }
    }
}
