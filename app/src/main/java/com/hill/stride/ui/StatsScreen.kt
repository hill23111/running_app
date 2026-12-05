package com.hill.stride.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hill.stride.data.PeriodTotal
import com.hill.stride.data.RunRepository
import com.hill.stride.data.Stats

@Composable
fun StatsScreen(onOpenRun: (Long) -> Unit, modifier: Modifier = Modifier) {
    val runs by RunRepository.runs.collectAsStateWithLifecycle()
    val weekly = remember(runs) { Stats.weekly(runs) }
    val monthly = remember(runs) { Stats.monthly(runs) }
    val bests = remember(runs) { Stats.personalBests(runs) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Stats", fontSize = 28.sp, fontWeight = FontWeight.Bold)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryTile("This week", "${formatDistanceKm(weekly.last().distanceM)} km", "${weekly.last().runs} runs", Modifier.weight(1f))
            SummaryTile("This month", "${formatDistanceKm(monthly.last().distanceM)} km", "${monthly.last().runs} runs", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryTile("All time", "${formatDistanceKm(runs.sumOf { it.distanceM })} km", "${runs.size} runs", Modifier.weight(1f))
            SummaryTile("Total time", formatDuration(runs.sumOf { it.durationMs }), "moving", Modifier.weight(1f))
        }

        Section("Weekly distance (km)") { BarChart(weekly) }
        Section("Monthly distance (km)") { BarChart(monthly) }

        Section("Personal bests") {
            if (bests.isEmpty()) {
                Text("Finish a run to set your first personal bests.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            bests.forEach { pb ->
                Card(
                    onClick = { onOpenRun(pb.runId) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(pb.label, fontWeight = FontWeight.SemiBold)
                            Text(formatShortDate(pb.date), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val value = when {
                            pb.distanceM != null -> "${formatDistanceKm(pb.distanceM)} km"
                            pb.valueMs != null -> formatDuration(pb.valueMs)
                            else -> "-"
                        }
                        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(title: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(title, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun BarChart(data: List<PeriodTotal>) {
    val max = (data.maxOfOrNull { it.distanceM } ?: 0.0).coerceAtLeast(1000.0)
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.background
    Column {
        Row(Modifier.fillMaxWidth()) {
            data.forEach { p ->
                Text(
                    if (p.distanceM > 0) String.format(java.util.Locale.US, "%.1f", p.distanceM / 1000) else "",
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / data.size
            val barW = slot * 0.6f
            data.forEachIndexed { i, p ->
                val x = i * slot + (slot - barW) / 2
                drawRoundRect(trackColor, Offset(x, 0f), Size(barW, size.height), CornerRadius(8f, 8f))
                val h = (p.distanceM / max).toFloat() * size.height
                if (h > 0f) {
                    drawRoundRect(barColor, Offset(x, size.height - h), Size(barW, h), CornerRadius(8f, 8f))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            data.forEach { p ->
                Text(
                    p.label,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
