package com.bbb.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/** Something Quick log asked the Gym to open. */
sealed class GymRequest {
    object NewWorkout : GymRequest()
    object Cardio : GymRequest()
    class StartRoutine(val routine: Routine) : GymRequest()
    /** Tapped a routine mission on the Bridge: go on it, or change today's workout. */
    class Mission(val routine: Routine) : GymRequest()
    /** Tapped the Train mission: pick a workout, then you're offered mission assist. */
    object TrainMission : GymRequest()
}

/** The Gym room. [tab]: 0 workout, 1 routines, 2 exercise library, 3 records. */
@Composable
fun TrainScreen(vm: MainViewModel, tab: Int = 0, request: GymRequest? = null, onRequestDone: () -> Unit = {}) {
    var editing by remember { mutableStateOf<Workout?>(null) }
    var editingRoutine by remember { mutableStateOf<Routine?>(null) }
    var cardioFor by remember { mutableStateOf(false) }
    val metric = vm.profile.metric
    // mission flow
    var editingCtx by remember { mutableStateOf<Routine?>(null) }      // routine the open workout came from (for rest times)
    var assisting by remember { mutableStateOf<Workout?>(null) }
    var assistCtx by remember { mutableStateOf<Routine?>(null) }
    var missionPrompt by remember { mutableStateOf<Routine?>(null) }
    var assistAsk by remember { mutableStateOf<Pair<Workout, Routine?>?>(null) }
    var assistNext by remember { mutableStateOf(false) }

    /** Open a workout; on a mission, first ask about mission assist. */
    fun start(w: Workout, r: Routine?) {
        if (assistNext) { assistNext = false; assistAsk = w to r } else { editingCtx = r; editing = w }
    }

    LaunchedEffect(request) {
        when (request) {
            null -> return@LaunchedEffect
            GymRequest.NewWorkout -> start(Workout(vm.newId(), vm.date.toString(), "Workout"), null)
            GymRequest.Cardio -> cardioFor = true
            is GymRequest.StartRoutine -> start(vm.workoutFromRoutine(request.routine), request.routine)
            is GymRequest.Mission -> missionPrompt = request.routine
            GymRequest.TrainMission -> assistNext = true
        }
        onRequestDone()
    }

    missionPrompt?.let { r ->
        AlertDialog(
            onDismissRequest = { missionPrompt = null },
            containerColor = Lofi.Panel,
            title = { Text("Mission: ${r.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    r.exercises.forEach { e ->
                        Text("${e.exercise} · ${e.sets} × ${e.repsText}" + (e.kg?.let { " · ${weightText(it, metric)}" } ?: ""), style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    PixelButton("Go on mission", color = Lofi.Lavender, modifier = Modifier.fillMaxWidth(), onClick = {
                        missionPrompt = null
                        assistAsk = vm.workoutFromRoutine(r) to r
                    })
                    PixelButton("Change today's workout", outlined = true, color = Lofi.Peach, modifier = Modifier.fillMaxWidth(), onClick = {
                        missionPrompt = null
                        assistNext = true
                    })
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { missionPrompt = null }) { Text("Not now", color = Lofi.Muted) } },
        )
    }
    assistAsk?.let { (w, r) ->
        AlertDialog(
            onDismissRequest = { assistAsk = null; editingCtx = r; editing = w },
            containerColor = Lofi.Panel,
            title = { Text("Mission assist?") },
            text = { Text("It walks you through every set: the exercise, the weight and reps to hit, and a rest timer between sets and exercises.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { assistAsk = null; assistCtx = r; assisting = w }) { Text("Yes, assist me", color = Lofi.Lavender) }
            },
            dismissButton = {
                TextButton(onClick = { assistAsk = null; editingCtx = r; editing = w }) { Text("No, just log it", color = Lofi.Muted) }
            },
        )
    }

    assisting?.let { w ->
        MissionAssist(vm, w, assistCtx, onClose = { assisting = null; assistCtx = null })
        return
    }

    editing?.let { w ->
        WorkoutEditor(vm, w, onClose = { editing = null }, onSaveRoutine = { editingRoutine = it },
            onAssist = { built -> editing = null; assistCtx = editingCtx; assisting = built })
        editingRoutine?.let { r -> RoutineEditor(vm, r, onClose = { editingRoutine = null }) }
        return
    }

    if (tab == 2) {
        ExerciseBrowser(Modifier.fillMaxSize().padding(horizontal = 16.dp), onPick = null)
    } else LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (tab == 0 && assistNext) item {
            PixelPanel(Modifier.fillMaxWidth(), border = Lofi.Lavender) {
                Text("Pick today's workout: start an empty one or tap a routine. Then you can turn on mission assist.",
                    style = MaterialTheme.typography.bodyMedium, color = Lofi.Lavender)
            }
        }
        if (tab == 0) item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelButton("Workout", icon = Sprites.DUMBBELL, modifier = Modifier.weight(1f), onClick = {
                    start(Workout(vm.newId(), vm.date.toString(), "Workout"), null)
                })
                PixelButton("Cardio", icon = Sprites.HEART, modifier = Modifier.weight(1f), color = Lofi.Mint, onClick = { cardioFor = true })
            }
        }

        // the day's workouts
        if (tab == 0 && vm.dayWorkouts.isEmpty()) {
            item { Text("No workout logged this day. Start one above, or pick a routine.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted, modifier = Modifier.padding(start = 4.dp)) }
        }
        if (tab == 0 && vm.routines.isNotEmpty()) item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                vm.routines.sortedBy { it.name.lowercase() }.take(3).forEach { r ->
                    PixelButton("▶ " + r.name, outlined = true, color = Lofi.Lavender, modifier = Modifier.weight(1f), onClick = { start(vm.workoutFromRoutine(r), r) })
                }
            }
        }
        if (tab == 0) items(vm.dayWorkouts, key = { it.id }) { w ->
            PixelPanel(Modifier.fillMaxWidth().clickable { editing = w }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(w.name.uppercase(), style = MaterialTheme.typography.titleMedium, color = Lofi.Peach, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.deleteWorkout(w) }) { Icon(Icons.Filled.Delete, "Delete workout", tint = Lofi.Muted) }
                    }
                    w.lifts.forEach { Text(Exercises.describe(it, metric), style = MaterialTheme.typography.bodyMedium) }
                    w.cardio.forEach { Text(Exercises.describe(it, metric), style = MaterialTheme.typography.bodyMedium, color = Lofi.Mint) }
                    val bits = buildList {
                        if (w.setCount > 0) add("${w.setCount} sets")
                        if (w.volumeKg > 0) add("${weightText(w.volumeKg, metric)} moved")
                        w.minutes?.let { add("$it min") }
                        if (w.kcal > 0) add("${w.kcal.roundToInt()} kcal")
                    }
                    if (bits.isNotEmpty()) Text(bits.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                    if (w.notes.isNotBlank()) Text(w.notes, style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                }
            }
        }

        // routines
        if (tab == 1) item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Routines", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { editingRoutine = Routine(vm.newId(), "", emptyList()) }) {
                    Text("+ NEW", style = MaterialTheme.typography.titleSmall, color = Lofi.Peach)
                }
            }
        }
        if (tab == 1 && vm.routines.isEmpty()) {
            item {
                Text("Save a routine (like “Push day”) to start it in one tap. Make one here, or use “Save as routine” on a workout.",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            }
        }
        if (tab == 1) items(vm.routines.sortedBy { it.name.lowercase() }, key = { "r${it.id}" }) { r ->
            PixelPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(r.name.uppercase(), style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender)
                    Text(r.exercises.joinToString(" · ") { "${it.exercise} ${it.sets}×${it.repsText}" },
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("Start", onClick = { start(vm.workoutFromRoutine(r), r) }, color = Lofi.Lavender, modifier = Modifier.weight(1f))
                        PixelButton("Edit", onClick = { editingRoutine = r }, outlined = true, color = Lofi.Muted, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (tab == 3) {
            if (vm.records.isEmpty()) item { Text("Log a few lifts and your best sets show up here, with an estimated 1-rep max.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted) }
            item { RecordsCard(vm) }
        }
    }

    if (cardioFor) {
        CardioDialog(metric, vm.weightKgOn(vm.date.toString()), initial = null, onDismiss = { cardioFor = false }) { c ->
            cardioFor = false
            // add to the day's cardio session, or start one
            val existing = vm.dayWorkouts.firstOrNull { it.lifts.isEmpty() && it.name == "Cardio" }
            vm.saveWorkout(existing?.copy(cardio = existing.cardio + c)
                ?: Workout(vm.newId(), vm.date.toString(), "Cardio", cardio = listOf(c), minutes = c.minutes.roundToInt()))
        }
    }
    editingRoutine?.let { r -> RoutineEditor(vm, r, onClose = { editingRoutine = null }) }
}

// ---------------------------------------------------------------- weigh-ins

@Composable
fun WeighInCard(vm: MainViewModel) {
    val metric = vm.profile.metric
    val day = vm.date.toString()
    val logged = vm.weightOn(day)
    var text by remember(day, logged) { mutableStateOf(logged?.let { weightNum(it.kg, metric) } ?: "") }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite(Sprites.SCALE, Modifier.size(22.dp), tint = Lofi.Butter)
                Spacer(Modifier.width(10.dp))
                Text("Weigh-in", style = MaterialTheme.typography.titleMedium, color = Lofi.Butter)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text("Weight (${unit(metric)})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                PixelButton(if (logged == null) "Log" else "Update", color = Lofi.Butter, enabled = (text.num() ?: 0.0) > 0, onClick = {
                    text.num()?.let { vm.logWeight(day, toKg(it, metric)) }
                })
                if (logged != null) IconButton(onClick = { vm.deleteWeight(day) }) { Icon(Icons.Filled.Delete, "Delete weigh-in", tint = Lofi.Muted) }
            }
            val ws = vm.weights
            if (ws.size >= 2) {
                val pts = ws.map { (parseDate(it.date) ?: today()) to (if (metric) it.kg else kgToLb(it.kg)) }
                val to = today()
                val from = maxOf(pts.first().first, to.minusDays(89))
                DayLineChart(
                    listOf(
                        ChartLine("Weigh-ins", Lofi.Butter.copy(alpha = 0.6f), pts, dots = true),
                        ChartLine("7-day average", Lofi.Peach, movingAverage(pts), dots = false),
                    ),
                    from, to, unit(metric),
                )
                val first = ws.first(); val last = ws.last()
                val change = last.kg - first.kg
                Text(
                    (if (change <= 0) "▼ " else "▲ ") + weightText(kotlin.math.abs(change), metric) +
                        " since ${parseDate(first.date)?.short() ?: first.date}",
                    style = MaterialTheme.typography.bodyMedium, color = if (change <= 0) Lofi.Mint else Lofi.Pink,
                )
            } else {
                Text("Weigh in a few mornings a week; the chart and your calorie target follow your trend.",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            }
        }
    }
}

@Composable
fun RecordsCard(vm: MainViewModel) {
    val prs = vm.records
    if (prs.isEmpty()) return
    val metric = vm.profile.metric
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Personal records", style = MaterialTheme.typography.titleMedium, color = Lofi.Peach)
            prs.take(12).forEach { r ->
                Row {
                    Text(r.exercise, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("${weightText(r.kg, metric)} × ${r.reps}", style = MaterialTheme.typography.bodyMedium, color = Lofi.Cream)
                }
                Text("≈ ${weightText(r.e1rm, metric)} 1-rep max · ${parseDate(r.date)?.short() ?: r.date}",
                    style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            }
        }
    }
}

// ---------------------------------------------------------------- workout editor

private data class SetText(val reps: String, val weight: String)
private data class LiftText(
    val exercise: String, val sets: List<SetText>, val rest: Int, val restAfter: Int,
    /** Superset with the next exercise (no rest between them). */
    val linkNext: Boolean = false,
    val toFailure: Boolean = false,
)

/** "⛓ Superset with next" and "To failure" switches under an exercise. */
@Composable
private fun SetStyleChips(toFailure: Boolean, onFailure: (Boolean) -> Unit, linkNext: Boolean?, onLink: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = toFailure, onClick = { onFailure(!toFailure) },
            label = { Text(if (toFailure) "✓ To failure" else "To failure") })
        if (linkNext != null) FilterChip(selected = linkNext, onClick = { onLink(!linkNext) },
            label = { Text(if (linkNext) "⛓ Superset with next" else "Superset with next") })
    }
}

