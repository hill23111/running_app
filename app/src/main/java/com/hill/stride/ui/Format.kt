package com.hill.stride.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

fun formatDistanceKm(meters: Double): String = String.format(Locale.US, "%.2f", meters / 1000.0)

fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

/** Pace as m:ss per km, or "--:--" when unknown or unrealistically slow. */
fun formatPace(secPerKm: Double?): String {
    if (secPerKm == null || secPerKm.isNaN() || secPerKm <= 0 || secPerKm > 59 * 60) return "--:--"
    val total = secPerKm.roundToLong()
    return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
}

fun formatDate(epochMs: Long): String =
    SimpleDateFormat("EEE d MMM yyyy · HH:mm", Locale.getDefault()).format(Date(epochMs))

fun formatShortDate(epochMs: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(epochMs))
