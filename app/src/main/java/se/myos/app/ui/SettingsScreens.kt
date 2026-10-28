package se.myos.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.Route
import se.myos.app.data.BodyMode
import se.myos.app.data.Ritual
import se.myos.app.data.RunGoal
import se.myos.app.data.SleepTarget
import se.myos.app.health.HealthSync
import se.myos.app.logic.Fmt
import se.myos.app.notify.Reminders
import java.text.DateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Date

@Composable
fun ToggleRow(title: String, sub: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    val h = LocalHaptics.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = C.Text)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
        Switch(on, { h.tick(); onChange(it) }, colors = SwitchDefaults.colors(checkedTrackColor = C.Accent))
    }
}

/** HH:MM field that saves on "Set". */
@Composable
fun TimeSetter(label: String, minute: Int, onSet: (Int) -> Unit) {
    AutoField(label, Fmt.clock(minute), Fmt::parseClock, { it != minute }, onSet, placeholder = "08:30")
}

/**
 * A text field that saves itself shortly after you stop typing, like the rest of Settings.
 * Invalid input is shown in red and never saved.
 */
@Composable
fun <T> AutoField(
    label: String, initial: String, parse: (String) -> T?, changed: (T) -> Boolean, onSave: (T) -> Unit,
    modifier: Modifier = Modifier, suffix: String? = null, number: Boolean = false, placeholder: String? = null,
) {
    var text by remember(initial) { mutableStateOf(initial) }
    val h = LocalHaptics.current
    val parsed = parse(text)
    LaunchedEffect(text) {
        kotlinx.coroutines.delay(700)
        if (parsed != null && changed(parsed)) { h.tick(); onSave(parsed) }
    }
    Column(modifier) {
        Field(label, text, { text = it }, suffix = suffix, number = number, placeholder = placeholder)
        if (parsed == null && text.isNotBlank()) Text(if (number) "Type a number" else "Use HH:MM", style = MaterialTheme.typography.labelSmall, color = C.Bad)
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val connect = LocalConnect.current
    val connectExtras = LocalConnectExtras.current
    val d = vm.data
    val s = d.settings
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) vm.message = "Notifications are blocked. Allow them in Android settings → Apps → MyOS."
    }
    fun askNotif() { if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) notif.launch(Manifest.permission.POST_NOTIFICATIONS) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", onBack = { vm.pop() })
        ScreenList(bottom = 40.dp) {
            item {
                VCard {
                    AutoField("Your name", s.name, { it.trim() }, { it != vm.data.settings.name }, { vm.saveSettings(vm.data.settings.copy(name = it)) })
                    ToggleRow("Haptics", "Taps when you tick, save and switch", s.haptics) { vm.saveSettings(s.copy(haptics = it)) }
                }
            }

            // ---------- plan ----------
            item { SectionTitle("Your plan") }
            item {
                val days = DayOfWeek.values().filter { s.schedule[it]?.let { p -> p.train || p.run } == true }
                LinkCard("Weekly schedule", if (days.isEmpty()) "Pick the days you train and run" else days.joinToString(" · ") { day ->
                    val p = s.schedule[day]!!
                    Fmt.dayName(day).take(3) + " " + listOfNotNull(if (p.train) "train" else null, if (p.run) "run" else null).joinToString("+")
                }, C.Muscle) { vm.push(Route.Schedule) }
            }
            if (s.showHabits) item {
                LinkCard("Daily habits", d.dailyGoals.filter { it.active }.size.let { "$it active · shown on Today and in the morning reminder" }, C.Accent) { vm.push(Route.DailyGoals) }
            }
            item {
                LinkCard("Body goal", d.bodyGoal?.let { g ->
                    if (g.mode == BodyMode.WEIGHT) "${Fmt.one(g.startWeight)} → ${Fmt.one(g.goalWeight)} kg by ${Fmt.date(g.endDate)}"
                    else "${Fmt.one(g.startBodyFat)} → ${Fmt.one(g.goalBodyFat)}% body fat by ${Fmt.date(g.endDate)} · ${g.pace.label.lowercase()}"
                } ?: "Not set", C.Weight) { vm.push(Route.BodyGoalEdit) }
            }
            item { LinkCard("Running goal", d.runGoal?.let { "5k ${Fmt.duration(it.goal5k)} · 10k ${Fmt.duration(it.goal10k)} by ${Fmt.date(it.targetDate)}" } ?: "Not set", C.Run) { vm.push(Route.RunGoalEdit) } }
            item {
                val p = d.profile
                LinkCard("About you", if (p.set) "${p.sex.label}, ${p.age}, ${Fmt.one(p.heightCm).removeSuffix(".0")} cm · ${p.activity.label.lowercase()} · ${p.experience.label.lowercase()}"
                    else "Height, age and activity for accurate calories", C.Food) { vm.push(Route.Profile) }
            }
            item { LinkCard("Food targets", "${se.myos.app.logic.Nutrition.kcal(d.nutrition.kcal.toDouble())} cal · ${d.nutrition.protein} g protein a day" + if (s.autoNutrition && d.bodyGoal != null) " · follows your plan" else "", C.Food) { vm.push(Route.Nutrition) } }
            item { SleepTargetEditor(vm) }

            // ---------- reminders ----------
            item { SectionTitle("Hard reminders") }
            item {
                VCard(accent = C.Accent) {
                    ToggleRow("Morning: weigh in and see your goals", if (s.morning.enabled) "Every day at ${Fmt.clock(s.morning.minuteOfDay)}" else "Off", s.morning.enabled) {
                        vm.saveSettings(s.copy(morning = s.morning.copy(enabled = it))); if (it) askNotif()
                    }
                    if (s.morning.enabled) TimeSetter("Time", s.morning.minuteOfDay) { vm.saveSettings(vm.data.settings.copy(morning = Ritual(true, it))) }
                    Hairline()
                    ToggleRow("Night: plot the day and plan tomorrow", if (s.night.enabled) "Every day at ${Fmt.clock(s.night.minuteOfDay)}" else "Off", s.night.enabled) {
                        vm.saveSettings(s.copy(night = s.night.copy(enabled = it))); if (it) askNotif()
                    }
                    if (s.night.enabled) {
                        TimeSetter("Time", s.night.minuteOfDay) { vm.saveSettings(vm.data.settings.copy(night = Ritual(true, it))) }
                        ToggleRow("Nag until it's done", "Again 30 and 60 minutes later if you haven't reviewed", s.nag) { vm.saveSettings(s.copy(nag = it)) }
                    }
                    Text("Both ring like an alarm and stay in the notification shade until you open them. The night one goes away when the review is saved.",
                        style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    Hairline()
                    ReminderStatus(vm, onAskNotif = { askNotif() })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Show now", Modifier.weight(1f)) {
                            if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) askNotif()
                            else {
                                val why = Reminders.test(context, d)
                                vm.message = why?.let { "$it Opening settings…" } ?: "Test sent. It should pop up now."
                                if (why != null) Reminders.openSettings(context)
                            }
                        }
                        SecondaryButton("Notification settings", Modifier.weight(1f)) { Reminders.openSettings(context) }
                    }
                }
            }

            // ---------- health ----------
            item { SectionTitle("What MyOS tracks") }
            item {
                VCard {
                    ToggleRow("Body", "Weigh-ins, body composition and a body goal", s.showBody) { vm.saveSettings(s.copy(showBody = it)) }
                    ToggleRow("Food", "Calories and macros, barcode scanner", s.showFood) { vm.saveSettings(s.copy(showFood = it)) }
                    ToggleRow("Sleep", "Nightly score out of 100", s.showSleep) { vm.saveSettings(s.copy(showSleep = it)) }
                    ToggleRow("Training", "Workout logger with routines and progression", s.showTraining) { vm.saveSettings(s.copy(showTraining = it)) }
                    ToggleRow("Running", "Runs and a month-by-month plan", s.showRunning) { vm.saveSettings(s.copy(showRunning = it)) }
                    ToggleRow("Screen time", "Daily phone use against your limit", s.showScreen) { vm.saveSettings(s.copy(showScreen = it)); vm.refreshScreenTime() }
                    ToggleRow("Daily habits", "Small things to tick off each day, with a streak", s.showHabits) { vm.saveSettings(s.copy(showHabits = it)) }
                    val lvl = se.myos.app.logic.Modules.level(s)
                    Text(when (lvl) {
                        1 -> "Level 1: MyOS shows only this. Everything else is hidden until you switch it on."
                        2 -> "Level 2: what you track shows up together on Today, in the + menu and in the night review."
                        else -> "Level 3: the Plan Engine is on. Your body goal, calories and training week are linked, and coach notes explain the numbers."
                    }, style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
            }
            item {
                VCard(accent = C.Weight) {
                    Text("Health Connect", style = MaterialTheme.typography.titleSmall, color = C.Text)
                    when (vm.healthStatus) {
                        HealthSync.Status.UNAVAILABLE -> Text("Not available on this phone. On Android 14+ it is built in; older phones can install it from the Play Store.", style = MaterialTheme.typography.bodySmall, color = C.Text2)
                        HealthSync.Status.NEEDS_UPDATE -> Text("Health Connect needs an update from the Play Store.", style = MaterialTheme.typography.bodySmall, color = C.Text2)
                        HealthSync.Status.AVAILABLE -> {
                            val n = vm.healthGranted.intersect(HealthSync.PERMISSIONS).size
                            val bg = HealthSync.BACKGROUND in vm.healthGranted
                            val hist = HealthSync.HISTORY in vm.healthGranted
                            Text(if (n == 0) "Not connected." else "Reading $n of ${HealthSync.PERMISSIONS.size} data types" +
                                (if (bg) " · syncs in the background" else " · syncs when you open the app") + (if (hist) " · full history" else ""),
                                style = MaterialTheme.typography.bodySmall, color = C.Text2)
                            Text("Last sync: " + if (d.lastSync == 0L) "never" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(d.lastSync)),
                                style = MaterialTheme.typography.bodySmall, color = C.Text3)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton(if (n == 0) "Connect" else "Permissions", Modifier.weight(1f)) { connect() }
                                SecondaryButton(if (vm.syncing) "Syncing…" else "Sync now", Modifier.weight(1f)) { if (n > 0) vm.sync() else connect() }
                            }
                            if (n > 0 && (!bg || !hist)) SecondaryButton("Allow background sync and history", Modifier.fillMaxWidth()) { connectExtras() }
                            if (d.syncReport.isNotBlank()) Text("Last result: ${d.syncReport}", style = MaterialTheme.typography.bodySmall, color = C.Text2)
                        }
                    }
                    Text("In Samsung Health: ⋮ → Settings → Health Connect, and allow weight, body composition, sleep and exercise. Samsung doesn't share muscle mass, so MyOS estimates it from each body-fat reading, calibrated to the last watch number you typed in. Values you type are never overwritten.",
                        style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
            }

            // ---------- data ----------
            item { SectionTitle("Your data") }
            item {
                LinkCard("Run setup again", "Pick what to track and set the plan again. Logged data is kept.", C.Accent) {
                    vm.saveSettings(s.copy(onboarded = false)); vm.stack.clear()
                }
            }
            item {
                VCard {
                    Text("Backup", style = MaterialTheme.typography.titleSmall, color = C.Text)
                    Text("Your data lives on this phone and is also backed up automatically to your Google account by Android (about once a day while charging on Wi-Fi). " +
                        "On Android 12+ the backup is end-to-end encrypted with your screen lock, so only your phone can read it. It doesn't use your Drive storage.",
                        style = MaterialTheme.typography.bodySmall, color = C.Text2)
                    Text("New phone: sign in with the same Google account, restore from backup during setup, then install MyOS. " +
                        "Check it's on in Android Settings → Google → Backup. The food databases are downloaded again rather than backed up.",
                        style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    SecondaryButton("Export everything as CSV", Modifier.fillMaxWidth()) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "MyOS export"); putExtra(Intent.EXTRA_TEXT, vm.csv())
                        }
                        context.startActivity(Intent.createChooser(send, "Export"))
                    }
                }
            }
        }
    }
}

