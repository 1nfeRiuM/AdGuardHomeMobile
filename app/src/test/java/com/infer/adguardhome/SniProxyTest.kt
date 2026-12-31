package com.infer.adguardhome

import com.infer.adguardhome.data.api.*
import com.infer.adguardhome.data.demo.DemoAdGuardRepository
import com.infer.adguardhome.ui.clients.ClientEditDraft
import com.infer.adguardhome.ui.clients.validProxyAddresses
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class SniProxyTest {
    @Test fun addresses() {
        assertTrue(validProxyAddresses("192.0.2.10", ""))
        assertTrue(validProxyAddresses("", "2001:db8::10"))
        assertFalse(validProxyAddresses("", ""))
        assertFalse(validProxyAddresses("localhost", ""))
        assertFalse(validProxyAddresses("127.0.0.1", ""))
        assertFalse(validProxyAddresses("999.0.0.1", ""))
        assertFalse(validProxyAddresses("", "::ffff:192.0.2.10"))
        assertFalse(validProxyAddresses("", "fe80::1"))
    }

    @Test fun apiCapabilityAndPatchAreBackwardCompatible() {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        assertFalse(json.decodeFromString<ClientsResponseDto>("{}").sniProxySupported)
        assertTrue(json.decodeFromString<ClientsResponseDto>("""{"sni_proxy_supported":true}""").sniProxySupported)
        val p = json.encodeToString(ClientSniProxyRequestDto("test",false))
        assertEquals("""{"name":"test","enabled":false}""",p)
    }

    @Test fun togglePreservesFullClient() = runBlocking {
        val repo = DemoAdGuardRepository()
        val policy = DnsPolicy(rate = 8, daily = 99, rewrites = listOf(PolicyRewrite("example.org","A","192.0.2.1")))
        val original = ClientDto(name = "test", ids = listOf("test-id"), upstreams = listOf("1.1.1.1"), policy = policy)
        repo.addClient(original).getOrThrow()
        repo.setClientSniProxy(ClientSniProxyRequestDto("test",true,"192.0.2.10")).getOrThrow()
        val after = repo.getClients().getOrThrow().clients.single { it.name == "test" }
        assertEquals(original, after.copy(policy = after.policy!!.copy(sniProxy = null)))
        assertTrue(after.policy!!.sniProxy!!.enabled)
        val editor = ClientEditDraft(after)
        val edited = editor.copy(form = editor.form.copy(rate = "9"))
        assertEquals(after.policy!!.sniProxy, edited.policyResult(after,true).getOrThrow()!!.sniProxy)
        repo.setClientSniProxy(ClientSniProxyRequestDto("test",false)).getOrThrow()
        val off = repo.getClients().getOrThrow().clients.single { it.name == "test" }
        assertFalse(off.policy!!.sniProxy!!.enabled)
        assertEquals("192.0.2.10",off.policy!!.sniProxy!!.ipv4)
        assertEquals(original,off.copy(policy=off.policy!!.copy(sniProxy=null)))
        repo.setClientSniProxy(ClientSniProxyRequestDto("test",true)).getOrThrow()
        assertTrue(repo.getClients().getOrThrow().clients.single { it.name == "test" }.policy!!.sniProxy!!.enabled)
    }
}
