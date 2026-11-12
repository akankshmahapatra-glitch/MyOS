package se.myos.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.data.BodyMode
import se.myos.app.data.DailyGoal
import se.myos.app.data.DailyKind
import se.myos.app.data.DayPlan
import se.myos.app.data.Ritual
import se.myos.app.data.RunGoal
import se.myos.app.data.Seed
import se.myos.app.data.SetupPlan
import se.myos.app.data.SleepTarget
import se.myos.app.data.WeighIn
import se.myos.app.health.HealthSync
import se.myos.app.health.ScreenTime
import se.myos.app.logic.Fmt
import se.myos.app.notify.Reminders
import se.myos.app.training.TrainingViewModel
import java.time.DayOfWeek
import java.time.LocalDate

enum class Focus(val label: String, val blurb: String, val icon: ImageVector, val color: Color) {
    BODY("Body", "Body fat, muscle and weight", Icons.Outlined.MonitorWeight, C.Weight),
    FOOD("Food", "Calories and protein, barcode scanner", Icons.Outlined.Restaurant, C.Food),
    SLEEP("Sleep", "A nightly score out of 100", Icons.Outlined.Bedtime, C.Sleep),
    TRAINING("Training", "Routines and a workout logger", Icons.Outlined.FitnessCenter, C.Muscle),
    RUNNING("Running", "5k and 10k goals, month by month", Icons.AutoMirrored.Outlined.DirectionsRun, C.Run),
    SCREEN("Screen time", "Daily phone use vs a limit", Icons.Outlined.PhoneAndroid, C.Screen),
    HABITS("Daily habits", "Small things to tick off, with a streak", Icons.Outlined.Check, C.Goal),
}

/** [secs]: roughly how long the step takes with the defaults, for the "about 30 s left" line. */
private enum class Step(val title: String, val sub: String, val secs: Int = 8) {
    FOCUS("What do you want MyOS for?", "Pick one to keep it simple, or several. Each pick adds one short step, and you can add more later.", 10),
    PROFILE("About you", "For an accurate calorie number. Stays on this phone.", 12),
    TRAINING("Your training week", "Pick the days you train and the routine for each."),
    RUNNING("Your running", "Targets for each month are generated from this."),
    BODY("Your body goal", "Set a target. Calories, training, deadline and checkpoints are worked out for you.", 15),
    FOOD("Your food targets", "Daily calories and protein. Logged food ticks these goals off."),
    SLEEP("Your sleep", "Your score is measured against this."),
    SCREEN("Your screen time", "A daily limit to stay under."),
    DAILY("Daily habits", "Small things you want to do every day. Tap to add."),
    REMINDERS("Hard reminders", "One in the morning with today's goals, one at night for the review."),
    CONNECT("Connect", "Let MyOS read your data and remind you."),
}

private val extraIdeas = se.myos.app.data.Seed.dailyIdeas

