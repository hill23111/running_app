package com.hill.stride.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** Keeps an in-memory list of saved runs that the UI observes. */
object RunRepository {
    private val _runs = MutableStateFlow<List<RunSummary>>(emptyList())
    val runs: StateFlow<List<RunSummary>> = _runs

    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        _runs.value = RunDatabase.get(context).summaries()
    }

    suspend fun save(
        context: Context,
        startTime: Long,
        durationMs: Long,
        distanceM: Double,
        points: List<TrackPoint>,
    ): Long = withContext(Dispatchers.IO) {
        val id = RunDatabase.get(context).insert(startTime, durationMs, distanceM, points)
        _runs.value = RunDatabase.get(context).summaries()
        id
    }

    suspend fun detail(context: Context, id: Long): RunDetail? = withContext(Dispatchers.IO) {
        RunDatabase.get(context).detail(id)
    }

    suspend fun delete(context: Context, id: Long) = withContext(Dispatchers.IO) {
        RunDatabase.get(context).delete(id)
        _runs.value = RunDatabase.get(context).summaries()
    }
}
