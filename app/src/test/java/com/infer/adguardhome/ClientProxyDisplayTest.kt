package com.infer.adguardhome

import com.infer.adguardhome.data.api.ClientDto
import com.infer.adguardhome.data.api.ClientSniProxyDto
import com.infer.adguardhome.data.api.ClientSniProxyRequestDto
import com.infer.adguardhome.data.api.DnsPolicy
import com.infer.adguardhome.data.api.PolicyRewrite
import com.infer.adguardhome.data.api.PolicyUsage
import com.infer.adguardhome.ui.clients.withConfirmedProxy
import org.junit.Assert.*
import org.junit.Test

class ClientProxyDisplayTest {
    @Test fun acknowledgedTogglePreservesConfigAndCounters() {
        val original = ClientDto(name = "test", ids = listOf("test-id"),
            upstreams = listOf("1.1.1.1"), usage = PolicyUsage(today = 35),
            policy = DnsPolicy(rate = 8, daily = 99, rewrites = listOf(PolicyRewrite("example.org", "A", "192.0.2.1")),
                sniProxy = ClientSniProxyDto(false, "192.0.2.10", "2001:db8::10")))
        val other = ClientDto(name = "other", ids = listOf("other-id"))
        val request = ClientSniProxyRequestDto("test", true)
        val changed = original.withConfirmedProxy(request)
        assertTrue(changed.policy!!.sniProxy!!.enabled)
        assertEquals(original, changed.withConfirmedProxy(ClientSniProxyRequestDto("test", false)))
        assertSame(other, other.withConfirmedProxy(request))
    }

    @Test fun firstSetupAndAddressEditsPreserveUntouchedFamily() {
        val original = ClientDto(name = "test", ids = listOf("test-id"))
        val first = original.withConfirmedProxy(ClientSniProxyRequestDto("test", true, "192.0.2.10", "2001:db8::10"))
        val edited = first.withConfirmedProxy(ClientSniProxyRequestDto("test", false, ipv4 = "192.0.2.20"))
        assertEquals(ClientSniProxyDto(false, "192.0.2.20", "2001:db8::10"), edited.policy!!.sniProxy)
        val cleared = edited.withConfirmedProxy(ClientSniProxyRequestDto("test", false, ipv6 = ""))
        assertEquals("", cleared.policy!!.sniProxy!!.ipv6)
        assertEquals("192.0.2.20", cleared.policy!!.sniProxy!!.ipv4)
    }
}
