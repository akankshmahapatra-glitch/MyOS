package se.myos.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import se.myos.app.AppViewModel
import se.myos.app.Route
import se.myos.app.Tab
import se.myos.app.HealthTab
import se.myos.app.health.HealthSync
import se.myos.app.notify.Reminders
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.ui.MiniWorkoutBar
import se.myos.app.training.ui.TrainingOverlay
import se.myos.app.training.ui.TrainingSection

/** Health Connect permission requests, available everywhere. */
val LocalConnect = staticCompositionLocalOf<() -> Unit> { {} }
val LocalConnectExtras = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun MyOSApp(vm: AppViewModel, tvm: TrainingViewModel) {
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        if (!vm.onPermissionsResult(it)) HealthSync.openPermissions(context)
    }
    val extrasLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        vm.onPermissionsResult(vm.healthGranted + it)
        if (it.isEmpty()) vm.message = "This phone's Health Connect didn't offer background or history access."
    }
    val connect: () -> Unit = {
        if (vm.healthGranted.intersect(HealthSync.PERMISSIONS).isEmpty()) permLauncher.launch(HealthSync.PERMISSIONS)
        else HealthSync.openPermissions(context)
    }
    val connectExtras: () -> Unit = { extrasLauncher.launch(HealthSync.EXTRAS) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(vm.data.settings.onboarded) {
        if (vm.data.settings.onboarded && Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(vm.message) { vm.message?.let { snackbar.showSnackbar(it); vm.message = null } }

    CompositionLocalProvider(LocalConnect provides connect, LocalConnectExtras provides connectExtras) {
        if (!vm.data.settings.onboarded) {
            OnboardingScreen(vm, tvm)
            return@CompositionLocalProvider
        }
        var quickAdd by remember { mutableStateOf(false) }
        BackHandler(enabled = vm.stack.isNotEmpty()) { vm.pop() }
        // A tab whose modules are all off disappears; if you were on it, go to Today.
        val st0 = vm.data.settings
        LaunchedEffect(st0.showTraining, se.myos.app.logic.Modules.hasTrack(st0)) {
            if ((vm.tab == Tab.TRAIN && !st0.showTraining) || (vm.tab == Tab.TRACK && !se.myos.app.logic.Modules.hasTrack(st0))) vm.tab = Tab.TODAY
        }
        BackHandler(enabled = vm.stack.isEmpty() && vm.tab != Tab.TODAY) { vm.tab = Tab.TODAY }

        Box(Modifier.fillMaxSize().canvasBg()) {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    Column(Modifier.background(G.nav)) {
                        MiniWorkoutBar(tvm)
                        BottomNav(vm) {
                            // With a single thing to log, + does it straight away instead of opening a menu of one.
                            val st = vm.data.settings
                            val kinds = listOf(st.showFood, st.showBody, st.showSleep, st.showRunning, st.showTraining, st.showHabits).count { it }
                            when {
                                kinds == 1 && st.showTraining -> startToday(vm, tvm)
                                kinds == 1 && st.showFood -> vm.push(Route.FoodAdd(se.myos.app.logic.Nutrition.mealNow(), java.time.LocalDate.now()))
                                else -> quickAdd = true
                            }
                        }
                    }
                },
            ) { pad ->
                Box(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding())) {
                    // Tabs cross-fade with a small slide in the direction you moved.
                    AnimatedContent(
                        targetState = vm.tab,
                        transitionSpec = {
                            val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                            (fadeIn(tween(260, 60)) + slideInHorizontally(tween(320, easing = EaseOutSoft)) { w -> dir * w / 10 }) togetherWith
                                (fadeOut(tween(140)) + slideOutHorizontally(tween(220)) { w -> -dir * w / 14 })
                        },
                        label = "tabs",
                    ) { tab ->
                        when (tab) {
                            Tab.TODAY -> TodayScreen(vm, tvm)
                            Tab.TRACK -> HealthScreen(vm, tvm)
                            Tab.TRAIN -> Column(Modifier.fillMaxSize()) {
                                HeaderBar(divider = false) { TabHeader(vm, "Train") }
                                Box(Modifier.weight(1f)) { TrainingSection(tvm) }
                            }
                            Tab.REVIEW -> ReviewTab(vm)
                        }
                    }
                }
            }
            // Pages slide in from the right and back out to the right.
            AnimatedContent(
                targetState = vm.stack.lastOrNull() to vm.stack.size,
                transitionSpec = {
                    if (targetState.second > initialState.second)
                        (slideInHorizontally(tween(340, easing = EaseOutSoft)) { it } + fadeIn(tween(200))) togetherWith fadeOut(tween(260, 80))
                    else
                        fadeIn(tween(200)) togetherWith (slideOutHorizontally(tween(280)) { it } + fadeOut(tween(260)))
                },
                contentKey = { it.second },
                label = "pages",
            ) { (route, _) ->
                if (route != null) Box(Modifier.fillMaxSize().canvasBg().imePadding()) {
                    when (route) {
                        is Route.DailyReview -> DailyReviewScreen(vm, route.date)
                        Route.Settings -> SettingsScreen(vm)
                        Route.Schedule -> ScheduleScreen(vm, tvm)
                        Route.DailyGoals -> DailyGoalsScreen(vm)
                        Route.BodyGoalEdit -> BodyGoalScreen(vm)
                        Route.RunGoalEdit -> GoalEditPage(vm, "Running goal") { RunGoalEditor(vm, standalone = true) }
                        is Route.FoodAdd -> FoodAddScreen(vm, route.meal, route.date)
                        is Route.FoodCreate -> FoodCreateScreen(vm, route.barcode, route.meal, route.date)
                        Route.Nutrition -> NutritionScreen(vm)
                        Route.Profile -> ProfileScreen(vm)
                    }
                }
            }
            TrainingOverlay(tvm)
        }
        if (quickAdd) QuickAddSheet(vm, tvm) { quickAdd = false }
    }
}

