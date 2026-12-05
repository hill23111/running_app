package com.hill.stride.tracking

import com.hill.stride.data.TrackPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class RunStatus { IDLE, RUNNING, PAUSED }

data class TrackingState(
    val status: RunStatus = RunStatus.IDLE,
    val startedAt: Long = 0L,
    val elapsedMs: Long = 0L,
    val distanceM: Double = 0.0,
    val points: List<TrackPoint> = emptyList(),
    /** Rolling pace over the last ~30 s, seconds per km. */
    val currentPaceSecPerKm: Double? = null,
    val gpsAccuracyM: Float? = null,
    val hasFix: Boolean = false,
) {
    val avgPaceSecPerKm: Double?
        get() = if (distanceM >= 50) (elapsedMs / 1000.0) / (distanceM / 1000.0) else null
}

/** Shared state between the tracking service and the UI. */
object Tracker {
    internal val mutableState = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = mutableState

    /** Id of the run that was just saved, for the UI to open once. */
    internal val mutableSavedRun = MutableStateFlow<Long?>(null)
    val savedRun: StateFlow<Long?> = mutableSavedRun

    fun consumeSavedRun() {
        mutableSavedRun.value = null
    }
}