/** Shown between two exercises in a superset instead of a rest timer. */
@Composable
private fun SupersetLink(letter: String?) {
    Text("⛓ SUPERSET ${letter ?: ""} · straight into the next exercise, no rest",
        style = MaterialTheme.typography.labelMedium, color = Lofi.Butter, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
}

/** Rest time with − / + in 15-second steps; shows the suggested time and lets you go back to it. */
private fun LiftText.restOrNull() = rest.takeIf { it != Rest.betweenSets(exercise) }
private fun LiftText.restAfterOrNull() = restAfter.takeIf { it != Rest.betweenExercises(exercise) }

@Composable
private fun RestStepper(label: String, secs: Int, suggested: Int, accent: Color, onChange: (Int) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Lofi.Panel).border(1.dp, accent.copy(alpha = 0.5f), shape).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = accent)
            Text(
                if (secs == suggested) "Suggested time" else "Suggested ${Rest.label(suggested)} · tap to reset",
                style = MaterialTheme.typography.labelSmall, color = Lofi.Muted,
                modifier = if (secs == suggested) Modifier else Modifier.clickable { onChange(suggested) },
            )
        }
        TextButton(onClick = { onChange((secs - 15).coerceAtLeast(0)) }) { Text("−", style = MaterialTheme.typography.headlineSmall, color = Lofi.Cream) }
        Text(Rest.label(secs), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
        TextButton(onClick = { onChange((secs + 15).coerceAtMost(900)) }) { Text("+", style = MaterialTheme.typography.headlineSmall, color = Lofi.Cream) }
    }
}