private fun Tab.icon(): ImageVector = when (this) {
    Tab.TODAY -> Icons.Outlined.WbSunny
    Tab.TRACK -> Icons.Outlined.Insights
    Tab.TRAIN -> Icons.Outlined.FitnessCenter
    Tab.REVIEW -> Icons.Outlined.EventNote
}

@Composable
private fun BottomNav(vm: AppViewModel, onAdd: () -> Unit) {
    val h = LocalHaptics.current
    Column(Modifier.fillMaxWidth().background(G.nav)) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val st = vm.data.settings
            NavItem(vm, Tab.TODAY)
            if (se.myos.app.logic.Modules.hasTrack(st)) NavItem(vm, Tab.TRACK)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(C.Accent).clickable { h.heavy(); onAdd() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Add, "Log", tint = C.OnAccent, modifier = Modifier.size(24.dp))
                }
            }
            if (st.showTraining) NavItem(vm, Tab.TRAIN)
            NavItem(vm, Tab.REVIEW)
        }
    }
}

@Composable
private fun RowScope.NavItem(vm: AppViewModel, t: Tab) {
    val h = LocalHaptics.current
    val on = vm.tab == t
    val a = androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, tween(260), label = "nav").value
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { if (!on) h.tick(); vm.tab = t }.padding(top = 0.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(10.dp))
        Icon(t.icon(), t.label, tint = lerpColor(C.Text3, Color.White, a), modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(t.label, style = MaterialTheme.typography.labelSmall, color = lerpColor(C.Text3, Color.White, a))
    }
}

enum class AddKind { WEIGH, SLEEP, RUN }