@Composable
fun SleepTargetEditor(vm: AppViewModel) {
    val t = vm.data.sleepTarget
    // Saves as you go: tap an hours chip, or type a time and it saves when you stop typing.
    VCard(accent = C.Sleep) {
        Text("Sleep target", style = MaterialTheme.typography.titleSmall, color = C.Text)
        ChoiceRow(listOf(6.5, 7.0, 7.5, 8.0, 8.5, 9.0), t.hours, { Fmt.one(it).removeSuffix(".0") + " h" }, { C.Sleep }) {
            vm.saveSleepTarget(vm.data.sleepTarget.copy(hours = it))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AutoField("Asleep by", Fmt.clock(t.bedMin), Fmt::parseClock, { it != vm.data.sleepTarget.bedMin },
                { vm.saveSleepTarget(vm.data.sleepTarget.copy(bedMin = it)) }, Modifier.weight(1f))
            AutoField("Up at", Fmt.clock(t.wakeMin), Fmt::parseClock, { it != vm.data.sleepTarget.wakeMin },
                { vm.saveSleepTarget(vm.data.sleepTarget.copy(wakeMin = it)) }, Modifier.weight(1f))
        }
    }
}

/** Running goal. How often you run comes from the weekly schedule. */
@Composable
fun RunGoalEditor(vm: AppViewModel, standalone: Boolean = false) {
    val g = vm.data.runGoal
    var editing by remember { mutableStateOf(standalone) }
    var s5 by remember(g) { mutableStateOf(g?.let { Fmt.duration(it.start5k) } ?: "30:00") }
    var s10 by remember(g) { mutableStateOf(g?.let { Fmt.duration(it.start10k) } ?: "65:00") }
    var g5 by remember(g) { mutableStateOf(g?.let { Fmt.duration(it.goal5k) } ?: "25:00") }
    var g10 by remember(g) { mutableStateOf(g?.let { Fmt.duration(it.goal10k) } ?: "55:00") }
    var start by remember(g) { mutableStateOf(g?.startDate ?: LocalDate.now()) }
    var target by remember(g) { mutableStateOf(g?.targetDate ?: LocalDate.now().plusMonths(6)) }
    val runDays = DayOfWeek.values().filter { vm.data.settings.schedule[it]?.run == true }
    VCard(accent = C.Run) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Running goal", style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text(g?.let { "5k ${Fmt.duration(it.goal5k)} · 10k ${Fmt.duration(it.goal10k)} by ${Fmt.date(it.targetDate)}" } ?: "None set", style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
            if (!standalone) TextButton(onClick = { editing = !editing }) { Text(if (editing) "Close" else if (g == null) "Set" else "Edit") }
        }
        if (editing) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("5k now", s5, { s5 = it }, Modifier.weight(1f)); Field("5k goal", g5, { g5 = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("10k now", s10, { s10 = it }, Modifier.weight(1f)); Field("10k goal", g10, { g10 = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) { DateField("From", start) { start = it } }
                Column(Modifier.weight(1f)) { DateField("Goal date", target) { target = it } }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (runDays.isEmpty()) "No run days in your schedule yet." else "Run days: " + runDays.joinToString(", ") { Fmt.dayName(it).take(3) },
                    style = MaterialTheme.typography.bodySmall, color = C.Text2, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.push(Route.Schedule) }) { Text("Schedule", color = C.Accent) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (g != null) SecondaryButton("Remove", Modifier.weight(1f)) { vm.saveRunGoal(null); editing = standalone; if (standalone) vm.pop() }
                PrimaryButton("Save", Modifier.weight(1f), color = C.Run) {
                    val t = listOf(s5, s10, g5, g10).map { Fmt.parseDuration(it) }
                    if (t.any { it == null } || !target.isAfter(start)) vm.message = "Times as mm:ss, and the goal date after the start."
                    else {
                        vm.saveRunGoal(RunGoal(t[0]!!, t[1]!!, t[2]!!, t[3]!!, start, target, runDays.size.coerceAtLeast(1), runDays.firstOrNull() ?: DayOfWeek.SATURDAY))
                        editing = standalone; vm.message = "Running goal saved."; if (standalone) vm.pop()
                    }
                }
            }
        }
    }
}

