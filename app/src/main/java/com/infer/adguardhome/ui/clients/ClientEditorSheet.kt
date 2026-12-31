package com.infer.adguardhome.ui.clients

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.infer.adguardhome.data.api.BlockedServiceDto
import com.infer.adguardhome.data.api.ClientDto
import com.infer.adguardhome.data.api.DnsPolicy
import com.infer.adguardhome.data.api.PolicyUsage
import com.infer.adguardhome.ui.oneui.*
import java.time.OffsetDateTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClientEditorSheet(
    initial: ClientDto,
    state: ClientsUiState,
    isNew: Boolean,
    startSection: ClientEditorSection,
    onDismiss: () -> Unit,
    onSave: (ClientDto) -> Unit,
) {
    val colors = OneUiTheme.colors
    val window = LocalOneUiWindow.current
    val horizontalHeader = window.inlineClientEditor
    val focus = LocalFocusManager.current
    val supported = state.supportsPolicy || initial.policy != null
    val sections = ClientEditorSection.entries.filter { it != ClientEditorSection.POLICY || supported }
    val initialDraft = remember(initial) { ClientEditDraft(initial) }
    var draft by remember(initial) { mutableStateOf(initialDraft) }
    var chosen by remember(initial, startSection) { mutableStateOf(startSection) }
    val selectedSection = chosen.takeIf(sections::contains) ?: ClientEditorSection.GENERAL
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val stateHolder = rememberSaveableStateHolder()
    val parsedPolicy = remember(draft.form, initial, supported) { draft.policyResult(initial, supported) }
    val candidate = remember(draft, parsedPolicy, initial, supported) {
        if (parsedPolicy.isSuccess) draft.toClient(initial, supported, parsedPolicy.getOrNull()) else null
    }
    val identityValid = draft.name.isNotBlank() && splitClientLines(draft.idsText).isNotEmpty()
    val dirty = draft != initialDraft
    val saveEnabled = !state.saving && state.error == null && identityValid && candidate != null && (isNew || candidate != initial)
    val requestDismiss = {
        if (!state.saving) {
            focus.clearFocus()
            if (dirty) confirmDiscard = true else onDismiss()
        }
    }

    // A drag/back gesture must not hide the sheet before the discard confirmation.
    // Keep the draft and the sheet visible when the user chooses to continue editing.
    val latestDirty by rememberUpdatedState(dirty)
    val latestSaving by rememberUpdatedState(state.saving)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { next ->
        when {
            next != SheetValue.Hidden -> true
            latestSaving -> false
            latestDirty -> { confirmDiscard = true; false }
            else -> true
        }
    })
    val editorContent: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().fillMaxHeight(if (window.compactHeader) 1f else 0.94f).imePadding()
            .padding(horizontal = 16.dp, vertical = if (window.compactHeader) 4.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (isNew) "Новый клиент" else initial.name, style = if (window.compactHeader) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!window.compactHeader) Text(if (isNew) "Добавление клиента" else "Настройки клиента", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                if (horizontalHeader) {
                    OneUiSegmentedControl(options = sections.map { it.label }, selectedIndex = sections.indexOf(selectedSection),
                        modifier = Modifier.weight(2f),
                        onSelect = { index -> if (!state.saving) { focus.clearFocus(); chosen = sections[index] } })
                }
                IconButton(onClick = requestDismiss, enabled = !state.saving) {
                    Icon(Icons.Rounded.Close, "Закрыть настройки клиента", tint = colors.textSecondary)
                }
            }
            if (!horizontalHeader) OneUiSegmentedControl(options = sections.map { it.label }, selectedIndex = sections.indexOf(selectedSection),
                onSelect = { index -> if (!state.saving) { focus.clearFocus(); chosen = sections[index] } })
            AnimatedContent(targetState = selectedSection, modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                transitionSpec = {
                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    if (window.compactHeader) fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                    else (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { (it * .22f * dir).toInt() } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { (-it * .16f * dir).toInt() } + fadeOut(tween(150)))
                }, label = "clientEditorSection") { section ->
                stateHolder.SaveableStateProvider(section.name) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (section) {
                            ClientEditorSection.GENERAL -> GeneralSection(draft, { draft = it }, state.supportedTags, state.dotServer, supported)
                            ClientEditorSection.PROTECTION -> ProtectionSection(draft, { draft = it }, state.allServices)
                            ClientEditorSection.DNS -> DnsSection(draft) { draft = it }
                            ClientEditorSection.POLICY -> PolicySection(draft.form, { draft = draft.copy(form = it) }, initial,
                                parsedPolicy.exceptionOrNull()?.message, onReset = { confirmReset = true })
                        }
                    }
                }
            }
            OneUiDivider(startIndent = 0.dp, endIndent = 0.dp)
            if (!identityValid) {
                TextButton(onClick = { focus.clearFocus(); chosen = ClientEditorSection.GENERAL }, modifier = Modifier.fillMaxWidth()) {
                    Text("Укажите имя и хотя бы один идентификатор", color = colors.warning, style = MaterialTheme.typography.labelMedium)
                }
            } else if (parsedPolicy.isFailure) {
                TextButton(onClick = { focus.clearFocus(); chosen = ClientEditorSection.POLICY }, modifier = Modifier.fillMaxWidth()) {
                    Text("Проверьте параметры политики DNS", color = colors.danger, style = MaterialTheme.typography.labelMedium)
                }
            } else if (state.error != null) {
                Text("Нет связи с сервером. Сохранение отключено.", color = colors.danger, style = MaterialTheme.typography.bodySmall)
            }
            state.saveError?.let { Text(it, color = colors.danger, style = MaterialTheme.typography.bodySmall) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OneUiSecondaryButton(text = "Отмена", onClick = requestDismiss, modifier = Modifier.weight(0.8f), enabled = !state.saving)
                OneUiPrimaryButton(text = if (isNew) "Добавить" else "Сохранить", onClick = {
                    focus.clearFocus(); candidate?.let(onSave)
                }, modifier = Modifier.weight(1.2f), enabled = saveEnabled, loading = state.saving)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
    // A tall modal bottom sheet can draw its header under the status bar on a
    // short edge-to-edge window. Use a proper inset-aware dialog there instead.
    // The draft and selected section stay above both hosts, including on rotation.
    if (window.compactHeader) {
        Dialog(onDismissRequest = requestDismiss, properties = DialogProperties(
            usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        )) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center) {
                Surface(Modifier.widthIn(max = 900.dp).fillMaxWidth().fillMaxHeight(),
                    color = colors.card, shape = RoundedCornerShape(22.dp)) {
                    editorContent()
                }
            }
        }
    } else {
        ModalBottomSheet(onDismissRequest = requestDismiss,
            sheetState = sheetState,
            sheetMaxWidth = BottomSheetDefaults.SheetMaxWidth,
            containerColor = colors.card, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            editorContent()
        }
    }
    if (confirmDiscard) {
        OneUiBottomDialog(onDismiss = { confirmDiscard = false }, title = "Закрыть без сохранения?", subtitle = "Внесённые изменения будут потеряны. Сервер не изменится.",
            confirmText = "Закрыть", dismissText = "Продолжить", isDestructive = true, onConfirm = { confirmDiscard = false; onDismiss() })
    }
    if (confirmReset) {
        OneUiBottomDialog(onDismiss = { confirmReset = false }, title = "Сбросить правила и лимиты?",
            subtitle = "Изменится только черновик. Для применения нажмите «Сохранить».", confirmText = "Сбросить", isDestructive = true,
            onConfirm = { draft = draft.copy(form = PolicyForm(DnsPolicy())); confirmReset = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneralSection(draft: ClientEditDraft, onChange: (ClientEditDraft) -> Unit, supportedTags: List<String>, dotServer: String, supported: Boolean) {
    val colors = OneUiTheme.colors
    val clipboard = LocalClipboardManager.current
    var copiedHost by remember { mutableStateOf<String?>(null) }
    OneUiSectionHeader("Идентификация")
    val nameField: @Composable (Modifier) -> Unit = { modifier ->
        OneUiTextField(draft.name, { onChange(draft.copy(name = it)) }, "Имя клиента", modifier = modifier, placeholder = "Galaxy S25 Ultra")
    }
    val idsField: @Composable (Modifier) -> Unit = { modifier ->
        OneUiTextField(draft.idsText, { onChange(draft.copy(idsText = it)) }, "Идентификаторы", modifier = modifier,
            placeholder = "192.168.1.14\nAA:BB:CC:11:22:33", singleLine = false, minLines = 2,
            supportingText = "IP, CIDR, MAC или ClientID. По одному в строке.")
    }
    if (LocalOneUiWindow.current.inlineClientEditor) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            nameField(Modifier.weight(1f))
            idsField(Modifier.weight(1.3f))
        }
    } else {
        nameField(Modifier)
        idsField(Modifier)
    }
    if (supported) {
        OneUiGroupCard(containerColor = colors.cardElevated, contentPadding = PaddingValues(12.dp)) {
            Text("Зашифрованный DNS", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text("ClientID для DoT, DoH и DoQ", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            OneUiSecondaryButton("Сгенерировать ClientID", onClick = {
                onChange(draft.copy(idsText = listOf(draft.idsText.trim(), randomId()).filter(String::isNotBlank).joinToString("\n")))
            }, modifier = Modifier.fillMaxWidth())
            val hosts = dotHosts(splitClientLines(draft.idsText), dotServer)
            hosts.forEachIndexed { index, host ->
                OneUiDivider(startIndent = 0.dp, endIndent = 0.dp)
                OneUiListRow(title = if (copiedHost == host) "DoT скопирован" else "Адрес DoT ${if (hosts.size > 1) index + 1 else ""}".trim(),
                    subtitle = host, icon = Icons.Rounded.Dns, trailing = {
                        IconButton(onClick = { clipboard.setText(AnnotatedString(host)); copiedHost = host }) {
                            Icon(Icons.Rounded.ContentCopy, "Скопировать адрес DoT", tint = colors.accent)
                        }
                    })
            }
            if (hosts.isEmpty() && dotServer.isBlank()) Text("Сервер не сообщил имя DoT или DoT выключен.", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (supportedTags.isNotEmpty() || draft.tags.isNotEmpty()) {
        OneUiSectionHeader("Теги устройства")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (supportedTags + draft.tags).distinct().forEach { tag ->
                OneUiFilterChip(tag, tag in draft.tags, { onChange(draft.copy(tags = if (tag in draft.tags) draft.tags - tag else draft.tags + tag)) }, horizontalPadding = 9.dp)
            }
        }
    }
    OneUiSectionHeader("Журнал и статистика")
    OneUiGroupCard(containerColor = colors.cardElevated) {
        OneUiSwitchRow("Игнорировать в журнале запросов", checked = draft.ignoreQueryLog, onCheckedChange = { onChange(draft.copy(ignoreQueryLog = it)) })
        OneUiDivider()
        OneUiSwitchRow("Игнорировать в статистике", checked = draft.ignoreStats, onCheckedChange = { onChange(draft.copy(ignoreStats = it)) })
    }
}

@Composable
private fun ProtectionSection(draft: ClientEditDraft, onChange: (ClientEditDraft) -> Unit, allServices: List<BlockedServiceDto>) {
    val colors = OneUiTheme.colors
    OneUiSectionHeader("Фильтрация")
    OneUiGroupCard(containerColor = colors.cardElevated) {
        OneUiSwitchRow("Глобальные настройки", subtitle = "Наследовать параметры фильтрации с сервера", checked = draft.useGlobalSettings,
            onCheckedChange = { onChange(draft.copy(useGlobalSettings = it)) })
        if (!draft.useGlobalSettings) {
            OneUiDivider(); OneUiSwitchRow("Фильтрация и списки", checked = draft.filtering, onCheckedChange = { onChange(draft.copy(filtering = it)) })
            OneUiDivider(); OneUiSwitchRow("Безопасный просмотр", checked = draft.safeBrowsing, onCheckedChange = { onChange(draft.copy(safeBrowsing = it)) })
            OneUiDivider(); OneUiSwitchRow("Родительский контроль", checked = draft.parental, onCheckedChange = { onChange(draft.copy(parental = it)) })
            OneUiDivider(); OneUiSwitchRow("Безопасный поиск", checked = draft.safeSearch, onCheckedChange = { onChange(draft.copy(safeSearch = it)) })
        }
    }
    OneUiSectionHeader("Блокировка сервисов")
    OneUiGroupCard(containerColor = colors.cardElevated) {
        OneUiSwitchRow("Глобальные блокировки", subtitle = "Использовать список сервера", checked = draft.useGlobalServices,
            onCheckedChange = { onChange(draft.copy(useGlobalServices = it)) })
        if (!draft.useGlobalServices) {
            OneUiDivider()
            ServiceSelector(allServices, draft.blockedServices, { onChange(draft.copy(blockedServices = it)) })
        }
    }
}

@Composable
private fun ServiceSelector(allServices: List<BlockedServiceDto>, blocked: Set<String>, onChange: (Set<String>) -> Unit) {
    val colors = OneUiTheme.colors
    var search by remember { mutableStateOf("") }
    var selectedOnly by remember { mutableStateOf(false) }
    var limit by remember(search, selectedOnly) { mutableIntStateOf(12) }
    // Include unknown IDs already configured on the server, so they are not silently dropped.
    val options = remember(allServices, blocked) { (allServices + (blocked - allServices.map { it.id }.toSet()).map { BlockedServiceDto(id = it, name = it) })
        .distinctBy { it.id }.sortedBy { it.name.lowercase() } }
    val visible = options.filter { (!selectedOnly || it.id in blocked) && (search.isBlank() || it.id.contains(search.trim(), true) || it.name.contains(search.trim(), true)) }
    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Заблокировано: ${blocked.size}", color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
        OneUiSearchBar(search, { search = it }, "Найти сервис…")
        OneUiFilterChip("Только выбранные", selectedOnly, { selectedOnly = !selectedOnly }, horizontalPadding = 9.dp)
        if (visible.isEmpty()) Text(if (options.isEmpty()) "Сервер не сообщил список сервисов" else "Ничего не найдено", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        visible.take(limit).forEachIndexed { index, svc ->
            if (index > 0) OneUiDivider(startIndent = 4.dp, endIndent = 4.dp)
            OneUiSwitchRow(svc.name.ifBlank { svc.id }, subtitle = svc.id.takeIf { it != svc.name }, checked = svc.id in blocked,
                activeColor = colors.danger, onCheckedChange = { enabled -> onChange(if (enabled) blocked + svc.id else blocked - svc.id) })
        }
        if (visible.size > limit) TextButton(onClick = { limit += 12 }, modifier = Modifier.fillMaxWidth()) {
            Text("Показать ещё (${visible.size - limit})", color = colors.accent)
        }
    }
}

@Composable
private fun DnsSection(draft: ClientEditDraft, onChange: (ClientEditDraft) -> Unit) {
    val colors = OneUiTheme.colors
    OneUiSectionHeader("DNS-апстримы")
    Text("Пустой список использует DNS-апстримы сервера. Один адрес в строке.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    OneUiTextField(draft.upstreamsText, { onChange(draft.copy(upstreamsText = it)) }, "Индивидуальные upstream DNS",
        placeholder = "https://cloudflare-dns.com/dns-query", singleLine = false, minLines = 3)
    OneUiGroupCard(containerColor = colors.cardElevated) {
        OneUiSwitchRow("Отдельный кэш апстримов", subtitle = "Использовать кэш только для этого клиента", checked = draft.upstreamsCache,
            onCheckedChange = { onChange(draft.copy(upstreamsCache = it)) })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PolicySection(form: PolicyForm, onChange: (PolicyForm) -> Unit, initial: ClientDto, error: String?, onReset: () -> Unit) {
    val colors = OneUiTheme.colors
    val number = KeyboardOptions(keyboardType = KeyboardType.Number)
    Text("Настройки применяются к ClientID в DoT, DoH и DoQ. IP и MAC не участвуют.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    initial.usage?.let { usage ->
        OneUiGroupCard(containerColor = colors.cardElevated, contentPadding = PaddingValues(14.dp)) { ClientQuotaSummary(initial.policy ?: DnsPolicy(), usage) }
    }
    OneUiSectionHeader("Доступ и срок действия")
    OneUiGroupCard(containerColor = colors.cardElevated) {
        OneUiSwitchRow("Отключить DNS клиента", subtitle = "Изменение применяется после сохранения", checked = form.disabled, activeColor = colors.danger,
            onCheckedChange = { onChange(form.copy(disabled = it)) })
    }
    OneUiTextField(form.expires, { onChange(form.copy(expires = it)) }, "Действует до (RFC3339)", placeholder = "2027-01-01T00:00:00Z")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1L, 7L, 30L).forEach { days ->
            OneUiFilterChip("$days дн.", false, { onChange(form.copy(expires = OffsetDateTime.now(ZoneOffset.UTC).plusDays(days).withNano(0).toInstant().toString())) }, horizontalPadding = 8.dp)
        }
        OneUiFilterChip("Без срока", form.expires.isBlank(), { onChange(form.copy(expires = "")) }, horizontalPadding = 8.dp)
    }
    OneUiSectionHeader("Скорость и квоты")
    Text("0 означает без лимита. При burst = 0 используется скорость.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OneUiTextField(form.rate, { onChange(form.copy(rate = it)) }, "Запросов/сек", modifier = Modifier.weight(1f), keyboardOptions = number)
        OneUiTextField(form.burst, { onChange(form.copy(burst = it)) }, "Burst", modifier = Modifier.weight(1f), keyboardOptions = number)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OneUiTextField(form.daily, { onChange(form.copy(daily = it)) }, "Квота/сутки", modifier = Modifier.weight(1f), keyboardOptions = number)
        OneUiTextField(form.monthly, { onChange(form.copy(monthly = it)) }, "Квота/месяц", modifier = Modifier.weight(1f), keyboardOptions = number)
    }
    OneUiSectionHeader("Домены и перезаписи")
    OneUiTextField(form.allowed, { onChange(form.copy(allowed = it)) }, "Разрешённые домены", singleLine = false, minLines = 2, placeholder = "*.example.org")
    OneUiTextField(form.blocked, { onChange(form.copy(blocked = it)) }, "Заблокированные домены", singleLine = false, minLines = 2, placeholder = "example.org")
    OneUiTextField(form.records, { onChange(form.copy(records = it)) }, "Перезаписи DNS", singleLine = false, minLines = 4,
        placeholder = "*.lan.test A 192.0.2.1\nhost.test AAAA ::1\nalias.test CNAME host.test\nno.test NXDOMAIN", supportingText = "Одна запись в строке. Типы A, AAAA, CNAME, NXDOMAIN.")
    error?.let { Text(it, color = colors.danger, style = MaterialTheme.typography.bodySmall) }
    OneUiSecondaryButton("Сбросить правила и лимиты", onClick = onReset, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ClientQuotaSummary(policy: DnsPolicy, usage: PolicyUsage) {
    val colors = OneUiTheme.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Использование (UTC)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text("Принято: ${formatCompactCount(usage.accepted)} · отклонено: ${formatCompactCount(usage.rejected)}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        Text("Действующие лимиты на сервере", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        QuotaProgress("Сегодня", usage.today, policy.daily)
        QuotaProgress("За месяц", usage.month, policy.monthly)
    }
}

@Composable
private fun QuotaProgress(label: String, used: Long, limit: Long) {
    val colors = OneUiTheme.colors
    val ratio = quotaFraction(used, limit)
    val color = when {
        ratio == null -> colors.textPrimary
        ratio >= 1f -> colors.danger
        ratio >= 0.8f -> colors.warning
        else -> colors.adGuardGreen
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(if (ratio == null) "$label: $used (без лимита)" else "$label: $used / $limit", style = MaterialTheme.typography.bodyMedium, color = color)
        if (ratio != null) {
            val progress by animateFloatAsState(ratio, label = "quota")
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = color, trackColor = colors.divider)
        }
    }
}
