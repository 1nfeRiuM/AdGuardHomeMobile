package com.infer.adguardhome.ui.dashboard

import androidx.compose.ui.res.painterResource
import com.infer.adguardhome.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.infer.adguardhome.ui.oneui.*
import com.infer.adguardhome.ui.updater.AppUpdateBannerCard
import com.infer.adguardhome.ui.updater.AppUpdateBottomSheet
import com.infer.adguardhome.ui.updater.AppUpdateViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    onOpenServers: () -> Unit,
    onOpenQuickActions: () -> Unit,
    onOpenQueryLogWithSearch: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
    updateViewModel: AppUpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val colors = OneUiTheme.colors
    val window = LocalOneUiWindow.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        updateViewModel.autoCheckIfEnabled()
    }

    var showPauseDialog by remember(state.activeServer?.id, state.activeServer?.buildBaseUrl()) { mutableStateOf(false) }
    val serverKey = state.activeServer?.id to state.activeServer?.buildBaseUrl()

    val serverName = state.activeServer?.name ?: "AdGuard Home"
    val bundle = state.bundle
    val status = bundle?.status
    val stats = bundle?.stats

    val subtitleText = when {
        state.error != null -> "Нет актуальной связи с сервером"
        status == null -> state.activeServer?.displayAddress() ?: "Подключение..."
        status.protectionEnabled -> "Защита активна  •  ${status.version}"
        status.protectionDisabledDuration > 0 -> "Защита на паузе  •  ${status.version}"
        else -> "Защита отключена  •  ${status.version}"
    }

    OneUiCollapsingScaffold(
        title = "AdGuard Home",
        subtitle = subtitleText,
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.refresh(recheckVersion = true) },
        headerBadge = {
            Row(
                modifier = Modifier
                    .clip(OneUiPillShape)
                    .background(colors.card)
                    .clickable(onClick = onOpenServers)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                state.error != null -> colors.danger
                                status?.protectionEnabled == true -> colors.adGuardGreen
                                status != null -> colors.warning
                                else -> colors.textTertiary
                            }
                        )
                )
                Text(
                    text = serverName,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = if (window.compactHeader) Modifier.weight(1f, fill = false) else Modifier,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary,
                )
                if (state.activeServer?.isDemo == true) {
                    Text(
                        text = "DEMO",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.purple,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Сменить сервер",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        actions = {
            IconButton(onClick = onOpenQuickActions) {
                Icon(painterResource(R.drawable.oui_des_ic_ab_search), contentDescription = "Быстрые действия", tint = colors.textPrimary)
            }
            IconButton(onClick = { viewModel.refresh(recheckVersion = true) }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = colors.textPrimary)
            }
        },
    ) {
        if (state.error != null) {
            item {
                OneUiErrorBanner(
                    message = state.error ?: "Ошибка сети",
                    onRetry = { viewModel.refresh() },
                )
            }
        }

        updateState.availableUpdate?.let { appUpdate ->
            item(key = "app_update_banner") {
                AppUpdateBannerCard(
                    update = appUpdate,
                    onClick = { updateViewModel.openSheet() },
                )
            }
        }

        if (state.isLoading && bundle == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.accent)
                }
            }
        }

        if (bundle != null && status != null && stats != null) {
            // Update banner if a newer AdGuard Home version is available
            val newVer = bundle.versionInfo?.newVersion
            if (!newVer.isNullOrBlank() && newVer != status.version) {
                item {
                    OneUiGroupCard(
                        containerColor = colors.accentContainer,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Доступна версия $newVer",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = bundle.versionInfo.announcement ?: "Нажмите для обновления сервера",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (bundle.versionInfo.canAutoUpdate) {
                                Spacer(Modifier.width(8.dp))
                                OneUiPrimaryButton(
                                    text = "Обновить",
                                    loading = state.isUpdatingServer,
                                    onClick = { viewModel.triggerServerUpdate() },
                                    modifier = Modifier.height(38.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Master Protection Hero Card
            val protectionCard: @Composable () -> Unit = {
                val isProtected = status.protectionEnabled
                val targetAccent = when {
                    isProtected -> colors.adGuardGreen
                    status.protectionDisabledDuration > 0 -> colors.warning
                    else -> colors.danger
                }
                val targetBg = when {
                    isProtected -> colors.adGuardGreenContainer
                    status.protectionDisabledDuration > 0 -> colors.warningContainer
                    else -> colors.dangerContainer
                }

                val heroAccent by animateColorAsState(targetAccent, label = "protectionAccent")
                val heroBg by animateColorAsState(targetBg, label = "protectionBackground")
                OneUiGroupCard(containerColor = heroBg, contentPadding = PaddingValues(if (window.landscape) 14.dp else 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(colors.card.copy(alpha = 0.82f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = heroAccent,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isProtected -> "Защита DNS включена"
                                    status.protectionDisabledDuration > 0 -> "Защита на паузе"
                                    else -> "Защита отключена"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = status.dnsAddresses.firstOrNull()?.let { "$it:${status.dnsPort}" }
                                    ?: "Порт DNS: ${status.dnsPort}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        OneUiSwitch(
                            checked = isProtected,
                            onCheckedChange = { enabled -> viewModel.setProtection(enabled) },
                            activeColor = colors.adGuardGreen,
                            modifier = Modifier.semantics { contentDescription = "Защита DNS" },
                            enabled = state.error == null,
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.PauseCircleOutline, contentDescription = null,
                            tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                        Text("Пауза защиты", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(5.dp))
                    val pausePresets = listOf("30 сек" to 30_000L, "1 мин" to 60_000L,
                        "10 мин" to 600_000L, "1 час" to 3_600_000L)
                    // Wrap instead of clipping the final preset on narrow displays.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        pausePresets.forEach { (label, ms) ->
                            OneUiFilterChip(label = label,
                                selected = !isProtected && status.protectionDisabledDuration == ms,
                                selectedColor = colors.warning, enabled = state.error == null, horizontalPadding = 8.dp,
                                onClick = { viewModel.setProtection(enabled = false, durationMs = ms) })
                        }
                        OneUiFilterChip(label = "Ещё", selected = false, enabled = state.error == null, horizontalPadding = 8.dp,
                            onClick = { showPauseDialog = true })
                    }
                }
            }

            // Compact DNS summary: display counts once, with the ratio and period as context.
            val summaryCard: @Composable () -> Unit = {
                val total = stats.numDnsQueries
                val blocked = stats.numBlockedFiltering
                val blockedPct = if (total > 0) (blocked * 100.0 / total) else 0.0
                val avgMs = stats.avgProcessingTime * 1000.0

                OneUiGroupCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Сводка DNS", style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary)
                            Text(dnsPeriodLabel(stats.dnsQueries.size, stats.timeUnits),
                                style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Spacer(Modifier.height(if (window.landscape) 2.dp else 5.dp))
                            Text("Доля блокировок", style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary)
                        }
                        OneUiDonutRatio(
                            ratio = (blockedPct / 100.0).toFloat(),
                            accentColor = colors.danger,
                            centerTitle = String.format("%.1f%%", blockedPct),
                            centerSubtitle = "",
                            size = if (window.landscape) 54.dp else 72.dp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMiniTile("Запросы", formatCompactCount(total), colors.accent, Modifier.weight(1f))
                        KpiMiniTile("Блокировки", formatCompactCount(blocked), colors.danger, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMiniTile("Угрозы / 18+", "${stats.numReplacedSafeBrowsing} / ${stats.numReplacedParental}",
                            colors.warning, Modifier.weight(1f))
                        KpiMiniTile("Отклик", String.format("%.1f мс", avgMs), colors.adGuardGreen, Modifier.weight(1f))
                    }
                }
            }


            if (window.twoColumnDashboard) {
                item(key = "landscape_overview") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) { protectionCard() }
                        Column(Modifier.weight(1f)) { summaryCard() }
                    }
                }
            } else {
                item(key = "protection") { protectionCard() }
                item(key = "dns_summary") { summaryCard() }
            }

            // Interactive Time-Series Chart
            item(key = "dns_chart") {
                OneUiSectionHeader("Динамика запросов")
                OneUiGroupCard(contentPadding = PaddingValues(14.dp)) {
                    OneUiAreaLineChart(
                        series = listOf(
                            ChartSeries("Запросы", stats.dnsQueries, colors.accent),
                            ChartSeries("Блокировки", stats.blockedFiltering, colors.danger),
                        ),
                        height = if (window.landscape) 124.dp else 136.dp,
                        unitLabel = if (stats.timeUnits == "days") "д" else "ч",
                        seriesKey = serverKey,
                    )
                }
            }

            // Quick Protection Modules
            val modulesCard: @Composable () -> Unit = {
                OneUiSectionHeader("Модули защиты")
                OneUiGroupCard {
                    OneUiSwitchRow(
                        title = "DNS-фильтрация",
                        subtitle = "${bundle.filtering.filters.count { it.enabled }} активных списков",
                        icon = Icons.Rounded.FilterAlt,
                        iconTint = colors.accent,
                        checked = bundle.filtering.enabled,
                        onCheckedChange = viewModel::toggleFiltering,
                    )
                    OneUiDivider(startIndent = 72.dp)
                    OneUiSwitchRow(
                        title = "Безопасный просмотр",
                        subtitle = "Блокировка вредоносных и фишинговых сайтов",
                        icon = Icons.Rounded.Security,
                        iconTint = colors.adGuardGreen,
                        activeColor = colors.adGuardGreen,
                        checked = bundle.safeBrowsingEnabled,
                        onCheckedChange = viewModel::toggleSafeBrowsing,
                    )
                    OneUiDivider(startIndent = 72.dp)
                    OneUiSwitchRow(
                        title = "Родительский контроль",
                        subtitle = "Блокировка сайтов с контентом 18+",
                        icon = Icons.Rounded.FamilyRestroom,
                        iconTint = colors.purple,
                        activeColor = colors.purple,
                        checked = bundle.parentalEnabled,
                        onCheckedChange = viewModel::toggleParental,
                    )
                    OneUiDivider(startIndent = 72.dp)
                    OneUiSwitchRow(
                        title = "Безопасный поиск",
                        subtitle = "Фильтрация выдачи Google, Yandex, YouTube и др.",
                        icon = Icons.Rounded.Search,
                        iconTint = colors.warning,
                        activeColor = colors.warning,
                        checked = bundle.safeSearch.enabled,
                        onCheckedChange = viewModel::toggleSafeSearch,
                    )
                }
            }

            val topActivity: @Composable () -> Unit = {
                DashboardTopActivity(stats = stats, serverKey = serverKey, onOpenQueryLogWithSearch = onOpenQueryLogWithSearch)
            }
            if (window.landscape && window.widthDp >= 900) {
                item(key = "landscape_detail") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) { modulesCard() }
                        Column(Modifier.weight(1f)) { topActivity() }
                    }
                }
            } else {
                item(key = "protection_modules") { modulesCard() }
                item(key = "top_activity") { topActivity() }
            }
        }
    }

    if (showPauseDialog) {
        var customMinutes by remember { mutableStateOf("15") }
        OneUiBottomDialog(
            onDismiss = { showPauseDialog = false },
            title = "Приостановить защиту",
            subtitle = "Укажите длительность паузы в минутах (0 — отключить бессрочно)",
            confirmText = "Применить",
            onConfirm = {
                val mins = customMinutes.toLongOrNull() ?: 0L
                viewModel.setProtection(enabled = false, durationMs = if (mins > 0) mins * 60_000L else null)
                showPauseDialog = false
            },
        ) {
            OneUiTextField(
                value = customMinutes,
                onValueChange = { customMinutes = it.filter(Char::isDigit) },
                label = "Минуты",
                placeholder = "15",
            )
        }
    }

    if (updateState.showSheet) {
        AppUpdateBottomSheet(
            state = updateState,
            onDismiss = { updateViewModel.dismissSheet() },
            onDownloadAndInstall = { updateViewModel.startDownloadAndInstall(context) },
        )
    }
}

@Composable
private fun KpiMiniTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.cardElevated)
            .padding(horizontal = 11.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
