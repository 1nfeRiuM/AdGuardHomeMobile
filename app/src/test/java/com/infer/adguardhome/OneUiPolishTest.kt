package com.infer.adguardhome

import com.infer.adguardhome.ui.clients.quotaFraction
import com.infer.adguardhome.ui.navigation.QuickDestination
import org.junit.Assert.*
import org.junit.Test

class OneUiPolishTest {
    @Test
    fun `command search accepts Russian and English keywords`() {
        assertTrue(QuickDestination.CLIENTS.matches("лимиты"))
        assertTrue(QuickDestination.CLIENTS.matches("rate limit"))
        assertTrue(QuickDestination.DNS.matches("  NXDOMAIN   bootstrap "))
        assertTrue(QuickDestination.TLS.matches("сертификат"))
        assertFalse(QuickDestination.FILTERS.matches("NXDOMAIN bootstrap"))
        assertTrue(QuickDestination.entries.all { it.matches("") })
    }

    @Test
    fun `quota progress distinguishes unlimited and clamps exceeded usage`() {
        assertNull(quotaFraction(50, 0))
        assertEquals(0f, quotaFraction(-1, 100)!!, 0.001f)
        assertEquals(0.75f, quotaFraction(75, 100)!!, 0.001f)
        assertEquals(1f, quotaFraction(250, 100)!!, 0.001f)
        assertEquals(1f, quotaFraction(Long.MAX_VALUE, Long.MAX_VALUE)!!, 0.001f)
    }
}