@Composable
private fun WorkoutEditor(vm: MainViewModel, initial: Workout, onClose: () -> Unit, onSaveRoutine: (Routine) -> Unit, onAssist: (Workout) -> Unit) {
    val metric = vm.profile.metric
    fun w(kg: Double) = if (kg > 0) weightNum(kg, metric) else ""
    var name by remember { mutableStateOf(initial.name) }
    var lifts by remember {
        val links = Supersets.linksFromIds(initial.lifts.map { it.superset })
        mutableStateOf(initial.lifts.mapIndexed { i, l -> LiftText(l.exercise, l.sets.map { SetText(it.reps.toString(), w(it.kg)) },
            l.rest ?: Rest.betweenSets(l.exercise), l.restAfter ?: Rest.betweenExercises(l.exercise), links[i], l.toFailure) })
    }
    var cardio by remember { mutableStateOf(initial.cardio) }
    var minutes by remember { mutableStateOf(initial.minutes?.toString() ?: "") }
    var notes by remember { mutableStateOf(initial.notes) }
    var picking by remember { mutableStateOf(false) }
    var addingCardio by remember { mutableStateOf(false) }
    var demoFor by remember { mutableStateOf<ExerciseInfo?>(null) }
    /** Only one exercise is open for editing at a time; the rest show a one-line summary. */
    var open by remember { mutableStateOf(if (initial.lifts.isEmpty()) -1 else 0) }
    val isNew = vm.workouts.none { it.id == initial.id }

    fun ssIds() = Supersets.idsFromLinks(lifts.mapIndexed { i, l -> l.linkNext && i < lifts.lastIndex })
    fun build(): Workout = initial.copy(
        name = name.trim().ifBlank { "Workout" },
        lifts = lifts.zip(ssIds()).map { (l, id) ->
            LiftLog(l.exercise, l.sets.mapNotNull { s ->
                val reps = s.reps.trim().toIntOrNull() ?: return@mapNotNull null
                if (reps <= 0) null else LiftSet(reps, s.weight.num()?.let { toKg(it, metric) } ?: 0.0)
            }, l.restOrNull(), l.restAfterOrNull(), id, l.toFailure)
        }.filter { it.sets.isNotEmpty() },
        cardio = cardio,
        minutes = minutes.trim().toIntOrNull(),
        notes = notes.trim(),
    )

    fun updateLift(i: Int, f: (LiftText) -> LiftText) { lifts = lifts.mapIndexed { k, l -> if (k == i) f(l) else l } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isNew) "NEW WORKOUT" else "EDIT WORKOUT", style = MaterialTheme.typography.headlineSmall, color = Lofi.Peach, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
            }
        }
        item {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        if (lifts.isNotEmpty()) item {
            PixelButton("▶ Mission assist", outlined = true, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth(), onClick = {
                // planned sets (even ones with no reps typed yet) go to the assistant
                onAssist(initial.copy(name = name.trim().ifBlank { "Workout" }, lifts = lifts.zip(ssIds()).map { (l, id) ->
                    LiftLog(l.exercise, l.sets.map { st -> LiftSet(st.reps.trim().toIntOrNull() ?: 8, st.weight.num()?.let { toKg(it, metric) } ?: 0.0) },
                        l.restOrNull(), l.restAfterOrNull(), id, l.toFailure)
                }.filter { it.sets.isNotEmpty() }, cardio = cardio))
            })
        }
        itemsIndexed(lifts) { i, l ->
            val letters = Supersets.letters(ssIds())
            val inSuperset = letters[i] != null
            val prevLinked = i > 0 && lifts[i - 1].linkNext
            fun remove() {
                lifts = lifts.filterIndexed { k, _ -> k != i }
                open = when { open == i -> -1; open > i -> open - 1; else -> open }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (open != i) {
                // collapsed: tap to open it for editing
                PixelPanel(Modifier.fillMaxWidth().clickable { open = i }, border = Lofi.Border) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            letters[i]?.let { Text("SUPERSET $it", style = MaterialTheme.typography.labelSmall, color = Lofi.Butter) }
                            Text("▸ " + l.exercise.uppercase(), style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender)
                            val done = l.sets.mapNotNull { s ->
                                s.reps.trim().toIntOrNull()?.takeIf { it > 0 }?.let { LiftSet(it, s.weight.num()?.let { w -> toKg(w, metric) } ?: 0.0) }
                            }
                            Text(
                                if (done.isEmpty()) "No sets yet · tap to edit"
                                else Exercises.describe(LiftLog("", done), metric).trim() + (if (l.toFailure) " · to failure" else "") + " · tap to edit",
                                style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                            )
                        }
                        IconButton(onClick = { remove() }) { Icon(Icons.Filled.Close, "Remove exercise", tint = Lofi.Muted) }
                    }
                }
            } else PixelPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("▾ " + l.exercise.uppercase(), style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender,
                            modifier = Modifier.weight(1f).clickable { open = -1 })
                        ExerciseCatalog.find(l.exercise)?.let { info ->
                            TextButton(onClick = { demoFor = info }) { Text("▶ DEMO", style = MaterialTheme.typography.labelLarge, color = Lofi.Lavender) }
                        }
                        IconButton(onClick = { remove() }) { Icon(Icons.Filled.Close, "Remove exercise", tint = Lofi.Muted) }
                    }
                    val last = vm.lastSets(l.exercise)?.takeIf { isNew || initial.lifts.none { it.exercise == l.exercise } }
                    if (last != null) {
                        Text("Last time: " + Exercises.describe(LiftLog("", last), metric).trim(), style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                    }
                    letters[i]?.let { Text("SUPERSET $it", style = MaterialTheme.typography.labelMedium, color = Lofi.Butter) }
                    SetStyleChips(
                        toFailure = l.toFailure, onFailure = { v -> updateLift(i) { it.copy(toFailure = v) } },
                        linkNext = if (i < lifts.lastIndex) l.linkNext else null, onLink = { v -> updateLift(i) { it.copy(linkNext = v) } },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SET", style = MaterialTheme.typography.labelMedium, color = Lofi.Muted, modifier = Modifier.width(36.dp))
                        Text(if (l.toFailure) "REPS DONE" else "REPS", style = MaterialTheme.typography.labelMedium, color = Lofi.Muted, modifier = Modifier.weight(1f))
                        Text("WEIGHT (${unit(metric).uppercase()})", style = MaterialTheme.typography.labelMedium, color = Lofi.Muted, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(40.dp))
                    }
                    l.sets.forEachIndexed { si, s ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${si + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(30.dp))
                            OutlinedTextField(s.reps, { v -> updateLift(i) { it.copy(sets = it.sets.mapIndexed { k, x -> if (k == si) x.copy(reps = v) else x }) } },
                                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(s.weight, { v -> updateLift(i) { it.copy(sets = it.sets.mapIndexed { k, x -> if (k == si) x.copy(weight = v) else x }) } },
                                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                                placeholder = { Text("body") })
                            IconButton(onClick = { updateLift(i) { it.copy(sets = it.sets.filterIndexed { k, _ -> k != si }) } }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Filled.Close, "Remove set", tint = Lofi.Muted)
                            }
                        }
                    }
                    PixelButton("+ Set", outlined = true, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth(), onClick = {
                        updateLift(i) { it.copy(sets = it.sets + (it.sets.lastOrNull() ?: SetText("8", ""))) }
                    })
                    // in a superset only the last exercise's rest is used: it's the rest between rounds
                    if (!l.linkNext || i == lifts.lastIndex) {
                        RestStepper(if (prevLinked) "REST BETWEEN ROUNDS" else "REST BETWEEN SETS", l.rest, Rest.betweenSets(l.exercise), Lofi.Mint) { v -> updateLift(i) { it.copy(rest = v) } }
                    }
                }
            }
            if (i < lifts.lastIndex) {
                if (l.linkNext) SupersetLink(letters[i])
                // the break before the next exercise: a bit longer, for walking over and setting up
                else RestStepper("↓ REST BEFORE NEXT EXERCISE", l.restAfter, Rest.betweenExercises(l.exercise), Lofi.Peach) { v -> updateLift(i) { it.copy(restAfter = v) } }
            }
            }
        }
        item {
            PixelButton("Add exercise", icon = Sprites.PLUS, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth(), onClick = { picking = true })
        }
        if (cardio.isNotEmpty()) {
            itemsIndexed(cardio) { i, c ->
                PixelPanel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Exercises.describe(c, metric), style = MaterialTheme.typography.bodyLarge, color = Lofi.Mint, modifier = Modifier.weight(1f))
                        IconButton(onClick = { cardio = cardio.filterIndexed { k, _ -> k != i } }) { Icon(Icons.Filled.Close, "Remove", tint = Lofi.Muted) }
                    }
                }
            }
        }
        item {
            PixelButton("Add cardio", icon = Sprites.HEART, outlined = true, color = Lofi.Mint, modifier = Modifier.fillMaxWidth(), onClick = { addingCardio = true })
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(minutes, { minutes = it }, label = { Text("Total minutes") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            }
        }
        item {
            OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("Save workout", modifier = Modifier.fillMaxWidth(), onClick = {
                    val w = build()
                    if (w.lifts.isEmpty() && w.cardio.isEmpty()) {
                        vm.message = "Add an exercise with at least one set, or some cardio."
                    } else {
                        vm.saveWorkout(w)
                        onClose()
                    }
                })
                if (lifts.isNotEmpty()) {
                    PixelButton("Save as routine", outlined = true, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth(), onClick = {
                        val w = build()
                        val existing = vm.routines.firstOrNull { it.name.equals(w.name, true) }
                        onSaveRoutine(Routine(existing?.id ?: vm.newId(), w.name, w.lifts.map { l ->
                            RoutineExercise(l.exercise, l.sets.size, l.sets.first().reps, l.sets.first().kg.takeIf { it > 0 }, l.rest, l.restAfter, l.superset, l.toFailure)
                        }))
                    })
                }
                PixelButton("Cancel", outlined = true, color = Lofi.Muted, modifier = Modifier.fillMaxWidth(), onClick = onClose)
            }
        }
    }

    if (picking) {
        ExercisePicker(onDismiss = { picking = false }) { ex ->
            picking = false
            val prev = vm.lastSets(ex)
            val sets = prev?.map { SetText(it.reps.toString(), w(it.kg)) } ?: List(3) { SetText("8", "") }
            lifts = lifts + LiftText(ex, sets, Rest.betweenSets(ex), Rest.betweenExercises(ex))
            open = lifts.lastIndex   // the new one opens; the previous one folds up
        }
    }
    demoFor?.let { ExerciseDemoDialog(it, onDismiss = { demoFor = null }) }
    if (addingCardio) {
        CardioDialog(metric, vm.weightKgOn(initial.date), initial = null, onDismiss = { addingCardio = false }) {
            addingCardio = false
            cardio = cardio + it
        }
    }
}

