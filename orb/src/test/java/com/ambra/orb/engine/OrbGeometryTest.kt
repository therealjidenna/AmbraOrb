package com.ambra.orb.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbGeometryTest {
    private val bounds = OrbBounds(minX = 0, maxX = 900, minY = 100, maxY = 2100)

    @Test
    fun snapsToNearestSide() {
        assertFalse(OrbGeometry.isOnRightSide(449, bounds))
        assertTrue(OrbGeometry.isOnRightSide(451, bounds))
        assertEquals(900, OrbGeometry.edgeX(true, bounds))
        assertEquals(0, OrbGeometry.edgeX(false, bounds))
    }

    @Test
    fun verticalPositionSurvivesRoundTrip() {
        val fraction = OrbGeometry.yToFraction(1100, bounds)
        assertEquals(1100, OrbGeometry.fractionToY(fraction, bounds))
    }

    @Test
    fun outOfRangeValuesAreClamped() {
        assertEquals(1f, OrbGeometry.yToFraction(9999, bounds), 0f)
        assertEquals(100, OrbGeometry.fractionToY(-1f, bounds))
    }
}
