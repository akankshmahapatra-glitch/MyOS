# MyOS: instructions and file guide

What this project is, how to build and work on it, and what every file does. Hand this to any developer or AI working on the code. README.md describes the features; this file describes the code.

## Contents

1. [What MyOS is](#1-what-myos-is)
2. [Build and run](#2-build-and-run)
3. [How to work on it](#3-how-to-work-on-it)
4. [Rules for changes](#4-rules-for-changes)
5. [Project layout](#5-project-layout)
6. [Build and project files](#6-build-and-project-files)
7. [App resources](#7-app-resources)
8. [Kotlin code: what each file does](#8-kotlin-code-what-each-file-does)
   - [App entry and state](#81-app-entry-and-state)
   - [data/](#82-data)
   - [logic/](#83-logic)
   - [health/](#84-health)
   - [food/](#85-food)
   - [notify/](#86-notify)
   - [calendar/](#87-calendar)
   - [ui/](#88-ui)
   - [training/](#89-training)
9. [Where to change common things](#9-where-to-change-common-things)

---

## 1. What MyOS is

An Android app (Kotlin, Jetpack Compose, Material 3) that combines body composition, food, sleep, training, running, screen time and daily habits in one place. Each part is a "module" you can turn on or off; the app only shows what's on.

- Package: `se.myos.app`
- minSdk 26, targetSdk 35, compileSdk 36, Java/Kotlin target 17
- Kotlin 2.0.21, Android Gradle Plugin 8.11.1, Gradle 8.14.3, Compose BOM 2024.12.01
- All data is stored on the phone as JSON (no server, no account). Health data comes in read-only from Health Connect.

## 2. Build and run

**In Android Studio:** File → Open → this folder → Trust project. Wait for Gradle sync, then press Run with a phone or emulator selected.

**From a terminal:**
```bash
chmod +x gradlew            # once, if the file lost its executable flag
./gradlew assembleDebug     # APK ends up in app/build/outputs/apk/debug/
./gradlew installDebug      # builds and installs on a connected phone
```
If Gradle can't find Java, point it at the JDK bundled with Android Studio, e.g. `export JAVA_HOME="$HOME/android-studio/jbr"`.

**On GitHub:** every push runs `.github/workflows/build.yml`, which builds the app and attaches the debug APK to the run (Actions tab → the run → Artifacts).

**Live view:** run on a phone over Wi-Fi (Device dropdown → Pair Devices Using Wi-Fi), watch it in View → Tool Windows → Running Devices, and keep Live Edit on so UI edits appear without reinstalling.

## 3. How to work on it

- `main` must always build. Work on a branch (`claude/...` for the cloud assistant, `local/...` for an AI or person on the computer).
- Pull before starting, commit small steps, push, and merge into `main` only after the GitHub build is green.
- Only one person or AI edits the same files at a time.
- After a change, build (`./gradlew assembleDebug`) and fix every error before handing it over.

## 4. Rules for changes

- **Don't change business logic, data formats, sync, alarms or plan-engine maths** when working on the look. Visual changes go in `ui/` and `training/ui/`.
- **Saved data must stay readable.** Adding a field to a model means giving it a default and reading it with `opt...` in the matching `Storage.kt`. Never rename a saved key or an exercise id.
- **Colours come only from `ui/Theme.kt`** (`C.Accent` mint-teal, `C.Train`, `C.Sleep`, `C.Goal`, `C.Food`, `C.Weight`, `C.Run`, `C.Screen`, food's `C.Protein`/`C.Carbs`/`C.FatMacro` and meal colours, plus neutrals). No hard-coded hex values in screens, no gradients with two hues, no emoji in the interface.
- **Modules decide visibility.** Ask `logic/Modules.kt` whether something is on rather than checking settings by hand.

## 5. Project layout

```
MyOS/
├─ .github/workflows/build.yml     GitHub build
├─ build.gradle.kts, settings.gradle.kts, gradle.properties, gradlew, gradle/
├─ README.md                       features and design
├─ INSTRUCTIONS.md                 this file
├─ licenses/                       font licence
└─ app/
   ├─ build.gradle.kts             app settings and libraries
   └─ src/main/
      ├─ AndroidManifest.xml
      ├─ res/                      fonts, icons, colours, backup rules
      └─ java/se/myos/app/
         ├─ MainActivity.kt, AppViewModel.kt, PrivacyActivity.kt
         ├─ data/       models, saving, starting data
         ├─ logic/      calculations (plan engine, calories, scores, goals)
         ├─ health/     Health Connect and screen time
         ├─ food/       food databases and barcode scanner
         ├─ notify/     morning and night reminders
         ├─ calendar/   phone calendar access
         ├─ ui/         every screen except training, plus theme and shared components
         └─ training/   the workout logger: its own data, logic and screens
```

## 6. Build and project files

| File | What it does |
|---|---|
| `settings.gradle.kts` | Names the project, lists the `app` module and where libraries are downloaded from. |
| `build.gradle.kts` | Plugin versions for the whole project (Android, Kotlin, Compose). |
| `app/build.gradle.kts` | The app itself: SDK versions, app id, version number and every library (Compose, Health Connect, WorkManager, ML Kit scanner...). |
| `gradle.properties` | Gradle settings (memory, AndroidX). |
| `gradlew`, `gradlew.bat`, `gradle/wrapper/` | The Gradle wrapper: downloads the right Gradle version so everyone builds the same way. |
| `.gitignore` | Keeps build output and machine-specific files out of git. |
| `.gitattributes` | Fixes line endings so `gradlew` keeps working. |
| `.github/workflows/build.yml` | Builds the app on GitHub on every push and attaches the APK. |
| `README.md` | Feature and design description. |
| `docs/VISUALS_PLAN.md` | Plan (not built yet) for front/back SVG muscle maps and per-exercise how-to visuals, with sources and licences. |
| `licenses/PlusJakartaSans-OFL.txt` | Licence for the bundled font. |

## 7. App resources

| File | What it does |
|---|---|
| `AndroidManifest.xml` | Permissions (Health Connect reading, exact alarms, notifications, usage stats, internet for the food databases), the activities, the reminder and boot receivers, and backup settings. |
| `res/font/jakarta_500/600/700/800.ttf` | Plus Jakarta Sans, the app's only font. |
| `res/drawable/ic_launcher_foreground.xml` | The launcher icon: a mint-teal pulse line. |
| `res/drawable/ic_stat_review.xml` | The small white icon shown in notifications. |
| `res/mipmap-anydpi-v26/ic_launcher.xml` | Puts the launcher icon together (black background plus foreground). |
| `res/values/colors.xml` | Window and launcher background colours (black). |
| `res/values/strings.xml` | The app name (all other text is in the Kotlin code). |
| `res/values/themes.xml` | The base window theme (dark, no action bar) used before Compose draws. |
| `res/xml/backup_rules.xml`, `data_extraction_rules.xml` | Which files Android's automatic backup includes. |

## 8. Kotlin code: what each file does

All paths below are under `app/src/main/java/se/myos/app/`.

### 8.1 App entry and state

| File | What it does |
|---|---|
| `MainActivity.kt` | Starts the app, sets up the theme and Health Connect permission launchers, starts and stops the once-a-minute screen-time refresh when the app opens and closes. |
| `AppViewModel.kt` | The app's central state: holds all data, the current tab and page stack (`Tab`, `HealthTab`, `Route`), and every action that changes data (save weigh-in, log food, toggle a habit, sync Health Connect, turn modules on...). Saves to disk after each change. |
| `PrivacyActivity.kt` | The privacy-policy page Health Connect opens from its permission screen. |

### 8.2 data/

| File | What it does |
|---|---|
| `data/Models.kt` | Every data type: settings, profile, weigh-ins, sleep, runs, food entries, body goal, daily goals and day logs, schedule, tasks and areas. |
| `data/Storage.kt` | Reads and writes everything (except training) as one JSON file. A broken file is renamed, never overwritten. Holds the migrations for older saved data. |
| `data/Seed.kt` | Starting data for a new user: default areas, habit ideas and settings. |

### 8.3 logic/

Pure calculations with no UI. Safe to unit-test.

| File | What it does |
|---|---|
| `logic/BodyPlan.kt` | The Plan Engine: calories burned (resting burn × activity + training), the daily calorie target, the pace and finish date for a body goal, and the checkpoints along the way. |
| `logic/Coach.kt` | Keeps the body plan, training week and calorie targets in step (works out the training week from the schedule). |
| `logic/Insights.kt` | Turns the Plan Engine's working into readable "coach notes" and the burn breakdown. |
| `logic/Bridges.kt` | Decides when to show one quiet card suggesting another module, based on what you've logged. |
| `logic/Modules.kt` | Which modules are on, the level (1, 2 or 3) that follows, and helpers every screen uses to decide what to show. |
| `logic/Daily.kt` | Today's goals (weigh in, workout, run, screen limit, bedtime, your own habits) and whether each is done. |
| `logic/Scores.kt` | Goal progress bars and scores: body goal progress (muscle is not part of the goal) and the sleep score (duration 50, timing/lateness 25, consistency 25; see `sleepBreakdown`). |
| `logic/Nutrition.kt` | Food totals (calories, protein, carbs, fat) and targets. |
| `logic/WeekPlan.kt` | Matches the workouts you actually did against the planned week, so moving a session doesn't break the plan. |
| `logic/WeekSummary.kt` | Everything the weekly review shows for one Monday to Sunday week. |
| `logic/RunPlan.kt` | Month-by-month running targets from your running goal. |
| `logic/Plan.kt` | Helpers for tasks, habits, progress and screen time (due dates, repeats, progress share). |
| `logic/Fuzzy.kt` | Typo-tolerant food search (ignores accents, matches word starts, forgives swapped letters). |
| `logic/Format.kt` | Number, date, time and duration formatting (`Fmt`) and week helpers (`Week`). |

### 8.4 health/

| File | What it does |
|---|---|
| `health/HealthSync.kt` | Reads weight, body fat, sleep and runs from Health Connect (Samsung Health and Galaxy Watch data reach it through Health Connect). Read-only. |
| `health/Merge.kt` | Folds a Health Connect read into the app's data, estimates muscle when only body fat is measured, and writes the "New from Health Connect" messages. |
| `health/SyncWorker.kt` | Background sync about once an hour while the app is closed (only if background reading was allowed). |
| `health/ScreenTime.kt` | Screen time per day and per app from Android's usage stats (needs Usage access). |

### 8.5 food/

| File | What it does |
|---|---|
| `food/FoodApi.kt` | The food databases: USDA generic foods (downloaded once, searched on the phone), Livsmedelsverket (Swedish), and Open Food Facts for barcodes and branded products. |
| `food/Scanner.kt` | The barcode scanner (Google's ML Kit code scanner; needs no camera permission). |

### 8.6 notify/

| File | What it does |
|---|---|
| `notify/RestTimer.kt` | The rest timer outside the app: a silent countdown notification while resting and an alarm-style alert when the rest is over (exact alarm + `RestTimerReceiver`). Started and stopped by `TrainingViewModel`. |
| `notify/Reminders.kt` | The morning reminder (today's goals) and the night review reminder (repeats 30 and 60 minutes later until done), a 1-minute test alarm, last-fired times and battery or channel checks. Also the receivers that reschedule alarms after a reboot, an app update or a time-zone change. |

### 8.7 calendar/

| File | What it does |
|---|---|
| `calendar/CalendarRepo.kt` | Reads the phone's calendars (Google Calendar included) and writes time blocks for scheduled tasks. |

### 8.8 ui/

Screens and shared building blocks.

**Theme and building blocks**

| File | What it does |
|---|---|
| `ui/Theme.kt` | All colours (`C`), the one-hue gradients (`grad`, `gradColors`), typography (`T`, Plus Jakarta Sans, tabular numbers via `num()`), haptics and the Material theme. Change colours here only. |
| `ui/Glass.kt` | Card surface (`glass()`), plain background, dashed outline for empty states, `IconBadge` (grey circle, icon in the section colour), the icon set `Ic` and `HeaderBar`. |
| `ui/Components.kt` | Shared pieces: cards (`VCard`), the scrolling page list, tiles, progress bars and rings, pills and chips, `Segmented` tabs, buttons, empty states, `PageMeta`, `MonitorRow`. |
| `ui/Motion.kt` | Animation helpers (kept short and calm), `FitText` (shrinks text to fit), card headers, the top-fade on scrolling lists, small chips. |
| `ui/Charts.kt` | Line charts over dates with goal lines and tap-to-read, and the score bars. |

**Screens**

| File | What it does |
|---|---|
| `ui/App.kt` | The app shell: bottom navigation, the + button and its quick-log sheet, page routing, `TabHeader` (the big title at the top of each tab), and `startToday` (starts today's workout). |
| `ui/TodayScreen.kt` | The home screen: greeting and date, Health Connect news, quick weigh-in, week strip, today's session or run, the rings, food and goals tiles, and habits. |
| `ui/HealthScreen.kt` | The Track tab: the coloured sub-tabs (Body, Food, Sleep, Run, Screen, Habits) and which section shows. |
| `ui/BodyScreen.kt` | Track → Body: body chart with filters, the plan card and checkpoints, muscle as something to monitor, coach notes. |
| `ui/BodyGoalUi.kt` | The body-goal planner (aim, pace, deadline, energy and training cards, plan preview), shared by the page and the setup. |
| `ui/FoodScreens.kt` | Track → Food: the day's calorie bar by meal, macros, the food diary, food search and barcode adding, amount picker, custom foods and nutrition targets. |
| `ui/SleepScreen.kt` | Track → Sleep: nights, length and bedtime against your target. |
| `ui/RunScreen.kt` | Track → Run: runs, the monthly running plan and progress towards your goal. |
| `ui/ScreenSection.kt` | Track → Screen: today against your limit, the last two weeks and top apps. |
| `ui/HabitsSection.kt` | Track → Habits: today's checklist, the last 7 days you can tick, ideas to add. |
| `ui/Review.kt` | The Review tab (week summary, week dots, coach notes) and the 20-second night review. |
| `ui/CoachUi.kt` | Coach notes card, the "how your calories are worked out" card, and the module-suggestion card. |
| `ui/Dialogs.kt` | Dialogs for adding or editing a weigh-in, a night of sleep and a run, plus a date field. |
| `ui/ScheduleGoals.kt` | The weekly schedule (which days train or run) and the daily habits editor. |
| `ui/SettingsScreens.kt` | Settings: modules, reminders and their status, sleep and running goals, backup info, plus reusable auto-saving fields. |
| `ui/ProfileUi.kt` | Profile editor (sex, birth year, height, activity), shared by settings and setup. |
| `ui/Setup.kt` | First-run setup: what you want MyOS for, then only the steps those modules need. |

### 8.9 training/

The workout logger. It started as a separate app, so it has its own data, logic and screens, and its own `C` and `G` in `training/ui/Theme.kt` that point at the main theme (training's accent is orange).

| File | What it does |
|---|---|
| `training/TrainingViewModel.kt` | Training state: routines, the active workout, history, its own page stack, and actions (start, log a set, finish, edit routines). |
| `training/data/Models.kt` | Training data types: exercises, muscles, equipment, rep goals, routines, sets and workouts. |
| `training/data/Library.kt` | The built-in exercise library (loaded from code; only custom exercises are saved). Never rename an id. |
| `training/data/Seed.kt` | The starting 4-day program for first launch. |
| `training/data/Storage.kt` | Saves training data as its own JSON file. |
| `training/logic/Progression.kt` | What to do this session: suggested weight and reps from last time and your rep goal. |
| `training/logic/Stats.kt` | Personal records, volume and sets per muscle per week. |
| `training/logic/Format.kt` | Training number, time, volume and set formatting. |
| `training/ui/Theme.kt` | Training colours and gradients, mapped to the main theme (orange accent). |
| `training/ui/Components.kt` | Training building blocks: panels, top bar, buttons, pills, chips, exercise avatars. |
| `training/ui/App.kt` | Training's full-screen pages, its section inside the app and the mini bar for a running workout. |
| `training/ui/TrainScreen.kt` | The Train tab: this week, routines and the start button. |
| `training/ui/WorkoutScreen.kt` | The active workout: logging sets, rest timer, suggestions, plates, and finishing (including workouts logged afterwards). |
| `training/ui/HistoryScreen.kt` | Past workouts and the detail of one workout. |
| `training/ui/ProgressScreen.kt` | Weekly sets per muscle, exercise progress grouped by muscle, and one exercise's history. |
| `training/ui/RoutineEditScreen.kt` | Creating and editing a routine. |
| `training/ui/Pickers.kt` | The exercise picker (search, muscle and equipment filters, custom exercises) and exercise info. |
| `training/ui/BodyMap.kt` | The muscle map that shows which muscles a routine or week hits. |
| `training/ui/Charts.kt` | Training charts: line chart, weekly bar chart, horizontal and segment bars. |

## 9. Where to change common things

| I want to change... | Go to |
|---|---|
| A colour, font or text size | `ui/Theme.kt` |
| How cards, buttons, chips or tabs look | `ui/Components.kt`, `ui/Glass.kt` |
| The home screen | `ui/TodayScreen.kt` |
| The bottom bar or the + menu | `ui/App.kt` |
| A Track section | `ui/BodyScreen.kt`, `FoodScreens.kt`, `SleepScreen.kt`, `RunScreen.kt`, `ScreenSection.kt`, `HabitsSection.kt` |
| The workout logger | `training/ui/` |
| Calorie or body-goal maths | `logic/BodyPlan.kt` |
| What counts as today's goals | `logic/Daily.kt` |
| Reminder times or behaviour | `notify/Reminders.kt` |
| The rest timer alert | `notify/RestTimer.kt` |
| What Health Connect reads | `health/HealthSync.kt`, `health/Merge.kt` |
| A new saved field | the model in `data/Models.kt` and its read/write in `data/Storage.kt` |
| A new library or SDK version | `app/build.gradle.kts` |