// ---------------------------------------------------------------- pickers & dialogs

/**
 * Pick an exercise: search across everything, or browse by muscle group (collapsed until tapped)
 * within Weights, Cables, Calisthenics or Rings. Each row has a Demo button.
 */
@Composable
fun ExercisePicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PixelPanel(Modifier.fillMaxWidth().padding(12.dp), fill = Lofi.Night) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Add exercise", style = MaterialTheme.typography.titleMedium, color = Lofi.Peach, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Close") }
                }
                ExerciseBrowser(Modifier.fillMaxWidth(), onPick = onPick)
            }
        }
    }
}

/**
 * Search or browse every exercise (Weights / Cables / Calisthenics, by muscle group), each with a demo.
 * [onPick] null = library mode: tapping an exercise opens its demo.
 */
@Composable
fun ExerciseBrowser(modifier: Modifier = Modifier, onPick: ((String) -> Unit)?) {
    var query by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(ExerciseKind.WEIGHTS) }
    var open by remember { mutableStateOf(setOf<String>()) }
    var demo by remember { mutableStateOf<ExerciseInfo?>(null) }
    val pick: (ExerciseInfo) -> Unit = { e ->
        if (onPick != null) onPick(e.name)
        if (onPick == null) demo = e
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search exercises or muscles") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Lofi.Muted) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear search") } },
        )
        val q = query.trim()
        if (q.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExerciseKind.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { k ->
                            val c = when (k) { ExerciseKind.WEIGHTS -> Lofi.Peach; ExerciseKind.CABLES -> Lofi.Lavender; ExerciseKind.CALISTHENICS -> Lofi.Mint; ExerciseKind.RINGS -> Lofi.Butter }
                            PixelButton(k.label, outlined = kind != k, color = c,
                                modifier = Modifier.weight(1f), onClick = { kind = k; open = emptySet() })
                        }
                    }
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (q.isNotEmpty()) {
                val hits = ExerciseCatalog.search(q)
                if (onPick != null && hits.none { it.name.equals(q, true) }) {
                    item {
                        PixelButton("Add “${q.replaceFirstChar { it.uppercase() }}” as a new exercise", outlined = true, color = Lofi.Mint,
                            modifier = Modifier.fillMaxWidth(), onClick = { onPick(q.replaceFirstChar { it.uppercase() }) })
                    }
                }
                if (hits.isEmpty()) item { Text("No exercises match “$q”.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted) }
                items(hits, key = { "s_" + it.name }) { e -> ExerciseRow(e, showKind = true, onPick = { pick(e) }, onDemo = { demo = e }) }
            } else {
                ExerciseCatalog.GROUPS.forEach { g ->
                    val list = ExerciseCatalog.ALL.filter { it.group == g && it.kind == kind }
                    if (list.isEmpty()) return@forEach
                    val expanded = g in open
                    item(key = "g_$g") {
                        Row(
                            Modifier.fillMaxWidth().clickable { open = if (expanded) open - g else open + g }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text((if (expanded) "▾ " else "▸ ") + g, style = MaterialTheme.typography.titleSmall,
                                color = if (expanded) Lofi.Cream else Lofi.Muted, modifier = Modifier.weight(1f))
                            Text("${list.size}", style = MaterialTheme.typography.labelMedium, color = Lofi.Muted)
                        }
                    }
                    if (expanded) items(list, key = { "e_" + it.name }) { e -> ExerciseRow(e, showKind = false, onPick = { pick(e) }, onDemo = { demo = e }) }
                }
            }
        }
    }
    demo?.let { d -> ExerciseDemoDialog(d, onDismiss = { demo = null }, onAdd = onPick?.let { p -> { demo = null; p(d.name) } }) }
}

