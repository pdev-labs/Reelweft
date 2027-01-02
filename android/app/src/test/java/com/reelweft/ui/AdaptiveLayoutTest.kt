package com.reelweft.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveLayoutTest {
    @Test
    fun widthClassesMatchCompactMediumExpandedBreakpoints() {
        assertEquals(WidthSize.Compact, widthSizeFor(320))
        assertEquals(WidthSize.Compact, widthSizeFor(599))
        assertEquals(WidthSize.Medium, widthSizeFor(600))
        assertEquals(WidthSize.Medium, widthSizeFor(839))
        assertEquals(WidthSize.Expanded, widthSizeFor(840))
        assertEquals(WidthSize.Expanded, widthSizeFor(1280))
    }

    @Test
    fun heightClassesKeepShortLandscapeWindowsCompact() {
        assertEquals(HeightSize.Compact, heightSizeFor(360))
        assertEquals(HeightSize.Compact, heightSizeFor(479))
        assertEquals(HeightSize.Medium, heightSizeFor(480))
        assertEquals(HeightSize.Medium, heightSizeFor(899))
        assertEquals(HeightSize.Expanded, heightSizeFor(900))
        assertEquals(HeightSize.Expanded, heightSizeFor(1440))
    }

    @Test
    fun columnCountNeverCollapsesPosterGridOnNarrowPhones() {
        // 320dp phone with 16dp gutters leaves 288dp; two 120dp posters fit.
        assertEquals(2, adaptiveColumnCount(288, 120, 14, 7))
        // 360dp phone leaves 328dp and still fits two comfortable posters.
        assertEquals(2, adaptiveColumnCount(328, 120, 14, 7))
        // Large phone / small foldable grows to three.
        assertEquals(3, adaptiveColumnCount(480, 120, 14, 7))
    }

    @Test
    fun columnCountGrowsWithTabletsAndCapsAtMax() {
        assertEquals(3, adaptiveColumnCount(464, 126, 14, 7))
        assertEquals(4, adaptiveColumnCount(648, 138, 14, 7))
        assertEquals(7, adaptiveColumnCount(1072, 138, 14, 7))
        assertEquals(7, adaptiveColumnCount(2400, 138, 14, 7))
    }

    @Test
    fun columnCountFallsBackSafelyForTinyOrInvalidWidths() {
        assertEquals(1, adaptiveColumnCount(0, 300, 16, 3))
        assertEquals(1, adaptiveColumnCount(280, 300, 16, 3))
        assertEquals(1, adaptiveColumnCount(-10, 112, 14, 7))
        assertEquals(1, adaptiveColumnCount(500, 0, 14, 7))
        assertEquals(1, adaptiveColumnCount(500, 112, 14, 0))
    }

    @Test
    fun posterMinimumsGetDenserOnCompactAndWiderOnExpanded() {
        assertEquals(120, posterMinWidthDp(WidthSize.Compact))
        assertEquals(126, posterMinWidthDp(WidthSize.Medium))
        assertEquals(138, posterMinWidthDp(WidthSize.Expanded))
    }
}
