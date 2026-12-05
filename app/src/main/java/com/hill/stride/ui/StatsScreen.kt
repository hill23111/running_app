package com.hill.stride.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hill.stride.data.PeriodTotal
import com.hill.stride.data.RunRepository
import com.hill.stride.data.Stats
import java.util.Locale

@Composable
fun StatsScreen(onOpenRun: (Long) -> Unit, bottomInset: Dp, modifier: Modifier = Modifier) {
    val runs by RunRepository.runs.collectAsStateWithLifecycle()
    val weekly = remember(runs) { Stats.weekly(runs) }
    val monthly = remember(runs) { Stats.monthly(runs) }
    val bests = remember(runs) { Stats.personalBests(runs) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var period by remember { mutableIntStateOf(0) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = top + 16.dp, bottom = bottomInset + 16.dp),
    ) {
        Text("Stats", style = TextStyle(color = TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.Black), modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(16.dp))

        var i = 0
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EntranceItem(i++, Modifier.weight(1f)) { BigTile("This week", weekly.last().distanceM, "${weekly.last().runs} runs") }
            EntranceItem(i++, Modifier.weight(1f)) { BigTile("This month", monthly.last().distanceM, "${monthly.last().runs} runs") }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EntranceItem(i++, Modifier.weight(1f)) { StatTile("All time · ${runs.size} runs", "${formatDistanceKm(runs.sumOf { it.distanceM })} km", Modifier.fillMaxWidth()) }
            EntranceItem(i++, Modifier.weight(1f)) { StatTile("Moving time", formatDuration(runs.sumOf { it.durationMs }), Modifier.fillMaxWidth()) }
        }

        Spacer(Modifier.height(24.dp))
        SectionTitle("Distance")
        EntranceItem(i++) {
            GlassCard(Modifier.fillMaxWidth()) {
                SegmentedToggle(listOf("Weekly", "Monthly"), period) { period = it }
                Spacer(Modifier.height(16.dp))
                androidx.compose.animation.Crossfade(targetState = period, label = "chart") { p ->
                    BarChart(if (p == 0) weekly else monthly)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionTitle("Personal bests")
        if (bests.isEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Finish a run to set your first personal bests.", style = TextStyle(color = TextSecondary, fontSize = 14.sp))
            }
        }
        bests.forEachIndexed { index, pb ->
            EntranceItem(i + index, Modifier.padding(bottom = 10.dp)) {
                GlassCard(onClick = { onOpenRun(pb.runId) }, modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(CoolGradient),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.EmojiEvents, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pb.label, style = TextStyle(color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                            Text(formatShortDate(pb.date), style = TextStyle(color = TextSecondary, fontSize = 12.sp))
                        }
                        val value = when {
                            pb.distanceM != null -> "${formatDistanceKm(pb.distanceM)} km"
                            pb.valueMs != null -> formatDuration(pb.valueMs)
                            else -> "-"
                        }
                        Text(value, style = TextStyle(color = Brand, fontSize = 20.sp, fontWeight = FontWeight.Black))
                    }
                }
            }
        }
    }
}

@Composable
private fun BigTile(title: String, meters: Double, sub: String) {
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp), tint = Brand, fillAlpha = 0.10f).padding(16.dp)) {
        Text(title, style = TextStyle(color = TextSecondary, fontSize = 12.sp))
        Row(verticalAlignment = Alignment.Bottom) {
            RollingText(formatDistanceKm(meters), style = TextStyle(color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Black))
            Text(" km", style = TextStyle(color = TextSecondary, fontSize = 14.sp), modifier = Modifier.padding(bottom = 5.dp))
        }
        Text(sub, style = TextStyle(color = TextSecondary, fontSize = 12.sp))
    }
}

@Composable
private fun SegmentedToggle(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(50), fillAlpha = 0.05f).padding(4.dp)) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(50))
                    .then(if (active) Modifier.background(BrandGradient) else Modifier)
                    .pressable({ onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = TextStyle(color = if (active) Color.White else TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

@Composable
private fun BarChart(data: List<PeriodTotal>) {
    val max = (data.maxOfOrNull { it.distanceM } ?: 0.0).coerceAtLeast(1000.0)
    val grow = remember(data) { Animatable(0f) }
    LaunchedEffect(data) { grow.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    val track = Color.White.copy(alpha = 0.06f)
    val current = Brush.verticalGradient(listOf(BrandPink, Brand))
    val past = Brush.verticalGradient(listOf(Cyan.copy(alpha = 0.9f), Violet))

    Column {
        Row(Modifier.fillMaxWidth()) {
            data.forEach { p ->
                Text(
                    if (p.distanceM > 0) String.format(Locale.US, "%.1f", p.distanceM / 1000) else "",
                    style = TextStyle(color = TextPrimary, fontSize = 11.sp, textAlign = TextAlign.Center),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val slot = size.width / data.size
            val barW = slot * 0.56f
            val r = CornerRadius(barW / 2, barW / 2)
            data.forEachIndexed { i, p ->
                val x = i * slot + (slot - barW) / 2
                drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), r)
                val h = (p.distanceM / max).toFloat() * size.height * grow.value
                if (h > 0f) {
                    val hh = h.coerceAtLeast(barW)
                    drawRoundRect(
                        if (i == data.lastIndex) current else past,
                        Offset(x, size.height - hh), Size(barW, hh), r,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            data.forEach { p ->
                Text(
                    p.label,
                    style = TextStyle(color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
