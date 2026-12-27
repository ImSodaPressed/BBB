package com.bbb.app

import com.bbb.app.Muscle.ABS
import com.bbb.app.Muscle.ADDUCTORS
import com.bbb.app.Muscle.BICEPS
import com.bbb.app.Muscle.CALVES
import com.bbb.app.Muscle.CHEST
import com.bbb.app.Muscle.FOREARMS
import com.bbb.app.Muscle.GLUTES
import com.bbb.app.Muscle.HAMSTRINGS
import com.bbb.app.Muscle.LATS
import com.bbb.app.Muscle.LOWER_BACK
import com.bbb.app.Muscle.QUADS
import com.bbb.app.Muscle.SHOULDERS
import com.bbb.app.Muscle.TRICEPS
import com.bbb.app.Muscle.UPPER_BACK

enum class ExerciseKind(val label: String) { WEIGHTS("Weights"), CABLES("Cables"), CALISTHENICS("Calisthenics"), RINGS("Rings") }
enum class Equip { BARBELL, DUMBBELL, CABLE, MACHINE, NONE, RINGS }

/**
 * One exercise in the library: what it works (primary = main movers, helpers count half a set in
 * the weekly muscle figures), how to do it, and which demo animation shows it (DemoMotions.kt).
 */
class ExerciseInfo(
    val name: String,
    val group: String,
    val kind: ExerciseKind,
    val equip: Equip,
    val motion: String,
    val primary: List<Muscle>,
    val helpers: List<Muscle>,
    val cues: List<String>,
)

object ExerciseCatalog {
    val GROUPS = listOf("Chest", "Back", "Legs", "Shoulders", "Arms", "Core", "Full body")

    private val W = ExerciseKind.WEIGHTS
    private val C = ExerciseKind.CALISTHENICS
    private val CB = ExerciseKind.CABLES
    private val R = ExerciseKind.RINGS
    private fun x(
        name: String, group: String, kind: ExerciseKind, equip: Equip, motion: String,
        primary: List<Muscle>, helpers: List<Muscle>, vararg cues: String,
    ) = ExerciseInfo(name, group, kind, equip, motion, primary, helpers, cues.toList())
    private fun m(vararg ms: Muscle) = ms.toList()
    private val none = emptyList<Muscle>()

