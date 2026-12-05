package com.hill.stride.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hill.stride.data.RunDetail
import com.hill.stride.data.RunMath
import com.hill.stride.data.RunRepository
import kotlinx.coroutines.launch

@Composable
fun RunDetailScreen(runId: Long, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<RunDetail?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(runId) {
        detail = RunRepository.detail(context, runId)
        loaded = true
    }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Run", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { confirmDelete = true }, enabled = detail != null) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete run")
            }
        }

        val d = detail
        if (d == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (loaded) Text("Run not found") else CircularProgressIndicator()
            }
            return@Column
        }
        val s = d.summary

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (d.points.isNotEmpty()) {
                RouteMap(
                    points = d.points,
                    follow = false,
                    modifier = Modifier.fillMaxWidth().height(300.dp),
                )
            }
            Column(Modifier.padding(20.dp)) {
                Text(formatDate(s.startTime), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("Distance", "${formatDistanceKm(s.distanceM)} km")
                    Stat("Time", formatDuration(s.durationMs))
                    Stat("Avg pace", "${formatPace(s.avgPaceSecPerKm)} /km")
                }
                val bests = listOfNotNull(
                    s.best1kMs?.let { "Fastest 1K" to it },
                    s.best5kMs?.let { "Fastest 5K" to it },
                    s.best10kMs?.let { "Fastest 10K" to it },
                )
                if (bests.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        bests.forEach { (label, ms) -> Stat(label, formatDuration(ms)) }
                    }
                }

                val splits = remember(d) { RunMath.splits(d.points) }
                if (splits.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    Text("Splits", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    splits.forEachIndexed { i, (meters, ms) ->
                        val pace = if (meters > 0) (ms / 1000.0) / (meters / 1000.0) else null
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            val label = if (meters >= 999.0) "Km ${i + 1}" else "Last ${formatDistanceKm(meters)} km"
                            Text(label, modifier = Modifier.weight(1f))
                            Text(formatDuration(ms), modifier = Modifier.weight(1f))
                            Text("${formatPace(pace)} /km", fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this run?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        RunRepository.delete(context, runId)
                        onBack()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
