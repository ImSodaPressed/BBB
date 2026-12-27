package com.bbb.app

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * Mission assist: walks through a workout one set at a time. Shows the exercise, the weight and reps to
 * hit (adjustable), then counts down the rest: the set rest within an exercise, the longer between-exercise
 * rest after its last set. Supersets go round by round with no rest between their exercises, then the
 * round rest. ◀ / ▶ step back or forward if you tapped by mistake.
 */

private fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

@Composable
fun MissionAssist(vm: MainViewModel, plan: Workout, routine: Routine?, onClose: () -> Unit) {
    val metric = vm.profile.metric
    val ids = remember(plan) { plan.lifts.map { it.superset } }
    val steps = remember(plan) { Supersets.order(plan.lifts.map { it.sets.size }, ids) }
    val groups = remember(plan) { Supersets.groups(ids) }
    val letters = remember(plan) { Supersets.letters(ids) }
    fun groupOf(li: Int) = groups.first { li in it }
    var sets by remember(plan) { mutableStateOf(plan.lifts.map { it.sets }) }
    var step by remember { mutableStateOf(0) }
    var done by remember { mutableStateOf(setOf<Int>()) }
    var restEnd by remember { mutableStateOf<Long?>(null) }
    var restTotal by remember { mutableStateOf(1) }
    var finished by remember { mutableStateOf(steps.isEmpty()) }
    var quitAsk by remember { mutableStateOf(false) }
    var demo by remember { mutableStateOf<ExerciseInfo?>(null) }
    val started = remember { nowMillis() }
    var now by remember { mutableStateOf(nowMillis()) }

    AskNotificationPermission()
    DisposableEffect(Unit) { onDispose { RestAlarm.cancel() } }

    fun nextLabel(i: Int): String {
        if (i !in steps.indices) return ""
        val (li, si) = steps[i]
        val s = sets[li][si]
        return "${plan.lifts[li].exercise} · set ${si + 1} · " + (if (s.kg > 0) weightText(s.kg, metric) else "body weight") +
            if (s.failure || plan.lifts[li].toFailure) " × to failure" else " × ${s.reps}"
    }
    fun startRest(end: Long) { restEnd = end; RestAlarm.schedule(end, plan.name, nextLabel(step)) }
    fun stopRest() { if (restEnd != null) RestAlarm.cancel(); restEnd = null }

    LaunchedEffect(Unit) {
        while (true) {
            now = nowMillis()
            restEnd?.let { end ->
                if (now >= end) {
                    restEnd = null
                    // ring in the app if it's open now; if we're only catching up after being away, the phone already rang
                    if (now - end < 3000) RestAlarm.countdownDone() else RestAlarm.cancel()
                }
            }
            delay(250)
        }
    }

    fun specFor(exercise: String) = routine?.exercises?.firstOrNull { it.exercise.equals(exercise, true) }
    fun setRest(li: Int): Int { val l = plan.lifts[li]; return l.rest ?: specFor(l.exercise)?.restSecs ?: Rest.betweenSets(l.exercise) }
    fun exerciseRest(li: Int): Int { val l = plan.lifts[li]; return l.restAfter ?: specFor(l.exercise)?.restAfterSecs ?: Rest.betweenExercises(l.exercise) }
    /**
     * Rest after finishing step [i]. One exercise: set rest, then the longer rest after its last set.
     * Superset: none between its exercises; after each round the last exercise's set rest; after the final
     * round the last exercise's "rest before next exercise".
     */
    fun restAfter(i: Int): Int {
        val (li, si) = steps[i]
        val g = groupOf(li)
        val next = steps.getOrNull(i + 1) ?: return 0
        val sameGroup = next.first in g
        return when {
            !sameGroup -> exerciseRest(g.last())
            g.size == 1 -> setRest(li)
            next.second == si -> 0                // same round: straight into the next exercise
            else -> setRest(g.last())             // end of a round
        }
    }
    fun complete() {
        done = done + step
        if (step >= steps.lastIndex) { stopRest(); finished = true; return }
        val r = restAfter(step)
        step += 1
        restTotal = r.coerceAtLeast(1)
        if (r > 0) startRest(nowMillis() + r * 1000L) else stopRest()
    }
    fun save() {
        val lifts = plan.lifts.mapIndexed { li, l ->
            l.copy(sets = sets[li].filterIndexed { si, _ -> steps.indexOf(li to si) in done })
        }.filter { it.sets.isNotEmpty() }
        if (lifts.isEmpty() && plan.cardio.isEmpty()) { vm.message = "No sets done, so nothing was saved."; onClose(); return }
        val mins = ((nowMillis() - started) / 60_000).toInt().coerceAtLeast(1)
        vm.saveWorkout(plan.copy(lifts = lifts, minutes = plan.minutes ?: mins))
        vm.message = "Mission logged: ${lifts.sumOf { it.sets.size }} sets in $mins min."
        onClose()
    }
    fun editSet(li: Int, si: Int, f: (LiftSet) -> LiftSet) {
        sets = sets.mapIndexed { a, list -> if (a == li) list.mapIndexed { b, x -> if (b == si) f(x) else x } else list }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MISSION", style = MaterialTheme.typography.labelSmall, color = Lofi.Lavender)
                Text(plan.name, style = MaterialTheme.typography.headlineSmall)
            }
            Text(clock(now - started), style = MaterialTheme.typography.titleMedium, color = Lofi.Muted)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { if (finished) onClose() else quitAsk = true }, contentAlignment = Alignment.Center) {
                Text("✕", style = MaterialTheme.typography.titleMedium, color = Lofi.Muted)
            }
        }
        PixelBar(if (steps.isEmpty()) 1f else done.size.toFloat() / steps.size, Lofi.Lavender)
        Text("${done.size} of ${steps.size} sets done", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val end = restEnd
            when {
                finished -> FinishedPanel(done.size, steps.size, clock(now - started), onSave = { save() })
                end != null -> {
                    val (li, si) = steps[step]
                    val next = sets[li][si]
                    val prevLi = steps.getOrNull(step - 1)?.first
                    RestPanel(
                        left = end - now, total = restTotal * 1000L,
                        betweenExercises = prevLi == null || prevLi !in groupOf(li),
                        nextText = "${plan.lifts[li].exercise} · set ${si + 1} of ${sets[li].size} · " +
                            (if (next.kg > 0) weightText(next.kg, metric) else "body weight") +
                            if (next.failure || plan.lifts[li].toFailure) " × to failure" else " × ${next.reps}",
                        onAdd = { s -> startRest((restEnd ?: nowMillis()) + s * 1000L); if (s > 0) restTotal += s },
                        onSkip = { stopRest() },
                    )
                }
                else -> {
                    val (li, si) = steps[step]
                    val ex = plan.lifts[li].exercise
                    val cur = sets[li][si]
                    val g = groupOf(li)
                    val failure = cur.failure || plan.lifts[li].toFailure
                    val inc = if (metric) 2.5 else toKg(5.0, false)
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShipCard(Modifier.fillMaxWidth(), border = Lofi.Lavender) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        letters[li]?.let { l ->
                                            Text("SUPERSET $l · ${g.indexOf(li) + 1} of ${g.size} · round ${si + 1}",
                                                style = MaterialTheme.typography.labelMedium, color = Lofi.Butter)
                                        }
                                        Text(ex, style = MaterialTheme.typography.headlineSmall, color = Lofi.Lavender)
                                        Text("Set ${si + 1} of ${sets[li].size}" + (if (step in done) " · done" else ""),
                                            style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                                    }
                                    ExerciseCatalog.find(ex)?.let { info ->
                                        TextButton(onClick = { demo = info }) { Text("▶ Demo", style = MaterialTheme.typography.labelLarge, color = Lofi.Lavender) }
                                    }
                                }
                                Stepper(
                                    label = "WEIGHT",
                                    value = if (cur.kg > 0) weightText(cur.kg, metric) else "Body weight",
                                    onMinus = { editSet(li, si) { it.copy(kg = (it.kg - inc).coerceAtLeast(0.0)) } },
                                    onPlus = { editSet(li, si) { it.copy(kg = it.kg + inc) } },
                                )
                                if (failure) Text(
                                    "TO FAILURE — keep going until you can't do another clean rep, then set the reps you got.",
                                    style = MaterialTheme.typography.bodyMedium, color = Lofi.Peach,
                                )
                                Stepper(
                                    label = if (failure) "REPS DONE" else "REPS",
                                    value = "${cur.reps}",
                                    onMinus = { editSet(li, si) { it.copy(reps = (it.reps - 1).coerceAtLeast(1)) } },
                                    onPlus = { editSet(li, si) { it.copy(reps = it.reps + 1) } },
                                )
                                vm.lastSets(ex)?.let { last ->
                                    Text("Last time: " + Exercises.describe(LiftLog(ex, last), metric), style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                                }
                                val rest = restAfter(step)
                                val nxt = steps.getOrNull(step + 1)
                                Text(
                                    when {
                                        nxt == null -> "Last set of the mission"
                                        nxt.first in g && rest == 0 -> "Superset: straight into ${plan.lifts[nxt.first].exercise}, no rest"
                                        nxt.first in g && g.size > 1 -> "End of round ${si + 1} · then rest ${Rest.label(rest)}"
                                        nxt.first in g -> "Then rest ${Rest.label(rest)}"
                                        else -> "Last set · then ${Rest.label(rest)} before the next exercise"
                                    },
                                    style = MaterialTheme.typography.bodySmall, color = if (nxt != null && nxt.first in g && rest == 0) Lofi.Butter else Lofi.Muted,
                                )
                            }
                        }
                        if (step < steps.lastIndex) {
                            val (nli, nsi) = steps[step + 1]
                            Text("Up next: ${plan.lifts[nli].exercise} · set ${nsi + 1}", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted)
                        }
                    }
                }
            }
        }

        if (!finished) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundBtn("◀", enabled = step > 0 || restEnd != null) {
                    stopRest(); step = (step - 1).coerceAtLeast(0)
                }
                Box(
                    Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (restEnd == null) Lofi.Lavender else Lofi.PanelHi)
                        .clickable { if (restEnd == null) complete() else stopRest() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (restEnd != null) "Start next set" else if (step >= steps.lastIndex) "✓ Last set done" else "✓ Set done",
                        style = MaterialTheme.typography.titleMedium, color = if (restEnd == null) Lofi.Night else Lofi.Cream,
                    )
                }
                RoundBtn("▶", enabled = step < steps.lastIndex) { stopRest(); step = (step + 1).coerceAtMost(steps.lastIndex) }
            }
        }
    }

    demo?.let { ExerciseDemoDialog(it, onDismiss = { demo = null }) }
    if (quitAsk) {
        AlertDialog(
            onDismissRequest = { quitAsk = false },
            containerColor = Lofi.Panel,
            title = { Text("End mission?") },
            text = { Text(if (done.isEmpty()) "You haven't finished a set yet." else "You've done ${done.size} of ${steps.size} sets.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (done.isNotEmpty()) TextButton(onClick = { quitAsk = false; save() }) { Text("Save ${done.size} sets", color = Lofi.Lavender) }
                    TextButton(onClick = { quitAsk = false; onClose() }) { Text("Discard", color = Lofi.Red) }
                    TextButton(onClick = { quitAsk = false }) { Text("Keep going", color = Lofi.Muted) }
                }
            },
        )
    }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundBtn("−", onClick = onMinus)
            Text(value, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            RoundBtn("+", onClick = onPlus)
        }
    }
}

