package se.myos.app.training.ui

import androidx.compose.animation.togetherWith

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import se.myos.app.ui.canvasBg
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import se.myos.app.training.Screen
import se.myos.app.training.Tab
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.logic.fmtClock

/** Full-screen training pages (active workout, details, editors). Returns true if one is showing. */
@Composable
fun TrainingOverlay(vm: TrainingViewModel): Boolean {
    BackHandler(enabled = vm.stack.isNotEmpty()) { vm.pop() }
    // Workout, detail and editor pages slide up/in like the rest of the app.
    androidx.compose.animation.AnimatedContent(
        targetState = vm.stack.lastOrNull() to vm.stack.size,
        transitionSpec = {
            if (targetState.second > initialState.second)
                (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(340, easing = se.myos.app.ui.EaseOutSoft)) { it } +
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200))) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(260, 80))
            else
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(280)) { it } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(260)))
        },
        contentKey = { it.second },
        label = "training-pages",
    ) { (screen, _) ->
        if (screen != null) Box(Modifier.fillMaxSize().canvasBg()) {
            when (screen) {
                is Screen.Active -> WorkoutScreen(vm)
                is Screen.WorkoutDetail -> WorkoutDetailScreen(vm, screen.id, screen.justFinished)
                is Screen.ExerciseDetail -> ExerciseDetailScreen(vm, screen.id)
                is Screen.RoutineEdit -> RoutineEditScreen(vm, screen.id)
            }
        }
    }
    return vm.stack.isNotEmpty()
}

/** Training section inside Health: Routines, History and Progress. */
@Composable
fun TrainingSection(vm: TrainingViewModel) {
    val hx = se.myos.app.ui.LocalHaptics.current
    Column(Modifier.fillMaxSize()) {
        se.myos.app.ui.HeaderBar { Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(Tab.TRAIN to "Routines", Tab.HISTORY to "History", Tab.PROGRESS to "Progress").forEach { (t, label) ->
                val on = vm.tab == t
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) se.myos.app.ui.C.OnAccent else C.Text3,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) G.brand else androidx.compose.ui.graphics.SolidColor(Color.Transparent))
                        .clickable { if (!on) hx.tick(); vm.tab = t }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        } }
        Box(Modifier.weight(1f)) {
            when (vm.tab) {
                Tab.TRAIN -> TrainScreen(vm, PaddingValues(0.dp))
                Tab.HISTORY -> HistoryScreen(vm, PaddingValues(0.dp))
                Tab.PROGRESS -> ProgressScreen(vm, PaddingValues(0.dp))
            }
        }
    }
}

/** Shown above the bottom bar anywhere in the app while a workout is running. */
@Composable
fun MiniWorkoutBar(vm: TrainingViewModel) {
    val w = vm.active ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(G.brand)
            .clickable { vm.push(Screen.Active) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = se.myos.app.ui.C.OnAccent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Workout in progress", style = MaterialTheme.typography.labelSmall, color = se.myos.app.ui.C.OnAccent.copy(alpha = 0.8f))
            Text(w.name, style = MaterialTheme.typography.titleMedium, color = se.myos.app.ui.C.OnAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(fmtClock((now - w.startedAt) / 1000), style = MaterialTheme.typography.titleMedium, color = se.myos.app.ui.C.OnAccent)
    }
}