private data class QA(val label: String, val icon: ImageVector, val color: Color, val go: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddSheet(vm: AppViewModel, tvm: TrainingViewModel, onClose: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dialog by remember { mutableStateOf<AddKind?>(null) }
    val s = vm.data.settings
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state, containerColor = C.Surface, dragHandle = null) {
        Column(Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Log", style = MaterialTheme.typography.titleLarge, color = C.Text)
            val items = buildList {
                if (s.showFood) add(QA("Food", Icons.Outlined.Restaurant, C.Food) { onClose(); vm.push(Route.FoodAdd(se.myos.app.logic.Nutrition.mealNow(), java.time.LocalDate.now())) })
                if (s.showBody) add(QA("Weigh-in", Icons.Outlined.MonitorWeight, C.Weight) { dialog = AddKind.WEIGH })
                if (s.showSleep) add(QA("Sleep", Icons.Outlined.Bedtime, C.Sleep) { dialog = AddKind.SLEEP })
                if (s.showRunning) add(QA("Run", Icons.AutoMirrored.Outlined.DirectionsRun, C.Run) { dialog = AddKind.RUN })
                if (s.showTraining) add(QA("Workout", Icons.Outlined.FitnessCenter, C.Train) { onClose(); startToday(vm, tvm) })
                if (s.showHabits) add(QA("Habits", Icons.Outlined.TaskAlt, C.Goal) { onClose(); vm.stack.clear(); vm.tab = Tab.TRACK; vm.healthTab = HealthTab.HABITS })
            }
            items.chunked(3).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (label, icon, color, go) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(C.Surface2).clickable { go() }.padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(icon, null, tint = color, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(label, style = MaterialTheme.typography.labelLarge, color = C.Text, maxLines = 1)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            } }
            Spacer(Modifier.height(4.dp))
        }
    }
    when (dialog) {
        AddKind.WEIGH -> WeighInDialog(null, vm.data.bodyGoal, { vm.saveWeighIn(it); dialog = null; onClose() }, null) { dialog = null }
        AddKind.SLEEP -> SleepDialog(null, vm.data.sleepTarget, { vm.saveSleep(it); dialog = null; onClose() }, null) { dialog = null }
        AddKind.RUN -> RunDialog(null, vm.data.runGoal, { vm.saveRun(it); dialog = null; onClose() }, null) { dialog = null }
        null -> {}
    }
}

/** Starts today's scheduled routine (or the next one in the rotation), or resumes a running workout. */
fun startToday(vm: AppViewModel, tvm: TrainingViewModel, routineId: String? = null) {
    if (tvm.active != null) { tvm.push(se.myos.app.training.Screen.Active); return }
    val today = java.time.LocalDate.now()
    val id = routineId ?: se.myos.app.logic.Daily.plan(vm.data, today).routineId
    val r = tvm.routines.firstOrNull { it.id == id } ?: tvm.nextRoutine()
    tvm.startWorkout(r)
}

/** Header used by tab screens: title, subtitle and the avatar that opens Settings. */
@Composable
fun TabHeader(vm: AppViewModel, title: String, subtitle: String? = null, highlight: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    // Small context line above, big title below (like the reference). [highlight] is one word of the title set in
    // the accent, in italics: the app's only typographic flourish.
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = C.Text2, maxLines = 1)
            val t = androidx.compose.ui.text.buildAnnotatedString {
                val i = if (highlight.isNullOrEmpty()) -1 else title.indexOf(highlight)
                if (i < 0) append(title) else {
                    append(title.substring(0, i))
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = C.Accent, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                    append(highlight!!)
                    pop()
                    // Italics lean into the next word and the tight headline tracking makes it worse, so the gap after
                    // the highlighted word gets an extra thin space ("Thursday 5 Nov", not "Thursday5 Nov").
                    val rest = title.substring(i + highlight.length)
                    append(if (rest.startsWith(" ")) "\u2009" + rest else rest)
                }
            }
            // Shrinks (down to 75%) rather than cutting the title off next to the avatar.
            var scale by remember(title) { androidx.compose.runtime.mutableFloatStateOf(1f) }
            val st = MaterialTheme.typography.headlineMedium
            Text(t, style = st.copy(fontSize = st.fontSize * scale), color = C.Text, maxLines = 1, softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
                onTextLayout = { r -> if (r.hasVisualOverflow && scale > 0.75f) scale = (scale - 0.06f).coerceAtLeast(0.75f) })
        }
        actions()
        Spacer(Modifier.width(6.dp))
        val initial = vm.data.settings.name.trim().firstOrNull()?.uppercase() ?: "•"
        Box(Modifier.size(40.dp).clip(CircleShape).background(C.Surface2).clickable { vm.push(Route.Settings) }, contentAlignment = Alignment.Center) {
            Text(initial, style = MaterialTheme.typography.titleSmall, color = C.Text)
        }
    }
}