@Composable
private fun RoundBtn(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(56.dp).clip(shape).background(Lofi.Panel).border(1.dp, if (enabled) Lofi.Border else Lofi.Line, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.headlineSmall, color = if (enabled) Lofi.Cream else Lofi.Line) }
}

@Composable
private fun RestPanel(left: Long, total: Long, betweenExercises: Boolean, nextText: String, onAdd: (Int) -> Unit, onSkip: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
        Text(if (betweenExercises) "REST · NEXT EXERCISE" else "REST", style = MaterialTheme.typography.titleMedium, color = Lofi.Mint)
        Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
            val frac = (left.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
            Canvas(Modifier.size(220.dp)) {
                val sw = 14.dp.toPx(); val inset = sw / 2
                val arc = Size(size.width - sw, size.height - sw)
                drawArc(Lofi.Line, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(sw))
                drawArc(Lofi.Mint, -90f, 360f * frac, false, Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
            }
            Text(clock(left + 999), style = MaterialTheme.typography.displayLarge)
        }
        Text("Next: $nextText", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton("−15 s", outlined = true, color = Lofi.Muted, onClick = { onAdd(-15) })
            PixelButton("+15 s", outlined = true, color = Lofi.Mint, onClick = { onAdd(15) })
            PixelButton("Skip rest", outlined = true, color = Lofi.Peach, onClick = onSkip)
        }
    }
}

@Composable
private fun FinishedPanel(done: Int, total: Int, time: String, onSave: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
        Text("Mission complete", style = MaterialTheme.typography.displaySmall, color = Lofi.Mint, textAlign = TextAlign.Center)
        Text("$done of $total sets · $time", style = MaterialTheme.typography.titleMedium, color = Lofi.Cream)
        PixelButton("Save workout", color = Lofi.Mint, modifier = Modifier.fillMaxWidth(), onClick = onSave)
    }
}

