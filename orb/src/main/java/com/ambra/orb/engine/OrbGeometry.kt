package com.ambra.orb.engine

/** Area the orb window's top-left corner may occupy, in screen pixels. */
data class OrbBounds(val minX: Int, val maxX: Int, val minY: Int, val maxY: Int)

/** Pure positioning maths, kept free of Android classes so it can be unit tested. */
object OrbGeometry {
    fun isOnRightSide(x: Int, bounds: OrbBounds): Boolean = x > (bounds.minX + bounds.maxX) / 2

    fun edgeX(onRight: Boolean, bounds: OrbBounds): Int = if (onRight) bounds.maxX else bounds.minX

    fun yToFraction(y: Int, bounds: OrbBounds): Float {
        val range = bounds.maxY - bounds.minY
        if (range <= 0) return 0f
        return ((y - bounds.minY).toFloat() / range).coerceIn(0f, 1f)
    }

    fun fractionToY(fraction: Float, bounds: OrbBounds): Int {
        val range = (bounds.maxY - bounds.minY).coerceAtLeast(0)
        return bounds.minY + (fraction.coerceIn(0f, 1f) * range).toInt()
    }
}
