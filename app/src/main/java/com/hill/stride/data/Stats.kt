package com.hill.stride.data

import java.util.Calendar
import java.util.Locale

data class PeriodTotal(val label: String, val distanceM: Double, val runs: Int)

data class PersonalBest(val label: String, val valueMs: Long?, val distanceM: Double?, val runId: Long, val date: Long)

object Stats {
    /** Totals for the last [count] weeks (Monday start), oldest first. */
    fun weekly(runs: List<RunSummary>, count: Int = 8, now: Long = System.currentTimeMillis()): List<PeriodTotal> {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            if (timeInMillis > now) add(Calendar.WEEK_OF_YEAR, -1)
        }
        val out = ArrayList<PeriodTotal>()
        for (i in 0 until count) {
            val start = cal.timeInMillis
            val endCal = (cal.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, 1) }
            val end = endCal.timeInMillis
            val inWeek = runs.filter { it.startTime in start until end }
            val label = String.format(Locale.US, "%d/%d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1)
            out += PeriodTotal(label, inWeek.sumOf { it.distanceM }, inWeek.size)
            cal.add(Calendar.WEEK_OF_YEAR, -1)
        }
        return out.reversed()
    }

    /** Totals for the last [count] calendar months, oldest first. */
    fun monthly(runs: List<RunSummary>, count: Int = 6, now: Long = System.currentTimeMillis()): List<PeriodTotal> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val out = ArrayList<PeriodTotal>()
        for (i in 0 until count) {
            val start = cal.timeInMillis
            val end = (cal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }.timeInMillis
            val inMonth = runs.filter { it.startTime in start until end }
            val label = cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.getDefault()) ?: ""
            out += PeriodTotal(label, inMonth.sumOf { it.distanceM }, inMonth.size)
            cal.add(Calendar.MONTH, -1)
        }
        return out.reversed()
    }

    fun personalBests(runs: List<RunSummary>): List<PersonalBest> {
        val out = mutableListOf<PersonalBest>()
        fun fastest(label: String, pick: (RunSummary) -> Long?) {
            runs.filter { pick(it) != null }.minByOrNull { pick(it)!! }?.let {
                out += PersonalBest(label, pick(it), null, it.id, it.startTime)
            }
        }
        fastest("Fastest 1K") { it.best1kMs }
        fastest("Fastest 5K") { it.best5kMs }
        fastest("Fastest 10K") { it.best10kMs }
        runs.maxByOrNull { it.distanceM }?.let {
            out += PersonalBest("Longest run", null, it.distanceM, it.id, it.startTime)
        }
        runs.maxByOrNull { it.durationMs }?.let {
            out += PersonalBest("Longest time", it.durationMs, null, it.id, it.startTime)
        }
        return out
    }
}