    val ALL: List<ExerciseInfo> = listOf(
        // ------------------------------------------------------------ chest (weights)
        x("Bench Press", "Chest", W, Equip.BARBELL, "BENCH", m(CHEST), m(SHOULDERS, TRICEPS),
            "Feet flat, shoulder blades pinched together on the bench.", "Lower the bar to mid-chest, then press up and slightly back over your shoulders."),
        x("Incline Bench Press", "Chest", W, Equip.BARBELL, "BENCH", m(CHEST), m(SHOULDERS, TRICEPS),
            "Set the bench to about 30°.", "Touch the bar to your upper chest and press straight up."),
        x("Decline Bench Press", "Chest", W, Equip.BARBELL, "BENCH", m(CHEST), m(TRICEPS, SHOULDERS),
            "Hook your feet in and lie back on the decline.", "Lower the bar to your lower chest, press back up."),
        x("Dumbbell Bench Press", "Chest", W, Equip.DUMBBELL, "BENCH", m(CHEST), m(SHOULDERS, TRICEPS),
            "Start with the dumbbells over your chest, palms facing your feet.", "Lower until your elbows are just below the bench, then press together."),
        x("Incline Dumbbell Press", "Chest", W, Equip.DUMBBELL, "BENCH", m(CHEST), m(SHOULDERS, TRICEPS),
            "Bench at 30–45°.", "Lower the dumbbells beside your upper chest, press up and in."),
        x("Chest Fly", "Chest", W, Equip.DUMBBELL, "FLY", m(CHEST), m(SHOULDERS),
            "Lie on a flat bench, a soft bend in your elbows the whole time.", "Open your arms wide until you feel a chest stretch, then hug them back together."),
        x("Incline Dumbbell Fly", "Chest", W, Equip.DUMBBELL, "FLY", m(CHEST), m(SHOULDERS),
            "Bench at about 30°, elbows slightly bent.", "Lower in a wide arc, squeeze back up over your upper chest."),
        // cable chest flies by pulley height: high pulleys = lower chest, chest height = middle, low = upper chest
        x("High Cable Chest Fly", "Chest", CB, Equip.CABLE, "CABLE_FLY", m(CHEST), m(SHOULDERS),
            "Pulleys set high, a handle in each hand, step forward with a slight lean, soft bend in the elbows.", "Bring your hands down and together in front of your hips, squeeze, open slowly."),
        x("Cable Chest Fly", "Chest", CB, Equip.CABLE, "CABLE_FLY_MID", m(CHEST), m(SHOULDERS),
            "Pulleys at chest height, a handle in each hand, step forward, soft bend in the elbows.", "Hug your hands together in front of your chest, squeeze, open slowly until you feel a stretch."),
        x("Low Cable Chest Fly", "Chest", CB, Equip.CABLE, "CABLE_FLY_LOW", m(CHEST), m(SHOULDERS),
            "Pulleys set low, a handle in each hand, step forward, palms up, soft bend in the elbows.", "Sweep your hands up and together to chin height, squeeze your upper chest, lower slowly."),
        x("Cable Crossover", "Chest", CB, Equip.CABLE, "CABLE_FLY", m(CHEST), m(SHOULDERS),
            "Pulleys set high, one step forward, slight lean.", "Bring the handles down and together in front of your hips, squeeze, return slowly."),
        x("Pec Deck", "Chest", W, Equip.MACHINE, "PEC_DECK", m(CHEST), m(SHOULDERS),
            "Seat set so the handles are at chest height.", "Bring the pads together in front of you, pause, open slowly."),
        x("Machine Chest Press", "Chest", W, Equip.MACHINE, "BENCH", m(CHEST), m(SHOULDERS, TRICEPS),
            "Handles level with mid-chest, back against the pad.", "Press out until your arms are straight, return under control."),
        x("Dumbbell Pullover", "Chest", W, Equip.DUMBBELL, "PULLOVER", m(CHEST, LATS), m(TRICEPS),
            "Hold one dumbbell over your chest with both hands.", "Lower it back behind your head with slightly bent elbows, then pull it back over."),

        // ------------------------------------------------------------ chest (bodyweight)
        x("Push-up", "Chest", C, Equip.NONE, "PUSHUP", m(CHEST), m(SHOULDERS, TRICEPS, ABS),
            "Hands under your shoulders, body in one straight line.", "Lower your chest to just above the floor, elbows about 45° from your body, push back up."),
        x("Wide Push-up", "Chest", C, Equip.NONE, "PUSHUP", m(CHEST), m(SHOULDERS, TRICEPS, ABS),
            "Hands wider than your shoulders.", "Lower your chest between your hands, keep your hips level."),
        x("Diamond Push-up", "Chest", C, Equip.NONE, "PUSHUP", m(TRICEPS, CHEST), m(SHOULDERS, ABS),
            "Thumbs and index fingers touch under your chest.", "Keep your elbows close to your sides as you lower."),
        x("Incline Push-up", "Chest", C, Equip.NONE, "PUSHUP", m(CHEST), m(SHOULDERS, TRICEPS),
            "Hands on a bench or counter (easier than the floor).", "Lower your chest to the edge, push back up with a straight body."),
        x("Decline Push-up", "Chest", C, Equip.NONE, "PUSHUP", m(CHEST, SHOULDERS), m(TRICEPS, ABS),
            "Feet up on a bench, hands on the floor.", "Lower your face toward the floor between your hands, push up."),
        x("Archer Push-up", "Chest", C, Equip.NONE, "PUSHUP", m(CHEST), m(SHOULDERS, TRICEPS, ABS),
            "Hands very wide.", "Shift down toward one hand while the other arm stays straight; alternate sides."),
        x("Clap Push-up", "Chest", C, Equip.NONE, "PUSHUP", m(CHEST), m(SHOULDERS, TRICEPS),
            "Start from a normal push-up position.", "Push up hard enough for your hands to leave the floor, clap, land softly."),
        x("Dips", "Chest", C, Equip.NONE, "DIP", m(CHEST, TRICEPS), m(SHOULDERS),
            "Arms straight on parallel bars, lean slightly forward.", "Lower until your shoulders are just below your elbows, press back up."),
        x("Bench Dips", "Arms", C, Equip.NONE, "BENCH_DIP", m(TRICEPS), m(CHEST, SHOULDERS),
            "Hands on the edge of a bench behind you, legs out.", "Bend your elbows straight back to about 90°, press up."),

        // ------------------------------------------------------------ back (weights)
        x("Deadlift", "Back", W, Equip.BARBELL, "DEADLIFT", m(LOWER_BACK, GLUTES, HAMSTRINGS), m(QUADS, UPPER_BACK, FOREARMS, LATS),
            "Bar over mid-foot, flat back, chest up.", "Push the floor away and stand tall; lower by pushing your hips back."),
        x("Sumo Deadlift", "Back", W, Equip.BARBELL, "DEADLIFT", m(GLUTES, QUADS, LOWER_BACK), m(HAMSTRINGS, UPPER_BACK, FOREARMS),
            "Wide stance, toes out, hands inside your knees.", "Spread your knees, keep your chest up and stand the bar straight up."),
        x("Rack Pull", "Back", W, Equip.BARBELL, "RDL", m(LOWER_BACK, UPPER_BACK), m(GLUTES, HAMSTRINGS, FOREARMS),
            "Bar on pins just below your knees.", "Pull to standing, squeeze your shoulder blades at the top."),
        x("Barbell Row", "Back", W, Equip.BARBELL, "ROW", m(UPPER_BACK, LATS), m(BICEPS, LOWER_BACK, FOREARMS),
            "Hinge forward to about 45°, back flat.", "Pull the bar to your lower ribs, elbows back, lower with control."),
        x("Pendlay Row", "Back", W, Equip.BARBELL, "ROW", m(UPPER_BACK, LATS), m(BICEPS, LOWER_BACK),
            "Torso almost parallel to the floor, bar starts on the floor.", "Row explosively to your chest, set it back down each rep."),
        x("Dumbbell Row", "Back", W, Equip.DUMBBELL, "ROW", m(LATS, UPPER_BACK), m(BICEPS),
            "One hand and knee on a bench, back flat.", "Pull the dumbbell to your hip, elbow close to your side."),
        x("Seated Cable Row", "Back", CB, Equip.CABLE, "ROW_SEATED", m(UPPER_BACK, LATS), m(BICEPS),
            "Sit tall, knees slightly bent.", "Pull the handle to your stomach, squeeze your shoulder blades, reach forward slowly."),
        x("T-Bar Row", "Back", W, Equip.BARBELL, "ROW", m(UPPER_BACK, LATS), m(BICEPS, LOWER_BACK),
            "Straddle the bar, hinge forward with a flat back.", "Pull the handle to your chest, lower until your arms are straight."),
        x("Chest-Supported Row", "Back", W, Equip.DUMBBELL, "ROW", m(UPPER_BACK, LATS), m(BICEPS),
            "Chest on an incline bench, dumbbells hanging.", "Row both dumbbells up, squeeze, lower slowly."),
        x("Lat Pulldown", "Back", CB, Equip.CABLE, "PULLDOWN", m(LATS), m(BICEPS, UPPER_BACK),
            "Grip a little wider than your shoulders, thighs under the pads.", "Pull the bar to your upper chest, leading with your elbows."),
        x("Close-Grip Pulldown", "Back", CB, Equip.CABLE, "PULLDOWN", m(LATS), m(BICEPS, UPPER_BACK),
            "Use a V-handle, lean back slightly.", "Pull to your upper chest, elbows down and back."),
        x("Straight-Arm Pulldown", "Back", CB, Equip.CABLE, "STRAIGHT_ARM", m(LATS), m(TRICEPS),
            "Stand at a high pulley, arms straight, slight hinge.", "Sweep the bar down to your thighs with straight arms."),
        x("Face Pull", "Back", CB, Equip.CABLE, "FACE_PULL", m(UPPER_BACK), m(SHOULDERS),
            "Rope at face height, thumbs toward you.", "Pull the rope toward your face, hands ending beside your ears."),
        x("Good Morning", "Back", W, Equip.BARBELL, "GOOD_MORNING", m(HAMSTRINGS, LOWER_BACK), m(GLUTES),
            "Bar on your upper back, soft knees.", "Push your hips back until your torso is near parallel, then stand up."),
        x("Back Extension", "Back", W, Equip.MACHINE, "GOOD_MORNING", m(LOWER_BACK), m(GLUTES, HAMSTRINGS),
            "Hips on the pad, feet locked in.", "Lower your torso, then raise it until your body is straight."),

        // ------------------------------------------------------------ back (bodyweight)
        x("Pull-up", "Back", C, Equip.NONE, "PULLUP", m(LATS), m(BICEPS, UPPER_BACK, FOREARMS),
            "Overhand grip slightly wider than your shoulders, start from a dead hang.", "Pull until your chin clears the bar, lower all the way down."),
        x("Chin-up", "Back", C, Equip.NONE, "PULLUP", m(LATS, BICEPS), m(UPPER_BACK, FOREARMS),
            "Underhand grip, shoulder width.", "Pull your chest toward the bar, lower slowly."),
        x("Wide-Grip Pull-up", "Back", C, Equip.NONE, "PULLUP", m(LATS), m(UPPER_BACK, BICEPS),
            "Hands well outside your shoulders.", "Pull your chest up toward the bar, elbows out and down."),
        x("Negative Pull-up", "Back", C, Equip.NONE, "PULLUP", m(LATS), m(BICEPS, UPPER_BACK),
            "Jump or step up so your chin is over the bar.", "Lower yourself as slowly as you can (3–5 seconds)."),
        x("Muscle-up", "Back", C, Equip.NONE, "MUSCLE_UP", m(LATS, CHEST, TRICEPS), m(BICEPS, SHOULDERS, ABS),
            "Explosive pull-up to your lower chest.", "Lean forward over the bar and press up to straight arms."),
        x("Inverted Row", "Back", C, Equip.NONE, "INV_ROW", m(UPPER_BACK, LATS), m(BICEPS, ABS),
            "Hang under a bar at waist height, heels on the floor, body straight.", "Pull your chest to the bar, lower with control."),
        x("Superman", "Back", C, Equip.NONE, "SUPERMAN", m(LOWER_BACK), m(GLUTES, UPPER_BACK),
            "Lie face down, arms reaching forward.", "Lift your arms, chest and legs a few inches, hold, lower."),

        // ------------------------------------------------------------ legs (weights)
        x("Squat", "Legs", W, Equip.BARBELL, "SQUAT", m(QUADS, GLUTES), m(HAMSTRINGS, LOWER_BACK),
            "Bar on your upper back, feet shoulder width, toes slightly out.", "Sit down between your heels until your thighs are about level, drive back up."),
        x("Front Squat", "Legs", W, Equip.BARBELL, "FRONT_SQUAT", m(QUADS), m(GLUTES, ABS, UPPER_BACK),
            "Bar resting on the front of your shoulders, elbows high.", "Squat straight down keeping your torso upright."),
        x("Goblet Squat", "Legs", W, Equip.DUMBBELL, "GOBLET", m(QUADS, GLUTES), m(ABS),
            "Hold a dumbbell against your chest.", "Squat down between your knees, chest tall, stand back up."),
        x("Hack Squat", "Legs", W, Equip.MACHINE, "SQUAT", m(QUADS), m(GLUTES),
            "Back against the pad, feet mid-platform.", "Lower until your knees are about 90°, press back up."),
        x("Leg Press", "Legs", W, Equip.MACHINE, "LEG_PRESS", m(QUADS), m(GLUTES),
            "Feet shoulder width on the platform, back flat on the seat.", "Lower until your knees are near your chest, press without locking your knees."),
        x("Romanian Deadlift", "Legs", W, Equip.BARBELL, "RDL", m(HAMSTRINGS, GLUTES), m(LOWER_BACK, FOREARMS),
            "Start standing, soft knees.", "Slide the bar down your thighs by pushing your hips back; stand when your hamstrings stretch."),
        x("Stiff-Leg Deadlift", "Legs", W, Equip.BARBELL, "RDL", m(HAMSTRINGS), m(GLUTES, LOWER_BACK),
            "Legs nearly straight.", "Hinge at the hips with a flat back, lower to mid-shin, stand up."),
        x("Lunge", "Legs", W, Equip.DUMBBELL, "LUNGE", m(QUADS, GLUTES), m(HAMSTRINGS),
            "Step forward, torso upright.", "Lower until your back knee nearly touches the floor, push back to standing."),
        x("Walking Lunge", "Legs", W, Equip.DUMBBELL, "LUNGE", m(QUADS, GLUTES), m(HAMSTRINGS),
            "Long steps, upright torso.", "Lunge down, then step the back foot through into the next lunge."),
        x("Bulgarian Split Squat", "Legs", W, Equip.DUMBBELL, "SPLIT_SQUAT", m(QUADS, GLUTES), m(HAMSTRINGS),
            "Back foot on a bench, front foot well forward.", "Drop your back knee straight down, drive up through your front heel."),
        x("Step-up", "Legs", W, Equip.DUMBBELL, "STEP_UP", m(QUADS, GLUTES), m(HAMSTRINGS),
            "Whole foot on a knee-height box.", "Drive up through that heel until standing tall on the box, step down slowly."),
        x("Leg Extension", "Legs", W, Equip.MACHINE, "LEG_EXT", m(QUADS), none,
            "Pad on your lower shins, knees in line with the machine's pivot.", "Straighten your legs, squeeze, lower slowly."),
        x("Leg Curl", "Legs", W, Equip.MACHINE, "LEG_CURL", m(HAMSTRINGS), none,
            "Lie face down, pad just above your heels.", "Curl your heels toward your glutes, lower slowly."),
        x("Hip Thrust", "Legs", W, Equip.BARBELL, "HIP_THRUST", m(GLUTES), m(HAMSTRINGS),
            "Upper back on a bench, bar across your hips.", "Drive your hips up until your body is flat from knees to shoulders, squeeze."),
        x("Cable Kickback", "Legs", CB, Equip.CABLE, "KICKBACK_LEG", m(GLUTES), m(HAMSTRINGS),
            "Ankle strap on, hold the machine, slight forward lean.", "Kick your leg straight back, squeeze your glute, return slowly."),
        // hip abductors (outer hip = glute medius / minimus) and adductors (inner thigh)
        x("Hip Abduction Machine", "Legs", W, Equip.MACHINE, "HIP_ABDUCT", m(GLUTES), none,
            "Sit tall with your back on the pad, pads on the outside of your knees.", "Push your knees apart as far as you can, pause, bring them back slowly."),
        x("Hip Adduction Machine", "Legs", W, Equip.MACHINE, "HIP_ADDUCT", m(ADDUCTORS), none,
            "Sit tall, pads on the inside of your knees, start with your legs apart.", "Squeeze your knees together, pause, let them open slowly to a comfortable stretch."),
        x("Cable Hip Abduction", "Legs", CB, Equip.CABLE, "CABLE_ABDUCT", m(GLUTES), none,
            "Low pulley, ankle strap on the leg farthest from the machine, hold on for balance.", "Lift the leg out to the side without leaning, lower slowly."),
        x("Cable Hip Adduction", "Legs", CB, Equip.CABLE, "CABLE_ADDUCT", m(ADDUCTORS), none,
            "Low pulley, ankle strap on the leg nearest the machine, start with that leg out to the side.", "Sweep the leg in and just past your standing foot, return slowly."),
        x("Copenhagen Plank", "Legs", C, Equip.NONE, "COPENHAGEN", m(ADDUCTORS), m(ABS),
            "Side plank on your forearm, top foot (or knee, for an easier version) on a bench, bottom leg under it.", "Lift your hips into a straight line and hold; squeeze with the inner thigh of the top leg."),
        x("Calf Raise", "Legs", W, Equip.MACHINE, "CALF", m(CALVES), none,
            "Balls of your feet on the edge of a step.", "Rise as high as you can, pause, lower your heels below the step."),
        x("Seated Calf Raise", "Legs", W, Equip.MACHINE, "CALF", m(CALVES), none,
            "Pad on your knees, balls of your feet on the platform.", "Raise your heels all the way, lower for a full stretch."),

        // ------------------------------------------------------------ legs (bodyweight)
        x("Bodyweight Squat", "Legs", C, Equip.NONE, "BW_SQUAT", m(QUADS, GLUTES), m(HAMSTRINGS),
            "Feet shoulder width, arms forward for balance.", "Sit down until your thighs are level, stand up tall."),
        x("Jump Squat", "Legs", C, Equip.NONE, "JUMP", m(QUADS, GLUTES), m(CALVES, HAMSTRINGS),
            "Quarter squat, arms back.", "Jump as high as you can, land softly and sink straight into the next one."),
        x("Pistol Squat", "Legs", C, Equip.NONE, "PISTOL", m(QUADS, GLUTES), m(HAMSTRINGS, ABS),
            "Stand on one leg, the other straight out in front.", "Squat all the way down on one leg, stand back up without touching down."),
        x("Jumping Lunge", "Legs", C, Equip.NONE, "LUNGE", m(QUADS, GLUTES), m(HAMSTRINGS, CALVES),
            "Start in a lunge.", "Jump and switch legs in the air, land softly in a lunge."),
        x("Box Jump", "Legs", C, Equip.NONE, "BOX_JUMP", m(QUADS, GLUTES), m(CALVES, HAMSTRINGS),
            "Stand an arm's length from a sturdy box.", "Swing your arms and jump onto the box, land softly, step down."),
        x("Nordic Curl", "Legs", C, Equip.NONE, "NORDIC", m(HAMSTRINGS), m(GLUTES),
            "Kneel with your heels anchored under something heavy.", "Lower your body forward as slowly as you can, catch yourself, push back up."),
        x("Glute Bridge", "Legs", C, Equip.NONE, "BRIDGE", m(GLUTES), m(HAMSTRINGS),
            "Lie on your back, knees bent, feet flat.", "Squeeze your glutes and lift your hips until your body is straight, lower."),
        x("Single-Leg Glute Bridge", "Legs", C, Equip.NONE, "BRIDGE", m(GLUTES), m(HAMSTRINGS, ABS),
            "One foot flat, the other leg straight up.", "Drive up through the planted heel, keep your hips level."),
        x("Lateral Band Walk", "Legs", C, Equip.NONE, "BAND_WALK", m(GLUTES), m(QUADS),
            "Mini band just above your knees, feet hip width, quarter squat.", "Step sideways, then bring the other foot only part way so the band stays tight. Walk both ways."),
        x("Side-Lying Leg Raise", "Legs", C, Equip.NONE, "SIDE_LEG_RAISE", m(GLUTES), none,
            "Lie on your side, head on your arm, legs straight and stacked.", "Lift the top leg about 45° with your toes pointing forward, lower slowly."),
        x("Wall Sit", "Legs", C, Equip.NONE, "WALL_SIT", m(QUADS), m(GLUTES),
            "Back flat against a wall.", "Slide down until your thighs are level and hold."),
        x("Single-Leg Calf Raise", "Legs", C, Equip.NONE, "CALF", m(CALVES), none,
            "Stand on one foot on a step, hold a wall.", "Rise up high on your toes, lower slowly below the step."),

        // ------------------------------------------------------------ shoulders
        x("Overhead Press", "Shoulders", W, Equip.BARBELL, "PRESS_OVERHEAD", m(SHOULDERS), m(TRICEPS, UPPER_BACK),
            "Bar on the front of your shoulders, glutes and abs tight.", "Press straight overhead, moving your head back out of the way, lock out."),
        x("Dumbbell Shoulder Press", "Shoulders", W, Equip.DUMBBELL, "PRESS_OVERHEAD", m(SHOULDERS), m(TRICEPS),
            "Dumbbells at shoulder height, palms forward.", "Press up until your arms are straight, lower to your shoulders."),
        x("Arnold Press", "Shoulders", W, Equip.DUMBBELL, "PRESS_OVERHEAD", m(SHOULDERS), m(TRICEPS),
            "Start with palms facing you at chin height.", "Rotate your palms forward as you press overhead."),
        x("Push Press", "Shoulders", W, Equip.BARBELL, "PRESS_OVERHEAD", m(SHOULDERS), m(TRICEPS, QUADS),
            "Bar on your shoulders, small knee dip.", "Drive up with your legs and press the bar overhead in one motion."),
        x("Lateral Raise", "Shoulders", W, Equip.DUMBBELL, "RAISE_SIDE", m(SHOULDERS), m(UPPER_BACK),
            "Dumbbells at your sides, slight bend in the elbows.", "Raise your arms out to the sides to shoulder height, lower slowly."),
        x("Cable Lateral Raise", "Shoulders", CB, Equip.CABLE, "CABLE_RAISE_SIDE", m(SHOULDERS), none,
            "Low pulley on the opposite side.", "Raise your arm out to the side to shoulder height."),
        x("Front Raise", "Shoulders", W, Equip.DUMBBELL, "RAISE_FRONT", m(SHOULDERS), none,
            "Dumbbells in front of your thighs.", "Raise straight arms in front to shoulder height, lower slowly."),
        x("Rear Delt Fly", "Shoulders", W, Equip.DUMBBELL, "REAR_FLY", m(UPPER_BACK), m(SHOULDERS),
            "Hinge forward, dumbbells hanging.", "Raise your arms out and back, squeezing your shoulder blades."),
        x("Upright Row", "Shoulders", W, Equip.BARBELL, "UPRIGHT_ROW", m(SHOULDERS, UPPER_BACK), m(BICEPS),
            "Hands about shoulder width.", "Pull the bar up your body to chest height, elbows leading."),
        x("Shrug", "Shoulders", W, Equip.DUMBBELL, "SHRUG", m(UPPER_BACK), m(FOREARMS),
            "Stand tall with heavy dumbbells.", "Lift your shoulders straight up to your ears, pause, lower."),
        x("Pike Push-up", "Shoulders", C, Equip.NONE, "PIKE_PU", m(SHOULDERS), m(TRICEPS, UPPER_BACK),
            "Hips high in an upside-down V.", "Lower the top of your head toward the floor between your hands, press up."),
        x("Handstand Push-up", "Shoulders", C, Equip.NONE, "HSPU", m(SHOULDERS, TRICEPS), m(UPPER_BACK, ABS),
            "Kick up into a handstand against a wall.", "Lower your head to the floor, press back to straight arms."),
        x("Handstand", "Shoulders", C, Equip.NONE, "HANDSTAND", m(SHOULDERS), m(TRICEPS, ABS, UPPER_BACK),
            "Hands shoulder width, push the floor away.", "Stack hips over shoulders, squeeze legs together, hold."),

        // ------------------------------------------------------------ arms
        x("Barbell Curl", "Arms", W, Equip.BARBELL, "CURL", m(BICEPS), m(FOREARMS),
            "Elbows pinned to your sides.", "Curl the bar to your shoulders without swinging, lower all the way."),
        x("EZ-Bar Curl", "Arms", W, Equip.BARBELL, "CURL", m(BICEPS), m(FOREARMS),
            "Grip the angled parts of the bar.", "Curl up, squeeze, lower slowly."),
        x("Dumbbell Curl", "Arms", W, Equip.DUMBBELL, "CURL", m(BICEPS), m(FOREARMS),
            "Palms forward, elbows by your sides.", "Curl the dumbbells up, turning your pinkies up at the top."),
        x("Hammer Curl", "Arms", W, Equip.DUMBBELL, "CURL", m(BICEPS, FOREARMS), none,
            "Palms facing each other.", "Curl straight up without twisting, lower slowly."),
        x("Preacher Curl", "Arms", W, Equip.BARBELL, "CURL", m(BICEPS), none,
            "Upper arms flat on the preacher pad.", "Curl up, lower until your arms are almost straight."),
        x("Incline Dumbbell Curl", "Arms", W, Equip.DUMBBELL, "CURL", m(BICEPS), none,
            "Lie back on an incline bench, arms hanging.", "Curl without moving your elbows forward."),
        x("Concentration Curl", "Arms", W, Equip.DUMBBELL, "CURL", m(BICEPS), none,
            "Seated, elbow braced on your inner thigh.", "Curl the dumbbell to your shoulder, squeeze."),
        x("Cable Curl", "Arms", CB, Equip.CABLE, "CABLE_CURL", m(BICEPS), m(FOREARMS),
            "Low pulley, step back.", "Curl the handle up, keep your elbows still."),
        x("Reverse Curl", "Arms", W, Equip.BARBELL, "CURL", m(FOREARMS, BICEPS), none,
            "Overhand grip.", "Curl the bar up keeping your wrists straight."),
        x("Wrist Curl", "Arms", W, Equip.DUMBBELL, "CURL", m(FOREARMS), none,
            "Forearms on your thighs, palms up.", "Curl just your wrists up and down."),
        x("Tricep Pushdown", "Arms", CB, Equip.CABLE, "PUSHDOWN", m(TRICEPS), none,
            "High pulley, elbows tucked at your sides.", "Push the bar down until your arms are straight, return to 90°."),
        x("Rope Pushdown", "Arms", CB, Equip.CABLE, "PUSHDOWN", m(TRICEPS), none,
            "High pulley with a rope.", "Push down and spread the rope apart at the bottom."),
        x("Skull Crusher", "Arms", W, Equip.BARBELL, "SKULL", m(TRICEPS), none,
            "Lie on a bench, bar over your forehead.", "Bend only your elbows to lower the bar toward your head, extend back up."),
        x("Overhead Tricep Extension", "Arms", W, Equip.DUMBBELL, "OH_EXT", m(TRICEPS), none,
            "Hold one dumbbell overhead with both hands.", "Lower it behind your head, elbows pointing up, extend."),
        x("Close-Grip Bench Press", "Arms", W, Equip.BARBELL, "BENCH", m(TRICEPS, CHEST), m(SHOULDERS),
            "Hands about shoulder width.", "Lower to your lower chest, elbows tucked, press up."),
        x("Tricep Kickback", "Arms", W, Equip.DUMBBELL, "KICKBACK_ARM", m(TRICEPS), none,
            "Hinge forward, upper arm parallel to the floor.", "Straighten your arm back, squeeze, return."),

        // ------------------------------------------------------------ core
        x("Plank", "Core", C, Equip.NONE, "PLANK", m(ABS), m(SHOULDERS),
            "Forearms under shoulders, body straight from head to heels.", "Squeeze your glutes and abs and hold; don't let your hips sag."),
        x("Side Plank", "Core", C, Equip.NONE, "SIDE_PLANK", m(ABS), m(SHOULDERS, GLUTES),
            "On one forearm, feet stacked.", "Lift your hips into a straight line and hold."),
        x("Crunch", "Core", C, Equip.NONE, "CRUNCH", m(ABS), none,
            "Lie on your back, knees bent.", "Curl your shoulders off the floor, pause, lower."),
        x("Sit-up", "Core", C, Equip.NONE, "SITUP", m(ABS), none,
            "Knees bent, feet anchored.", "Roll all the way up to sitting, lower with control."),
        x("Bicycle Crunch", "Core", C, Equip.NONE, "CRUNCH", m(ABS), none,
            "Hands by your head, legs up.", "Bring each elbow toward the opposite knee as you extend the other leg."),
        x("V-up", "Core", C, Equip.NONE, "VUP", m(ABS), none,
            "Lie flat, arms overhead.", "Lift your legs and torso together to touch your toes, lower slowly."),
        x("Hanging Leg Raise", "Core", C, Equip.NONE, "HANG_LEG_RAISE", m(ABS), m(FOREARMS),
            "Hang from a bar, no swinging.", "Raise straight legs to hip height or higher, lower slowly."),
        x("Hanging Knee Raise", "Core", C, Equip.NONE, "HANG_KNEE_RAISE", m(ABS), m(FOREARMS),
            "Hang from a bar.", "Pull your knees up to your chest, lower slowly."),
        x("Lying Leg Raise", "Core", C, Equip.NONE, "LYING_LEG_RAISE", m(ABS), none,
            "Lie flat, lower back pressed into the floor.", "Raise straight legs to vertical, lower without touching the floor."),
        x("Hollow Body Hold", "Core", C, Equip.NONE, "HOLLOW", m(ABS), none,
            "Lower back flat on the floor.", "Lift your shoulders and legs a few inches and hold."),
        x("Dragon Flag", "Core", C, Equip.NONE, "LYING_LEG_RAISE", m(ABS), m(LATS),
            "Lie on a bench gripping it behind your head.", "Raise your whole body straight up from the shoulders, lower slowly."),
        x("L-sit", "Core", C, Equip.NONE, "LSIT", m(ABS), m(TRICEPS, SHOULDERS),
            "Hands on the floor or parallel bars beside your hips.", "Press down to lift your body and hold your legs straight out."),
        x("Ab Wheel", "Core", C, Equip.NONE, "AB_WHEEL", m(ABS), m(LATS),
            "Kneel holding the wheel under your shoulders.", "Roll out as far as you can with a flat back, pull back in with your abs."),
        x("Russian Twist", "Core", C, Equip.NONE, "TWIST", m(ABS), none,
            "Sit leaning back, feet up or on the floor.", "Rotate your hands from side to side."),
        x("Mountain Climber", "Core", C, Equip.NONE, "MOUNTAIN", m(ABS), m(SHOULDERS, QUADS),
            "Push-up position.", "Drive your knees to your chest one after the other, quickly."),
        x("Front Lever", "Core", C, Equip.NONE, "FRONT_LEVER", m(LATS, ABS), m(UPPER_BACK),
            "Hang from a bar with straight arms.", "Pull your body up to horizontal, face up, and hold."),
        x("Cable Crunch", "Core", CB, Equip.CABLE, "CABLE_CRUNCH", m(ABS), none,
            "Kneel facing a high pulley, rope by your head.", "Crunch down by rounding your spine, not by sitting back."),
        x("Weighted Sit-up", "Core", W, Equip.DUMBBELL, "SITUP", m(ABS), none,
            "Hold a plate or dumbbell on your chest.", "Sit all the way up, lower with control."),

        // ------------------------------------------------------------ full body
        x("Burpee", "Full body", C, Equip.NONE, "BURPEE", m(QUADS, CHEST), m(SHOULDERS, ABS, GLUTES, TRICEPS),
            "Squat down and put your hands on the floor.", "Jump your feet back, do a push-up, jump them in and leap up."),
        x("Jumping Jack", "Full body", C, Equip.NONE, "JUMPING_JACK", m(CALVES), m(SHOULDERS, GLUTES),
            "Stand tall, arms by your sides.", "Jump your feet out while raising your arms overhead, jump back."),
        x("Farmer's Carry", "Full body", W, Equip.DUMBBELL, "WALK", m(FOREARMS, UPPER_BACK), m(ABS, GLUTES),
            "Heavy dumbbells at your sides, stand tall.", "Walk with short, steady steps, shoulders back."),
        x("Kettlebell Swing", "Full body", W, Equip.DUMBBELL, "SWING", m(GLUTES, HAMSTRINGS), m(LOWER_BACK, SHOULDERS),
            "Hinge and hike the bell back between your legs.", "Snap your hips forward to swing it to chest height."),
        // ------------------------------------------------------------ more cable work
        x("Low-to-High Cable Fly", "Chest", CB, Equip.CABLE, "CABLE_FLY_LOW", m(CHEST), m(SHOULDERS),
            "Pulleys at the bottom, a handle in each hand, a slight bend in the elbows.", "Sweep the hands up and together to chin height — think upper chest — then lower slowly."),
        x("Single-Arm Cable Row", "Back", CB, Equip.CABLE, "CABLE_ROW_STAND", m(LATS, UPPER_BACK), m(BICEPS),
            "Staggered stance, pulley about chest height, arm long and reaching.", "Drive the elbow back past your ribs, squeeze the shoulder blade, reach forward again."),
        x("Cable Pull-Through", "Legs", CB, Equip.CABLE, "PULL_THROUGH", m(GLUTES, HAMSTRINGS), m(LOWER_BACK),
            "Face away from a low pulley, rope between your legs, soft knees.", "Push your hips back until you feel the hamstrings, then snap them forward and squeeze."),
        x("Cable Woodchopper", "Core", CB, Equip.CABLE, "WOODCHOP", m(ABS), m(SHOULDERS),
            "Pulley high on one side, both hands on the handle, arms long.", "Rotate through your torso and pull down across your body to the opposite hip, pivoting the back foot."),
        x("Cable Y-Raise", "Shoulders", CB, Equip.CABLE, "Y_RAISE", m(SHOULDERS), m(UPPER_BACK),
            "Two low pulleys, cables crossed, thumbs up.", "Raise your arms up and out into a Y over your head, then lower with control."),
        x("Cable Upright Row", "Shoulders", CB, Equip.CABLE, "CABLE_UPRIGHT", m(SHOULDERS), m(UPPER_BACK, BICEPS),
            "Straight bar on a low pulley, hands about shoulder-width.", "Lead with the elbows, pull to mid-chest, elbows no higher than your shoulders."),
        // more cable delt work (rear delts count as upper back, like the dumbbell rear delt fly)
        x("Cable Rear Delt Fly", "Shoulders", CB, Equip.CABLE, "CABLE_REAR_FLY", m(UPPER_BACK), m(SHOULDERS),
            "Pulleys at shoulder height, cables crossed: right hand holds the left handle, left hand the right.", "Arms slightly bent, sweep them out to a T, squeeze your rear delts, return slowly."),
        x("Cable Shoulder Press", "Shoulders", CB, Equip.CABLE, "CABLE_PRESS", m(SHOULDERS), m(TRICEPS),
            "Low pulleys just behind you (or a bench between them), handles at your shoulders.", "Press straight up until your arms are locked out, lower under control."),
        x("Single-Arm Cable Rear Delt Row", "Shoulders", CB, Equip.CABLE, "FACE_PULL", m(UPPER_BACK), m(SHOULDERS, BICEPS),
            "Pulley at chest height, one handle, step back so the cable is tight.", "Pull your elbow back and out, wide and high, until your hand reaches your shoulder."),
        x("Behind-the-Back Cable Lateral Raise", "Shoulders", CB, Equip.CABLE, "CABLE_RAISE_SIDE", m(SHOULDERS), none,
            "Low pulley, cable runs behind your back to the far hand.", "Raise your arm out to the side to shoulder height, lower slowly."),
        x("Cable External Rotation", "Shoulders", CB, Equip.CABLE, "CABLE_EXT_ROT", m(SHOULDERS), none,
            "Pulley at elbow height, stand side-on, elbow tucked at your side and bent 90°.", "Rotate your forearm out away from your belly without moving the elbow; light weight, slow."),
        x("Cable Front Raise", "Shoulders", CB, Equip.CABLE, "CABLE_FRONT_RAISE", m(SHOULDERS), none,
            "Stand facing away from a low pulley, handle between your legs.", "Raise the handle straight in front of you to shoulder height, lower slowly."),
        x("Rope Hammer Curl", "Arms", CB, Equip.CABLE, "CABLE_CURL", m(BICEPS, FOREARMS), none,
            "Rope on a low pulley, palms facing each other, elbows pinned to your sides.", "Curl up without swinging, squeeze at the top, lower all the way."),
        // ---------------- gymnastic rings (unstable, so harder than the bar / floor version)
        x("Ring Dip", "Chest", R, Equip.RINGS, "RING_DIP", m(CHEST, TRICEPS), m(SHOULDERS, ABS),
            "Start in a support hold, arms locked, rings by your hips.", "Lower until your shoulders are just below your elbows, keep the rings close, press back up."),
        x("Ring Push-up", "Chest", R, Equip.RINGS, "RING_PUSHUP", m(CHEST), m(SHOULDERS, TRICEPS, ABS),
            "Rings a few inches off the floor, body straight, arms locked.", "Lower your chest between the rings, elbows close, press up and turn the rings out at the top."),
        x("Ring Support Hold", "Shoulders", R, Equip.RINGS, "RING_SUPPORT", m(TRICEPS, SHOULDERS), m(CHEST, ABS),
            "Jump up to the top of a dip, arms locked straight.", "Hold still with the rings by your hips, turned out a little; time it."),
        x("Ring Row", "Back", R, Equip.RINGS, "RING_ROW", m(UPPER_BACK, LATS), m(BICEPS, ABS),
            "Hang under the rings, body straight, heels on the floor. Lower rings or walk your feet forward to make it harder.", "Pull your chest up to the rings, squeeze your shoulder blades, lower slowly."),
        x("Ring Pull-up", "Back", R, Equip.RINGS, "RING_PULLUP", m(LATS), m(BICEPS, UPPER_BACK, FOREARMS),
            "Hang from the rings, arms straight; the rings can turn as you pull.", "Pull until your chin is over the rings, lower all the way."),
        x("Ring Chin-up", "Back", R, Equip.RINGS, "RING_PULLUP", m(LATS, BICEPS), m(UPPER_BACK, FOREARMS),
            "Hang from the rings with palms facing you.", "Pull until your chin is over the rings, lower all the way."),
        x("Ring Muscle-up", "Back", R, Equip.RINGS, "RING_MUSCLE_UP", m(LATS, CHEST, TRICEPS), m(BICEPS, SHOULDERS, ABS),
            "False grip (wrists over the rings), hang with arms straight.", "Pull the rings to your chest, roll your shoulders over them, then press out to a support."),
        x("Ring L-sit", "Core", R, Equip.RINGS, "RING_LSIT", m(ABS), m(TRICEPS, SHOULDERS, QUADS),
            "Support hold on the rings, arms locked.", "Lift both legs straight out level with your hips and hold; tuck the knees to make it easier."),
        x("Ring Front Lever", "Back", R, Equip.RINGS, "RING_FRONT_LEVER", m(LATS), m(ABS, UPPER_BACK),
            "Hang from the rings with straight arms.", "Pull your body up level, face up, arms straight; tuck the knees to make it easier, hold."),
        x("Ring Hanging Knee Raise", "Core", R, Equip.RINGS, "RING_HANG_KNEE", m(ABS), m(FOREARMS),
            "Hang from the rings, arms straight.", "Bring your knees up to your chest without swinging, lower slowly."),
        x("Ring Hanging Leg Raise", "Core", R, Equip.RINGS, "RING_HANG_LEG", m(ABS), m(FOREARMS),
            "Hang from the rings, arms straight, legs together.", "Raise straight legs to hip height or higher without swinging, lower slowly."),
    )

    private val byName: Map<String, ExerciseInfo> = ALL.associateBy { it.name.lowercase() }

    fun find(name: String): ExerciseInfo? = byName[name.trim().lowercase()]

    fun search(query: String): List<ExerciseInfo> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val words = q.split(' ').filter { it.isNotBlank() }
        return ALL.filter { e ->
            val hay = (e.name + " " + e.group + " " + e.primary.joinToString(" ") { it.label }).lowercase()
            words.all { it in hay }
        }.sortedBy { if (it.name.lowercase().startsWith(q)) 0 else 1 }
    }

    /** A YouTube search for a video of the exercise. */
    fun videoUrl(e: ExerciseInfo): String = "https://www.youtube.com/results?search_query=" + urlEncode("how to do ${e.name} proper form")
}
