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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.datetime.isoDayNumber
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The ship: a Bridge (home) and six rooms. Each room has a few tabs along the top; the bottom bar
 * always has "Bridge" and "Quick log", so you're never more than one tap from home or from logging.
 */

class RoomTab(val label: String, val icon: PixelSprite)

enum class Room(val title: String, val kicker: String, val icon: PixelSprite, val color: Color, val tabs: List<RoomTab>) {
    BRIDGE("Bridge", "", Sprites.HOME, Lofi.Peach, emptyList()),
    GALLEY("Galley", "Food", Sprites.FORK, Lofi.Peach, listOf(
        RoomTab("Meals", Sprites.LIST), RoomTab("Add", Sprites.PLUS), RoomTab("Ideas", Sprites.BULB), RoomTab("Nutrients", Sprites.LEAF))),
    GYM("Gym", "Training", Sprites.DUMBBELL, Lofi.Lavender, listOf(
        RoomTab("Workout", Sprites.DUMBBELL), RoomTab("Routines", Sprites.LIST), RoomTab("Exercises", Sprites.SEARCH), RoomTab("Records", Sprites.STAR))),
    MEDBAY("Med bay", "Body", Sprites.HEART, Lofi.Mint, listOf(
        RoomTab("Weight", Sprites.SCALE), RoomTab("Muscles", Sprites.HEART), RoomTab("Vitamins", Sprites.LEAF))),
    COMMS("Comms", "Bros", Sprites.BROS, Lofi.Pink, listOf(
        RoomTab("Compare", Sprites.CHART), RoomTab("His log", Sprites.LIST), RoomTab("Messages", Sprites.MSG), RoomTab("Codes", Sprites.KEY))),
    LOG("Log room", "History", Sprites.CHART, Lofi.Butter, listOf(
        RoomTab("Week", Sprites.LIST), RoomTab("Month", Sprites.LIST), RoomTab("Charts", Sprites.CHART))),
    QUARTERS("Quarters", "Profile & setup", Sprites.GEAR, Lofi.Muted, emptyList());

    /** Rooms whose content is for one day get the date switcher. */
    fun dated(tab: Int): Boolean = when (this) {
        BRIDGE, GALLEY -> true
        GYM -> tab == 0
        MEDBAY -> tab != 1
        else -> false
    }
}

// ---------------------------------------------------------------- chrome

private val CardShape = RoundedCornerShape(14.dp)

@Composable
fun ShipCard(modifier: Modifier = Modifier, border: Color = Lofi.Line, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(
        modifier.clip(CardShape).background(Lofi.Panel).border(1.dp, border, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
    ) { content() }
}

@Composable
fun RoomHeader(room: Room, kicker: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            Sprite(Sprites.BACK, Modifier.size(18.dp), tint = Lofi.Muted)
        }
        Column(Modifier.weight(1f)) {
            Text(kicker.uppercase(), style = MaterialTheme.typography.labelSmall.onArt(), color = room.color)
            Text(room.title, style = MaterialTheme.typography.headlineSmall.onArt())
        }
        Sprite(room.icon, Modifier.size(22.dp), tint = room.color)
    }
}

@Composable
fun RoomTabs(room: Room, tab: Int, onTab: (Int) -> Unit) {
    if (room.tabs.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        room.tabs.forEachIndexed { i, t ->
            val on = i == tab
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier.weight(1f).clip(shape).background(Lofi.Panel).border(1.dp, if (on) room.color else Lofi.Line, shape)
                    .clickable { onTab(i) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Sprite(t.icon, Modifier.size(16.dp), tint = if (on) room.color else Lofi.Muted)
                Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (on) room.color else Lofi.Muted, maxLines = 1)
            }
        }
    }
}

