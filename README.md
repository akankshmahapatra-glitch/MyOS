# MyOS: health tracking on Android

MyOS tracks body composition, food, sleep, training, running and screen time. Tasks and projects stay in Notion.

## Build and install
1. In Android Studio, choose **File → Open** and select this `MyOS` folder (the one containing `settings.gradle.kts`).
2. Wait for the Gradle sync. If it asks for **Android SDK Platform 36**, click **Install**.
3. Plug in your phone, select it, and press **Run ▶**.

> This was written without a compiler, so the first build may show an error or two. Paste the error into Claude to fix it.

## Look: black, with one colour per section
- **Canvas and cards are neutral:** pure black (#000000), grey cards (#121212, radius 24), white text and two greys. No tints anywhere in the chrome.
- **Each section has its own colour,** all at a similar brightness: workouts orange (#FF9F45), sleep purple (#A48BFF), habits blue (#5AAEFF), food green (#8BD95A), body pink (#FF8FB8), running coral (#FF6F61), screen time yellow (#FFD25A). A section uses its colour for its icon (the round badge stays grey), its progress (rings, bars, chart lines), its selected tab in Track, and inside its own page for links and buttons. The whole workout logger uses orange.
- **Food has its own chart colours:** protein rose, carbs amber, fat soft blue; breakfast amber, lunch green, dinner purple, snacks pink.
- **The app's own colour is a light mint-teal (#4DE2C3):** the + button, the selected day, the main buttons, the launcher icon.
- **Gradients are quiet and one hue:** a ring or bar goes from a deeper shade to the full colour; Today's session, run, review and weigh-in cards have a soft wash of their colour in one corner. Never two hues in one gradient.
- **Charts with several series** use the section colour plus white and greys (body: weight teal, muscle orange, lean white, fat grey). "Over" and "missed" show in white.
- **Type:** Plus Jakarta Sans throughout, with tabular figures for numbers. Labels are sentence case with no letter-spacing. The page title is big, with a small context line above it. On Today the weekday is in lime italics, the one flourish.
- **Less noise:** Track pages don't repeat the tab's name. Explanations that said the obvious are gone. Numbers don't count up, bars fill quickly (under half a second), and nothing bounces.
- **Icons:** monoline, in round dark buttons. No emoji.

## Levels: use as little or as much as you want
- **Level 1, one module:** MyOS is only that. A training-only setup has no Track tab, no food or body cards, no night review and no reminders, and + starts a workout straight away. Food-only: + opens food search.
- **Level 2, a few modules:** they share one Today screen, the + menu, the Review tab and the 20-second night review, each showing only what you use.
- **Level 3, the Plan Engine:** a body goal plus food and/or training. Calories, training week and deadline are linked, and **coach notes** explain the numbers.
- **Soft bridges:** one quiet card on Today when your own logs suggest a second module (12+ sets for a muscle → track food for protein; 4+ short or late nights → screen time; 10+ days of food → weigh-ins for a measured burn). "Not now" hides it for good.
- Switch modules in Settings → What MyOS tracks, which also shows your level.

## First open: branched setup
Step 1 is "What do you want MyOS for?" (plus an optional name, or **Import my MyOS setup**). After that you only get the steps for what you picked, each with defaults so Next works straight away; the header says how long is left. Training only is two screens: pick, then days a week (3 by default).
1. **What to track:** Body, Food, Sleep, Training, Running, Screen time, Daily habits.
3. **Body goal.**
   - **Body fat & muscle:** pick a target (lose fat to X%, or build muscle to X kg). Goal weight follows from it.
   - **Weight only:** a goal weight with no body-fat or muscle numbers.
   - **Pace:** Realistic or Optimistic. The two are shown side by side with their deadlines, and the checkpoints are generated from the one you pick.
4. **Sleep** target.
5. **Training days**, with the routine for each.
6. **Running:** run days, plus your current and goal 5k and 10k times.
7. **Screen-time limit.**
8. **Daily habits** (only if picked).
9. **Reminder times** (only for modules that use them).
10. **Connect:** only the permissions your modules need.

You can run it again from Settings. Logged data is kept.

## Layout
- **Today**
  - Morning weigh-in in two taps: yesterday's weight pre-filled, nudge it with − / +, Save.
  - A tile grid: sleep (length vs target and bedtime vs target), workouts this week, screen time with a 7-day mini chart, food (calories left plus carbs/protein/fat in grams vs target), and daily goals, plus a streak badge. Numbers count up and bars fill when you open a page.
  - The week with training and run days marked.
  - Today's session: Start workout, or the run with this month's targets.
  - Daily goals.
  - The daily review card in the evening.
  - Body progress.
- **Track:** Body, Food, Sleep, Run and Screen.
  - Body shows the generated plan, with each checkpoint marked hit or missed.
- **Train:** routines, the workout logger (hold a set and drag to reorder it), history and progress.
- **Review** (only the modules you use; tiles line up and never cut off their labels)
  - This week: sessions done vs planned, daily-goal rate, weight change, sleep, screen time.
  - Daily goals, day by day: each circle is the % of that day's daily goals ticked, ✓ = night review done. Tap a day to open it.
  - Past daily reviews.

## Food
- **Scan:** Google's barcode scanner (Play services, no camera permission) reads EAN/UPC codes, even curved or worn ones. Products are looked up in Open Food Facts (millions of products, good coverage of Swedish shops).
- **Search (English or Swedish, typos OK):**
  - Basic foods from USDA FoodData Central (~7,800 generic foods in English, downloaded once, 6.7 MB) and Livsmedelsverket (~2,500, Swedish and English names), searched on the phone, so results are instant and always the same.
  - Packaged products from Open Food Facts (worldwide, Swedish products first). A misspelled search is also sent corrected ("chiken" → "chicken"). If it's busy, there's a Try again button.
- **Your foods:** everything you log is saved, so recent foods and favourites (★) are one tap. Unknown barcode? Type the label once and it's saved with the barcode.
- **Day view (Track → Food):** calories left, a budget bar split into breakfast, lunch, dinner and snacks, each block coloured by its carbs/protein/fat (grey = calories still left), protein/carbs/fat in grams, each meal with "same as yesterday", and the last 7 days against your target.
- **Targets:** calories and protein (carbs and fat optional), with a suggestion from your weight and body plan.
- Searching and looking up barcodes need internet; your saved foods work offline.

## One plan: body, food and training
The body goal, the calorie targets and the training week come from one engine, so they always agree.
- **Calories burned** = resting burn (from lean mass when body fat is known, otherwise from height, age and sex) × daily movement + the workouts in your schedule + runs. After two weeks of weigh-ins and food logs, your real burn (intake minus the energy in your weight change) is measured and blended in.
- **Goal types:** Lose fat (deficit), Build muscle (small surplus), Recomp (about maintenance; suits beginners, people coming back and people with more body fat, slow for trained lean people) and Maintain.
- **Pace:** Optimistic means fewer calories on a cut (or more on a bulk) and more training days and sets. Realistic is steadier.
- **Training more:** on a cut, calories stay fixed, so an extra session burns more and you finish sooner. On a bulk or recomp the extra session is eaten back, so you build muscle a bit faster with the same surplus.
- The Body tab shows when you'll finish at your current week. "Set my week to N training days" fills the schedule.
- Food targets follow the plan (Food → targets), or switch it off and set your own.

## Moved sessions
The training days stay where you planned them. A workout logged on another day ticks off the planned day for that routine: do Monday's chest day on Tuesday and Monday shows "Workout done · done on Tuesday", while Tuesday's leg day stays open.

## The 20-second night review
One tap for how the day went (five faces), tick your habits, glance at "Today in numbers" (filled in from your logs), Done. The Done button stays on screen. Energy, a note and the trend charts are under "More".

## Plan Engine, visible
- **Today (Level 3):** coach notes, e.g. "Day 1 counted for Monday", "Extra session: about 300 calories, about 2 days closer", "Finishing 5 days early".
- **Track → Body:** "What the plan sees" and **How your calories are worked out**: resting burn (Katch-McArdle or Mifflin-St Jeor) × movement + workouts and runs = estimated burn, then the measured burn (or progress bars towards unlocking it: 10 food days and 5 weigh-ins), then your target and the deficit or surplus.
- **Track → Food:** one line under the bar ("Target 2 100 = measured burn 2 650 − 550 deficit"); tap for the full working.
- **Review:** this week's coach notes.

## Workouts logged afterwards
If you type in a past workout quickly, Finish notices (much shorter than the sets could take) and asks for the real day, start time and length. History and the week plan use those.

## Backup
Android Auto Backup saves your data (not the food databases) to your Google account about once a day. On Android 12+ it only runs end-to-end encrypted with your screen lock. Restore on a new phone by restoring from backup during phone setup. CSV export is still in Settings.

## Daily habits
Only for small habits that don't have their own section (water, steps, stretching, reading…). You tick them by hand. Weigh-ins, workouts, runs, food, sleep and screen time are tracked in their own sections.

## Sleep
The sleep score (0–100) has three parts, modelled on how Oura, Fitbit and Garmin build theirs, using what we have (when you fell asleep and woke up):
- **Duration, 50 points:** full marks at your target hours; each hour short costs 12.5 points. More than 1.5 h over the target costs up to 10.
- **Timing, 25 points (lateness):** full marks if you fell asleep within 15 minutes of your target bedtime, falling to 0 at 2.5 h late. Early is fine.
- **Consistency, 25 points:** how close bedtime and wake-up were to your own average of the previous 7 nights (your targets until there are 3 nights). Within 20 minutes is full marks, 2 h off is 0. Regular sleep timing predicts health at least as well as duration (UK Biobank, Windred et al. 2023).

Bands: 85+ great, 70–84 good, 50–69 fair, under 50 poor. The Sleep page shows last night as a ring with the three parts, and a "When you slept" chart of the last 14 nights against your target window.

## Workout logger extras
- **Rest timer outside the app:** while you rest, a silent countdown sits in the notification shade and on the lock screen; when the rest is over, an alarm-style notification (sound and vibration) tells you which set is next, even if the phone is locked or you're in another app.
- **Progression set by set:** if your sets use different weights (ramping up, pyramids, back-off sets), each set is compared with the same set last time and progresses on its own, instead of everything being judged by the heaviest set. The exercise page shows a "Set by set" chart and the change per set (+2.5 kg, +1 rep) in the history, plus an "Avg set 1RM" line.
- **Notes for next time:** each exercise can have a pinned note (seat height, grip, a niggle), shown in every workout and on the exercise page until you change it.

## Food extras
- **Add food** button on the Food page opens on the meal for the time of day.
- **Amounts are remembered:** a food opens at the amount you had last time, and Recent and Favourites have a one-tap "+ 180 g" to add it again.
- **Recipes:** save any meal with two or more foods as a recipe ("Save as recipe" on the meal card), then add it from Add food → Recipes in one tap, at ½, 1, 1½ or 2 portions.

## Screen time
Read from Android's usage stats when you open the app, then every minute while it's open. Android writes usage events in batches, so the last few minutes can lag a little.

## Hard reminders
- **Morning** (default 07:30): weigh in first, then your goal's next checkpoint, today's calories and protein, and today's goals. Today shows a weigh-in card until you've logged one.
- **Night** (default 21:30): plot the day: calories and protein vs target, weight trend vs the planned line, goals done. Opens the daily review with the charts and tomorrow's plan. It stays in the shade until the review is saved, and nags 30 and 60 minutes later (you can turn that off).

Both use exact alarms, so they ring like an alarm clock. **Settings → Hard reminders → Status** checks everything that can block them (notification permission, the reminder channel, exact alarms, battery restriction), shows the next time each will ring and when it last went off, and has a **Test the real alarm in 1 minute** button. On Samsung, set MyOS's battery to Unrestricted (the Fix button does it).

## Health Connect
Weight, body fat, sleep and runs sync in the background (hourly, and when you open the app). Values you type are never overwritten.
- **Muscle:** Samsung doesn't share skeletal muscle with Health Connect, so every synced body-fat reading gets an estimated muscle value: lean mass × your own ratio, taken from the last watch number you typed in (0.55 by default, 0.50 for women). It's shown with "~" and "estimated". Type one real number from the watch to calibrate it.
- **What's new:** when something comes in automatically, a "New from Health Connect" card on Today lists it (weigh-in with weight, fat and muscle; sleep; runs), and a message pops up. "Got it" clears it.

## Body goal progress
Progress is body fat (or weight for a weight-only or bulk goal). Muscle is monitored, not scored: it shows its reading, the change since the start, and the floor to stay above, so a new goal starts at 0%.

## Habits
Track → Habits shows today's checklist, the last 7 days per habit (tap a square to tick or untick that day) and each habit's streak. It's also on Today (tile and list) and in the + menu.

## Roadmap: Free and Pro (not built)
Billing needs a Play Console account, so this is only a plan.
- **Free, forever:** every module at Level 1-2, the workout logger with all 144 exercises and progression, food logging with barcode scanner and all three databases, sleep, running, screen time, habits, reminders, Health Connect, Auto Backup and CSV export. Nothing you log is ever locked.
- **Pro (one-time or yearly):** the Plan Engine's adaptive parts: measured burn, coach notes, automatic calorie updates when the training week changes, finish-date forecasts. Plus long-range trends (6-12 month charts), routine templates and a deload planner, and an encrypted Drive file backup you can restore on demand.
- **Paywall moment:** after 14 days, when the measured burn unlocks ("Your burn is now measured"), show it once for free, then offer Pro. Never paywall logging.
