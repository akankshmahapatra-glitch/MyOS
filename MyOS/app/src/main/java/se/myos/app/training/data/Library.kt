package se.myos.app.training.data

import se.myos.app.training.data.Equipment.BAND
import se.myos.app.training.data.Equipment.BARBELL
import se.myos.app.training.data.Equipment.BODYWEIGHT
import se.myos.app.training.data.Equipment.CABLE
import se.myos.app.training.data.Equipment.DUMBBELL
import se.myos.app.training.data.Equipment.KETTLEBELL
import se.myos.app.training.data.Equipment.MACHINE
import se.myos.app.training.data.Equipment.OTHER
import se.myos.app.training.data.Muscle.ADDUCTORS
import se.myos.app.training.data.Muscle.BACK
import se.myos.app.training.data.Muscle.BICEPS
import se.myos.app.training.data.Muscle.CALVES
import se.myos.app.training.data.Muscle.CHEST
import se.myos.app.training.data.Muscle.CORE
import se.myos.app.training.data.Muscle.FOREARMS
import se.myos.app.training.data.Muscle.FULL_BODY
import se.myos.app.training.data.Muscle.GLUTES
import se.myos.app.training.data.Muscle.HAMSTRINGS
import se.myos.app.training.data.Muscle.LOWER_BACK
import se.myos.app.training.data.Muscle.OBLIQUES
import se.myos.app.training.data.Muscle.QUADS
import se.myos.app.training.data.Muscle.SHOULDERS
import se.myos.app.training.data.Muscle.TRAPS
import se.myos.app.training.data.Muscle.TRICEPS
import se.myos.app.training.data.TrackType.ASSISTED
import se.myos.app.training.data.TrackType.REPS_ONLY
import se.myos.app.training.data.TrackType.TIME
import se.myos.app.training.data.TrackType.WEIGHT_DISTANCE
import se.myos.app.training.data.TrackType.WEIGHT_REPS

/**
 * Built-in exercise library. Always loaded from code (only custom exercises are stored),
 * so the library can grow in app updates without touching saved data.
 * Ids are stable: never rename an id, workouts refer to them.
 */
object Library {

    private fun defaultInc(eq: Equipment, type: TrackType): Double = when (type) {
        REPS_ONLY -> 2.5
        TIME -> 5.0
        WEIGHT_DISTANCE -> 10.0
        ASSISTED -> 2.5
        WEIGHT_REPS -> when (eq) {
            DUMBBELL -> 2.0
            KETTLEBELL -> 4.0
            else -> 2.5
        }
    }

    private fun e(
        id: String,
        name: String,
        muscle: Muscle,
        eq: Equipment,
        sec: List<Muscle> = emptyList(),
        type: TrackType = WEIGHT_REPS,
        inc: Double? = null,
        rest: Int = 90,
        cue: String = "",
    ) = Exercise(
        id = id,
        name = name,
        muscle = muscle,
        type = type,
        increment = inc ?: defaultInc(eq, type),
        restSec = rest,
        custom = false,
        secondary = sec,
        equipment = eq,
        cue = cue,
    )