@Composable
private fun ExerciseRow(e: ExerciseInfo, showKind: Boolean, onPick: () -> Unit, onDemo: () -> Unit) {
    PixelPanel(Modifier.fillMaxWidth().clickable(onClick = onPick), fill = Lofi.Panel) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    (if (showKind) "${e.kind.label} · " else "") + e.primary.joinToString(", ") { it.label },
                    style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, maxLines = 1,
                )
            }
            TextButton(onClick = onDemo) { Text("▶ Demo", style = MaterialTheme.typography.labelLarge, color = Lofi.Lavender) }
        }
    }
}

/** Animated demonstration of one exercise: the movement, the muscles it works, form tips, a video link. */
@Composable
fun ExerciseDemoDialog(e: ExerciseInfo, onDismiss: () -> Unit, onAdd: (() -> Unit)? = null) {
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PixelPanel(Modifier.fillMaxWidth().padding(12.dp), fill = Lofi.Night) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name.uppercase(), style = MaterialTheme.typography.titleMedium, color = Lofi.Peach)
                            Text("${e.kind.label} · ${e.group}", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                        }
                        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Close") }
                    }
                }
                item {
                    Box(Modifier.fillMaxWidth().background(Lofi.Panel)) {
                        ExerciseAnimation(e, Modifier.fillMaxWidth())
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val sets = e.primary.associateWith { 12.0 } + e.helpers.filter { it !in e.primary }.associateWith { 5.0 }
                        AstronautFigure(sets, back = false, modifier = Modifier.width(56.dp))
                        AstronautFigure(sets, back = true, modifier = Modifier.width(56.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("WORKS", style = MaterialTheme.typography.titleSmall, color = Lofi.Cream)
                            Text(e.primary.joinToString(", ") { it.label }, style = MaterialTheme.typography.bodyMedium, color = Lofi.Peach)
                            if (e.helpers.isNotEmpty()) {
                                Text("Helped by " + e.helpers.joinToString(", ") { it.label.lowercase() },
                                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("HOW TO", style = MaterialTheme.typography.titleSmall, color = Lofi.Cream)
                        e.cues.forEachIndexed { i, c ->
                            Row {
                                Text("${i + 1}. ", style = MaterialTheme.typography.bodyMedium, color = Lofi.Lavender)
                                Text(c, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("Watch a video", outlined = true, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth(),
                            onClick = { runCatching { uri.openUri(ExerciseCatalog.videoUrl(e)) } })
                        if (onAdd != null) PixelButton("Add to workout", modifier = Modifier.fillMaxWidth(), onClick = onAdd)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardioDialog(metric: Boolean, bodyKg: Double, initial: CardioLog?, onDismiss: () -> Unit, onSave: (CardioLog) -> Unit) {
    var activity by remember { mutableStateOf(initial?.activity ?: "Run") }
    var minutes by remember { mutableStateOf(initial?.minutes?.let { fmt(it) } ?: "") }
    var distance by remember { mutableStateOf(initial?.km?.let { if (metric) fmt(it) else fmt(it / 1.609344) } ?: "") }
    var kcal by remember { mutableStateOf(initial?.kcal?.roundToInt()?.toString() ?: "") }
    val mins = minutes.num()
    val km = distance.num()?.takeIf { it > 0 }?.let { toKm(it, metric) }
    val estimate = mins?.let { Exercises.estimateKcal(activity, it, bodyKg, km) }
    val basis = mins?.let { Burn.cardioMet(activity, it, km).second }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("LOG CARDIO", style = MaterialTheme.typography.titleMedium, color = Lofi.Mint) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Exercises.CARDIO.forEach { (a, _) ->
                        FilterChip(
                            selected = activity == a, onClick = { activity = a },
                            label = { Text(a, style = MaterialTheme.typography.bodyMedium) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Lofi.Mint, selectedLabelColor = Lofi.Night),
                        )
                    }
                }
                OutlinedTextField(minutes, { minutes = it }, label = { Text("Minutes") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(distance, { distance = it }, label = { Text("Distance (${if (metric) "km" else "mi"}, optional)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(kcal, { kcal = it }, label = { Text("Calories burned (optional)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    placeholder = { estimate?.let { Text("≈ ${it.roundToInt()} estimated") } })
                if (estimate != null && kcal.isBlank()) {
                    Text("Calories above resting, from your weight (${weightText(bodyKg, metric)}) and $basis " +
                        "(2024 Compendium of Physical Activities). Add a distance for a pace-based estimate; a heart-rate watch is more accurate.",
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = (mins ?: 0.0) > 0, onClick = {
                onSave(CardioLog(activity, mins!!, distance.num()?.takeIf { it > 0 }?.let { toKm(it, metric) },
                    kcal.num()?.takeIf { it > 0 } ?: estimate))
            }) { Text("SAVE", style = MaterialTheme.typography.titleSmall) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", style = MaterialTheme.typography.titleSmall) } },
    )
}

private data class RoutineText(
    val exercise: String, val sets: String, val reps: String, val weight: String, val rest: Int, val restAfter: Int,
    val linkNext: Boolean = false, val toFailure: Boolean = false,
)

@Composable
fun RoutineEditor(vm: MainViewModel, initial: Routine, onClose: () -> Unit) {
    val metric = vm.profile.metric
    var name by remember { mutableStateOf(initial.name) }
    var rows by remember {
        val links = Supersets.linksFromIds(initial.exercises.map { it.superset })
        mutableStateOf(initial.exercises.mapIndexed { i, it ->
            RoutineText(it.exercise, it.sets.toString(), it.reps.toString(), it.kg?.let { k -> weightNum(k, metric) } ?: "", it.restSecs, it.restAfterSecs,
                links[i], it.toFailure)
        })
    }
    var picking by remember { mutableStateOf(false) }
    val exists = vm.routines.any { it.id == initial.id }
    fun update(i: Int, f: (RoutineText) -> RoutineText) { rows = rows.mapIndexed { k, r -> if (k == i) f(r) else r } }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PixelPanel(Modifier.fillMaxWidth().padding(12.dp), fill = Lofi.Night) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (exists) "EDIT ROUTINE" else "NEW ROUTINE", style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender, modifier = Modifier.weight(1f))
                        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
                    }
                }
                item { OutlinedTextField(name, { name = it }, label = { Text("Name (e.g. Push day)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                itemsIndexed(rows) { i, r ->
                    val letters = Supersets.letters(Supersets.idsFromLinks(rows.mapIndexed { k, x -> x.linkNext && k < rows.lastIndex }))
                    val prevLinked = i > 0 && rows[i - 1].linkNext
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        letters[i]?.let { Text("SUPERSET $it", style = MaterialTheme.typography.labelSmall, color = Lofi.Butter) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(r.exercise, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { rows = rows.filterIndexed { k, _ -> k != i } }) { Icon(Icons.Filled.Close, "Remove", tint = Lofi.Muted) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(r.sets, { v -> update(i) { it.copy(sets = v) } }, label = { Text("Sets") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(if (r.toFailure) "Failure" else r.reps, { v -> update(i) { it.copy(reps = v) } }, label = { Text("Reps") }, singleLine = true,
                                enabled = !r.toFailure,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(r.weight, { v -> update(i) { it.copy(weight = v) } }, label = { Text(unit(metric)) }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        SetStyleChips(
                            toFailure = r.toFailure, onFailure = { v -> update(i) { it.copy(toFailure = v) } },
                            linkNext = if (i < rows.lastIndex) r.linkNext else null, onLink = { v -> update(i) { it.copy(linkNext = v) } },
                        )
                        // in a superset only the last exercise's rest is used: it's the rest between rounds
                        if (!r.linkNext || i == rows.lastIndex) {
                            RestStepper(if (prevLinked) "REST BETWEEN ROUNDS" else "REST BETWEEN SETS", r.rest, Rest.betweenSets(r.exercise), Lofi.Mint) { v -> update(i) { it.copy(rest = v) } }
                        }
                        if (i < rows.lastIndex) {
                            Spacer(Modifier.height(4.dp))
                            if (r.linkNext) SupersetLink(letters[i])
                            // the break before the next exercise: a bit longer, for walking over and setting up
                            else RestStepper("↓ REST BEFORE NEXT EXERCISE", r.restAfter, Rest.betweenExercises(r.exercise), Lofi.Peach) { v -> update(i) { it.copy(restAfter = v) } }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
                item { PixelButton("Add exercise", icon = Sprites.PLUS, outlined = true, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth(), onClick = { picking = true }) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (exists) PixelButton("Delete", outlined = true, color = Lofi.Red, modifier = Modifier.weight(1f), onClick = { vm.deleteRoutine(initial); onClose() })
                        PixelButton("Save", color = Lofi.Lavender, modifier = Modifier.weight(1f), enabled = name.isNotBlank() && rows.isNotEmpty(), onClick = {
                            val ids = Supersets.idsFromLinks(rows.mapIndexed { k, x -> x.linkNext && k < rows.lastIndex })
                            vm.saveRoutine(Routine(initial.id, name.trim(), rows.mapIndexed { k, it ->
                                // keep the suggested times as "default" so better suggestions later still apply
                                val rest = it.rest.takeIf { s -> s != Rest.betweenSets(it.exercise) }
                                val after = it.restAfter.takeIf { s -> s != Rest.betweenExercises(it.exercise) }
                                RoutineExercise(it.exercise, it.sets.toIntOrNull()?.coerceIn(1, 20) ?: 3, it.reps.toIntOrNull()?.coerceIn(1, 100) ?: 8,
                                    it.weight.num()?.takeIf { w -> w > 0 }?.let { w -> toKg(w, metric) }, rest, after, ids[k], it.toFailure)
                            }))
                            onClose()
                        })
                    }
                }
            }
        }
    }
    if (picking) {
        ExercisePicker(onDismiss = { picking = false }) { ex ->
            picking = false
            rows = rows + RoutineText(ex, "3", "8", vm.lastSets(ex)?.lastOrNull()?.kg?.takeIf { it > 0 }?.let { weightNum(it, metric) } ?: "",
                Rest.betweenSets(ex), Rest.betweenExercises(ex))
        }
    }
}