@Composable
fun ShipBottomBar(atBridge: Boolean, onBridge: () -> Unit, onQuickLog: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF0F1229)).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = RoundedCornerShape(999.dp)
        Row(
            Modifier.height(46.dp).clip(shape).background(Lofi.Panel).border(1.dp, if (atBridge) Lofi.Peach else Lofi.Line, shape)
                .clickable(onClick = onBridge).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Sprite(Sprites.HOME, Modifier.size(16.dp), tint = if (atBridge) Lofi.Peach else Lofi.Cream)
            Text("Bridge", style = MaterialTheme.typography.labelLarge, color = if (atBridge) Lofi.Peach else Lofi.Cream)
        }
        Row(
            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp)).background(Lofi.Peach).clickable(onClick = onQuickLog),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Sprite(Sprites.PLUS, Modifier.size(16.dp), tint = Lofi.Night)
            Spacer(Modifier.width(8.dp))
            Text("Quick log", style = MaterialTheme.typography.labelLarge, color = Lofi.Night)
        }
    }
}

// ---------------------------------------------------------------- bridge

/** One line of Today's missions as shown: how it's going and where tapping it goes. */
class Order(
    val def: MissionDef, val title: String, val status: String, val done: Boolean,
    val room: Room, val tab: Int, val routine: Routine? = null,
)

/** The missions for the day on the Bridge, in the order you set. A routine mission replaces "Train" that day. */
fun todaysMissions(vm: MainViewModel): List<Order> = missionsOn(vm, vm.date)

/** The missions for [date] and whether each is done. [entries]/[workouts] can be passed in when already grouped. */
fun missionsOn(
    vm: MainViewModel,
    date: kotlinx.datetime.LocalDate,
    entries: List<FoodEntry> = vm.entries.filter { it.date == date.toString() },
    workouts: List<Workout> = vm.workouts.filter { it.date == date.toString() }.sortedBy { it.id },
): List<Order> {
    val day = date.toString()
    val iso = date.dayOfWeek.isoDayNumber
    val eaten = vm.sum(entries)
    val ws = workouts
    val defs = vm.missions.filter { it.on(iso) }
    val hasRoutine = defs.any { d -> d.kind == "routine" && vm.routines.any { it.id == d.routineId } }
    return defs.mapNotNull { d ->
        when (d.kind) {
            "weigh" -> {
                val w = vm.weightOn(day)
                Order(d, "Weigh in", w?.let { weightText(it.kg, vm.profile.metric) } ?: "not yet", w != null, Room.MEDBAY, 0)
            }
            "meals" -> {
                val meals = listOf(Meal.BREAKFAST, Meal.LUNCH, Meal.DINNER).count { m -> entries.any { it.meal == m } }
                Order(d, "Log your meals", "$meals of 3", meals >= 3, Room.GALLEY, if (meals >= 3) 0 else 1)
            }
            "train" -> if (hasRoutine) null else Order(d, "Train", ws.firstOrNull()?.name ?: "start a workout", ws.isNotEmpty(), Room.GYM, 0)
            "protein" -> if (!vm.profile.configured) null else {
                val t = vm.targets.protein
                val left = (t - eaten.protein).roundToInt()
                Order(d, "Hit $t g protein", if (left > 0) "$left g to go" else "done", eaten.protein >= t * 0.95, Room.GALLEY, 3)
            }
            "routine" -> vm.routines.firstOrNull { it.id == d.routineId }?.let { r ->
                val done = ws.isNotEmpty()
                Order(d, "Mission: ${r.name}", if (done) ws.first().name else "${r.exercises.size} exercises", done, Room.GYM, 0, r)
            }
            else -> Order(d, d.text.ifBlank { "Mission" }, if (vm.ticked(day, d.id)) "done" else "tap to tick", vm.ticked(day, d.id), Room.BRIDGE, 0)
        }
    }
}

