package com.hill.stride.tracking

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.hill.stride.MainActivity
import com.hill.stride.R
import com.hill.stride.data.RunMath
import com.hill.stride.data.RunRepository
import com.hill.stride.data.TrackPoint
import com.hill.stride.ui.formatDistanceKm
import com.hill.stride.ui.formatDuration
import com.hill.stride.ui.formatPace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that owns GPS tracking for a run. Running as a foreground
 * service with a location type keeps updates flowing while the screen is off.
 */
class TrackingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var tickerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var updatesActive = false

    // Timing: accumulated moving time plus the current running stretch.
    private var accumulatedMs = 0L
    private var resumedAtElapsed = 0L
    private var segment = 0
    private var lastPoint: TrackPoint? = null
    private var lastFixElapsed = 0L

    // Recent (activeMs, cumulative distance) samples for the rolling pace.
    private val recent = ArrayDeque<Pair<Long, Double>>()

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach { onLocation(it) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start()
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
            ACTION_STOP -> stop()
            else -> {
                // Restarted by the system with no intent: nothing to resume safely.
                if (Tracker.state.value.status == RunStatus.IDLE) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun start() {
        if (Tracker.state.value.status != RunStatus.IDLE) return
        createChannel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type)

        accumulatedMs = 0L
        resumedAtElapsed = SystemClock.elapsedRealtime()
        segment = 0
        lastPoint = null
        recent.clear()
        Tracker.mutableState.value = TrackingState(
            status = RunStatus.RUNNING,
            startedAt = System.currentTimeMillis(),
        )
        acquireWakeLock()
        requestUpdates()
        startTicker()
    }

    private fun pause() {
        val s = Tracker.state.value
        if (s.status != RunStatus.RUNNING) return
        accumulatedMs += SystemClock.elapsedRealtime() - resumedAtElapsed
        Tracker.mutableState.value = s.copy(
            status = RunStatus.PAUSED,
            elapsedMs = accumulatedMs,
            currentPaceSecPerKm = null,
        )
        updateNotification()
    }

    private fun resume() {
        val s = Tracker.state.value
        if (s.status != RunStatus.PAUSED) return
        resumedAtElapsed = SystemClock.elapsedRealtime()
        segment++
        lastPoint = null
        recent.clear()
        Tracker.mutableState.value = s.copy(status = RunStatus.RUNNING)
        updateNotification()
    }

    private fun stop() {
        val s = Tracker.state.value
        if (s.status == RunStatus.IDLE) {
            shutdown()
            return
        }
        val total = if (s.status == RunStatus.RUNNING) {
            accumulatedMs + (SystemClock.elapsedRealtime() - resumedAtElapsed)
        } else accumulatedMs
        removeUpdates()
        tickerJob?.cancel()
        Tracker.mutableState.value = TrackingState()
        val appContext = applicationContext
        scope.launch {
            // Ignore accidental starts with no movement.
            if (s.distanceM >= 10 || total >= 60_000) {
                val id = RunRepository.save(appContext, s.startedAt, total, s.distanceM, s.points)
                Tracker.mutableSavedRun.value = id
            }
            shutdown()
        }
    }

    private fun shutdown() {
        removeUpdates()
        tickerJob?.cancel()
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun currentActiveMs(): Long {
        val s = Tracker.state.value
        return if (s.status == RunStatus.RUNNING) {
            accumulatedMs + (SystemClock.elapsedRealtime() - resumedAtElapsed)
        } else accumulatedMs
    }

    private fun onLocation(loc: android.location.Location) {
        val s = Tracker.state.value
        if (s.status == RunStatus.IDLE) return
        lastFixElapsed = SystemClock.elapsedRealtime()
        val accuracy = if (loc.hasAccuracy()) loc.accuracy else 999f
        var next = s.copy(gpsAccuracyM = accuracy, hasFix = accuracy <= MAX_ACCURACY_M)
        if (s.status == RunStatus.RUNNING && accuracy <= MAX_ACCURACY_M) {
            val active = currentActiveMs()
            val point = TrackPoint(loc.latitude, loc.longitude, active, segment)
            val prev = lastPoint
            if (prev == null) {
                lastPoint = point
                next = next.copy(points = s.points + point)
            } else {
                val d = RunMath.distanceM(prev.lat, prev.lon, point.lat, point.lon)
                val dtSec = (active - prev.activeMs) / 1000.0
                val speed = if (dtSec > 0) d / dtSec else Double.MAX_VALUE
                // Skip jitter while standing still and implausible jumps (> ~43 km/h).
                if (d >= MIN_STEP_M && speed <= MAX_SPEED_MPS) {
                    lastPoint = point
                    val dist = s.distanceM + d
                    recent.addLast(active to dist)
                    while (recent.size > 2 && active - recent.first().first > PACE_WINDOW_MS) {
                        recent.removeFirst()
                    }
                    next = next.copy(
                        points = s.points + point,
                        distanceM = dist,
                        currentPaceSecPerKm = rollingPace(),
                    )
                }
            }
        }
        Tracker.mutableState.value = next
    }

    private fun rollingPace(): Double? {
        if (recent.size < 2) return null
        val (t0, d0) = recent.first()
        val (t1, d1) = recent.last()
        val dd = d1 - d0
        val dt = (t1 - t0) / 1000.0
        if (dd < 15 || dt <= 0) return null
        return dt / (dd / 1000.0)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var n = 0
            while (isActive) {
                val s = Tracker.state.value
                if (s.status == RunStatus.IDLE) break
                var next = s.copy(elapsedMs = currentActiveMs())
                // If no movement was recorded for a while, pace is no longer current.
                if (s.status == RunStatus.RUNNING && recent.isNotEmpty() &&
                    next.elapsedMs - recent.last().first > STALE_PACE_MS
                ) {
                    next = next.copy(currentPaceSecPerKm = null)
                }
                if (SystemClock.elapsedRealtime() - lastFixElapsed > 15_000) {
                    next = next.copy(hasFix = false)
                }
                Tracker.mutableState.value = next
                if (n++ % 5 == 0) updateNotification()
                delay(1000)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestUpdates() {
        if (updatesActive) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(1000L)
            .setWaitForAccurateLocation(false)
            .build()
        fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        updatesActive = true
    }

    private fun removeUpdates() {
        if (!updatesActive) return
        fused.removeLocationUpdates(callback)
        updatesActive = false
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Stride:tracking").apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Run tracking", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shows your run while it is being recorded"
                    setShowBadge(false)
                }
            )
        }
    }

    private fun serviceIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this, requestCode,
            Intent(this, TrackingService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun buildNotification(): Notification {
        val s = Tracker.state.value
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (s.status == RunStatus.PAUSED) "Run paused" else "Running"
        val text = "${formatDistanceKm(s.distanceM)} km · ${formatDuration(s.elapsedMs)} · ${formatPace(s.avgPaceSecPerKm)} /km avg"
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
        if (s.status == RunStatus.PAUSED) {
            builder.addAction(0, "Resume", serviceIntent(ACTION_RESUME, 2))
        } else {
            builder.addAction(0, "Pause", serviceIntent(ACTION_PAUSE, 1))
        }
        builder.addAction(0, "Finish", serviceIntent(ACTION_STOP, 3))
        return builder.build()
    }

    private fun updateNotification() {
        if (Tracker.state.value.status == RunStatus.IDLE) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        removeUpdates()
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.hill.stride.START"
        const val ACTION_PAUSE = "com.hill.stride.PAUSE"
        const val ACTION_RESUME = "com.hill.stride.RESUME"
        const val ACTION_STOP = "com.hill.stride.STOP"

        private const val CHANNEL_ID = "tracking"
        private const val NOTIFICATION_ID = 42
        private const val MAX_ACCURACY_M = 30f
        private const val MIN_STEP_M = 3.0
        private const val MAX_SPEED_MPS = 12.0
        private const val PACE_WINDOW_MS = 30_000L
        private const val STALE_PACE_MS = 10_000L

        fun send(context: Context, action: String) {
            val intent = Intent(context, TrackingService::class.java).setAction(action)
            if (action == ACTION_START) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
