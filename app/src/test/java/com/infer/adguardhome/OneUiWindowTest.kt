package com.infer.adguardhome

import com.infer.adguardhome.ui.oneui.OneUiWindow
import org.junit.Assert.*
import org.junit.Test

class OneUiWindowTest {
    @Test fun portraitKeepsOriginalDock() {
        val phone = OneUiWindow(412, 892)
        assertFalse(phone.sideNavigation)
        assertFalse(phone.compactHeader)
        assertFalse(phone.twoColumnDashboard)
        assertFalse(phone.inlineFilters)
        assertFalse(OneUiWindow(800, 1280).sideNavigation)
    }

    @Test fun landscapeUsesRailAndTightHeader() {
        val rotated = OneUiWindow(892, 412)
        assertTrue(rotated.sideNavigation)
        assertTrue(rotated.compactHeader)
        assertTrue(rotated.twoColumnDashboard)
        assertTrue(rotated.inlineFilters)
    }

    @Test fun constrainedLandscapeAvoidsTinyColumns() {
        val small = OneUiWindow(568, 320)
        assertTrue(small.sideNavigation)
        assertTrue(small.compactHeader)
        assertFalse(small.twoColumnDashboard)
        assertFalse(small.inlineFilters)
    }

    @Test fun wideLandscapeKeepsHorizontalGesturesLocalAndUsesInlineEditor() {
        val wide = OneUiWindow(892, 412)
        assertFalse(wide.allowPageSwipes)
        assertTrue(wide.inlineHeaderBadge)
        assertTrue(wide.inlineClientEditor)
        val narrow = OneUiWindow(580, 320)
        assertFalse(narrow.allowPageSwipes)
        assertFalse(narrow.inlineHeaderBadge)
        assertFalse(narrow.inlineClientEditor)
        assertTrue(OneUiWindow(412, 892).allowPageSwipes)
    }

    @Test fun smallMultiWindowKeepsCompactHeaderNotRail() {
        val small = OneUiWindow(360, 300)
        assertFalse(small.sideNavigation)
        assertTrue(small.compactHeader)
        assertFalse(small.twoColumnDashboard)
    }
}
