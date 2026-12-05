package com.hill.stride.data

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object RunMath {
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(a), sqrt(1 - a))
    }

    /** Cumulative distance at each point; no distance is added across a pause (segment change). */
    fun cumulativeDistances(points: List<TrackPoint>): DoubleArray {
        val cum = DoubleArray(points.size)
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val d = if (a.segment == b.segment) distanceM(a.lat, a.lon, b.lat, b.lon) else 0.0
            cum[i] = cum[i - 1] + d
        }
        return cum
    }

    /**
     * Fastest moving time to cover [targetM] anywhere within the run, or null if the run
     * is shorter than that. Uses linear interpolation at the window start.
     */
    fun fastestSegmentMs(points: List<TrackPoint>, targetM: Double): Long? {
        if (points.size < 2) return null
        val cum = cumulativeDistances(points)
        if (cum.last() < targetM) return null
        var best = Long.MAX_VALUE
        var i = 0
        for (j in 1 until points.size) {
            if (cum[j] < targetM) continue
            // Move i forward while the window starting at i+1 still covers the target.
            while (i + 1 < j && cum[j] - cum[i + 1] >= targetM) i++
            // Interpolate the exact start between i and i+1.
            val startDist = cum[j] - targetM
            val t0 = interpolateTime(points, cum, i, startDist)
            val dt = (points[j].activeMs - t0).toLong()
            if (dt in 1 until best) best = dt
        }
        return if (best == Long.MAX_VALUE) null else best
    }

    private fun interpolateTime(points: List<TrackPoint>, cum: DoubleArray, i: Int, dist: Double): Double {
        val next = (i + 1).coerceAtMost(points.size - 1)
        val span = cum[next] - cum[i]
        if (span <= 0.0) return points[i].activeMs.toDouble()
        val f = ((dist - cum[i]) / span).coerceIn(0.0, 1.0)
        return points[i].activeMs + f * (points[next].activeMs - points[i].activeMs)
    }

    /** Moving time for each full km, plus the final partial km (if any) as (distanceM, ms). */
    fun splits(points: List<TrackPoint>): List<Pair<Double, Long>> {
        if (points.size < 2) return emptyList()
        val cum = cumulativeDistances(points)
        val out = mutableListOf<Pair<Double, Long>>()
        var nextKm = 1000.0
        var lastTime = points.first().activeMs.toDouble()
        for (j in 1 until points.size) {
            while (cum[j] >= nextKm) {
                val t = interpolateTime(points, cum, j - 1, nextKm)
                out += 1000.0 to (t - lastTime).toLong()
                lastTime = t
                nextKm += 1000.0
            }
        }
        val rest = cum.last() - (nextKm - 1000.0)
        if (rest >= 50) out += rest to (points.last().activeMs - lastTime).toLong()
        return out
    }
}
