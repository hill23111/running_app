package com.hill.stride.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunMathTest {
    // Points heading north, ~10 m apart (0.0000899 deg latitude), one every 2 s (5 m/s).
    private fun straightRun(n: Int, msPerPoint: Long = 2000, startSegment: Int = 0): List<TrackPoint> =
        (0 until n).map { i -> TrackPoint(51.0 + i * 0.00008993, 0.0, i * msPerPoint, startSegment) }

    @Test
    fun distanceIsAboutTenMetresPerStep() {
        val pts = straightRun(101)
        val cum = RunMath.cumulativeDistances(pts)
        assertEquals(1000.0, cum.last(), 5.0)
    }

    @Test
    fun fastestKmAtConstantPace() {
        val pts = straightRun(301) // ~3 km at 5 m/s -> 200 s per km
        val best = RunMath.fastestSegmentMs(pts, 1000.0)!!
        assertEquals(200_000.0, best.toDouble(), 2_000.0)
    }

    @Test
    fun fastestKmFindsTheFastSection() {
        // 1 km slow (4 s per 10 m) then 1 km fast (2 s per 10 m).
        val slow = straightRun(101, 4000)
        val fastStartMs = slow.last().activeMs
        val fast = (1..100).map { i ->
            TrackPoint(slow.last().lat + i * 0.00008993, 0.0, fastStartMs + i * 2000L, 0)
        }
        val best = RunMath.fastestSegmentMs(slow + fast, 1000.0)!!
        assertEquals(200_000.0, best.toDouble(), 3_000.0)
    }

    @Test
    fun tooShortRunHasNoBest() {
        assertNull(RunMath.fastestSegmentMs(straightRun(50), 1000.0))
    }

    @Test
    fun pauseGapAddsNoDistance() {
        val a = straightRun(11)
        // After the pause the runner is 1 km away; that jump must not count.
        val b = a.last().let { last ->
            (0 until 11).map { i -> TrackPoint(last.lat + 0.009 + i * 0.00008993, 0.0, last.activeMs + i * 2000L, 1) }
        }
        val cum = RunMath.cumulativeDistances(a + b)
        assertEquals(200.0, cum.last(), 3.0)
    }

    @Test
    fun splitsPerKm() {
        val pts = straightRun(251) // ~2.5 km
        val splits = RunMath.splits(pts)
        assertEquals(3, splits.size)
        assertEquals(200_000.0, splits[0].second.toDouble(), 2_000.0)
        assertEquals(500.0, splits[2].first, 10.0)
    }

    @Test
    fun routeCodecRoundTrip() {
        val pts = straightRun(5)
        val back = RouteCodec.decode(RouteCodec.encode(pts))
        assertEquals(pts.size, back.size)
        assertEquals(pts[3].lat, back[3].lat, 1e-6)
        assertEquals(pts[3].activeMs, back[3].activeMs)
    }
}
