package com.hill.stride.data

/** One GPS fix in a run. [activeMs] is moving time since start (pauses excluded). */
data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val activeMs: Long,
    val segment: Int,
)

/** Lightweight run info for lists and stats (no route). */
data class RunSummary(
    val id: Long,
    val startTime: Long,
    val durationMs: Long,
    val distanceM: Double,
    val best1kMs: Long?,
    val best5kMs: Long?,
    val best10kMs: Long?,
) {
    /** Average pace in seconds per km, or null if too short to be meaningful. */
    val avgPaceSecPerKm: Double?
        get() = if (distanceM >= 50) (durationMs / 1000.0) / (distanceM / 1000.0) else null
}

data class RunDetail(
    val summary: RunSummary,
    val points: List<TrackPoint>,
)

object RouteCodec {
    fun encode(points: List<TrackPoint>): String = buildString {
        points.forEachIndexed { i, p ->
            if (i > 0) append(';')
            append(p.segment).append(',')
            append("%.6f".format(java.util.Locale.US, p.lat)).append(',')
            append("%.6f".format(java.util.Locale.US, p.lon)).append(',')
            append(p.activeMs)
        }
    }

    fun decode(s: String?): List<TrackPoint> {
        if (s.isNullOrBlank()) return emptyList()
        return s.split(';').mapNotNull { part ->
            val f = part.split(',')
            if (f.size != 4) return@mapNotNull null
            TrackPoint(
                segment = f[0].toIntOrNull() ?: return@mapNotNull null,
                lat = f[1].toDoubleOrNull() ?: return@mapNotNull null,
                lon = f[2].toDoubleOrNull() ?: return@mapNotNull null,
                activeMs = f[3].toLongOrNull() ?: return@mapNotNull null,
            )
        }
    }
}
