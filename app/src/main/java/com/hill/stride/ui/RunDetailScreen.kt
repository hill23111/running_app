package com.hill.stride.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hill.stride.data.RunDetail
import com.hill.stride.data.RunMath
import com.hill.stride.data.RunRepository
import kotlinx.coroutines.launch

@Composable
fun RunDetailScreen(runId: Long, onBack: () -> Unit, bottomInset: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<RunDetail?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(runId) {
        detail = RunRepository.detail(context, runId)
        loaded = true
    }

    Box(modifier.fillMaxSize()) {
        val d = detail
        if (d == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (loaded) Text("Run not found", color = TextSecondary) else CircularProgressIndicator(color = Brand)
            }
        } else {
            val s = d.summary
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(380.dp).clipToBounds()) {
                    if (d.points.isNotEmpty()) {
                        RouteMap(points = d.points, follow = false, modifier = Modifier.fillMaxSize())
                    }
                    Box(
                        Modifier.fillMaxWidth().height(120.dp).align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Ink)))
                    )
                    Box(
                        Modifier.fillMaxWidth().height(110.dp)
                            .background(Brush.verticalGradient(listOf(Ink.copy(alpha = 0.8f), Color.Transparent)))
                    )
                }

                Column(Modifier.padding(horizontal = 16.dp).padding(top = 0.dp, bottom = bottomInset + 24.dp)) {
                    Text(formatDate(s.startTime), style = TextStyle(color = TextSecondary, fontSize = 13.sp), modifier = Modifier.padding(start = 4.dp))
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(start = 4.dp)) {
                        Text(formatDistanceKm(s.distanceM), style = TextStyle(color = TextPrimary, fontSize = 56.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp))
                        Text(" km", style = TextStyle(color = TextSecondary, fontSize = 18.sp), modifier = Modifier.padding(bottom = 10.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("Time", formatDuration(s.durationMs), Modifier.weight(1f))
                        StatTile("Avg pace", "${formatPace(s.avgPaceSecPerKm)}", Modifier.weight(1f))
                    }
                    val bests = listOfNotNull(
                        s.best1kMs?.let { "Best 1K" to it },
                        s.best5kMs?.let { "Best 5K" to it },
                        s.best10kMs?.let { "Best 10K" to it },
                    )
                    if (bests.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            bests.forEach { (label, ms) -> StatTile(label, formatDuration(ms), Modifier.weight(1f)) }
                        }
                    }

                    val splits = remember(d) { RunMath.splits(d.points) }
                    if (splits.isNotEmpty()) {
                        Spacer(Modifier.height(24.dp))
                        SectionTitle("Splits")
                        GlassCard(Modifier.fillMaxWidth(), padding = 16.dp) {
                            val paces = splits.map { (m, ms) -> if (m > 0) (ms / 1000.0) / (m / 1000.0) else 0.0 }
                            val fastest = paces.filter { it > 0 }.minOrNull() ?: 1.0
                            val slowest = paces.maxOrNull() ?: 1.0
                            splits.forEachIndexed { i, (meters, _) ->
                                SplitRow(
                                    label = if (meters >= 999.0) "${i + 1}" else formatDistanceKm(meters),
                                    pace = paces[i],
                                    fraction = if (slowest > 0) (fastest / paces[i].coerceAtLeast(0.001)).toFloat() else 0f,
                                    isFastest = paces[i] == fastest && splits.size > 1,
                                    index = i,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating glass top bar over the map.
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleGlassButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(visible = detail != null, enter = fadeIn()) {
                CircleGlassButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete run", tint = TextPrimary)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Color(0xFF181D2A),
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete this run?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        RunRepository.delete(context, runId)
                        onBack()
                    }
                }) { Text("Delete", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = TextPrimary) } },
        )
    }
}

@Composable
private fun CircleGlassButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(46.dp).pressable(onClick).darkGlass(CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.glass(RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(value, style = TextStyle(color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold))
        Text(label, style = TextStyle(color = TextSecondary, fontSize = 12.sp))
    }
}

@Composable
private fun SplitRow(label: String, pace: Double, fraction: Float, isFastest: Boolean, index: Int) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        grow.animateTo(fraction.coerceIn(0.05f, 1f), tween(650, delayMillis = index.coerceAtMost(12) * 50, easing = FastOutSlowInEasing))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = TextStyle(color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.width(44.dp))
        Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.06f))) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(grow.value).clip(RoundedCornerShape(11.dp))
                    .background(if (isFastest) BrandGradient else CoolGradient)
            )
        }
        Text(
            formatPace(pace),
            style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.width(62.dp).padding(start = 10.dp),
        )
    }
}
