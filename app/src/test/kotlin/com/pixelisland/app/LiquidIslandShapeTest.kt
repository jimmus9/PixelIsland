package com.pixelisland.app

import com.pixelisland.app.ui.island.computeLiquidIslandMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidIslandShapeTest {

    @Test
    fun `collapsed progress degenerates cleanly to pure pill`() {
        val m = computeLiquidIslandMetrics(
            widthPx = 300f,
            heightPx = 100f,
            expandProgress = 0f,
            targetNeckWidthPx = 120f,
            targetNeckHeightPx = 96f,
            targetFilletPx = 48f,
            bodyCornerPx = 60f
        )
        assertTrue(m.isPillOnly)
        assertEquals(0f, m.neckHeightPx, 0.001f)
        assertEquals(50f, m.bodyCornerPx, 0.001f)
    }

    @Test
    fun `mid and full expand progress interpolate smoothly without invalid geometry`() {
        val mid = computeLiquidIslandMetrics(
            widthPx = 700f,
            heightPx = 340f,
            expandProgress = 0.5f,
            targetNeckWidthPx = 132f,
            targetNeckHeightPx = 112f,
            targetFilletPx = 56f,
            bodyCornerPx = 88f
        )
        val full = computeLiquidIslandMetrics(
            widthPx = 980f,
            heightPx = 540f,
            expandProgress = 1f,
            targetNeckWidthPx = 132f,
            targetNeckHeightPx = 112f,
            targetFilletPx = 56f,
            bodyCornerPx = 88f
        )

        assertFalse(mid.isPillOnly)
        assertFalse(full.isPillOnly)
        assertTrue(full.neckHeightPx > mid.neckHeightPx)
        assertTrue(full.halfNeckPx < mid.halfNeckPx)
        assertTrue(full.domeRadiusPx in 1f..full.halfNeckPx)
        assertTrue(full.filletXPx > 0f)
        assertTrue(full.halfNeckPx + full.filletXPx + full.bodyCornerPx <= 980f / 2f + 0.01f)
        assertFalse(mid.neckHeightPx.isNaN())
        assertFalse(full.domeRadiusPx.isNaN())
    }
}