@Composable
fun LinkCard(title: String, sub: String, color: Color, onClick: () -> Unit) {
    VCard(accent = color, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = C.Text3)
        }
    }
}

/** An editor on its own page. */
@Composable
fun GoalEditPage(vm: AppViewModel, title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title, onBack = { vm.pop() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) { content() }
    }
}


/** Everything that can stop a reminder, checked live, plus when they last went off and a real 1-minute test alarm. */
@Composable
private fun ReminderStatus(vm: AppViewModel, onAskNotif: () -> Unit) {
    val context = LocalContext.current
    val d = vm.data
    val s = d.settings
    val tick = vm.resumeTick
    var testSet by remember { mutableStateOf(false) }
    val notifOk = remember(tick) { Reminders.canNotify(context) && androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val channelOk = remember(tick) { Reminders.channelOn(context) }
    val exactOk = remember(tick) { Reminders.exactAllowed(context) }
    val batteryOk = remember(tick) { Reminders.batteryUnrestricted(context) }
    val fmt = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", java.util.Locale.ENGLISH)
    fun last(k: Reminders.Kind) = Reminders.lastFired(context, k)?.format(fmt) ?: "not yet"

    Text("Status", style = MaterialTheme.typography.titleSmall, color = C.Text)
    StatusRow("Notifications allowed", notifOk, "Allow") { if (!Reminders.canNotify(context)) onAskNotif() else Reminders.openSettings(context) }
    StatusRow("Reminder channel on", channelOk, "Turn on") { Reminders.openSettings(context) }
    StatusRow("Exact alarms (on the minute)", exactOk, "Allow") { Reminders.openExactAlarmSettings(context) }
    StatusRow("Battery: not restricted", batteryOk, "Fix") { Reminders.requestBatteryUnrestricted(context) }
    if (!batteryOk) Text("Samsung can put MyOS to sleep and swallow the alarm. Tap Fix and choose Allow (or Battery → Unrestricted).",
        style = MaterialTheme.typography.bodySmall, color = C.Ok)
    if (!s.onboarded) Text("Reminders start once setup is finished.", style = MaterialTheme.typography.bodySmall, color = C.Ok)
    Text(buildString {
        if (s.morning.enabled) append("Next morning: ${Reminders.nextMorning(d).format(fmt)} · last went off: ${last(Reminders.Kind.MORNING)}\n")
        if (s.night.enabled) append("Next night: ${Reminders.nextNight(d).format(fmt)} · last went off: ${last(Reminders.Kind.NIGHT)}\n")
        append("Test alarm last went off: ${last(Reminders.Kind.TEST)}")
    }, style = MaterialTheme.typography.bodySmall, color = C.Text2)
    SecondaryButton(if (testSet) "Test alarm set: lock the phone and wait a minute" else "Test the real alarm in 1 minute", Modifier.fillMaxWidth()) {
        if (!Reminders.canNotify(context)) onAskNotif()
        else { Reminders.scheduleTest(context); testSet = true; vm.message = "Test alarm set for about a minute from now." }
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, fix: String, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (ok) Ic.Ok else Ic.NotOk, if (ok) "OK" else "Needs fixing", tint = if (ok) C.Good else C.Bad, modifier = Modifier.padding(end = 8.dp).size(18.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = C.Text, modifier = Modifier.weight(1f))
        if (!ok) TextButton(onClick = onFix) { Text(fix) }
    }
}
