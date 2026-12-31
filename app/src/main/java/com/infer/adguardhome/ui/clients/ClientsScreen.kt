package com.infer.adguardhome.ui.clients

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.infer.adguardhome.data.api.ClientDto
import com.infer.adguardhome.data.api.ClientSniProxyRequestDto
import com.infer.adguardhome.ui.oneui.*
import java.time.OffsetDateTime

private data class EditRequest(val initial: ClientDto, val originalName: String?, val section: ClientEditorSection = ClientEditorSection.GENERAL)

@Composable
fun ClientsScreen(viewModel: ClientsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = OneUiTheme.colors
    val inlineFilters = LocalOneUiWindow.current.inlineFilters
    var search by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf(ClientListScope.ALL.name) }
    var sort by rememberSaveable { mutableStateOf(ClientSort.NAME.name) }
    var sortExpanded by remember { mutableStateOf(false) }
    var editing by remember(state.generation) { mutableStateOf<EditRequest?>(null) }
    var proxyEditor by remember(state.generation) { mutableStateOf<Pair<ClientDto, Boolean>?>(null) }
    var clientToDelete by remember(state.generation) { mutableStateOf<ClientDto?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(search, scope, sort, state.generation) { listState.scrollToItem(0) }
    val scopeValue = ClientListScope.valueOf(scope)
    val sortValue = ClientSort.valueOf(sort)
    // These are server-reported policy states, not online/offline indicators.
    val now = OffsetDateTime.now()
    val persistent = state.persistentClients.filter { it.matchesQuery(search, state.dotServer) }.sortedClients(sortValue, now)
    val discovered = state.autoClients.filter { it.matchesQuery(search) }.sortedAutoClients(sortValue)
    val showPersistent = scopeValue != ClientListScope.DISCOVERED
    val showDiscovered = scopeValue != ClientListScope.PERSISTENT
    val canEdit = !state.isLoading && !state.isRefreshing && !state.saving && state.error == null
    val visibleCount = (if (showPersistent) persistent.size else 0) + (if (showDiscovered) discovered.size else 0)

    OneUiCollapsingScaffold(
        title = "Клиенты",
        fixedHeader = true,
        listState = listState,
        subtitle = "${state.persistentClients.size} постоянных  •  ${state.autoClients.size} обнаружено",
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.refresh() },
        actions = {
            Box {
                IconButton(onClick = { sortExpanded = true }) {
                    Icon(Icons.Rounded.Sort, contentDescription = "Сортировка: ${sortValue.label}", tint = colors.textPrimary)
                }
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    ClientSort.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(option.label, color = if (option == sortValue) colors.accent else colors.textPrimary) },
                            onClick = { sort = option.name; sortExpanded = false })
                    }
                }
            }
            IconButton(enabled = canEdit, onClick = { editing = EditRequest(ClientDto(), null) }) {
                Icon(Icons.Rounded.Add, contentDescription = "Добавить клиента", tint = if (canEdit) colors.accent else colors.textTertiary)
            }
        },
        pinnedSubHeader = {
            if (inlineFilters) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OneUiSearchBar(search, { search = it }, "Имя, ClientID, IP, тег…", Modifier.weight(0.9f))
                    OneUiSegmentedControl(options = ClientListScope.entries.map { it.label }, selectedIndex = scopeValue.ordinal,
                        onSelect = { scope = ClientListScope.entries[it].name }, modifier = Modifier.weight(1.1f))
                }
            } else {
                OneUiSearchBar(query = search, onQueryChange = { search = it }, placeholder = "Имя, ClientID, IP, MAC, тег…")
                Spacer(Modifier.height(6.dp))
                OneUiSegmentedControl(options = ClientListScope.entries.map { it.label }, selectedIndex = scopeValue.ordinal,
                    onSelect = { scope = ClientListScope.entries[it].name })
            }
        },
    ) {
        state.message?.let { msg ->
            item(key = "message") {
                OneUiGroupCard(containerColor = colors.accentContainer, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        Text("ОК", style = MaterialTheme.typography.labelLarge, color = colors.accent,
                            modifier = Modifier.clickable { viewModel.clearMessage() }.padding(8.dp))
                    }
                }
            }
        }
        state.error?.let { error -> item(key = "error") { OneUiErrorBanner(message = error, onRetry = { viewModel.refresh() }) } }
        if (state.isLoading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent)
                }
            }
        } else if (visibleCount == 0) {
            item(key = "empty") {
                OneUiGroupCard {
                    OneUiEmptyState(icon = Icons.Rounded.Devices,
                        title = if (search.isNotBlank()) "Клиенты не найдены" else "Нет клиентов",
                        subtitle = if (search.isNotBlank()) "Попробуйте другое имя, IP, ClientID или тег." else "Добавьте постоянного клиента, чтобы настроить для него DNS.",
                        actionLabel = if (search.isNotBlank()) "Очистить поиск" else if (canEdit && showPersistent) "Добавить клиента" else null,
                        onAction = if (search.isNotBlank()) ({ search = "" }) else if (canEdit && showPersistent) ({ editing = EditRequest(ClientDto(), null) }) else null)
                }
            }
        } else {
            if (showPersistent && persistent.isNotEmpty()) {
                item(key = "persistent_header") {
                    OneUiSectionHeader("Постоянные (${persistent.size})")
                }
                oneUiGroupedItems(items = persistent, key = { _, c -> "p_${c.name}" }, contentType = "persistent_client", dividerStartIndent = 64.dp) { _, client ->
                    PersistentClientRow(client, now, state.dotServer, state.supportsPolicy || client.policy != null, state.supportsSniProxy, canEdit,
                        onToggleProxy = {
                            val config = client.policy?.sniProxy
                            if (config?.enabled == true) viewModel.setSniProxy(ClientSniProxyRequestDto(client.name, false))
                            else if (config == null || (config.ipv4.isBlank() && config.ipv6.isBlank())) proxyEditor = client to true
                            else viewModel.setSniProxy(ClientSniProxyRequestDto(client.name, true))
                        },
                        onConfigureProxy = { proxyEditor = client to (client.policy?.sniProxy?.enabled == true) },
                        onEdit = { section -> editing = EditRequest(client, client.name, section) }, onDelete = { clientToDelete = client })
                }
            }
            if (showDiscovered && discovered.isNotEmpty()) {
                item(key = "discovered_header") { OneUiSectionHeader("Обнаружены в сети (${discovered.size})") }
                oneUiGroupedItems(items = discovered, key = { _, a -> "a_${a.ip}_${a.name}" }, contentType = "auto_client", dividerStartIndent = 64.dp) { _, auto ->
                    val configure = { editing = EditRequest(ClientDto(name = auto.name.ifBlank { auto.ip }, ids = listOf(auto.ip)), null) }
                    OneUiListRow(title = auto.name.ifBlank { auto.ip }, subtitle = "${auto.ip}  •  ${auto.source.uppercase()}",
                        icon = Icons.Rounded.Router, iconTint = colors.adGuardGreen, enabled = canEdit,
                        onClick = configure, trailing = { OneUiFilterChip("Настроить", false, configure, enabled = canEdit, horizontalPadding = 8.dp) })
                }
            }
        }
    }

    editing?.let { request ->
        ClientEditorSheet(initial = request.initial, state = state, isNew = request.originalName == null, startSection = request.section,
            onDismiss = { if (!state.saving) { viewModel.clearSaveError(); editing = null } },
            onSave = { updated -> viewModel.saveClient(request.originalName, updated) { editing = null } })
    }
    proxyEditor?.let { (client, enable) ->
        ClientSniProxyDialog(client, enable, canEdit, onDismiss = { proxyEditor = null },
            onSave = { request -> viewModel.setSniProxy(request); proxyEditor = null })
    }
    clientToDelete?.let { client ->
        OneUiBottomDialog(onDismiss = { clientToDelete = null }, title = "Удалить клиента?", subtitle = "Индивидуальные настройки для «${client.name}» будут удалены.",
            confirmText = "Удалить", isDestructive = true, confirmEnabled = canEdit,
            onConfirm = { viewModel.deleteClient(client.name); clientToDelete = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersistentClientRow(
    client: ClientDto, now: OffsetDateTime, dotServer: String, supportsPolicy: Boolean, supportsSniProxy: Boolean, canEdit: Boolean,
    onToggleProxy: () -> Unit, onConfigureProxy: () -> Unit,
    onEdit: (ClientEditorSection) -> Unit, onDelete: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val clipboard = LocalClipboardManager.current
    var expanded by remember(client.name) { mutableStateOf(false) }
    val status = client.policyState(now)
    val statusText = when (status) {
        ClientPolicyState.DISABLED -> "DNS отключён"
        ClientPolicyState.EXPIRED -> "Срок истёк"
        ClientPolicyState.QUOTA_REACHED -> "Квота достигнута"
        ClientPolicyState.CONFIGURED -> "Политика DNS"
        ClientPolicyState.NONE -> null
    }
    val statusColor = when (status) {
        ClientPolicyState.DISABLED, ClientPolicyState.EXPIRED -> colors.danger
        ClientPolicyState.QUOTA_REACHED -> colors.warning
        ClientPolicyState.CONFIGURED -> colors.adGuardGreen
        ClientPolicyState.NONE -> colors.textSecondary
    }
    val proxyAvailable = supportsSniProxy && client.ids.any(clientLabel::matches)
    val proxyEnabled = client.policy?.sniProxy?.enabled == true
    val policy = client.policy
    val hasCustomSettings = !client.useGlobalSettings || !client.useGlobalBlockedServices
    val hasBadges = statusText != null || hasCustomSettings || (policy?.rate ?: 0) > 0 ||
        ((policy?.daily ?: 0) > 0 && client.usage != null)
    val hosts = dotHosts(client.ids, dotServer)
    val idsLabel = client.ids.firstOrNull().orEmpty() + if (client.ids.size > 1) "  +${client.ids.size - 1}" else ""
    val iconColor = if (status == ClientPolicyState.DISABLED || status == ClientPolicyState.EXPIRED) statusColor
        else if (client.useGlobalSettings) colors.accent else colors.purple
    Row(Modifier.fillMaxWidth().clickable(enabled = canEdit) { onEdit(ClientEditorSection.GENERAL) }.padding(start = 14.dp, end = 2.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(iconColor.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center) { Icon(clientIconForTags(client.tags), null, tint = iconColor, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(client.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(idsLabel.ifBlank { "Нет идентификаторов" }, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (hasBadges) FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                statusText?.let { ClientBadge(it, statusColor) }
                if (hasCustomSettings) ClientBadge("Свои настройки", colors.purple)
                client.policy?.let { p ->
                    if (p.rate > 0) ClientBadge("${p.rate} запр/с", colors.accent)
                    if (p.daily > 0 && client.usage != null) ClientBadge("${formatCompactCount(client.usage.today)}/${formatCompactCount(p.daily)} · сутки", statusColor)
                }
            }
        }
        if (proxyAvailable) {
            Spacer(Modifier.width(6.dp))
            // The switch state is server-reported, not an online indicator. Label
            // and switch form a compact, independent control next to edit actions.
            Column(Modifier.width(70.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SNI-прокси", style = MaterialTheme.typography.labelSmall,
                    color = if (proxyEnabled) colors.accent else colors.textSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                OneUiSwitch(checked = proxyEnabled, onCheckedChange = { onToggleProxy() },
                    enabled = canEdit, activeColor = colors.accent,
                    modifier = Modifier.semantics { contentDescription = "SNI-прокси клиента ${client.name}" })
            }
        }
        Box {
            IconButton(onClick = { expanded = true }) { Icon(Icons.Rounded.MoreVert, "Действия: ${client.name}", tint = colors.textSecondary) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("Редактировать") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, enabled = canEdit,
                    onClick = { expanded = false; onEdit(ClientEditorSection.GENERAL) })
                if (supportsPolicy) DropdownMenuItem(text = { Text("Лимиты и квоты") }, leadingIcon = { Icon(Icons.Rounded.Speed, null) }, enabled = canEdit,
                    onClick = { expanded = false; onEdit(ClientEditorSection.POLICY) })
                if (proxyAvailable) DropdownMenuItem(text = { Text("Адрес SNI-прокси") }, leadingIcon = { Icon(Icons.Rounded.Router, null) }, enabled = canEdit,
                    onClick = { expanded = false; onConfigureProxy() })
                if (client.ids.isNotEmpty()) DropdownMenuItem(text = { Text("Копировать идентификаторы") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                    onClick = { expanded = false; clipboard.setText(AnnotatedString(client.ids.joinToString("\n"))) })
                if (hosts.isNotEmpty()) DropdownMenuItem(text = { Text(if (hosts.size == 1) "Копировать DoT" else "Копировать DoT-адреса") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { expanded = false; clipboard.setText(AnnotatedString(hosts.joinToString("\n"))) })
                DropdownMenuItem(text = { Text("Удалить", color = colors.danger) }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = colors.danger) },
                    enabled = canEdit, onClick = { expanded = false; onDelete() })
            }
        }
    }
}

@Composable
private fun ClientBadge(label: String, color: Color) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(OneUiPillShape).background(color.copy(alpha = 0.12f)).padding(horizontal = 7.dp, vertical = 3.dp),
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private fun clientIconForTags(tags: List<String>): ImageVector = when {
    tags.any { it.contains("phone") || it.contains("android") || it.contains("ios") } -> Icons.Rounded.PhoneAndroid
    tags.any { it.contains("tablet") } -> Icons.Rounded.TabletAndroid
    tags.any { it.contains("tv") } -> Icons.Rounded.Tv
    tags.any { it.contains("pc") || it.contains("laptop") || it.contains("windows") || it.contains("macos") } -> Icons.Rounded.Computer
    else -> Icons.Rounded.Devices
}
