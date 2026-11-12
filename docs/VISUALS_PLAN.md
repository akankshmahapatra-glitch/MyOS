# Plan: muscle maps and exercise visuals

Not built yet. This is how to do it.

## 1. Front and back muscle map (SVG)

**Goal:** a front and a back body figure where each muscle is filled by how much it was trained: one exercise (primary vs secondary), one workout, or sets per week.

**Shapes: use the MIT-licensed polygons from react-native-body-highlighter / react-body-highlighter.**
- Repo: https://github.com/giavinh79/react-body-highlighter (MIT, adapted from react-native-body-highlighter).
- It has an `anterior` and a `posterior` figure, with these regions: trapezius, upper-back, lower-back, chest, biceps, triceps, forearm, front-deltoids, back-deltoids, abs, obliques, adductor, hamstring, quadriceps, abductors, calves, gluteal, head, neck.
- The shapes are stored as polygon point lists in the package's JS source, which is easy to convert.

**Converting to Kotlin:** use a one-off script (`tools/gen_muscles.py`) that:
1. Clones the repo with git and reads the anterior and posterior polygon arrays.
2. Writes `training/ui/MuscleShapes.kt` with `val FRONT: Map<String, List<FloatArray>>` and `val BACK: ...` (point lists in the original viewBox, 100 × 200).
3. Copies the MIT licence to `licenses/react-body-highlighter-MIT.txt` (required).

Vector drawables (`res/drawable/muscle_front_chest.xml` and so on) would also work. Paths in Kotlin are simpler to tint one by one.

**Mapping to our `Muscle` enum:**

| Muscle | Front | Back |
|---|---|---|
| CHEST | chest | – |
| SHOULDERS | front-deltoids | back-deltoids |
| BICEPS | biceps | – |
| TRICEPS | – | triceps |
| FOREARMS | forearm | forearm |
| CORE | abs | – |
| OBLIQUES | obliques | – |
| TRAPS | trapezius | trapezius |
| BACK (lats, mid back) | – | upper-back |
| LOWER_BACK | – | lower-back |
| GLUTES | – | gluteal |
| QUADS | quadriceps | – |
| HAMSTRINGS | – | hamstring |
| CALVES | calves | calves |
| ADDUCTORS | adductor | adductor |
| FULL_BODY | all regions at a low level | all regions at a low level |

There is no ABDUCTORS muscle in the enum; the abductors shape can be lit together with GLUTES.

**Drawing:** a `MuscleFigure(intensity: Map<Muscle, Float>)` composable with two `Canvas`es side by side (front, back), scaled to fit the width.
- Each polygon becomes a `Path`.
- Untrained muscles are filled with `C.Surface3`.
- Trained muscles are filled with `C.Train` at an alpha between 0.35 and 1.0, depending on intensity. That matches the existing `heatColor()` in `BodyMap.kt`.
- Head and neck use `C.Surface2` as a silhouette.
- Tapping a muscle can show its name and sets, using a `Region` / `Path` contains-point check.

**Where it goes:**
- `ExerciseVisual` (exercise page): primary 1.0, secondary 0.45 (`exerciseIntensity()` already returns this).
- Progress → weekly sets: intensity = sets ÷ 10 (the growth band), from `Stats.muscleSetsThisWeek`.
- Workout summary (`HistoryScreen` detail).
- Keep the existing ranked bars under the figure for exact numbers.

## 2. How-to visual for each exercise

**Source: free-exercise-db** (https://github.com/yuhonas/free-exercise-db).
- It's released under the Unlicense (public domain), so there's no attribution or licence fee.
- It has 800+ exercises, each with step-by-step `instructions`, `primaryMuscles` / `secondaryMuscles`, and usually two photos, `0.jpg` (start position) and `1.jpg` (end position).

**Approach:**
1. Use a one-off script to match our `Library` ids to free-exercise-db ids by name and equipment. Fix the misses by hand, about 100 exercises. Store the result as `training/data/ExerciseMedia.kt`: `id -> (dbId, instructions)`.
2. Show the two photos as a simple loop: crossfade start ↔ end every ~0.9 s. With the movement cue under it, this reads like an animation.
3. Images:
   - **Option a (recommended):** download on demand from the GitHub raw URL the first time an exercise page opens, and cache in `filesDir/media/`. This needs Coil (`io.coil-kt:coil-compose`) or a small `HttpURLConnection` loader.
   - **Option b:** bundle only our ~100 exercises as WebP, about 5–8 MB, which works offline.
4. Use their numbered instructions as the "How to" steps, next to our own one-line `cue`.

**Later, if a polished look is wanted:** draw our own line-art animations, as SVG keyframes or Lottie, for the ~30 most-used lifts. That's design work, not code. Paid GIF sets such as ExerciseDB have licence terms that don't suit an app shipped on Play.
