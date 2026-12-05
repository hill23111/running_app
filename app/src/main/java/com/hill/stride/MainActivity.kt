package com.hill.stride

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hill.stride.data.RunRepository
import com.hill.stride.tracking.Tracker
import com.hill.stride.ui.BrandGradient
import com.hill.stride.ui.GlassBackground
import com.hill.stride.ui.HistoryScreen
import com.hill.stride.ui.RunDetailScreen
import com.hill.stride.ui.RunScreen
import com.hill.stride.ui.StatsScreen
import com.hill.stride.ui.StrideTheme
import com.hill.stride.ui.TextSecondary
import com.hill.stride.ui.darkGlass
import com.hill.stride.ui.pressable
import org.osmdroid.config.Configuration
import java.io.File

/** What the main area shows: a tab (0..2) or one run's detail (tab = -1). */
private data class Screen(val tab: Int, val runId: Long? = null)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        // osmdroid: identify the app to the tile server and keep the tile cache in app storage.
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }

        setContent {
            StrideTheme { StrideApp() }
        }
    }
}

@Composable
private fun StrideApp() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openRunId by rememberSaveable { mutableStateOf<Long?>(null) }
    val savedRun by Tracker.savedRun.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) { RunRepository.refresh(context.applicationContext) }
    LaunchedEffect(savedRun) {
        savedRun?.let {
            tab = 1
            openRunId = it
            Tracker.consumeSavedRun()
        }
    }
    BackHandler(enabled = openRunId != null) { openRunId = null }
    BackHandler(enabled = openRunId == null && tab != 0) { tab = 0 }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomInset = navInset + 88.dp

    GlassBackground {
        AnimatedContent(
            targetState = Screen(tab, openRunId),
            transitionSpec = { screenTransition(initialState, targetState) },
            label = "screens",
            modifier = Modifier.fillMaxSize(),
        ) { screen ->
            val runId = screen.runId
            when {
                runId != null -> RunDetailScreen(runId, onBack = { openRunId = null }, bottomInset = navInset)
                screen.tab == 0 -> RunScreen(bottomInset = bottomInset)
                screen.tab == 1 -> HistoryScreen(onOpen = { openRunId = it }, bottomInset = bottomInset)
                else -> StatsScreen(onOpenRun = { openRunId = it }, bottomInset = bottomInset)
            }
        }

        AnimatedVisibility(
            visible = openRunId == null,
            enter = slideInVertically(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { it * 2 } + fadeIn(),
            exit = slideOutVertically(tween(220)) { it * 2 } + fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            GlassNavBar(
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = navInset + 12.dp),
            )
        }
    }
}

private fun androidx.compose.animation.AnimatedContentTransitionScope<Screen>.screenTransition(
    from: Screen,
    to: Screen,
): ContentTransform = when {
    // Opening a run: it rises in over the list.
    to.runId != null && from.runId == null ->
        (slideInVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { it / 6 } +
            fadeIn(tween(260)) + scaleIn(tween(320), initialScale = 0.96f))
            .togetherWith(fadeOut(tween(200)) + scaleOut(tween(300), targetScale = 0.97f))
    // Closing a run.
    from.runId != null && to.runId == null ->
        (fadeIn(tween(260)) + scaleIn(tween(300), initialScale = 0.97f))
            .togetherWith(slideOutVertically(tween(260)) { it / 6 } + fadeOut(tween(200)))
    // Switching tabs slides in the direction of travel.
    else -> {
        val dir = if (to.tab > from.tab) 1 else -1
        (slideInHorizontally(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { dir * it / 4 } + fadeIn(tween(240)))
            .togetherWith(slideOutHorizontally(tween(240)) { -dir * it / 4 } + fadeOut(tween(180)))
    }
}

@Composable
private fun GlassNavBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val items = listOf(
        Triple("Run", Icons.AutoMirrored.Filled.DirectionsRun, 0),
        Triple("History", Icons.Filled.History, 1),
        Triple("Stats", Icons.Filled.Insights, 2),
    )
    BoxWithConstraints(
        modifier.fillMaxWidth().height(68.dp).darkGlass(RoundedCornerShape(34.dp)).padding(6.dp)
    ) {
        val slot = maxWidth / items.size
        val indicatorX by animateDpAsState(
            slot * selected,
            spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
            label = "indicator",
        )
        // Sliding gradient pill behind the selected tab.
        Box(
            Modifier.offset(x = indicatorX).width(slot).fillMaxHeight()
                .clip(RoundedCornerShape(30.dp)).background(BrandGradient)
        )
        Row(Modifier.fillMaxSize()) {
            items.forEach { (label, icon, index) ->
                NavItem(label, icon, selected == index, Modifier.weight(1f)) {
                    if (selected != index) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(index)
                    }
                }
            }
        }
    }
}

@Composable
private fun NavItem(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxHeight().pressable(onClick),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Color.White else TextSecondary)
        AnimatedVisibility(visible = selected) {
            Text(
                label,
                modifier = Modifier.padding(start = 6.dp),
                style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}
