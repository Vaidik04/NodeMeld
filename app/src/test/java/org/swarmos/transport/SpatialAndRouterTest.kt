package org.swarmos.transport

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

class SpatialAndRouterTest {

    @Test
    fun testPolarToCartesianSpatialOffset() {
        // 0 deg (North / straight ahead) at 2.0m -> x=0, y=-2.0
        val north = PeerSpatialPosition("p1", distanceMeters = 2.0f, azimuthDegrees = 0f)
        val (nx, ny) = north.toCartesianOffset()
        assertTrueClose(0f, nx)
        assertTrueClose(-2.0f, ny)

        // 90 deg (East / right) at 3.0m -> x=3.0, y=0
        val east = PeerSpatialPosition("p2", distanceMeters = 3.0f, azimuthDegrees = 90f)
        val (ex, ey) = east.toCartesianOffset()
        assertTrueClose(3.0f, ex)
        assertTrueClose(0f, ey)
    }

    private fun assertTrueClose(expected: Float, actual: Float) {
        assertEquals(expected, actual, 0.001f)
    }
}