    val all: List<Exercise> = listOf(
        // ------------------------------------------------------------------ chest
        e("bench", "Bench Press (Barbell)", CHEST, BARBELL, listOf(TRICEPS, SHOULDERS), rest = 180,
            cue = "Shoulder blades pinched, feet driving. Touch mid-chest, press up and slightly back."),
        e("incline_bench", "Incline Bench Press (Barbell)", CHEST, BARBELL, listOf(SHOULDERS, TRICEPS), rest = 150,
            cue = "30-45° bench. Lower to the upper chest with elbows about 45° from the body."),
        e("decline_bench", "Decline Bench Press (Barbell)", CHEST, BARBELL, listOf(TRICEPS), rest = 150,
            cue = "Lower to the lower chest. Short range, heavy and controlled."),
        e("smith_bench", "Bench Press (Smith Machine)", CHEST, MACHINE, listOf(TRICEPS, SHOULDERS), rest = 120,
            cue = "Set the bench so the bar touches your mid-chest. Stable, so push close to failure."),
        e("db_bench", "Bench Press (Dumbbell)", CHEST, DUMBBELL, listOf(TRICEPS, SHOULDERS), rest = 120,
            cue = "Let the dumbbells sink a little deeper than a bar. Press up and slightly together."),
        e("incline_db_press", "Incline Press (Dumbbell)", CHEST, DUMBBELL, listOf(SHOULDERS, TRICEPS), rest = 120,
            cue = "30° incline. Deep stretch at the bottom, don't clank the bells at the top."),
        e("chest_press", "Chest Press (Machine)", CHEST, MACHINE, listOf(TRICEPS, SHOULDERS), rest = 120,
            cue = "Handles at mid-chest height. Full stretch, push until just short of lockout."),
        e("incline_machine_press", "Incline Chest Press (Machine)", CHEST, MACHINE, listOf(SHOULDERS, TRICEPS), rest = 120,
            cue = "Keep your back flat on the pad and chest up. Control the stretch."),
        e("chest_fly", "Pec Deck (Machine)", CHEST, MACHINE, listOf(SHOULDERS), rest = 75,
            cue = "Soft elbows, hug a big tree. Pause one second in the squeeze."),
        e("db_fly", "Chest Fly (Dumbbell)", CHEST, DUMBBELL, listOf(SHOULDERS), rest = 75,
            cue = "Slight bend in the elbows, lower until you feel a deep chest stretch."),
        e("cable_fly", "Cable Crossover", CHEST, CABLE, listOf(SHOULDERS), rest = 75,
            cue = "Step forward, lean slightly. Bring hands together in front of the lower chest."),
        e("low_high_fly", "Low-to-High Cable Fly", CHEST, CABLE, listOf(SHOULDERS), rest = 75,
            cue = "Pulleys low. Sweep up to chin height to hit the upper chest."),
        e("pushup", "Push-up", CHEST, BODYWEIGHT, listOf(TRICEPS, SHOULDERS, CORE), REPS_ONLY, rest = 60,
            cue = "Body in one straight line. Chest to a fist's height off the floor."),
        e("deficit_pushup", "Deficit Push-up", CHEST, BODYWEIGHT, listOf(TRICEPS, SHOULDERS, CORE), REPS_ONLY, rest = 60,
            cue = "Hands on plates or handles so the chest sinks below the hands."),
        e("chest_dip", "Chest Dip", CHEST, BODYWEIGHT, listOf(TRICEPS, SHOULDERS), REPS_ONLY, rest = 90,
            cue = "Lean forward, elbows flared slightly. Lower until shoulders are below elbows."),

        // ------------------------------------------------------------------ back
        e("pullup", "Pull-up", BACK, BODYWEIGHT, listOf(BICEPS, FOREARMS), REPS_ONLY, rest = 120,
            cue = "Dead hang to chin over bar. Drive elbows down to your back pockets."),
        e("assisted_pullup", "Pull-up (Assisted)", BACK, MACHINE, listOf(BICEPS), ASSISTED, rest = 120,
            cue = "Log the assistance. Less assistance = progress. Full range every rep."),
        e("pullup_negative", "Pull-up Negative (5 s lower)", BACK, BODYWEIGHT, listOf(BICEPS), REPS_ONLY, rest = 90,
            cue = "Jump or step to the top, then lower for 5 full seconds."),
        e("chinup", "Chin-up", BACK, BODYWEIGHT, listOf(BICEPS), REPS_ONLY, rest = 120,
            cue = "Palms facing you, shoulder width. Chest to the bar."),
        e("neutral_pullup", "Neutral-Grip Pull-up", BACK, BODYWEIGHT, listOf(BICEPS, FOREARMS), REPS_ONLY, rest = 120,
            cue = "Palms facing each other. Easiest on the shoulders."),
        e("lat_pulldown", "Lat Pulldown (Cable)", BACK, CABLE, listOf(BICEPS), rest = 120,
            cue = "Slight lean back. Pull the bar to the upper chest, elbows to the floor."),
        e("close_pulldown", "Lat Pulldown (Close Grip)", BACK, CABLE, listOf(BICEPS), rest = 90,
            cue = "V-handle. Pull to the sternum and squeeze the lats."),
        e("single_arm_pulldown", "Single-Arm Lat Pulldown", BACK, CABLE, listOf(BICEPS), rest = 75,
            cue = "Pull the elbow down to your hip. Full stretch at the top."),
        e("straight_arm_pulldown", "Straight-Arm Pulldown (Cable)", BACK, CABLE, listOf(TRICEPS, CORE), rest = 75,
            cue = "Arms almost straight, sweep the bar to your thighs. Pure lats."),
        e("barbell_row", "Bent-Over Row (Barbell)", BACK, BARBELL, listOf(TRAPS, BICEPS, LOWER_BACK), rest = 120,
            cue = "Hinge to ~45°, flat back. Row to the belly button."),
        e("pendlay_row", "Pendlay Row", BACK, BARBELL, listOf(TRAPS, LOWER_BACK), rest = 150,
            cue = "Torso parallel to the floor. Each rep starts dead from the floor, explosive."),
        e("db_row", "One-Arm Row (Dumbbell)", BACK, DUMBBELL, listOf(BICEPS, TRAPS), rest = 90,
            cue = "Hand and knee on a bench. Pull the dumbbell to your hip, not your chest."),
        e("tbar_row", "Chest-Supported T-Bar Row", BACK, MACHINE, listOf(TRAPS, BICEPS), rest = 150,
            cue = "Chest glued to the pad. Pull elbows back and squeeze the shoulder blades."),
        e("chest_supported_db_row", "Chest-Supported Row (Dumbbell)", BACK, DUMBBELL, listOf(TRAPS, SHOULDERS), rest = 90,
            cue = "Lie face down on an incline bench. Row without lifting your chest."),
        e("seated_row", "Seated Cable Row", BACK, CABLE, listOf(TRAPS, BICEPS), rest = 120,
            cue = "Tall chest. Pull to the stomach, let the shoulders stretch forward on the way back."),
        e("machine_row", "Seated Row (Machine)", BACK, MACHINE, listOf(TRAPS, BICEPS), rest = 90,
            cue = "Chest on the pad. Lead with the elbows, hold the squeeze for a second."),
        e("inverted_row", "Inverted Row", BACK, BODYWEIGHT, listOf(BICEPS, CORE), REPS_ONLY, rest = 75,
            cue = "Body straight under a bar. Pull chest to the bar. Feet further forward = harder."),
        e("pullover_machine", "Pullover (Machine)", BACK, MACHINE, listOf(CHEST), rest = 75,
            cue = "Arc the handles down to your hips with straight-ish arms."),

        // ------------------------------------------------------------------ lower back / traps
        e("back_extension", "Back Extension (45°)", LOWER_BACK, BODYWEIGHT, listOf(GLUTES, HAMSTRINGS), REPS_ONLY, rest = 75,
            cue = "Hips on the pad. Lower with a flat back, squeeze glutes to come up. Hold a plate to load."),
        e("good_morning", "Good Morning (Barbell)", HAMSTRINGS, BARBELL, listOf(LOWER_BACK, GLUTES), rest = 120,
            cue = "Bar on the back, soft knees. Push hips back until you feel the hamstrings."),
        e("rack_pull", "Rack Pull", LOWER_BACK, BARBELL, listOf(TRAPS, GLUTES, FOREARMS), rest = 180,
            cue = "Bar just below the knees. Lock out hard, squeeze glutes."),
        e("bb_shrug", "Shrug (Barbell)", TRAPS, BARBELL, listOf(FOREARMS), rest = 75,
            cue = "Straight up toward the ears, hold one second. No rolling."),
        e("db_shrug", "Shrug (Dumbbell)", TRAPS, DUMBBELL, listOf(FOREARMS), rest = 75,
            cue = "Arms long, shrug straight up, pause at the top."),
        e("upright_row", "Upright Row (Cable)", SHOULDERS, CABLE, listOf(TRAPS), rest = 75,
            cue = "Wide grip, pull to the lower chest. Elbows lead."),
        e("farmer_carry", "Farmer's Carry", FOREARMS, DUMBBELL, listOf(TRAPS, CORE, GLUTES), WEIGHT_DISTANCE, inc = 4.0, rest = 90,
            cue = "Heavy dumbbells, tall posture, quick short steps. Log weight per hand."),

        // ------------------------------------------------------------------ shoulders
        e("ohp", "Overhead Press (Barbell)", SHOULDERS, BARBELL, listOf(TRICEPS, CORE), rest = 150,
            cue = "Squeeze glutes, bar from collarbone to over mid-foot. Head through at the top."),
        e("push_press", "Push Press", SHOULDERS, BARBELL, listOf(TRICEPS, QUADS), rest = 150,
            cue = "Short dip and drive with the legs, then press to lockout."),
        e("db_shoulder_press", "Shoulder Press (Dumbbell)", SHOULDERS, DUMBBELL, listOf(TRICEPS), rest = 120,
            cue = "Seated, back supported. Lower to ear level, press up and slightly in."),
        e("machine_shoulder_press", "Shoulder Press (Machine)", SHOULDERS, MACHINE, listOf(TRICEPS), rest = 120,
            cue = "Handles at shoulder height. Push to just short of lockout."),
        e("arnold_press", "Arnold Press (Dumbbell)", SHOULDERS, DUMBBELL, listOf(TRICEPS), rest = 90,
            cue = "Start palms facing you, rotate out as you press."),
        e("landmine_press", "Landmine Press", SHOULDERS, BARBELL, listOf(CHEST, TRICEPS, CORE), rest = 90,
            cue = "One arm, staggered stance. Press up and forward along the bar's arc."),
        e("lateral_raise", "Lateral Raise (Dumbbell)", SHOULDERS, DUMBBELL, emptyList(), inc = 1.0, rest = 60,
            cue = "Lead with the elbows, raise to shoulder height. Slow down, no swinging."),
        e("cable_lateral_raise", "Lateral Raise (Cable)", SHOULDERS, CABLE, emptyList(), inc = 1.25, rest = 60,
            cue = "Cable behind or in front of you. Constant tension from the bottom."),
        e("machine_lateral_raise", "Lateral Raise (Machine)", SHOULDERS, MACHINE, emptyList(), rest = 60,
            cue = "Pads on the outside of the elbows. Raise to shoulder height, pause."),
        e("front_raise", "Front Raise (Dumbbell)", SHOULDERS, DUMBBELL, listOf(CHEST), inc = 1.0, rest = 60,
            cue = "Raise to eye height with a slight elbow bend."),
        e("rear_delt_fly", "Rear Delt Reverse Fly (Machine)", SHOULDERS, MACHINE, listOf(TRAPS, BACK), rest = 60,
            cue = "Arms wide and long. Sweep back, think 'push the handles apart'."),
        e("db_rear_delt_fly", "Reverse Fly (Dumbbell)", SHOULDERS, DUMBBELL, listOf(TRAPS, BACK), inc = 1.0, rest = 60,
            cue = "Hinge forward, pinkies lead. Light weight, strict reps."),
        e("face_pull", "Face Pull (Cable)", SHOULDERS, CABLE, listOf(TRAPS, BACK), rest = 60,
            cue = "Rope at eye height. Pull to the forehead and rotate hands out."),

        // ------------------------------------------------------------------ biceps / forearms
        e("bb_curl", "Bicep Curl (Barbell)", BICEPS, BARBELL, listOf(FOREARMS), rest = 75,
            cue = "Elbows pinned to your sides. No hip swing."),
        e("ez_curl", "Bicep Curl (EZ Bar)", BICEPS, BARBELL, listOf(FOREARMS), rest = 75,
            cue = "Angled grip, easier on the wrists. Squeeze at the top."),
        e("db_curl", "Bicep Curl (Dumbbell)", BICEPS, DUMBBELL, listOf(FOREARMS), inc = 1.0, rest = 75,
            cue = "Turn the pinky up as you curl. Lower slowly."),
        e("hammer_curl", "Hammer Curl (Dumbbell)", BICEPS, DUMBBELL, listOf(FOREARMS), inc = 1.0, rest = 75,
            cue = "Neutral grip, thumbs up. Hits the brachialis and forearms."),
        e("incline_curl", "Seated Incline Curl (Dumbbell)", BICEPS, DUMBBELL, emptyList(), inc = 1.0, rest = 75,
            cue = "Arms hang behind the body for a big stretch. Don't let elbows drift forward."),
        e("preacher_curl", "Preacher Curl", BICEPS, MACHINE, emptyList(), rest = 90,
            cue = "Armpits tight on the pad. Full stretch at the bottom, controlled."),
        e("ez_preacher_curl", "Preacher Curl (EZ Bar)", BICEPS, BARBELL, emptyList(), rest = 90,
            cue = "Armpits tight on the pad. Full stretch at the bottom, controlled."),
        e("cable_curl", "Bicep Curl (Cable)", BICEPS, CABLE, listOf(FOREARMS), rest = 60,
            cue = "Constant tension. Squeeze hard at the top."),
        e("bayesian_curl", "Bayesian Curl (Cable)", BICEPS, CABLE, emptyList(), rest = 60,
            cue = "Face away from a low pulley, arm behind you. Curl without moving the elbow."),
        e("concentration_curl", "Concentration Curl", BICEPS, DUMBBELL, emptyList(), inc = 1.0, rest = 60,
            cue = "Elbow braced on the inner thigh. Slow and strict."),
        e("spider_curl", "Spider Curl (Dumbbell)", BICEPS, DUMBBELL, emptyList(), inc = 1.0, rest = 60,
            cue = "Chest on an incline bench, arms hanging straight down. Hard squeeze."),
        e("reverse_curl", "Reverse Curl (EZ Bar)", FOREARMS, BARBELL, listOf(BICEPS), rest = 60,
            cue = "Overhand grip. Builds the top of the forearm."),
        e("wrist_curl", "Wrist Curl (Dumbbell)", FOREARMS, DUMBBELL, emptyList(), inc = 1.0, rest = 45,
            cue = "Forearms on your thighs, roll the weight to the fingertips and curl up."),
        e("dead_hang", "Dead Hang", FOREARMS, BODYWEIGHT, listOf(BACK, SHOULDERS), TIME, rest = 60,
            cue = "Hang from a bar with active shoulders. Grip strength and shoulder health."),

        // ------------------------------------------------------------------ triceps
        e("tri_pushdown", "Triceps Pushdown (Cable)", TRICEPS, CABLE, emptyList(), rest = 75,
            cue = "Elbows locked at your sides. Full lockout, control the way up."),
        e("rope_pushdown", "Rope Pushdown (Cable)", TRICEPS, CABLE, emptyList(), rest = 60,
            cue = "Spread the rope apart at the bottom."),
        e("oh_tri_ext", "Overhead Triceps Extension (Cable)", TRICEPS, CABLE, emptyList(), rest = 90,
            cue = "Face away from the pulley, elbows by the ears. Deep stretch behind the head."),
        e("db_oh_ext", "Overhead Extension (Dumbbell)", TRICEPS, DUMBBELL, emptyList(), rest = 75,
            cue = "One dumbbell held with both hands. Lower behind the head, elbows forward."),
        e("skullcrusher", "Skullcrusher (EZ Bar)", TRICEPS, BARBELL, emptyList(), rest = 90,
            cue = "Lower the bar behind the head, not to the face. Elbows stay narrow."),
        e("close_grip_bench", "Close-Grip Bench Press", TRICEPS, BARBELL, listOf(CHEST, SHOULDERS), rest = 150,
            cue = "Hands shoulder-width. Elbows tucked, touch the lower chest."),
        e("dips", "Dips", TRICEPS, BODYWEIGHT, listOf(CHEST, SHOULDERS), REPS_ONLY, rest = 90,
            cue = "Upright torso, elbows back. Lower until upper arms are parallel."),
        e("bench_dip", "Bench Dip", TRICEPS, BODYWEIGHT, listOf(SHOULDERS), REPS_ONLY, rest = 60,
            cue = "Hands on a bench behind you, hips close to it."),
        e("cable_kickback", "Triceps Kickback (Cable)", TRICEPS, CABLE, emptyList(), inc = 1.25, rest = 60,
            cue = "Upper arm parallel to the floor, extend fully and squeeze."),
        e("diamond_pushup", "Diamond Push-up", TRICEPS, BODYWEIGHT, listOf(CHEST), REPS_ONLY, rest = 60,
            cue = "Hands together under the chest, elbows close."),

        // ------------------------------------------------------------------ quads
        e("squat", "Squat (Barbell)", QUADS, BARBELL, listOf(GLUTES, ADDUCTORS, LOWER_BACK), inc = 5.0, rest = 180,
            cue = "Brace hard, knees track over toes. Hips just below knees, drive up through mid-foot."),
        e("front_squat", "Front Squat (Barbell)", QUADS, BARBELL, listOf(GLUTES, CORE), inc = 2.5, rest = 180,
            cue = "Elbows high, upright torso. Sit straight down."),
        e("goblet_squat", "Goblet Squat", QUADS, DUMBBELL, listOf(GLUTES, CORE), rest = 90,
            cue = "Hold the dumbbell at the chest. Elbows inside the knees at the bottom."),
        e("hack_squat", "Hack Squat (Machine)", QUADS, MACHINE, listOf(GLUTES), inc = 5.0, rest = 150,
            cue = "Feet mid-plate. Go deep, keep the lower back on the pad."),
        e("smith_squat", "Squat (Smith Machine)", QUADS, MACHINE, listOf(GLUTES), inc = 5.0, rest = 150,
            cue = "Feet slightly forward of the bar. Deep and controlled."),
        e("leg_press", "Leg Press (Machine)", QUADS, MACHINE, listOf(GLUTES, ADDUCTORS), inc = 10.0, rest = 120,
            cue = "Lower until the knees reach your chest without the hips lifting."),
        e("leg_ext", "Leg Extension (Machine)", QUADS, MACHINE, emptyList(), rest = 75,
            cue = "Pause at the top, lower in two seconds."),
        e("bss", "Bulgarian Split Squat (Dumbbell)", QUADS, DUMBBELL, listOf(GLUTES, ADDUCTORS), rest = 120,
            cue = "Rear foot on a bench. Front shin roughly vertical. Log weight per dumbbell, reps per leg."),
        e("split_squat", "Split Squat (Dumbbell)", QUADS, DUMBBELL, listOf(GLUTES), rest = 90,
            cue = "Long stance, back knee to the floor. Reps per leg."),
        e("walking_lunge", "Walking Lunge (Dumbbell)", QUADS, DUMBBELL, listOf(GLUTES, ADDUCTORS), rest = 90,
            cue = "Long steps, back knee kisses the floor. Count each leg."),
        e("reverse_lunge", "Reverse Lunge (Dumbbell)", QUADS, DUMBBELL, listOf(GLUTES), rest = 90,
            cue = "Step back, drop straight down. Easier on the knees."),
        e("step_up", "Step-up (Dumbbell)", QUADS, DUMBBELL, listOf(GLUTES), rest = 90,
            cue = "Knee-height box. Drive through the top foot only. Reps per leg."),
        e("sissy_squat", "Sissy Squat", QUADS, BODYWEIGHT, emptyList(), REPS_ONLY, rest = 60,
            cue = "Hold something, lean back as the knees travel forward."),
        e("wall_sit", "Wall Sit", QUADS, BODYWEIGHT, listOf(GLUTES), TIME, rest = 60,
            cue = "Thighs parallel to the floor, back flat on the wall."),

        // ------------------------------------------------------------------ hamstrings / glutes / adductors
        e("deadlift", "Deadlift (Barbell)", HAMSTRINGS, BARBELL, listOf(GLUTES, LOWER_BACK, TRAPS, FOREARMS), inc = 5.0, rest = 180,
            cue = "Bar over mid-foot, lats tight, push the floor away. Lock out with glutes."),
        e("sumo_deadlift", "Sumo Deadlift (Barbell)", GLUTES, BARBELL, listOf(ADDUCTORS, HAMSTRINGS, QUADS), inc = 5.0, rest = 180,
            cue = "Wide stance, toes out, hands inside the knees. Spread the floor."),
        e("rdl", "Romanian Deadlift (Barbell)", HAMSTRINGS, BARBELL, listOf(GLUTES, LOWER_BACK), inc = 5.0, rest = 150,
            cue = "Soft knees, push hips back. Bar slides down the thighs until a big hamstring stretch."),
        e("db_rdl", "Romanian Deadlift (Dumbbell)", HAMSTRINGS, DUMBBELL, listOf(GLUTES, LOWER_BACK), rest = 120,
            cue = "Dumbbells close to the legs, hips back, flat back."),
        e("single_leg_rdl", "Single-Leg RDL (Dumbbell)", HAMSTRINGS, DUMBBELL, listOf(GLUTES, CORE), rest = 90,
            cue = "Hips square to the floor, reach the weight down. Balance builds ankle stability."),
        e("leg_curl", "Lying Leg Curl (Machine)", HAMSTRINGS, MACHINE, listOf(CALVES), rest = 75,
            cue = "Hips pressed into the pad. Curl fully, lower slowly."),
        e("seated_leg_curl", "Seated Leg Curl (Machine)", HAMSTRINGS, MACHINE, emptyList(), rest = 75,
            cue = "Lean forward slightly for a better stretch."),
        e("nordic_curl", "Nordic Curl", HAMSTRINGS, BODYWEIGHT, listOf(CALVES), REPS_ONLY, rest = 120,
            cue = "Ankles anchored, lower as slowly as you can. Great for sprint injury prevention."),
        e("hip_thrust", "Hip Thrust (Barbell)", GLUTES, BARBELL, listOf(HAMSTRINGS), inc = 5.0, rest = 120,
            cue = "Upper back on a bench, chin tucked. Squeeze glutes hard at the top."),
        e("glute_bridge", "Glute Bridge", GLUTES, BODYWEIGHT, listOf(HAMSTRINGS), REPS_ONLY, rest = 60,
            cue = "Back on the floor, drive through the heels. Add a plate to load."),
        e("cable_kickback_glute", "Glute Kickback (Cable)", GLUTES, CABLE, listOf(HAMSTRINGS), inc = 1.25, rest = 60,
            cue = "Ankle strap, kick back and slightly out without arching the lower back."),
        e("cable_pull_through", "Cable Pull-Through", GLUTES, CABLE, listOf(HAMSTRINGS), rest = 75,
            cue = "Face away from a low pulley, hinge and snap the hips forward."),
        e("hip_abduction", "Hip Abduction (Machine)", GLUTES, MACHINE, emptyList(), rest = 60,
            cue = "Lean slightly forward to bias the upper glutes."),
        e("hip_adduction", "Hip Adduction (Machine)", ADDUCTORS, MACHINE, emptyList(), rest = 60,
            cue = "Squeeze the knees together, slow on the way out."),
        e("copenhagen_plank", "Copenhagen Plank", ADDUCTORS, BODYWEIGHT, listOf(OBLIQUES), TIME, rest = 45,
            cue = "Side plank with the top leg on a bench. Bulletproofs the groin for sports."),
        e("trap_bar_dl", "Trap Bar Deadlift", GLUTES, BARBELL, listOf(QUADS, HAMSTRINGS, TRAPS), inc = 5.0, rest = 180,
            cue = "Stand in the middle, neutral handles. Push the floor away, fast off the floor."),
        e("kb_swing", "Kettlebell Swing", GLUTES, KETTLEBELL, listOf(HAMSTRINGS, CORE), rest = 75,
            cue = "Hinge, not squat. Snap the hips, the arms just guide the bell."),

        // ------------------------------------------------------------------ calves
        e("calf_raise", "Standing Calf Raise (Machine)", CALVES, MACHINE, emptyList(), inc = 5.0, rest = 75,
            cue = "Full stretch at the bottom, pause, then rise as high as you can."),
        e("seated_calf", "Seated Calf Raise (Machine)", CALVES, MACHINE, emptyList(), rest = 60,
            cue = "Targets the soleus. Slow and full range."),
        e("leg_press_calf", "Calf Press (Leg Press)", CALVES, MACHINE, emptyList(), inc = 10.0, rest = 60,
            cue = "Balls of the feet on the bottom edge of the plate. Knees nearly straight."),
        e("single_leg_calf", "Single-Leg Calf Raise (Dumbbell)", CALVES, DUMBBELL, emptyList(), rest = 60,
            cue = "On a step, hold a dumbbell. Count reps per leg."),
        e("tibialis_raise", "Tibialis Raise", CALVES, BODYWEIGHT, emptyList(), REPS_ONLY, rest = 45,
            cue = "Back against a wall, lift the toes. Shin health for jumping and running."),

        // ------------------------------------------------------------------ core
        e("crunch_machine", "Crunch (Machine)", CORE, MACHINE, emptyList(), rest = 60,
            cue = "Curl the ribs toward the hips. Breathe out hard at the bottom."),
        e("cable_crunch", "Cable Crunch", CORE, CABLE, emptyList(), rest = 60,
            cue = "Kneel, rope by the head. Crunch the elbows to the knees, hips stay still."),
        e("ab_wheel", "Ab Wheel Rollout", CORE, OTHER, listOf(BACK), REPS_ONLY, rest = 60,
            cue = "Start from the knees. Posterior pelvic tilt, roll out only as far as you can keep it."),
        e("hanging_leg_raise", "Hanging Leg Raise", CORE, BODYWEIGHT, listOf(FOREARMS), REPS_ONLY, rest = 60,
            cue = "Curl the pelvis up, don't just lift the legs. No swinging."),
        e("leg_raise_bars", "Leg Raise (Parallel Bars)", CORE, BODYWEIGHT, emptyList(), REPS_ONLY, rest = 60,
            cue = "Back against the pad, knees to chest, tilt the pelvis up."),
        e("toes_to_bar", "Toes to Bar", CORE, BODYWEIGHT, listOf(BACK, FOREARMS), REPS_ONLY, rest = 75,
            cue = "From a dead hang, bring the toes to the bar with control."),
        e("decline_situp", "Decline Sit-up", CORE, BODYWEIGHT, emptyList(), REPS_ONLY, rest = 60,
            cue = "Hold a plate on the chest to load it."),
        e("dead_bug", "Dead Bug", CORE, BODYWEIGHT, emptyList(), REPS_ONLY, rest = 45,
            cue = "Lower back pressed to the floor the whole time. Opposite arm and leg."),
        e("plank", "Plank", CORE, BODYWEIGHT, listOf(SHOULDERS), TIME, rest = 45,
            cue = "Squeeze glutes and quads, ribs down. Quality over time."),
        e("hollow_hold", "Hollow Body Hold", CORE, BODYWEIGHT, emptyList(), TIME, rest = 45,
            cue = "Lower back glued to the floor, arms and legs long and low."),
        e("l_sit", "L-Sit", CORE, BODYWEIGHT, listOf(TRICEPS, QUADS), TIME, rest = 60,
            cue = "On parallettes or dip bars, legs straight out in front."),
        e("side_plank", "Side Plank", OBLIQUES, BODYWEIGHT, listOf(CORE, GLUTES), TIME, rest = 45,
            cue = "Straight line from head to feet, hips high. Time per side."),
        e("pallof", "Pallof Press (Cable)", OBLIQUES, CABLE, listOf(CORE), rest = 60,
            cue = "Stand side-on to the cable, press straight out and resist the twist. Reps per side."),
        e("woodchop", "Cable Woodchop", OBLIQUES, CABLE, listOf(CORE, SHOULDERS), rest = 60,
            cue = "Rotate from the hips and trunk, arms stay long. Reps per side."),
        e("russian_twist", "Russian Twist", OBLIQUES, BODYWEIGHT, listOf(CORE), REPS_ONLY, rest = 45,
            cue = "Lean back, chest up, rotate shoulder to shoulder. Hold a plate to load."),
        e("suitcase_carry", "Suitcase Carry", OBLIQUES, DUMBBELL, listOf(FOREARMS, TRAPS), WEIGHT_DISTANCE, inc = 4.0, rest = 60,
            cue = "One heavy dumbbell, don't lean. Distance per side."),
        e("landmine_rotation", "Landmine Rotation", OBLIQUES, BARBELL, listOf(SHOULDERS, CORE), rest = 60,
            cue = "Arms long, rotate the bar side to side with the hips."),
        e("mountain_climber", "Mountain Climber", CORE, BODYWEIGHT, listOf(SHOULDERS, QUADS), TIME, rest = 45,
            cue = "Hips level with the shoulders, drive the knees fast."),

        // ------------------------------------------------------------------ athletic / full body
        e("box_jump", "Box Jump", QUADS, BODYWEIGHT, listOf(GLUTES, CALVES), REPS_ONLY, rest = 120,
            cue = "Explode up, land soft and quiet. Step down, never jump down."),
        e("broad_jump", "Broad Jump", GLUTES, BODYWEIGHT, listOf(QUADS, HAMSTRINGS, CALVES), REPS_ONLY, rest = 120,
            cue = "Big arm swing, jump as far as you can, stick the landing."),
        e("depth_jump", "Depth Jump", QUADS, BODYWEIGHT, listOf(CALVES, GLUTES), REPS_ONLY, rest = 120,
            cue = "Step off a low box, rebound up instantly. Minimal ground contact."),
        e("lateral_bound", "Lateral Bound", GLUTES, BODYWEIGHT, listOf(ADDUCTORS, QUADS), REPS_ONLY, rest = 90,
            cue = "Jump sideways off one leg, stick the landing on the other. Reps per side."),
        e("sled_push", "Sled Push", FULL_BODY, OTHER, listOf(QUADS, GLUTES, CALVES), WEIGHT_DISTANCE, rest = 105,
            cue = "Low body angle, drive the knees, short powerful steps."),
        e("sled_drag", "Sled Drag (Backwards)", QUADS, OTHER, listOf(CALVES), WEIGHT_DISTANCE, rest = 90,
            cue = "Walk backwards with straps, small steps. Knee-friendly quad work."),
        e("power_clean", "Power Clean", FULL_BODY, BARBELL, listOf(TRAPS, GLUTES, HAMSTRINGS, QUADS), rest = 180,
            cue = "Explode from the floor, shrug and pull under, catch on the shoulders."),
        e("hang_clean", "Hang Clean", FULL_BODY, BARBELL, listOf(TRAPS, GLUTES, HAMSTRINGS), rest = 150,
            cue = "Start above the knees, jump the bar up, fast elbows."),
        e("thruster", "Thruster (Dumbbell)", FULL_BODY, DUMBBELL, listOf(QUADS, SHOULDERS, TRICEPS), rest = 90,
            cue = "Front squat straight into an overhead press in one motion."),
        e("burpee", "Burpee", FULL_BODY, BODYWEIGHT, listOf(CHEST, QUADS, CORE), REPS_ONLY, rest = 60,
            cue = "Chest to floor, jump up with a clap overhead."),
        e("med_ball_slam", "Medicine Ball Slam", FULL_BODY, OTHER, listOf(CORE, BACK, SHOULDERS), inc = 2.0, rest = 60,
            cue = "Reach tall, slam the ball with everything you have."),
        e("med_ball_throw", "Rotational Med Ball Throw", OBLIQUES, OTHER, listOf(CORE, SHOULDERS, GLUTES), inc = 2.0, rest = 75,
            cue = "Side-on to a wall, load the back hip and throw hard. Reps per side."),
        e("band_pull_apart", "Band Pull-Apart", SHOULDERS, BAND, listOf(TRAPS, BACK), REPS_ONLY, rest = 45,
            cue = "Arms straight at shoulder height, pull the band to the chest."),
    )

    val byId: Map<String, Exercise> = all.associateBy { it.id }
}
