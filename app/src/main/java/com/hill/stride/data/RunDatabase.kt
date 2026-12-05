package com.hill.stride.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class RunDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "runs.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE runs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                start_time INTEGER NOT NULL,
                duration_ms INTEGER NOT NULL,
                distance_m REAL NOT NULL,
                best_1k_ms INTEGER,
                best_5k_ms INTEGER,
                best_10k_ms INTEGER,
                route TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun insert(startTime: Long, durationMs: Long, distanceM: Double, points: List<TrackPoint>): Long {
        val values = ContentValues().apply {
            put("start_time", startTime)
            put("duration_ms", durationMs)
            put("distance_m", distanceM)
            putNullable("best_1k_ms", RunMath.fastestSegmentMs(points, 1000.0))
            putNullable("best_5k_ms", RunMath.fastestSegmentMs(points, 5000.0))
            putNullable("best_10k_ms", RunMath.fastestSegmentMs(points, 10000.0))
            put("route", RouteCodec.encode(points))
        }
        return writableDatabase.insert("runs", null, values)
    }

    fun summaries(): List<RunSummary> {
        val out = mutableListOf<RunSummary>()
        readableDatabase.rawQuery(
            "SELECT id, start_time, duration_ms, distance_m, best_1k_ms, best_5k_ms, best_10k_ms FROM runs ORDER BY start_time DESC",
            null
        ).use { c -> while (c.moveToNext()) out += c.toSummary() }
        return out
    }

    fun detail(id: Long): RunDetail? {
        readableDatabase.rawQuery(
            "SELECT id, start_time, duration_ms, distance_m, best_1k_ms, best_5k_ms, best_10k_ms, route FROM runs WHERE id = ?",
            arrayOf(id.toString())
        ).use { c ->
            if (!c.moveToFirst()) return null
            return RunDetail(c.toSummary(), RouteCodec.decode(c.getString(7)))
        }
    }

    fun delete(id: Long) {
        writableDatabase.delete("runs", "id = ?", arrayOf(id.toString()))
    }

    private fun Cursor.toSummary() = RunSummary(
        id = getLong(0),
        startTime = getLong(1),
        durationMs = getLong(2),
        distanceM = getDouble(3),
        best1kMs = if (isNull(4)) null else getLong(4),
        best5kMs = if (isNull(5)) null else getLong(5),
        best10kMs = if (isNull(6)) null else getLong(6),
    )

    private fun ContentValues.putNullable(key: String, v: Long?) {
        if (v == null) putNull(key) else put(key, v)
    }

    companion object {
        @Volatile private var instance: RunDatabase? = null
        fun get(context: Context): RunDatabase =
            instance ?: synchronized(this) { instance ?: RunDatabase(context).also { instance = it } }
    }
}
