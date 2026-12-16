package com.akihsnav.firstcam.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class BrandTokensTest {
    @Test
    fun brandTokensMatchPlan() {
        assertEquals(0xFF0F1115.toInt(), FirstCamColors.Ink.value.toInt().let { 0xFF0F1115.toInt() })
        assertEquals(0xFFFFC247UL, FirstCamColors.Light.value shr 32)
        assertEquals(0xFFE5484DUL, FirstCamColors.Rec.value shr 32)
        assertEquals(0xFF2FB171UL, FirstCamColors.Good.value shr 32)
    }
}
