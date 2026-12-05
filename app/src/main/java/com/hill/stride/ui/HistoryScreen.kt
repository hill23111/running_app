package com.hill.stride.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hill.stride.data.RunRepository
import com.hill.stride.data.RunSummary

@Composable
fun HistoryScreen(onOpen: (Long) -> Unit, bottomInset: Dp, modifier: Modifier = Modifier) {
    val runs by RunRepository.runs.collectAsStateWithLifecycle()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    if (runs.isEmpty()) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            GlassCard(padding = 28.dp) {
                Icon(Icons.AutoMirrored.Filled.DirectionsRun, null, tint = Brand, modifier = Modifier.size(40.dp).align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp))
                Text("No runs yet", style = TextStyle(color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold), modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(4.dp))
                Text("Finish your first run and it will appear here.", style = TextStyle(color = TextSecondary, fontSize = 14.sp))
            }
        }
        return
    }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 16.dp, bottom = bottomInset + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column(Modifier.padding(start = 4.dp, bottom = 8.dp)) {
                Text("History", style = TextStyle(color = TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.Black))
                Text(
                    "${runs.size} runs · ${formatDistanceKm(runs.sumOf { it.distanceM })} km total",
                    style = TextStyle(color = TextSecondary, fontSize = 14.sp),
                )
            }
        }
        itemsIndexed(runs, key = { _, r -> r.id }) { index, run ->
            EntranceItem(index, Modifier.animateItem()) { RunCard(run) { onOpen(run.id) } }
        }
    }
}

/** Fades and lifts list items in, staggered, the first time they appear. */
@Composable
fun EntranceItem(index: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(420, delayMillis = (index.coerceAtMost(8)) * 45, easing = FastOutSlowInEasing))
    }
    Box(
        modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 40f
        }
    ) { content() }
}

@Composable
private fun RunCard(run: RunSummary, onClick: () -> Unit) {
    GlassCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(BrandGradient),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.DirectionsRun, null, tint = androidx.compose.ui.graphics.Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(formatDate(run.startTime), style = TextStyle(color = TextSecondary, fontSize = 12.sp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(formatDistanceKm(run.distanceM), style = TextStyle(color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Black))
                    Text(" km", style = TextStyle(color = TextSecondary, fontSize = 14.sp), modifier = Modifier.padding(bottom = 4.dp))
                }
                Text(
                    "${formatDuration(run.durationMs)}  ·  ${formatPace(run.avgPaceSecPerKm)} /km",
                    style = TextStyle(color = TextPrimary.copy(alpha = 0.85f), fontSize = 13.sp),
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSecondary)
        }
    }
}