@Composable
private fun MissionsCard(vm: MainViewModel, onOpen: (Room, Int) -> Unit, onGym: (GymRequest) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var scheduling by remember { mutableStateOf(false) }
    val orders = todaysMissions(vm)
    ShipCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (editing) "EDIT MISSIONS" else "TODAY'S MISSIONS · ${orders.count { it.done }} OF ${orders.size}",
                    style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, modifier = Modifier.weight(1f),
                )
                Text(
                    if (editing) "Done" else "Edit", style = MaterialTheme.typography.labelLarge, color = Lofi.Peach,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { editing = !editing }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            if (!editing) {
                if (orders.isEmpty()) Text("No missions today. Tap Edit to add one.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                orders.forEach { o ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                            val r = o.routine
                            when {
                                r != null -> onGym(GymRequest.Mission(r))
                                o.def.kind == "train" -> onGym(GymRequest.TrainMission)
                                o.def.kind == "custom" -> vm.toggleTick(vm.date.toString(), o.def.id)
                                else -> onOpen(o.room, o.tab)
                            }
                        }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Check(o.done)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            o.title, style = MaterialTheme.typography.bodyMedium,
                            color = if (o.done) Lofi.Muted else if (o.routine != null) Lofi.Lavender else Lofi.Cream,
                            textDecoration = if (o.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                            modifier = Modifier.weight(1f),
                        )
                        Text(o.status, style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                    }
                }
            } else {
                val list = vm.missions
                list.forEachIndexed { i, d ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(missionName(vm, d), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (d.builtIn) "built in · ${Missions.daysLabel(d.days)}" else Missions.daysLabel(d.days),
                                style = MaterialTheme.typography.labelSmall, color = Lofi.Muted,
                            )
                        }
                        SmallIcon("▲", enabled = i > 0) { vm.saveMissions(list.toMutableList().also { it.add(i - 1, it.removeAt(i)) }) }
                        SmallIcon("▼", enabled = i < list.lastIndex) { vm.saveMissions(list.toMutableList().also { it.add(i + 1, it.removeAt(i)) }) }
                        if (!d.builtIn) SmallIcon("✕", color = Lofi.Red) { vm.saveMissions(list.filter { it.id != d.id }) }
                        else Spacer(Modifier.width(40.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("+ Add mission", outlined = true, color = Lofi.Peach, modifier = Modifier.weight(1f), onClick = { adding = true })
                    PixelButton("Weekly schedule", outlined = true, color = Lofi.Lavender, modifier = Modifier.weight(1f), onClick = { scheduling = true })
                }
                Text(
                    "The four built-in missions can be moved but not removed. Train needs at least ${Missions.MIN_TRAIN_DAYS} days a week. " +
                        "A routine mission replaces Train on its days.",
                    style = MaterialTheme.typography.labelSmall, color = Lofi.Muted,
                )
            }
        }
    }
    if (adding) AddMissionDialog(vm, onDismiss = { adding = false }) { m -> vm.saveMissions(vm.missions + m); adding = false }
    if (scheduling) ScheduleDialog(vm, onDismiss = { scheduling = false })
}

/** A row of M T W T F S S toggles. */
@Composable
private fun DayToggles(days: Set<Int>, color: Color = Lofi.Peach, onToggle: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Missions.DAY_LETTERS.forEachIndexed { i, l ->
            val d = i + 1
            val on = d in days
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier.weight(1f).height(36.dp).clip(shape).background(if (on) color else Lofi.Night)
                    .border(1.dp, if (on) color else Lofi.Line, shape).clickable { onToggle(d) },
                contentAlignment = Alignment.Center,
            ) { Text(l, style = MaterialTheme.typography.labelLarge, color = if (on) Lofi.Night else Lofi.Cream) }
        }
    }
}

/** The week at a glance: which days each mission is on. Train needs at least 2 days, the rest at least 1. */
@Composable
private fun ScheduleDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    var plan by remember { mutableStateOf(vm.missions.associate { it.id to Missions.daySet(it) }) }
    val short = vm.missions.filter { (plan[it.id]?.size ?: 7) < Missions.minDays(it) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Lofi.Panel,
        title = { Text("Weekly schedule") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Pick the days each mission shows up on.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                vm.missions.forEach { d ->
                    val days = plan[d.id] ?: emptySet()
                    val train = d.kind == "train"
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(missionName(vm, d), style = MaterialTheme.typography.bodyMedium,
                                color = if (train) Lofi.Lavender else Lofi.Cream, modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (days.isEmpty()) "off" else Missions.daysLabel(days.toList()),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (days.size < Missions.minDays(d)) Lofi.Red else Lofi.Muted,
                            )
                        }
                        DayToggles(days, if (train) Lofi.Lavender else Lofi.Peach) { day ->
                            plan = plan + (d.id to (if (day in days) days - day else days + day))
                        }
                        if (train) Text("At least ${Missions.MIN_TRAIN_DAYS} days a week", style = MaterialTheme.typography.labelSmall,
                            color = if (days.size < Missions.MIN_TRAIN_DAYS) Lofi.Red else Lofi.Muted)
                    }
                }
                if (short.isNotEmpty()) Text(
                    "Pick more days for: " + short.joinToString(", ") { missionName(vm, it) },
                    style = MaterialTheme.typography.labelSmall, color = Lofi.Red,
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = short.isEmpty(), onClick = { vm.saveSchedule(plan); onDismiss() }) {
                Text("Save", color = if (short.isEmpty()) Lofi.Peach else Lofi.Muted)
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", color = Lofi.Muted) } },
    )
}

