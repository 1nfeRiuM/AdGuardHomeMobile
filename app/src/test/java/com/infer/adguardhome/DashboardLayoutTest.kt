package com.infer.adguardhome

import com.infer.adguardhome.data.api.StatsDto
import com.infer.adguardhome.ui.dashboard.ActivityCategory
import com.infer.adguardhome.ui.dashboard.TOP_PREVIEW_SIZE
import com.infer.adguardhome.ui.dashboard.activityPreviewSlots
import com.infer.adguardhome.ui.dashboard.activityTabDirection
import com.infer.adguardhome.ui.dashboard.dnsPeriodLabel
import com.infer.adguardhome.ui.oneui.chartBucketLabel
import com.infer.adguardhome.ui.oneui.chartPointIndex
import org.junit.Assert.*
import org.junit.Test

class DashboardLayoutTest {
    @Test
    fun `overview remains four slots for every category without discarding detailed data`() {
        val stats = StatsDto(
            topQueriedDomains = (1..8).map { mapOf("example$it.test" to it.toLong()) },
            topClients = listOf(mapOf("client-a" to 5L), mapOf("client-b" to 20L)),
            topUpstreamsResponses = listOf(mapOf("resolver.test" to 4L)),
        )
        val counts = ActivityCategory.entries.map { category ->
            val rows = category.rows(stats)
            val slots = activityPreviewSlots(rows)
            assertEquals(TOP_PREVIEW_SIZE, slots.size)
            assertEquals(rows.take(TOP_PREVIEW_SIZE), slots.filterNotNull())
            rows.size
        }
        assertEquals(listOf(8, 0, 2, 1), counts)
        assertEquals("example8.test", ActivityCategory.REQUESTS.rows(stats).first().first)
        assertEquals("client-b", ActivityCategory.CLIENTS.rows(stats).first().first)
    }

    @Test
    fun `relative chart selection uses real bucket position with matching edge padding`() {
        assertEquals("Весь период", chartBucketLabel(-1, 168, "ч"))
        assertEquals("3 ч назад", chartBucketLabel(164, 168, "ч"))
        assertEquals("Последний час", chartBucketLabel(167, 168, "ч"))
        assertEquals("Последний день", chartBucketLabel(6, 7, "д"))
        assertEquals(0, chartPointIndex(0f, 100f, 6f, 5))
        assertEquals(0, chartPointIndex(6f, 100f, 6f, 5))
        assertEquals(2, chartPointIndex(50f, 100f, 6f, 5))
        assertEquals(4, chartPointIndex(94f, 100f, 6f, 5))
        assertEquals(4, chartPointIndex(100f, 100f, 6f, 5))
        assertEquals(-1, chartPointIndex(0f, 100f, 6f, 0))
    }

    @Test
    fun `summary derives period from available buckets`() {
        assertEquals("За 7 дн.", dnsPeriodLabel(168, "hours"))
        assertEquals("За 7 дн.", dnsPeriodLabel(7, "days"))
        assertEquals("За 18 ч", dnsPeriodLabel(18, "hours"))
        assertEquals("За выбранный период", dnsPeriodLabel(0, "hours"))
    }
    @Test
    fun `activity transition direction follows the selected pill including rapid nonadjacent switches`() {
        assertEquals(1, activityTabDirection(ActivityCategory.REQUESTS, ActivityCategory.UPSTREAMS))
        assertEquals(-1, activityTabDirection(ActivityCategory.UPSTREAMS, ActivityCategory.REQUESTS))
        assertEquals(1, activityTabDirection(ActivityCategory.BLOCKED, ActivityCategory.CLIENTS))
        assertEquals(-1, activityTabDirection(ActivityCategory.CLIENTS, ActivityCategory.BLOCKED))
    }

}
