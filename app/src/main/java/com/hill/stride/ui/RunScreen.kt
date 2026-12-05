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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.location.LocationServices
import com.hill.stride.tracking.RunStatus
import com.hill.stride.tracking.Tracker
import com.hill.stride.tracking.TrackingService
import org.osmdroid.util.GeoPoint
import kotlin.coroutines.resume

@Composable
fun RunScreen(bottomInset: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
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

    fun act(action: String) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        TrackingService.send(context, action)
    }

    Box(modifier.fillMaxSize()) {
        // Keep the runner's dot in the open map area above the glass panel.
        val density = LocalDensity.current
        val panelOffsetPx = with(density) { -((bottomInset + 352.dp) / 2).roundToPx() }
        RouteMap(
            points = state.points,
            follow = true,
            fallbackCenter = lastKnown,
            centerOffsetYPx = panelOffsetPx,
            modifier = Modifier.fillMaxSize(),
        )
        // Soft fades so the map melts into the glass UI at the edges.
        Box(
            Modifier.fillMaxWidth().height(140.dp)
                .background(Brush.verticalGradient(listOf(Ink.copy(alpha = 0.85f), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxWidth().height(260.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Ink.copy(alpha = 0.9f))))
        )

        // Top bar: title and GPS state.
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Stride", style = TextStyle(color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Black))
                AnimatedContent(
                    targetState = when (state.status) {
                        RunStatus.IDLE -> "Ready when you are"
                        RunStatus.RUNNING -> "Recording"
                        RunStatus.PAUSED -> "Paused"
                    },
                    transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) },
                    label = "status",
                ) { Text(it, style = TextStyle(color = TextSecondary, fontSize = 13.sp)) }
            }
            AnimatedVisibility(
                visible = state.status != RunStatus.IDLE,
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
            ) {
                val (label, color) = when {
                    !state.hasFix -> "Finding GPS" to Color(0xFFFFB13D)
                    (state.gpsAccuracyM ?: 99f) <= 10f -> "GPS strong" to Mint
                    else -> "GPS ok" to Color(0xFFB4FF3D)
                }
                Pill(label, dot = color)
            }
        }

        // Bottom glass panel with live numbers and controls.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 14.dp, end = 14.dp, bottom = bottomInset + 12.dp)
                .fillMaxWidth()
                .darkGlass(RoundedCornerShape(32.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                RollingText(
                    formatDistanceKm(state.distanceM),
                    style = TextStyle(color = TextPrimary, fontSize = 72.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp),
                )
                Text(
                    "km",
                    modifier = Modifier.padding(start = 6.dp, bottom = 14.dp),
                    style = TextStyle(color = TextSecondary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Time", formatDuration(state.elapsedMs), Modifier.weight(1f))
                MetricTile("Pace", formatPace(state.currentPaceSecPerKm), Modifier.weight(1f))
                MetricTile("Avg pace", formatPace(state.avgPaceSecPerKm), Modifier.weight(1f))
            }
            Spacer(Modifier.height(22.dp))

            AnimatedContent(
                targetState = state.status,
                transitionSpec = {
                    (fadeIn(tween(280)) + scaleIn(spring(Spring.DampingRatioMediumBouncy), initialScale = 0.85f))
                        .togetherWith(fadeOut(tween(160)) + scaleOut(targetScale = 0.9f))
                },
                contentAlignment = Alignment.Center,
                label = "controls",
            ) { status ->
                when (status) {
                    RunStatus.IDLE -> StartButton {
                        if (hasFineLocation(context)) act(TrackingService.ACTION_START)
                        else launcher.launch(permissions)
                    }
                    RunStatus.RUNNING -> Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundButton(Icons.Filled.Pause, "Pause", Brush.linearGradient(listOf(Color(0xFF3A4255), Color(0xFF262C3A)))) {
                            act(TrackingService.ACTION_PAUSE)
                        }
                        RoundButton(Icons.Filled.Stop, "Finish", BrandGradient) { confirmFinish = true }
                    }
                    RunStatus.PAUSED -> Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundButton(Icons.Filled.PlayArrow, "Resume", Brush.linearGradient(listOf(Color(0xFF1FD08A), Color(0xFF13A86E)))) {
                            act(TrackingService.ACTION_RESUME)
                        }
                        RoundButton(Icons.Filled.Stop, "Finish", BrandGradient) { confirmFinish = true }
                    }
                }
            }

            AnimatedVisibility(
                visible = state.status == RunStatus.IDLE && (permissionDenied || !batteryUnrestricted),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(Modifier.padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (permissionDenied) {
                        Text(
                            "Stride needs precise location to track runs.",
                            style = TextStyle(color = Color(0xFFFF8A8A), fontSize = 13.sp),
                        )
                        Text(
                            "Open app settings",
                            modifier = Modifier.padding(top = 6.dp).pressable({ openAppSettings(context) })
                                .glass(RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp),
                            style = TextStyle(color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        )
                    } else {
                        Row(
                            Modifier.pressable({ requestBatteryExemption(context) })
                                .glass(RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.BatteryChargingFull, null, tint = Mint, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Allow unrestricted battery for screen-off tracking",
                                style = TextStyle(color = TextPrimary, fontSize = 12.sp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            containerColor = Color(0xFF181D2A),
            shape = RoundedCornerShape(28.dp),
            title = { Text("Finish run?") },
            text = { Text("Your run will be saved to history.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    act(TrackingService.ACTION_STOP)
                }) { Text("Finish", color = Brand, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmFinish = false }) { Text("Keep going", color = TextPrimary) }
            },
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.glass(RoundedCornerShape(20.dp), fillAlpha = 0.06f).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RollingText(value, style = TextStyle(color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold))
        Text(label, style = TextStyle(color = TextSecondary, fontSize = 12.sp))
    }
}

@Composable
private fun StartButton(onClick: () -> Unit) {
    val t = rememberInfiniteTransition(label = "pulse")
    val pulse by t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "p",
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(130.dp)) {
        // Expanding glow ring.
        Box(
            Modifier.size(96.dp)
                .graphicsLayer {
                    val s = 1f + pulse * 0.35f
                    scaleX = s; scaleY = s; alpha = (1f - pulse) * 0.6f
                }
                .clip(CircleShape)
                .background(BrandGradient)
        )
        Box(
            Modifier.size(96.dp)
                .pressable(onClick)
                .clip(CircleShape)
                .background(BrandGradient)
                .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("START", style = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp))
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, brush: Brush, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(78.dp)
                .pressable(onClick)
                .clip(CircleShape)
                .background(brush)
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = TextStyle(color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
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