/** One-time prompt: Train is no longer every day, so pick (at least) 2 days a week to train. */
@Composable
fun TrainDaysPrompt(vm: MainViewModel) {
    var days by remember { mutableStateOf(setOf<Int>()) }
    val ok = days.size >= Missions.MIN_TRAIN_DAYS
    androidx.compose.material3.AlertDialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = Lofi.Panel,
        title = { Text("Training days", color = Lofi.Lavender) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "The Train mission no longer shows up every day. Pick at least ${Missions.MIN_TRAIN_DAYS} days a week to train.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                DayToggles(days, Lofi.Lavender) { d -> days = if (d in days) days - d else days + d }
                Text(
                    if (ok) "Train on " + Missions.daysLabel(days.toList()) else "${days.size} of ${Missions.MIN_TRAIN_DAYS} picked",
                    style = MaterialTheme.typography.labelSmall, color = if (ok) Lofi.Mint else Lofi.Muted,
                )
                Text("You can change this later: Bridge › Edit › Weekly schedule.", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = ok, onClick = { vm.setTrainDays(days) }) {
                Text("Lock in", color = if (ok) Lofi.Lavender else Lofi.Muted)
            }
        },
    )
}

private fun missionName(vm: MainViewModel, d: MissionDef): String = when (d.kind) {
    "weigh" -> "Weigh in"
    "meals" -> "Log your meals"
    "train" -> "Train"
    "protein" -> "Hit your protein"
    "routine" -> "Mission: " + (vm.routines.firstOrNull { it.id == d.routineId }?.name ?: "deleted routine")
    else -> d.text
}

@Composable
private fun SmallIcon(text: String, enabled: Boolean = true, color: Color = Lofi.Cream, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleSmall, color = if (enabled) color else Lofi.Line) }
}

