package com.hill.stride.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.location.LocationServices
import com.hill.stride.tracking.RunStatus
import com.hill.stride.tracking.Tracker
import com.hill.stride.tracking.TrackingService
import org.osmdroid.util.GeoPoint
import kotlin.coroutines.resume
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
fun RunScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by Tracker.state.collectAsStateWithLifecycle()
    var confirmFinish by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var lastKnown by remember { mutableStateOf<GeoPoint?>(null) }
    var batteryUnrestricted by remember { mutableStateOf(true) }

    LifecycleResumeEffect(Unit) {
        batteryUnrestricted = isIgnoringBatteryOptimizations(context)
        onPauseOrDispose { }
    }

    val permissions = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            permissionDenied = false
            TrackingService.send(context, TrackingService.ACTION_START)
        } else {
            permissionDenied = true
        }
    }

    LaunchedEffect(Unit) {
        if (hasFineLocation(context)) lastKnown = fetchLastKnown(context)
    }

    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            RouteMap(
                points = state.points,
                follow = true,
                fallbackCenter = lastKnown,
                modifier = Modifier.fillMaxSize(),
            )
            if (state.status != RunStatus.IDLE) {
                GpsBadge(
                    hasFix = state.hasFix,
                    accuracy = state.gpsAccuracyM,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )
            }
            if (state.status == RunStatus.PAUSED) {
                Surface(
                    color = Color(0xCC000000),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                ) {
                    Text("PAUSED", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                formatDistanceKm(state.distanceM),
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
            )
            Text("kilometres", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Metric("Time", formatDuration(state.elapsedMs))
                Metric("Pace /km", formatPace(state.currentPaceSecPerKm))
                Metric("Avg /km", formatPace(state.avgPaceSecPerKm))
            }
            Spacer(Modifier.height(20.dp))

            when (state.status) {
                RunStatus.IDLE -> {
                    BigButton("Start", Icons.Filled.PlayArrow, MaterialTheme.colorScheme.primary) {
                        if (hasFineLocation(context)) {
                            TrackingService.send(context, TrackingService.ACTION_START)
                        } else {
                            launcher.launch(permissions)
                        }
                    }
                    if (permissionDenied) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Location permission is needed to track runs. Allow \"Precise\" location in app settings.",
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = { openAppSettings(context) }) { Text("Open app settings") }
                    }
                    if (!batteryUnrestricted) {
                        TextButton(onClick = { requestBatteryExemption(context) }) {
                            Text("Keep tracking reliable with screen off: allow unrestricted battery")
                        }
                    }
                }
                RunStatus.RUNNING -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BigButton("Pause", Icons.Filled.Pause, Color(0xFF455A64)) {
                        TrackingService.send(context, TrackingService.ACTION_PAUSE)
                    }
                    BigButton("Finish", Icons.Filled.Flag, MaterialTheme.colorScheme.primary) { confirmFinish = true }
                }
                RunStatus.PAUSED -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BigButton("Resume", Icons.Filled.PlayArrow, Color(0xFF2E7D32)) {
                        TrackingService.send(context, TrackingService.ACTION_RESUME)
                    }
                    BigButton("Finish", Icons.Filled.Flag, MaterialTheme.colorScheme.primary) { confirmFinish = true }
                }
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Finish run?") },
            text = { Text("Your run will be saved to history.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    TrackingService.send(context, TrackingService.ACTION_STOP)
                }) { Text("Finish") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Keep going") } },
        )
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}

@Composable
private fun BigButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        modifier = Modifier.height(64.dp).width(150.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GpsBadge(hasFix: Boolean, accuracy: Float?, modifier: Modifier = Modifier) {
    val (text, color) = when {
        !hasFix -> "Waiting for GPS…" to Color(0xFFFFA000)
        accuracy != null && accuracy <= 10f -> "GPS good" to Color(0xFF43A047)
        else -> "GPS ok" to Color(0xFF7CB342)
    }
    Surface(color = Color(0xCC000000), shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).padding(0.dp)) {
                Surface(color = color, shape = CircleShape, modifier = Modifier.fillMaxSize()) {}
            }
            Spacer(Modifier.width(6.dp))
            Text(text, fontSize = 13.sp)
        }
    }
}

private fun hasFineLocation(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private suspend fun fetchLastKnown(context: Context): GeoPoint? =
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        LocationServices.getFusedLocationProviderClient(context).lastLocation
            .addOnSuccessListener { loc -> cont.resume(loc?.let { GeoPoint(it.latitude, it.longitude) }) }
            .addOnFailureListener { cont.resume(null) }
    }

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

@SuppressLint("BatteryLife")
private fun requestBatteryExemption(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData(Uri.parse("package:${context.packageName}"))
    runCatching { context.startActivity(intent) }
        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
}

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    )
}