@Composable
fun OnboardingScreen(vm: AppViewModel, tvm: TrainingViewModel) {
    val context = LocalContext.current
    val connect = LocalConnect.current
    val h = LocalHaptics.current
    val s0 = vm.data.settings

    var name by remember { mutableStateOf(s0.name) }
    val focus = remember {
        mutableStateListOf<Focus>().apply {
            // First run starts empty (Level 1 by default); running setup again starts from what you use now.
            if (s0.onboarded) {
                if (s0.showBody) add(Focus.BODY); if (s0.showFood) add(Focus.FOOD); if (s0.showSleep) add(Focus.SLEEP); if (s0.showTraining) add(Focus.TRAINING)
                if (s0.showRunning) add(Focus.RUNNING); if (s0.showScreen) add(Focus.SCREEN); if (s0.showHabits) add(Focus.HABITS)
            }
        }
    }
    val body = remember { BodyDraft.from(vm) }
    val profileDraft = remember { ProfileDraft(vm.data.profile) }
    val st = vm.data.sleepTarget
    var sleepH by remember { mutableStateOf(Fmt.one(st.hours)) }
    var bed by remember { mutableStateOf(Fmt.clock(st.bedMin)) }
    var wake by remember { mutableStateOf(Fmt.clock(st.wakeMin)) }
    val schedule = remember { mutableStateMapOf<DayOfWeek, DayPlan>().apply { putAll(s0.schedule) } }
    val rg = vm.data.runGoal
    var r5 by remember { mutableStateOf(rg?.let { Fmt.duration(it.start5k) } ?: "30:00") }
    var g5 by remember { mutableStateOf(rg?.let { Fmt.duration(it.goal5k) } ?: "25:00") }
    var r10 by remember { mutableStateOf(rg?.let { Fmt.duration(it.start10k) } ?: "65:00") }
    var g10 by remember { mutableStateOf(rg?.let { Fmt.duration(it.goal10k) } ?: "55:00") }
    var runBy by remember { mutableStateOf<LocalDate?>(rg?.targetDate ?: LocalDate.now().plusMonths(6)) }
    var limit by remember { mutableIntStateOf(s0.screenLimitMin) }
    val customs = remember { mutableStateListOf<String>().apply { vm.data.dailyGoals.filter { it.kind == DailyKind.CUSTOM }.forEach { add(it.title) } } }
    var custom by remember { mutableStateOf("") }
    var morning by remember { mutableStateOf(s0.morning) }
    var night by remember { mutableStateOf(s0.night) }
    var nag by remember { mutableStateOf(s0.nag) }
    var nutrition by remember { mutableStateOf<se.myos.app.data.NutritionTarget?>(null) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    // Branched: only the steps for what you picked. A training-only setup is two screens (pick, training week).
    val wantsMorning = Focus.BODY in focus || Focus.HABITS in focus || Focus.FOOD in focus
    val wantsNight = Focus.HABITS in focus || Focus.FOOD in focus || Focus.BODY in focus || Focus.SLEEP in focus
    val wantsHealth = Focus.BODY in focus || Focus.SLEEP in focus || Focus.RUNNING in focus
    val steps = Step.values().filter {
        when (it) {
            Step.BODY -> Focus.BODY in focus; Step.SLEEP -> Focus.SLEEP in focus; Step.FOOD -> Focus.FOOD in focus
            Step.PROFILE -> Focus.BODY in focus || Focus.FOOD in focus
            Step.TRAINING -> Focus.TRAINING in focus; Step.RUNNING -> Focus.RUNNING in focus
            Step.SCREEN -> Focus.SCREEN in focus
            Step.DAILY -> Focus.HABITS in focus
            Step.REMINDERS -> wantsMorning || wantsNight
            Step.CONNECT -> wantsMorning || wantsNight || wantsHealth || Focus.SCREEN in focus
            Step.FOCUS -> true
        }
    }
    var at by remember { mutableIntStateOf(0) }
    val step = steps[at.coerceIn(0, steps.lastIndex)]
    BackHandler(enabled = at > 0) { at-- }

    fun autoGoals(): List<DailyGoal> = emptyList()


    fun weekNow() = se.myos.app.logic.Coach.training(
        vm.data.copy(settings = vm.data.settings.copy(schedule = schedule.toMap(), showTraining = Focus.TRAINING in focus, showRunning = Focus.RUNNING in focus)),
        tvm.routines,
    )

    fun maintenance(): se.myos.app.data.NutritionTarget? {
        val w = Fmt.num(body.weight) ?: vm.data.weighIns.lastOrNull { it.weight != null }?.weight ?: return null
        val r = se.myos.app.logic.BodyPlan.plan(LocalDate.now(), w, Fmt.num(body.bodyFat), Fmt.num(body.muscle), BodyMode.COMPOSITION,
            se.myos.app.data.Pace.REALISTIC, aim0 = se.myos.app.data.Aim.MAINTAIN, profile = profileDraft.value() ?: vm.data.profile, training = weekNow())
        return se.myos.app.data.NutritionTarget(r.kcal, r.protein, r.carbs, r.fat)
    }

    fun finish() {
        val old = vm.data.dailyGoals.filter { it.kind == DailyKind.CUSTOM }
        val daily = autoGoals() + customs.map { t -> old.firstOrNull { it.title == t } ?: DailyGoal(title = t) }
        val sched = schedule.toMap().mapValues { (_, p) ->
            p.copy(train = p.train && Focus.TRAINING in focus, run = p.run && Focus.RUNNING in focus)
        }.filterValues { it.train || it.run }
        val runDays = sched.filterValues { it.run }.keys.sorted()
        val settings = vm.data.settings.copy(
            name = name.trim(), onboarded = true,
            showBody = Focus.BODY in focus, showSleep = Focus.SLEEP in focus, showTraining = Focus.TRAINING in focus,
            showRunning = Focus.RUNNING in focus, showScreen = Focus.SCREEN in focus, showFood = Focus.FOOD in focus,
            showHabits = Focus.HABITS in focus,
            schedule = sched, screenLimitMin = limit, morning = morning, night = night, nag = nag,
        )
        val w = Fmt.num(body.weight)
        val today = LocalDate.now()
        val weighIn = if (Focus.BODY in focus && w != null && vm.data.weighIns.none { it.date == today })
            listOf(WeighIn(date = today, weight = w, bodyFat = Fmt.num(body.bodyFat).takeIf { body.mode == BodyMode.COMPOSITION },
                muscle = Fmt.num(body.muscle).takeIf { body.mode == BodyMode.COMPOSITION })) else emptyList()
        val times = listOf(r5, r10, g5, g10).map { Fmt.parseDuration(it) }
        val run = if (Focus.RUNNING in focus && times.none { it == null } && runBy != null)
            RunGoal(times[0]!!, times[1]!!, times[2]!!, times[3]!!, today, runBy!!, runDays.size.coerceAtLeast(1), runDays.firstOrNull() ?: DayOfWeek.SATURDAY)
        else null
        val sleep = if (Focus.SLEEP in focus) Fmt.num(sleepH)?.let { hh -> Fmt.parseClock(bed)?.let { b -> Fmt.parseClock(wake)?.let { wk -> SleepTarget(hh, b, wk) } } } else null
        vm.applySetup(SetupPlan(
            settings = settings, weighIns = weighIn,
            bodyGoal = if (Focus.BODY in focus) body.goal() else null,
            sleepTarget = sleep, runGoal = run, dailyGoals = daily,
            nutrition = if (Focus.FOOD in focus) nutrition
                ?: (if (Focus.BODY in focus) body.plan()?.let { se.myos.app.data.NutritionTarget(it.kcal, it.protein, it.carbs, it.fat) } else null)
                ?: maintenance() else null,
            profile = profileDraft.value(),
        ))
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        vm.message = if (wantsMorning || wantsNight) "All set. Your first reminder comes at ${Fmt.clock(if (morning.enabled && wantsMorning) morning.minuteOfDay else night.minuteOfDay)}."
            else "All set. Add more to MyOS any time in Settings."
    }

    Column(Modifier.fillMaxSize().canvasBg().statusBarsPadding().navigationBarsPadding()) {
        // progress
        val prog by animateFloatAsState((at + 1f) / steps.size, label = "progress")
        Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(C.Surface3)) {
            Box(Modifier.fillMaxWidth(prog).height(4.dp).clip(RoundedCornerShape(2.dp)).background(G.accent))
        }
        val left = steps.drop(at).sumOf { it.secs }
        Text("Step ${at + 1} of ${steps.size} · about ${if (left < 60) "$left s" else "${(left + 30) / 60} min"} left",
            style = MaterialTheme.typography.labelSmall, color = C.Text3, modifier = Modifier.padding(horizontal = 20.dp))
        AnimatedContent(step, transitionSpec = { fadeIn() togetherWith fadeOut() }, modifier = Modifier.weight(1f), label = "step") { cur ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Spacer(Modifier.height(12.dp))
                Text(cur.title, style = MaterialTheme.typography.headlineMedium, color = C.Text)
                Text(cur.sub, style = MaterialTheme.typography.bodyMedium, color = C.Text2)
                Spacer(Modifier.height(4.dp))
                when (cur) {
                    Step.FOCUS -> {
                        Field("Your name (optional)", name, { name = it })
                        Focus.values().toList().chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { f ->
                                val on = f in focus
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                        .background(if (on) grad(f.color) else SolidColor(C.Surface))
                                        .border(1.dp, if (on) Color.Transparent else C.Outline, RoundedCornerShape(20.dp))
                                        .clickable { h.tick(); if (on) focus.remove(f) else focus.add(f) }.padding(16.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(f.icon, null, tint = if (on) C.OnAccent else f.color, modifier = Modifier.size(26.dp))
                                        Spacer(Modifier.weight(1f))
                                        if (on) Icon(Icons.Outlined.Check, null, tint = C.OnAccent, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.height(18.dp))
                                    Text(f.label, style = MaterialTheme.typography.titleMedium, color = if (on) C.OnAccent else C.Text)
                                    Text(f.blurb, style = MaterialTheme.typography.bodySmall, color = if (on) C.OnAccent.copy(alpha = 0.85f) else C.Text3)
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                        }
                        Text(when (focus.size) {
                            0 -> "Nothing picked yet."
                            1 -> "Just ${focus.first().label.lowercase()}: MyOS will show only that."
                            else -> "${focus.size} picked. They'll share one Today screen" + if (Focus.BODY in focus && (Focus.FOOD in focus || Focus.TRAINING in focus)) ", and your body goal will set calories and training." else "."
                        }, style = MaterialTheme.typography.bodySmall, color = C.Text3)
                        VCard(onClick = { h.heavy(); vm.finishOnboarding(name, importMyOs = true, areas = emptyList()) }) {
                            Text("Import my MyOS setup", style = MaterialTheme.typography.titleSmall, color = C.Text)
                            Text("Akanksh's plan from Notion: 4-day split, Saturday runs, the cut to 12% and the running goal.",
                                style = MaterialTheme.typography.bodySmall, color = C.Text2)
                        }
                    }
                    Step.PROFILE -> ProfileEditor(profileDraft, Fmt.num(body.weight) ?: vm.data.weighIns.lastOrNull { it.weight != null }?.weight,
                        vm.data.weighIns.lastOrNull { it.bodyFat != null }?.bodyFat)
                    Step.BODY -> {
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            profileDraft.value()?.let { body.profile = it }
                            body.training = weekNow()
                        }
                        val applyDays: ((Int) -> Unit)? = if (Focus.TRAINING in focus) ({ n: Int ->
                            val days = se.myos.app.logic.Coach.spread(n)
                            var i = 0
                            DayOfWeek.values().forEach { day ->
                                val run = schedule[day]?.run == true
                                schedule[day] = if (day in days) DayPlan(true, tvm.routines.getOrNull(i++ % maxOf(tvm.routines.size, 1))?.id, run) else DayPlan(false, null, run)
                            }
                            body.training = weekNow(); h.confirm()
                        }) else null
                        BodyPlanner(body, onApplyDays = applyDays)
                    }
                    Step.FOOD -> {
                        val plan = if (Focus.BODY in focus) body.plan() else null
                        if (plan != null) {
                            EnergyCard(plan)
                            Text("These follow your body plan and update by themselves when your weight or training week changes. You can switch to your own numbers in Food targets later.",
                                style = MaterialTheme.typography.bodySmall, color = C.Text3)
                        } else {
                            val sug = maintenance() ?: se.myos.app.logic.Nutrition.suggest(vm.data)
                            val cur = nutrition ?: sug
                            NutritionEditor(cur, sug, saveLabel = "Use these targets") { nutrition = it; h.confirm(); at++ }
                        }
                        Text("Barcodes are read with Google's scanner. Products come from Open Food Facts, basic foods from Livsmedelsverket.",
                            style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    }
                    Step.SLEEP -> VCard(accent = C.Sleep) {
                        Field("Hours of sleep", sleepH, { sleepH = it }, suffix = "h", number = true)
                        ChoiceRow(listOf(7.0, 7.5, 8.0, 8.5, 9.0), Fmt.num(sleepH), { Fmt.one(it) + "h" }) { h.tick(); sleepH = Fmt.one(it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("Asleep by", bed, { bed = it }, Modifier.weight(1f), placeholder = "23:30")
                            Field("Up at", wake, { wake = it }, Modifier.weight(1f), placeholder = "07:30")
                        }
                        Text("Your sleep score and the bedtime bar are measured against this.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    }
                    Step.TRAINING -> {
                        fun applySplit(n: Int) {
                            val days = se.myos.app.logic.Coach.spread(n)
                            var i = 0
                            DayOfWeek.values().forEach { day ->
                                val run = schedule[day]?.run == true
                                schedule[day] = if (day in days) DayPlan(true, tvm.routines.getOrNull(i++ % maxOf(tvm.routines.size, 1))?.id, run) else DayPlan(false, null, run)
                            }
                        }
                        // A sensible default so "Next" works straight away: 3 days, routines in order.
                        androidx.compose.runtime.LaunchedEffect(Unit) { if (schedule.values.none { it.train }) applySplit(3) }
                        FormLabel("Days a week")
                        ChoiceRow(listOf(2, 3, 4, 5, 6), schedule.values.count { it.train }, { "$it days" }, { C.Muscle }) { h.tick(); applySplit(it) }
                        Text("Fine-tune below, or just tap Next.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                        DayOfWeek.values().forEach { day ->
                            val p = schedule[day] ?: DayPlan()
                            DayPlanCard(day, p.copy(run = p.run && Focus.RUNNING in focus), tvm.routines) { schedule[day] = it }
                        }
                    }
                    Step.RUNNING -> {
                        VCard(accent = C.Run) {
                            FormLabel("Run days")
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DayOfWeek.values().forEach { day ->
                                    val p = schedule[day] ?: DayPlan()
                                    Box(
                                        Modifier.weight(1f).size(40.dp).clip(CircleShape)
                                            .background(if (p.run) grad(C.Run) else SolidColor(C.Surface2))
                                            .clickable { h.tick(); schedule[day] = p.copy(run = !p.run) },
                                        contentAlignment = Alignment.Center,
                                    ) { Text(Fmt.dayName(day).take(2), style = MaterialTheme.typography.labelMedium, color = if (p.run) C.OnAccent else C.Text2) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Field("5k now", r5, { r5 = it }, Modifier.weight(1f)); Field("5k goal", g5, { g5 = it }, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Field("10k now", r10, { r10 = it }, Modifier.weight(1f)); Field("10k goal", g10, { g10 = it }, Modifier.weight(1f))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Reach it by", style = MaterialTheme.typography.bodyMedium, color = C.Text2, modifier = Modifier.weight(1f))
                                DatePick("Pick a date", runBy) { runBy = it }
                            }
                            Text("Times as mm:ss. Not sure? Leave the defaults and log a test run later.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                        }
                    }
                    Step.SCREEN -> VCard(accent = C.Screen) {
                        Text(Fmt.mins(limit), style = MaterialTheme.typography.displaySmall, color = C.Text)
                        ChoiceRow(listOf(60, 90, 120, 150, 180, 240, 300), limit, { Fmt.mins(it) }) { h.tick(); limit = it }
                        Text("MyOS needs usage access to read this. You'll be asked at the end.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    }
                    Step.DAILY -> {
                        Text("Only for small habits without their own section. Weigh-ins, workouts, runs, food and sleep are tracked separately.",
                            style = MaterialTheme.typography.bodySmall, color = C.Text3)
                        VCard {
                            FormLabel("Your own")
                            customs.forEach { t ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(t, style = MaterialTheme.typography.titleSmall, color = C.Text, modifier = Modifier.weight(1f))
                                    Text("Remove", style = MaterialTheme.typography.labelMedium, color = C.Text3, modifier = Modifier.clickable { h.reject(); customs.remove(t) })
                                }
                            }
                            val ideas = extraIdeas.filter { it !in customs }
                            if (ideas.isNotEmpty()) ChoiceRow(ideas, null, { "+ $it" }) { h.tick(); customs.add(it) }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Field("Add a goal", custom, { custom = it }, Modifier.weight(1f), placeholder = "Floss")
                                Text("Add", style = MaterialTheme.typography.labelLarge, color = if (custom.isBlank()) C.Text3 else C.Accent,
                                    modifier = Modifier.clickable(enabled = custom.isNotBlank()) { h.confirm(); customs.add(custom.trim()); custom = "" })
                            }
                        }
                    }
                    Step.REMINDERS -> {
                        if (wantsMorning) ReminderSetup("Morning: weigh in and see your goals", "Weigh in, then your next checkpoint, today's calories and your habits.", morning) { morning = it }
                        if (wantsNight) {
                            ReminderSetup("Night: the 20-second review", "How the day went, today in numbers, and tomorrow's plan.", night) { night = it }
                            VCard { ToggleRow("Nag until it's done", "Again 30 and 60 minutes after the night reminder", nag) { nag = it } }
                        }
                    }
                    Step.CONNECT -> {
                        if (wantsMorning || wantsNight) ConnectRow("Notifications", "For the morning and night reminders", Reminders.canNotify(context)) {
                            if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        if ((wantsMorning || wantsNight) && !Reminders.exactAllowed(context)) ConnectRow("Exact alarms", "So reminders come on the minute", false) { Reminders.openExactAlarmSettings(context) }
                        if (vm.healthStatus == HealthSync.Status.AVAILABLE && (Focus.BODY in focus || Focus.SLEEP in focus || Focus.RUNNING in focus))
                            ConnectRow("Health Connect", "Weight, body fat, sleep and runs from Samsung Health or your watch",
                                vm.healthGranted.intersect(HealthSync.PERMISSIONS).isNotEmpty()) { connect() }
                        if (Focus.SCREEN in focus) ConnectRow("Usage access", "Find MyOS and allow \"Permit usage access\"", ScreenTime.hasAccess(context)) { ScreenTime.openSettings(context) }
                        Text("You can do all of this later in Settings.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
        // buttons
        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (at > 0) SecondaryButton("Back", Modifier.weight(1f)) { h.tick(); at-- }
            val last = at >= steps.lastIndex
            val ok = when (step) {
                Step.FOCUS -> focus.isNotEmpty()
                Step.BODY -> body.plan() != null
                Step.PROFILE -> profileDraft.value() != null
                else -> true
            }
            PrimaryButton(if (last) "Start" else "Next", Modifier.weight(if (at > 0) 2f else 1f), enabled = ok) {
                if (last) { h.heavy(); finish() } else { h.tick(); at++ }
            }
        }
        if (step == Step.BODY) Text("Skip the body goal", style = MaterialTheme.typography.labelMedium, color = C.Text3,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).clickable { focus.remove(Focus.BODY) })
    }
}

@Composable
private fun ReminderSetup(title: String, sub: String, r: Ritual, onChange: (Ritual) -> Unit) {
    VCard(accent = C.Accent) {
        ToggleRow(title, sub, r.enabled) { onChange(r.copy(enabled = it)) }
        if (r.enabled) TimeSetter("Time", r.minuteOfDay) { onChange(Ritual(true, it)) }
    }
}

@Composable
private fun ConnectRow(title: String, sub: String, done: Boolean, onClick: () -> Unit) {
    VCard(onClick = if (done) null else onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
            Spacer(Modifier.width(10.dp))
            if (done) Pill("Done", C.Good) else Pill("Allow", C.Accent)
        }
    }
}