/** Add a routine or your own mission, and pick the days it shows up. */
@Composable
private fun AddMissionDialog(vm: MainViewModel, onDismiss: () -> Unit, onAdd: (MissionDef) -> Unit) {
    var routine by remember { mutableStateOf<Routine?>(null) }
    var custom by remember { mutableStateOf(vm.routines.isEmpty()) }
    var text by remember { mutableStateOf("") }
    var days by remember { mutableStateOf(setOf<Int>()) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Lofi.Panel,
        title = { Text("Add mission") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("Routine", outlined = custom, color = Lofi.Lavender, modifier = Modifier.weight(1f), onClick = { custom = false })
                    PixelButton("Your own", outlined = !custom, color = Lofi.Peach, modifier = Modifier.weight(1f), onClick = { custom = true })
                }
                if (!custom) {
                    if (vm.routines.isEmpty()) Text("No saved routines yet. Make one in Gym › Routines.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                    vm.routines.sortedBy { it.name.lowercase() }.forEach { r ->
                        val on = routine?.id == r.id
                        val shape = RoundedCornerShape(10.dp)
                        Row(
                            Modifier.fillMaxWidth().clip(shape).background(if (on) Lofi.Lavender.copy(alpha = 0.15f) else Lofi.Night)
                                .border(1.dp, if (on) Lofi.Lavender else Lofi.Line, shape).clickable { routine = r }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(r.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${r.exercises.size} exercises", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                        }
                    }
                } else {
                    androidx.compose.material3.OutlinedTextField(
                        text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("e.g. Drink 3 L of water") },
                    )
                }
                Text("DAYS", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                DayToggles(days) { d -> days = if (d in days) days - d else days + d }
                Text(
                    if (days.isEmpty()) "No days picked = every day" else "Shows on " + Missions.daysLabel(days.toList()),
                    style = MaterialTheme.typography.labelSmall, color = Lofi.Muted,
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = if (custom) text.isNotBlank() else routine != null,
                onClick = {
                    val r = routine
                    onAdd(
                        if (custom || r == null) MissionDef(vm.newId(), "custom", text = text.trim(), days = days.sorted())
                        else MissionDef(vm.newId(), "routine", routineId = r.id, days = days.sorted())
                    )
                },
            ) { Text("Add", color = Lofi.Peach) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", color = Lofi.Muted) } },
    )
}

@Composable
fun BridgeScreen(vm: MainViewModel, topInset: androidx.compose.ui.unit.Dp, onOpen: (Room, Int) -> Unit, onGym: (GymRequest) -> Unit) {
    val streak = remember(vm.entries) { Progress.streak(vm.myDays(90), today()) }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrolled by remember { androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 8 } }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            // banner: the view out the front window, running up behind the status bar
            Box(Modifier.fillMaxWidth().bleed(16.dp)) {
                BannerBackdrop(Room.BRIDGE, Modifier.matchParentSize())
                Column(Modifier.fillMaxWidth().padding(top = topInset, start = 16.dp, end = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                        Column(Modifier.align(Alignment.Center).padding(horizontal = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("BrokeBack Brothers", style = MaterialTheme.typography.headlineLarge.onArt(), color = Lofi.Peach, textAlign = TextAlign.Center)
                            Text(if (streak > 0) "Bridge · day $streak streak" else "Bridge", style = MaterialTheme.typography.labelMedium.onArt(), color = Lofi.Butter)
                        }
                        Box(
                            Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape).background(Lofi.Panel).border(1.dp, Lofi.Line, CircleShape)
                                .clickable { onOpen(Room.QUARTERS, 0) },
                            contentAlignment = Alignment.Center,
                        ) { Sprite(Sprites.GEAR, Modifier.size(16.dp), tint = Lofi.Cream) }
                    }
                    DateRow(vm)
                }
            }
        }
        if (!vm.profile.configured) {
            item {
                ShipCard(border = Lofi.Peach, onClick = { onOpen(Room.QUARTERS, 0) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("New game", style = MaterialTheme.typography.titleMedium, color = Lofi.Peach)
                        Text("Set up your profile in Quarters to get your daily calories and macros.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        item { LevelCard(vm) }
        item { FuelCard(vm, onClick = { onOpen(Room.GALLEY, 3) }) }
        item { MissionsCard(vm, onOpen, onGym) }
        item { RoomGrid(vm, onOpen) }
    }
    // once scrolled, keep the status bar readable over the cards
    if (scrolled) Box(Modifier.fillMaxWidth().height(topInset).background(Lofi.Night))
    }
}

@Composable
private fun Check(done: Boolean) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier.size(22.dp).clip(shape).then(if (done) Modifier.background(Lofi.Mint) else Modifier.border(1.5.dp, Lofi.Border, shape)),
        contentAlignment = Alignment.Center,
    ) { if (done) Text("✓", style = MaterialTheme.typography.labelMedium, color = Lofi.Night) }
}

/** The calorie ring with eaten / burned and the three macro bars. */
@Composable
fun FuelCard(vm: MainViewModel, onClick: () -> Unit) {
    val total = vm.sum(vm.dayEntries)
    val t = vm.targets
    val configured = vm.profile.configured
    val burned = vm.dayWorkouts.sumOf { it.kcal }
    val left = t.calories - total.kcal.roundToInt()
    ShipCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                val frac = if (configured && t.calories > 0) (total.kcal / t.calories).toFloat() else 0f
                Canvas(Modifier.size(112.dp)) {
                    val sw = 11.dp.toPx()
                    val inset = sw / 2
                    val arc = Size(size.width - sw, size.height - sw)
                    drawArc(Lofi.Line, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(sw))
                    if (frac > 0f) drawArc(if (frac > 1.02f) Lofi.Red else Lofi.Peach, -90f, 360f * frac.coerceAtMost(1f), false,
                        Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (configured) fmtInt(abs(left)) else fmtInt(total.kcal.roundToInt()), style = MaterialTheme.typography.titleLarge)
                    Text(if (!configured) "kcal eaten" else if (left >= 0) "kcal left" else "kcal over", style = MaterialTheme.typography.labelSmall,
                        color = if (left >= 0 || !configured) Lofi.Muted else Lofi.Red)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    Text("Eaten ", style = MaterialTheme.typography.labelMedium, color = Lofi.Cream)
                    Text(fmtInt(total.kcal.roundToInt()), style = MaterialTheme.typography.labelLarge)
                    if (configured) Text(" / ${fmtInt(t.calories)}", style = MaterialTheme.typography.labelMedium, color = Lofi.Muted)
                    Spacer(Modifier.weight(1f))
                    if (burned > 0) Text("+${burned.roundToInt()} burned", style = MaterialTheme.typography.labelMedium, color = Lofi.Mint)
                }
                MacroLine("Protein", total.protein, t.protein, Lofi.Pink, configured)
                MacroLine("Carbs", total.carbs, t.carbs, Lofi.Butter, configured)
                MacroLine("Fat", total.fat, t.fat, Lofi.Mint, configured)
            }
        }
    }
}

