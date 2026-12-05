package com.hill.stride

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hill.stride.data.RunRepository
import com.hill.stride.tracking.Tracker
import com.hill.stride.ui.HistoryScreen
import com.hill.stride.ui.RunDetailScreen
import com.hill.stride.ui.RunScreen
import com.hill.stride.ui.StatsScreen
import com.hill.stride.ui.StrideTheme
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // osmdroid: identify the app to the tile server and keep the tile cache in app storage.
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }

        setContent {
            StrideTheme {
                var tab by rememberSaveable { mutableStateOf(0) }
                var openRunId by rememberSaveable { mutableStateOf<Long?>(null) }
                val savedRun by Tracker.savedRun.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) { RunRepository.refresh(applicationContext) }
                LaunchedEffect(savedRun) {
                    savedRun?.let {
                        openRunId = it
                        tab = 1
                        Tracker.consumeSavedRun()
                    }
                }

                BackHandler(enabled = openRunId != null) { openRunId = null }

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0; openRunId = null },
                                icon = { Icon(Icons.AutoMirrored.Filled.DirectionsRun, null) },
                                label = { Text("Run") },
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1; openRunId = null },
                                icon = { Icon(Icons.Filled.History, null) },
                                label = { Text("History") },
                            )
                            NavigationBarItem(
                                selected = tab == 2,
                                onClick = { tab = 2; openRunId = null },
                                icon = { Icon(Icons.Filled.BarChart, null) },
                                label = { Text("Stats") },
                            )
                        }
                    },
                ) { padding ->
                    val m = Modifier.padding(padding)
                    val runId = openRunId
                    when {
                        runId != null -> RunDetailScreen(runId, onBack = { openRunId = null }, modifier = m)
                        tab == 0 -> RunScreen(m)
                        tab == 1 -> HistoryScreen(onOpen = { openRunId = it }, modifier = m)
                        else -> StatsScreen(onOpenRun = { openRunId = it }, modifier = m)
                    }
                }
            }
        }
    }
}
