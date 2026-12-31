package com.infer.adguardhome.ui.clients

import com.infer.adguardhome.data.api.AutoClientDto
import com.infer.adguardhome.data.api.ClientDto
import com.infer.adguardhome.data.api.ClientSniProxyDto
import com.infer.adguardhome.data.api.ClientSniProxyRequestDto
import com.infer.adguardhome.data.api.DnsPolicy
import com.infer.adguardhome.data.api.SafeSearchConfigDto
import java.time.OffsetDateTime
import java.util.Locale

internal enum class ClientListScope(val label: String) { ALL("Все"), PERSISTENT("Постоянные"), DISCOVERED("Обнаружены") }
internal enum class ClientSort(val label: String) { NAME("По имени"), POLICY("По состоянию"), SERVER("Порядок сервера") }
internal enum class ClientEditorSection(val label: String) { GENERAL("Основное"), PROTECTION("Защита"), DNS("DNS"), POLICY("Политика") }

internal enum class ClientPolicyState { DISABLED, EXPIRED, QUOTA_REACHED, CONFIGURED, NONE }

internal fun ClientDto.policyState(now: OffsetDateTime): ClientPolicyState {
    val p = policy ?: return ClientPolicyState.NONE
    if (p.disabled) return ClientPolicyState.DISABLED
    if (p.expires.isNotBlank() && runCatching { !OffsetDateTime.parse(p.expires).isAfter(now) }.getOrDefault(false)) {
        return ClientPolicyState.EXPIRED
    }
    if (usage?.let { (p.daily > 0 && it.today >= p.daily) || (p.monthly > 0 && it.month >= p.monthly) } == true) {
        return ClientPolicyState.QUOTA_REACHED
    }
    return if (p.copy(sniProxy = null) == DnsPolicy()) ClientPolicyState.NONE else ClientPolicyState.CONFIGURED
}

private fun queryMatches(query: String, fields: List<String>): Boolean = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
    .all { term -> fields.any { field -> field.contains(term, ignoreCase = true) } }

internal fun ClientDto.matchesQuery(query: String, dotServer: String): Boolean =
    queryMatches(query, listOf(name) + ids + tags + dotHosts(ids, dotServer))

internal fun AutoClientDto.matchesQuery(query: String): Boolean = queryMatches(query, listOf(name, ip, source))

internal fun dotHosts(ids: List<String>, dotServer: String): List<String> {
    val root = dotServer.trim().trimEnd('.')
    if (root.isBlank()) return emptyList()
    return ids.map(String::trim).filter(clientLabel::matches).distinct().map { "$it.$root" }
}

internal fun List<ClientDto>.sortedClients(sort: ClientSort, now: OffsetDateTime): List<ClientDto> = when (sort) {
    ClientSort.SERVER -> this
    ClientSort.NAME -> sortedBy { it.name.lowercase(Locale.ROOT) }
    ClientSort.POLICY -> sortedWith(compareBy<ClientDto> { it.policyState(now).ordinal }.thenBy { it.name.lowercase(Locale.ROOT) })
}

internal fun List<AutoClientDto>.sortedAutoClients(sort: ClientSort): List<AutoClientDto> = when (sort) {
    ClientSort.SERVER -> this
    else -> sortedBy { it.name.ifBlank { it.ip }.lowercase(Locale.ROOT) }
}

internal fun splitClientLines(value: String): List<String> = value.lines().map(String::trim).filter(String::isNotEmpty)

/** All forms preserve the complete server DTO, including fields that aren't editable here. */
internal data class ClientEditDraft(
    val name: String,
    val idsText: String,
    val tags: Set<String>,
    val useGlobalSettings: Boolean,
    val filtering: Boolean,
    val safeBrowsing: Boolean,
    val parental: Boolean,
    val safeSearch: Boolean,
    val useGlobalServices: Boolean,
    val blockedServices: Set<String>,
    val upstreamsText: String,
    val upstreamsCache: Boolean,
    val ignoreQueryLog: Boolean,
    val ignoreStats: Boolean,
    val form: PolicyForm,
) {
    constructor(initial: ClientDto) : this(
        initial.name, initial.ids.joinToString("\n"), initial.tags.toSet(), initial.useGlobalSettings,
        initial.filteringEnabled, initial.safeBrowsingEnabled, initial.parentalEnabled,
        initial.safeSearch?.enabled ?: initial.safeSearchEnabled, initial.useGlobalBlockedServices,
        initial.blockedServices.toSet(), initial.upstreams.joinToString("\n"), initial.upstreamsCacheEnabled,
        initial.ignoreQueryLog, initial.ignoreStatistics, PolicyForm(initial.policy ?: DnsPolicy()),
    )

    fun policyResult(initial: ClientDto, supported: Boolean): Result<DnsPolicy?> = runCatching {
        // If not edited, keep the exact policy supplied by the server even if a future
        // server supports a format this client doesn't yet know how to parse.
        if (!supported || form == PolicyForm(initial.policy ?: DnsPolicy())) initial.policy
        else form.parse().copy(sniProxy = initial.policy?.sniProxy).takeIf { initial.policy != null || it != DnsPolicy() }
    }

    fun toClient(initial: ClientDto, supported: Boolean, parsedPolicy: DnsPolicy?): ClientDto {
        val old = ClientEditDraft(initial)
        val safeSearchChanged = safeSearch != old.safeSearch
        return initial.copy(
            name = if (name == old.name) initial.name else name.trim(),
            ids = if (idsText == old.idsText) initial.ids else splitClientLines(idsText),
            tags = if (tags == old.tags) initial.tags else tags.toList(),
            useGlobalSettings = useGlobalSettings,
            filteringEnabled = filtering,
            safeBrowsingEnabled = safeBrowsing,
            parentalEnabled = parental,
            safeSearchEnabled = if (safeSearchChanged) safeSearch else initial.safeSearchEnabled,
            safeSearch = if (safeSearchChanged) (initial.safeSearch ?: SafeSearchConfigDto()).copy(enabled = safeSearch) else initial.safeSearch,
            useGlobalBlockedServices = useGlobalServices,
            blockedServices = if (blockedServices == old.blockedServices) initial.blockedServices else blockedServices.toList(),
            upstreams = if (upstreamsText == old.upstreamsText) initial.upstreams else splitClientLines(upstreamsText),
            upstreamsCacheEnabled = upstreamsCache,
            ignoreQueryLog = ignoreQueryLog,
            ignoreStatistics = ignoreStats,
            policy = if (supported) parsedPolicy else initial.policy,
        )
    }
}

/** Reflect a successful partial server response without touching other policy data. */
internal fun ClientDto.withConfirmedProxy(request: ClientSniProxyRequestDto): ClientDto {
    if (name != request.name) return this
    val existingPolicy = policy ?: DnsPolicy()
    val config = existingPolicy.sniProxy ?: ClientSniProxyDto()
    return copy(policy = existingPolicy.copy(sniProxy = config.copy(
        enabled = request.enabled,
        ipv4 = request.ipv4 ?: config.ipv4,
        ipv6 = request.ipv6 ?: config.ipv6,
    )))
}