@Composable
private fun MacroLine(name: String, v: Double, target: Int, color: Color, configured: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row {
            Text(name, style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.weight(1f))
            Text(if (configured) "${v.roundToInt()} / $target g" else "${v.roundToInt()} g", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        }
        PixelBar(if (configured && target > 0) (v / target).toFloat() else 0f, color, Modifier.height(5.dp))
    }
}

private fun fmtInt(n: Int): String {
    val s = abs(n).toString()
    val out = StringBuilder()
    s.forEachIndexed { i, c -> if (i > 0 && (s.length - i) % 3 == 0) out.append(','); out.append(c) }
    return (if (n < 0) "-" else "") + out
}

@Composable
private fun RoomGrid(vm: MainViewModel, onOpen: (Room, Int) -> Unit) {
    val metric = vm.profile.metric
    val eaten = vm.sum(vm.dayEntries).kcal.roundToInt()
    val bro = vm.friends.firstOrNull { !it.waiting && it.error == null }
    val broToday = bro?.day(today().toString())
    val week = remember(vm.entries, vm.workouts) { Progress.stats(vm.myDays(14), today(), 7) }
    val unread = vm.incomingMessages.size
    val tiles = listOf(
        Triple(Room.GALLEY, "${fmtInt(eaten)} kcal eaten", "meals · add · ideas"),
        Triple(Room.GYM, vm.dayWorkouts.firstOrNull()?.let { "${it.name} · ${it.setCount} sets" } ?: "No workout yet", "workouts · routines · demos"),
        Triple(Room.MEDBAY, vm.weights.lastOrNull()?.let { weightText(it.kg, metric) } ?: "Weigh in", "weight · muscles · vitamins"),
        Triple(Room.COMMS, when {
            bro == null -> "Link up with your bro"
            broToday != null -> "${bro.name.substringBefore(' ')}: ${broToday.eaten.kcal.roundToInt()} kcal"
            else -> bro.name.substringBefore(' ')
        }, "compare · his log · messages"),
        Triple(Room.LOG, "${week.daysOnTarget} of 7 days on target", "week · month · charts"),
        Triple(Room.QUARTERS, "Profile & setup", "targets · units · account"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (room, what, sub) ->
                    Box(Modifier.weight(1f)) {
                        ShipCard(Modifier.fillMaxWidth().heightIn(min = 118.dp), onClick = { onOpen(room, 0) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(room.color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                    Sprite(room.icon, Modifier.size(16.dp), tint = room.color)
                                }
                                Text(room.title, style = MaterialTheme.typography.titleMedium)
                                Text(what, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(sub, style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (room == Room.COMMS && unread > 0) {
                            Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(20.dp).clip(CircleShape).background(Lofi.Pink), contentAlignment = Alignment.Center) {
                                Text("$unread", style = MaterialTheme.typography.labelSmall, color = Lofi.Night)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- med bay

/** Med bay: 0 weight, 1 your muscle map, 2 vitamins & minerals. */
@Composable
fun MedBayScreen(vm: MainViewModel, tab: Int) {
    when (tab) {
        2 -> NutrientsContent(vm)
        else -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (tab == 0) item { WeighInCard(vm) }
            else item {
                val start = MuscleMap.weekStart(today()).toString()
                WeeklyMuscles(MuscleMap.weeklySets(vm.workouts.filter { it.date >= start }), null)
            }
        }
    }
}

// ---------------------------------------------------------------- log room

/** Log room: 0 this week, 1 last 30 days, 2 charts. */
@Composable
fun LogRoomScreen(vm: MainViewModel, tab: Int) {
    val days = remember(vm.entries, vm.workouts, vm.weights) { vm.myDays(60) }
    val end = today()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (tab == 0 || tab == 1) {
            val n = if (tab == 0) 7 else 30
            val s = Progress.stats(days, end, n)
            item { DayStrip(days, end, n) }
            item {
                ShipCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text((if (n == 7) "Last 7 days" else "Last 30 days").uppercase(), style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                        val cells = listOf(
                            Triple("${s.daysOnTarget} / $n", "days on target", Lofi.Mint),
                            Triple("${s.daysLogged}", "days logged", Lofi.Cream),
                            Triple(fmtInt(s.avgKcal.roundToInt()), "avg kcal", Lofi.Peach),
                            Triple("${s.avgProtein.roundToInt()} g", "avg protein", Lofi.Pink),
                            Triple("${s.proteinHits}", "protein hits", Lofi.Pink),
                            Triple("${s.workouts}", "workouts", Lofi.Lavender),
                            Triple("${s.sets}", "sets", Lofi.Lavender),
                            Triple("${s.cardioMinutes.roundToInt()} min", "cardio", Lofi.Mint),
                            Triple(fmtInt(s.burned.roundToInt()), "kcal burned", Lofi.Mint),
                            Triple("${s.streak}", "day streak", Lofi.Butter),
                        )
                        cells.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { (v, l, c) ->
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Lofi.Night).padding(8.dp)) {
                                        Text(v, style = MaterialTheme.typography.titleSmall, color = c, maxLines = 1)
                                        Text(l, style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, maxLines = 1)
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item {
                ShipCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Day by day".uppercase(), style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                        (0 until n).map { end.minusDays(it) }.forEach { d ->
                            val ds = days.firstOrNull { it.date == d.toString() }
                            val e = ds?.eaten
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable { vm.date = d }.padding(vertical = 3.dp)) {
                                Text(d.short(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(72.dp))
                                Text(if (e == null || ds.entries.isEmpty()) "—" else "${e.kcal.roundToInt()} kcal · P ${e.protein.roundToInt()}",
                                    style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, modifier = Modifier.weight(1f))
                                if (ds != null && ds.workouts.isNotEmpty()) Text(ds.workouts.joinToString(", ") { it.name }, style = MaterialTheme.typography.labelSmall,
                                    color = Lofi.Lavender, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(110.dp), textAlign = TextAlign.End)
                            }
                        }
                        Text("Tap a day to make it the current day everywhere.", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                    }
                }
            }
        } else {
            val from = end.minusDays(29)
            val kcal = days.filter { it.entries.isNotEmpty() }.mapNotNull { d -> parseDate(d.date)?.let { it to d.eaten.kcal } }
            val protein = days.filter { it.entries.isNotEmpty() }.mapNotNull { d -> parseDate(d.date)?.let { it to d.eaten.protein } }
            val goal = vm.targets
            item {
                ShipCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Calories · 30 days".uppercase(), style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                        DayLineChart(
                            listOfNotNull(
                                ChartLine("Eaten", Lofi.Peach, kcal),
                                if (vm.profile.configured) ChartLine("Target", Lofi.Muted, listOf(from to goal.calories.toDouble(), end to goal.calories.toDouble()), dots = false) else null,
                            ), from, end, "kcal",
                        )
                    }
                }
            }
            item {
                ShipCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Protein · 30 days".uppercase(), style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                        DayLineChart(
                            listOfNotNull(
                                ChartLine("Protein", Lofi.Pink, protein),
                                if (vm.profile.configured) ChartLine("Target", Lofi.Muted, listOf(from to goal.protein.toDouble(), end to goal.protein.toDouble()), dots = false) else null,
                            ), from, end, "g",
                        )
                    }
                }
            }
            item { WeighInCard(vm) }
            item { RecordsCard(vm) }
        }
    }
}

/** One square per day: green on target, yellow under, pink over, blue dot = trained. */
@Composable
private fun DayStrip(days: List<DayShare>, end: kotlinx.datetime.LocalDate, n: Int) {
    ShipCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val list = (n - 1 downTo 0).map { end.minusDays(it) }
            list.chunked(if (n <= 7) 7 else 10).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { d ->
                        val ds = days.firstOrNull { it.date == d.toString() }
                        val c = when {
                            ds == null || ds.entries.isEmpty() || ds.goals.kcal <= 0 -> Lofi.Line
                            Progress.onTarget(ds) -> Lofi.Mint
                            ds.eaten.kcal < ds.goals.kcal -> Lofi.Butter
                            else -> Lofi.Pink
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(Modifier.fillMaxWidth().height(if (n <= 7) 30.dp else 18.dp).clip(RoundedCornerShape(6.dp)).background(c))
                            Box(Modifier.size(5.dp).clip(CircleShape).background(if (ds != null && ds.workouts.isNotEmpty()) Lofi.Lavender else Color.Transparent))
                        }
                    }
                    repeat((if (n <= 7) 7 else 10) - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text("Green on target · yellow under · pink over · blue dot trained", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        }
    }
}

// ---------------------------------------------------------------- quick log

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLogSheet(
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onFood: () -> Unit,
    onMyMeals: () -> Unit,
    onWorkout: () -> Unit,
    onRoutine: (Routine) -> Unit,
    onCardio: () -> Unit,
    onWeigh: () -> Unit,
    onMessage: (() -> Unit)?,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Lofi.Panel) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quick log", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LogTile("Food", "search · say · scan", Sprites.FORK, Lofi.Peach, Modifier.weight(1f), onFood)
                LogTile("My meals", "${vm.savedMeals.size} saved", Sprites.STAR, Lofi.Peach, Modifier.weight(1f), onMyMeals)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LogTile("Workout", "start empty", Sprites.DUMBBELL, Lofi.Lavender, Modifier.weight(1f), onWorkout)
                LogTile("Cardio", "run · bike · swim", Sprites.RUN, Lofi.Mint, Modifier.weight(1f), onCardio)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LogTile("Weigh-in", vm.weightOn(vm.date.toString())?.let { weightText(it.kg, vm.profile.metric) } ?: "not yet", Sprites.SCALE, Lofi.Butter, Modifier.weight(1f), onWeigh)
                if (onMessage != null) LogTile("Message ${vm.broName?.substringBefore(' ') ?: "bro"}", "pops up on his phone", Sprites.MSG, Lofi.Pink, Modifier.weight(1f), onMessage)
                else Spacer(Modifier.weight(1f))
            }
            if (vm.routines.isNotEmpty()) {
                Text("Start a routine".uppercase(), style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                vm.routines.sortedBy { it.name.lowercase() }.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { r -> PixelButton("▶ ${r.name}", outlined = true, color = Lofi.Lavender, modifier = Modifier.weight(1f), onClick = { onRoutine(r) }) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogTile(title: String, sub: String, icon: PixelSprite, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape).background(Lofi.Night).border(1.dp, Lofi.Line, shape).clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Sprite(icon, Modifier.size(20.dp), tint = color)
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
