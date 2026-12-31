package com.infer.adguardhome

import com.infer.adguardhome.data.api.*
import com.infer.adguardhome.ui.clients.*
import java.time.OffsetDateTime
import org.junit.Assert.*
import org.junit.Test

class ClientMenuTest {
    private val now = OffsetDateTime.parse("2027-01-01T12:00:00Z")

    @Test
    fun searchMatchesNameTagsClientIdAndDotHostname() {
        val client = ClientDto(name = "Galaxy", ids = listOf("sample-id", "192.0.2.3", "AA:BB:CC:DD:EE:FF"), tags = listOf("device_phone"))
        assertTrue(client.matchesQuery("GALAXY phone sample-id", "dns.example.test"))
        assertTrue(client.matchesQuery("sample-id.dns.example.test", "dns.example.test"))
        assertTrue(client.matchesQuery("  AA:BB  ", "dns.example.test"))
        assertFalse(client.matchesQuery("unknown phone", "dns.example.test"))
        assertEquals(listOf("sample-id.dns.example.test"), dotHosts(client.ids, "dns.example.test."))
        assertTrue(dotHosts(client.ids, "").isEmpty())
        assertTrue(AutoClientDto(ip = "192.0.2.3", source = "arp").matchesQuery("192.0 arp"))
    }

    @Test
    fun statusUsesPolicyAndUsageNotNetworkPresence() {
        val expired = ClientDto(name = "old", policy = DnsPolicy(expires = "2027-01-01T00:00:00Z"))
        val disabled = ClientDto(name = "stopped", policy = DnsPolicy(disabled = true, expires = "2026-01-01T00:00:00Z"))
        val capped = ClientDto(name = "capped", policy = DnsPolicy(daily = 5), usage = PolicyUsage(today = 5))
        val configured = ClientDto(name = "active", policy = DnsPolicy(rate = 3))
        val normal = ClientDto(name = "normal")
        assertEquals(ClientPolicyState.DISABLED, disabled.policyState(now))
        assertEquals(ClientPolicyState.EXPIRED, expired.policyState(now))
        assertEquals(ClientPolicyState.QUOTA_REACHED, capped.policyState(now))
        assertEquals(ClientPolicyState.CONFIGURED, configured.policyState(now))
        assertEquals(ClientPolicyState.NONE, normal.policyState(now))
        assertEquals(listOf(disabled, expired, capped, configured, normal), listOf(normal, configured, capped, expired, disabled).sortedClients(ClientSort.POLICY, now))
    }

    @Test
    fun noOpPreservesExistingSettingsAndFieldsThatAreNotEditable() {
        val original = ClientDto(name = "test", ids = listOf("some-id"), tags = listOf("tag_b", "tag_a"),
            policy = DnsPolicy(rate = 7, daily = 33, allowed = listOf("*.example.org")), usage = PolicyUsage(today = 3),
            safeSearchEnabled = false, safeSearch = SafeSearchConfigDto(enabled = true, google = false),
            blockedServices = listOf("x", "y"), blockedServicesSchedule = BlockedServicesScheduleDto(timeZone = "UTC", mon = DayRangeDto(1, 5)),
            upstreamsCacheSize = 4096L)
        val draft = ClientEditDraft(original)
        assertEquals(original, draft.toClient(original, true, draft.policyResult(original, true).getOrThrow()))
        val change = draft.copy(name = " renamed ", safeSearch = false)
        val changed = change.toClient(original, true, change.policyResult(original, true).getOrThrow())
        assertEquals(original.copy(name = "renamed", safeSearchEnabled = false, safeSearch = original.safeSearch!!.copy(enabled = false)), changed)
        val unrelated = draft.copy(ignoreStats = true)
        assertEquals(original.copy(ignoreStatistics = true), unrelated.toClient(original, false, unrelated.policyResult(original, false).getOrThrow()))
    }

    @Test
    fun unsupportedAndUnknownServerPoliciesArePreservedWithoutInventingFields() {
        val stock = ClientDto(name = "stock", ids = listOf("192.0.2.1"))
        val known = ClientEditDraft(stock)
        assertNull(known.policyResult(stock, false).getOrThrow())
        assertNull(known.policyResult(stock, true).getOrThrow())
        assertNull(known.toClient(stock, false, null).safeSearch)
        val future = stock.copy(policy = DnsPolicy(rewrites = listOf(PolicyRewrite("test.example", "TXT", "opaque"))))
        val untouched = ClientEditDraft(future)
        assertEquals(future.policy, untouched.policyResult(future, true).getOrThrow())
        assertTrue(untouched.copy(form = untouched.form.copy(rate = "-1")).policyResult(future, true).isFailure)
    }
}
