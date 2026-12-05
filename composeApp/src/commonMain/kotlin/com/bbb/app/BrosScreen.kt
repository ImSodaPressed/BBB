package com.bbb.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val You = Lofi.Peach
private val Him = Lofi.Lavender

/** The Comms room. [tab]: 0 compare, 1 his log, 2 messages, 3 codes & account. */
@Composable
fun BrosScreen(vm: MainViewModel, tab: Int = 0, onGoSettings: () -> Unit, onCodes: () -> Unit = {}) {
    val account = vm.account
    val ready = vm.cloud.configured && account.signedIn

    // keep both phones fresh while this room is open
    LaunchedEffect(account.signedIn) {
        if (!account.signedIn) return@LaunchedEffect
        while (true) {
            vm.pushNow()
            vm.refreshFriends()
            delay(60_000)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (tab == 0) {
            // who's been working what this week (resets Monday): both of you, front and back
            item {
                val start = MuscleMap.weekStart(today()).toString()
                val mine = MuscleMap.weeklySets(vm.workouts.filter { it.date >= start })
                val bro = vm.friends.firstOrNull { !it.waiting && it.error == null }
                val his = bro?.let { f -> f.name to MuscleMap.weeklySets(f.days.filter { it.date >= start }.flatMap { it.workouts }) }
                WeeklyMuscles(mine, his, vm.levelInfo.level to bro?.profile?.xp?.let { Levels.info(it).level })
            }
        }
        if (tab != 3 && !ready) {
            item { ConnectPrompt(vm.cloud.configured, onCodes) }
        } else if (tab == 0 || tab == 1) {
            if (account.friends.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add your brother's code to see his progress here.", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted)
                        PixelButton("Swap codes", onClick = onCodes, outlined = true, color = Lofi.Lavender)
                    }
                }
            }
            vm.friends.forEach { f ->
                item(key = "f_${tab}_${f.uid}") { FriendSection(vm, f, log = tab == 1) }
            }
            if (vm.friendsLoading && vm.friends.isEmpty() && account.friends.isNotEmpty()) {
                item { Row(verticalAlignment = Alignment.CenterVertically) { PixelLoader(Modifier.size(28.dp)); Spacer(Modifier.width(10.dp)); Text("Loading…") } }
            }
        } else if (tab == 2) {
            if (platformName == "Android") item { MessageBroCard(vm) }
            item { ReceivedMessages(vm) }
        } else {
            when {
                !vm.cloud.configured -> item { NotSetUpCard() }
                !account.signedIn -> item { AuthCard(vm) }
                else -> {
                    if (!vm.profile.configured) {
                        item {
                            PixelPanel(Modifier.fillMaxWidth(), border = Lofi.Peach) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Set up your profile so ${vm.broName ?: "your brother"} sees your calorie goal.", style = MaterialTheme.typography.bodyMedium)
                                    PixelButton("Open Quarters", onClick = onGoSettings)
                                }
                            }
                        }
                    }
                    item { YourCodeCard(vm) }
                    item { AccountCard(vm) }
                }
            }
        }
    }
}

/** Shown in Comms before you have an account. */
@Composable
private fun ConnectPrompt(configured: Boolean, onCodes: () -> Unit) {
    PixelPanel(Modifier.fillMaxWidth(), border = Lofi.Lavender) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Link up with your brother", style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender)
            Text(
                if (configured) "Make an account and swap codes in the Codes tab. Then you'll see each other's food, workouts and weigh-ins here."
                else "Syncing isn't set up in this build yet. See the Codes tab.",
                style = MaterialTheme.typography.bodyMedium,
            )
            PixelButton("Go to Codes", onClick = onCodes, color = Lofi.Lavender)
        }
    }
}

/** Messages your brother sent you, newest first. */
@Composable
private fun ReceivedMessages(vm: MainViewModel) {
    val got = vm.friends.flatMap { f ->
        f.profile?.messages.orEmpty().filter { it.to == vm.account.uid }.map { f.name.ifBlank { "Your brother" } to it }
    }.sortedByDescending { it.second.sentAt }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Received", style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender)
            if (got.isEmpty()) Text(
                if (platformName == "Android") "Messages are one way for now: you send, he gets a pop-up on his iPhone."
                else "Nothing yet. When ${vm.broName ?: "your brother"} sends a message it pops up here.",
                style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
            )
            got.take(30).forEach { (from, m) ->
                Column {
                    Text("“${m.text}”", style = MaterialTheme.typography.bodyMedium)
                    Text("$from · ${ago(m.sentAt)}", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                }
            }
        }
    }
}

@Composable
private fun NotSetUpCard() {
    PixelPanel(Modifier.fillMaxWidth(), border = Lofi.Peach) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SYNC NOT SET UP", style = MaterialTheme.typography.titleMedium, color = Lofi.Peach)
            Text("This build has no Firebase project yet, so the app works on this phone only. " +
                "Follow “Set up syncing” in the BBB repository's README (about 10 minutes, free), then rebuild.",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AuthCard(vm: MainViewModel) {
    var creating by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (creating) "CREATE YOUR ACCOUNT" else "SIGN IN", style = MaterialTheme.typography.titleMedium, color = Lofi.Peach)
            Text("An account lets you and your brother see each other's food, workouts and weigh-ins. It also backs up your log.",
                style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            if (creating) {
                OutlinedTextField(name, { name = it }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            }
            OutlinedTextField(email, { email = it.trim() }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            OutlinedTextField(password, { password = it }, label = { Text("Password (6+ characters)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            val ok = email.contains("@") && password.length >= 6 && (!creating || name.isNotBlank())
            PixelButton(
                if (vm.authBusy) "Please wait…" else if (creating) "Create account" else "Sign in",
                enabled = ok && !vm.authBusy, modifier = Modifier.fillMaxWidth(),
                onClick = { if (creating) vm.signUp(name, email, password) else vm.signIn(email, password) },
            )
            TextButton(onClick = { creating = !creating }) {
                Text(if (creating) "I already have an account → SIGN IN" else "New here → CREATE ACCOUNT", style = MaterialTheme.typography.labelLarge, color = Lofi.Lavender)
            }
        }
    }
}

@Composable
private fun YourCodeCard(vm: MainViewModel) {
    val account = vm.account
    val clipboard = LocalClipboardManager.current
    var code by remember { mutableStateOf("") }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("YOUR CODE", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                    Text(account.code.ifBlank { "……" }, style = MaterialTheme.typography.headlineMedium, color = Lofi.Peach)
                }
                PixelButton("Copy", outlined = true, color = Lofi.Peach, enabled = account.code.isNotBlank(),
                    onClick = { clipboard.setText(AnnotatedString(account.code)); vm.message = "Copied ${account.code}. Text it to ${vm.broName ?: "your brother"}." })
            }
            val bro = vm.broName
            Text(if (bro != null) "Your code, in case $bro needs it again." else "Send this to your brother. Then type in the code from his app.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6) }, label = { Text(if (bro != null) "Add another code" else "Brother's code") },
                    singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                PixelButton("Add", enabled = code.length == 6, color = Lofi.Lavender, onClick = { vm.addFriend(code); code = "" })
            }
            SyncLine(vm)
        }
    }
}

@Composable
private fun SyncLine(vm: MainViewModel) {
    val err = vm.syncError
    val text = when {
        err != null -> "⚠ $err"
        vm.pendingUploads > 0 -> "Uploading ${vm.pendingUploads} day${if (vm.pendingUploads == 1) "" else "s"}…"
        vm.lastSynced != null -> "✓ Synced ${ago(vm.lastSynced!!)}"
        else -> "Not synced yet"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = if (err != null) Lofi.Red else Lofi.Muted, modifier = Modifier.weight(1f))
        TextButton(onClick = { vm.scheduleSync(0); vm.refreshFriends() }) { Text("SYNC NOW", style = MaterialTheme.typography.labelLarge, color = Lofi.Peach) }
    }
}

private fun ago(t: Long): String {
    val s = (nowMillis() - t) / 1000
    return when {
        s < 60 -> "just now"
        s < 3600 -> "${s / 60} min ago"
        s < 86400 -> "${s / 3600} h ago"
        else -> "${s / 86400} d ago"
    }
}

@Composable
private fun AccountCard(vm: MainViewModel) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Signed in as ${vm.account.name.ifBlank { "you" }} (${vm.account.email}). Change your name in Setup.",
            style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
        TextButton(onClick = { vm.signOut() }) { Text("SIGN OUT", style = MaterialTheme.typography.labelLarge, color = Lofi.Muted) }
    }
}

// ---------------------------------------------------------------- one brother

@Composable
private fun FriendSection(vm: MainViewModel, f: MainViewModel.Friend, log: Boolean) {
    val name = f.name.trim().ifBlank { "Your brother" }
    when {
        f.waiting -> PixelPanel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name.uppercase(), style = MaterialTheme.typography.titleMedium, color = Him)
                Text("Waiting for $name to add your code ${vm.account.code}. You'll see $name's progress as soon as $name does.",
                    style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { vm.removeFriend(f.uid) }) { Text("REMOVE", style = MaterialTheme.typography.labelLarge, color = Lofi.Muted) }
            }
        }
        f.error != null -> PixelPanel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name.uppercase(), style = MaterialTheme.typography.titleMedium, color = Him)
                Text("⚠ ${f.error}", style = MaterialTheme.typography.bodyMedium, color = Lofi.Red)
                PixelButton("Retry", onClick = { vm.refreshFriends() }, outlined = true)
            }
        }
        else -> FriendProgress(vm, f, name, log)
    }
}

@Composable
private fun FriendProgress(vm: MainViewModel, f: MainViewModel.Friend, name: String, log: Boolean) {
    val metric = vm.profile.metric
    val today = today()
    val mine = vm.myDays()
    val first = name
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // header
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            Text(if (log) "$first's log" else "You vs $first", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            f.days.maxOfOrNull { it.updatedAt }?.takeIf { it > 0 }?.let {
                Text("updated ${ago(it)}", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            }
        }
        f.profile?.let { Text("$first's goal: ${it.goal} · ${it.goals.kcal} kcal · ${it.goals.protein} g protein", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted) }

        if (!log) {
            TodayHeadToHead(vm.dayShare(today.toString()), f.day(today.toString()) ?: DayShare(today.toString(), f.profile?.goals ?: Goals(0, 0, 0, 0)), first, metric)
            WeekCompare(mine, f.days, first)
            WeekStrip(mine, f.days, first)
            WeightCompare(vm, f, first, metric)
        } else {
            FriendDayLog(f, first, metric)
            FriendWorkouts(f, first, metric)
            FriendRoutines(vm, f, first)
            TextButton(onClick = { vm.removeFriend(f.uid) }) { Text("Remove $first", style = MaterialTheme.typography.labelMedium, color = Lofi.Muted) }
        }
    }
}

@Composable
private fun TodayHeadToHead(me: DayShare, him: DayShare, first: String, metric: Boolean) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("TODAY", style = MaterialTheme.typography.titleMedium, color = Lofi.Cream)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PersonToday("YOU", me, You, metric, Modifier.weight(1f))
                PersonToday(first.uppercase(), him, Him, metric, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PersonToday(label: String, d: DayShare, color: Color, metric: Boolean, modifier: Modifier) {
    val eaten = d.eaten
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = color)
        Text("${eaten.kcal.roundToInt()} / ${d.goals.kcal}", style = MaterialTheme.typography.titleMedium)
        Text("kcal", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        PixelBar(if (d.goals.kcal > 0) (eaten.kcal / d.goals.kcal).toFloat() else 0f, Lofi.Peach, segments = 10)
        Text("Protein ${eaten.protein.roundToInt()} / ${d.goals.protein} g", style = MaterialTheme.typography.labelMedium)
        PixelBar(if (d.goals.protein > 0) (eaten.protein / d.goals.protein).toFloat() else 0f, Lofi.Pink, segments = 10)
        val sets = d.workouts.sumOf { it.setCount }
        val cardio = d.workouts.sumOf { w -> w.cardio.sumOf { it.minutes } }
        Text(
            when {
                d.workouts.isEmpty() -> "No workout yet"
                else -> d.workouts.joinToString(", ") { it.name } + buildString {
                    if (sets > 0) append(" · $sets sets")
                    if (cardio > 0) append(" · ${fmt(cardio)} min cardio")
                }
            },
            style = MaterialTheme.typography.labelMedium, color = if (d.workouts.isEmpty()) Lofi.Muted else Lofi.Mint,
        )
        d.weightKg?.let { Text("Weighed ${weightText(it, metric)}", style = MaterialTheme.typography.labelMedium, color = Lofi.Butter) }
    }
}

@Composable
private fun WeekCompare(mine: List<DayShare>, his: List<DayShare>, first: String) {
    val end = today()
    val a = Progress.stats(mine, end)
    val b = Progress.stats(his, end)
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Text("LAST 7 DAYS", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("YOU", style = MaterialTheme.typography.titleSmall, color = You, modifier = Modifier.width(64.dp), textAlign = TextAlign.End)
                Text(first.uppercase().take(7), style = MaterialTheme.typography.titleSmall, color = Him, modifier = Modifier.width(72.dp), textAlign = TextAlign.End)
            }
            CompareRow("Days on target", a.daysOnTarget.toDouble(), b.daysOnTarget.toDouble(), higherWins = true)
            CompareRow("Protein goal hit", a.proteinHits.toDouble(), b.proteinHits.toDouble(), higherWins = true)
            CompareRow("Days logged", a.daysLogged.toDouble(), b.daysLogged.toDouble(), higherWins = true)
            CompareRow("Logging streak", a.streak.toDouble(), b.streak.toDouble(), higherWins = true, suffix = "d")
            CompareRow("Workouts", a.workouts.toDouble(), b.workouts.toDouble(), higherWins = true)
            CompareRow("Sets lifted", a.sets.toDouble(), b.sets.toDouble(), higherWins = true)
            CompareRow("Cardio", a.cardioMinutes, b.cardioMinutes, higherWins = true, suffix = "m")
            CompareRow("Avg calories", a.avgKcal, b.avgKcal, higherWins = null)
            CompareRow("Avg protein", a.avgProtein, b.avgProtein, higherWins = null, suffix = "g")
            Text("On target = calories within 10% of your own goal.", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        }
    }
}

@Composable
private fun CompareRow(label: String, a: Double, b: Double, higherWins: Boolean?, suffix: String = "") {
    val aWins = higherWins != null && (if (higherWins) a > b else a < b)
    val bWins = higherWins != null && (if (higherWins) b > a else b < a)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text((if (aWins) "★ " else "") + a.roundToInt() + suffix, style = MaterialTheme.typography.bodyMedium,
            color = if (aWins) You else Lofi.Cream, modifier = Modifier.width(64.dp), textAlign = TextAlign.End)
        Text((if (bWins) "★ " else "") + b.roundToInt() + suffix, style = MaterialTheme.typography.bodyMedium,
            color = if (bWins) Him else Lofi.Cream, modifier = Modifier.width(72.dp), textAlign = TextAlign.End)
    }
}

/** Two rows of 7 squares: colour = how the day's calories went, white dot = worked out. */
@Composable
private fun WeekStrip(mine: List<DayShare>, his: List<DayShare>, first: String) {
    val end = today()
    val dates = (6 downTo 0).map { end.minusDays(it) }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Spacer(Modifier.width(56.dp))
                dates.forEach { d ->
                    Text(d.dow().take(2).uppercase(), style = MaterialTheme.typography.labelSmall, color = Lofi.Muted,
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
            listOf(Triple("YOU", mine, You), Triple(first.uppercase().take(6), his, Him)).forEach { (label, days, color) ->
                val byDate = days.associateBy { it.date }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.width(56.dp))
                    dates.forEach { d ->
                        val day = byDate[d.toString()]
                        Box(Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.size(22.dp)) {
                                val c = when {
                                    day == null || day.entries.isEmpty() -> Lofi.PanelHi
                                    Progress.onTarget(day) -> Lofi.Mint
                                    day.eaten.kcal > day.goals.kcal -> Lofi.Pink
                                    else -> Lofi.Butter
                                }
                                drawRect(c)
                                if (day != null && day.workouts.isNotEmpty()) {
                                    val p = size.width / 4
                                    drawRect(Lofi.Night, Offset(p * 1.5f, p * 1.5f), Size(p, p))
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Legend(Lofi.Mint, "on target"); Legend(Lofi.Butter, "under"); Legend(Lofi.Pink, "over"); Text("■ = trained", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            }
        }
    }
}

@Composable
private fun Legend(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(9.dp)) { drawRect(c) }
        Text(label, style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
    }
}

@Composable
private fun WeightCompare(vm: MainViewModel, f: MainViewModel.Friend, first: String, metric: Boolean) {
    val to = today()
    val from = to.minusDays(41)
    val mine = Progress.weightChange(vm.myDays(), from, metric)
    val his = Progress.weightChange(f.days, from, metric)
    if (mine.size < 2 && his.size < 2) return
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("WEIGHT CHANGE · 6 WEEKS", style = MaterialTheme.typography.titleMedium)
            DayLineChart(
                listOf(ChartLine("You", You, mine), ChartLine(first, Him, his)),
                from, to, unit(metric),
            )
            fun line(who: String, pts: List<Pair<kotlinx.datetime.LocalDate, Double>>) = pts.lastOrNull()?.let { (_, v) ->
                "$who: " + (if (v <= 0) "▼ " else "▲ ") + fmt(abs(v)) + " ${unit(metric)} since ${pts.first().first.short()}"
            }
            line("You", mine)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = You) }
            line(first, his)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Him) }
        }
    }
}

/** What he ate on a chosen day (last 7 days). */
@Composable
private fun FriendDayLog(f: MainViewModel.Friend, first: String, metric: Boolean) {
    val end = today()
    var day by remember { mutableStateOf(end.toString()) }
    val d = f.day(day)
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$first's FOOD".uppercase(), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until 7).map { end.minusDays(it) }.forEach { dd ->
                    FilterChip(
                        selected = day == dd.toString(), onClick = { day = dd.toString() },
                        label = { Text(if (dd == end) "Today" else dd.dow(), style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Him, selectedLabelColor = Lofi.Night),
                    )
                }
            }
            if (d == null || d.entries.isEmpty()) {
                Text("Nothing logged.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            } else {
                val n = d.eaten
                Text("${n.kcal.roundToInt()} kcal · P ${n.protein.roundToInt()} · C ${n.carbs.roundToInt()} · F ${n.fat.roundToInt()}",
                    style = MaterialTheme.typography.bodyMedium, color = Lofi.Peach)
                Meal.entries.forEach { meal ->
                    val list = d.entries.filter { it.meal == meal }
                    if (list.isNotEmpty()) {
                        Text(meal.label.uppercase(), style = MaterialTheme.typography.titleSmall, color = Lofi.Muted, modifier = Modifier.padding(top = 4.dp))
                        list.forEach { e ->
                            Row {
                                Text(e.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1)
                                Text("${e.totals.kcal.roundToInt()}", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                            }
                        }
                    }
                }
            }
            d?.weightKg?.let { Text("Weigh-in: ${weightText(it, metric)}", style = MaterialTheme.typography.bodySmall, color = Lofi.Butter) }
        }
    }
}

@Composable
private fun FriendWorkouts(f: MainViewModel.Friend, first: String, metric: Boolean) {
    val ws = f.days.flatMap { it.workouts }.sortedWith(compareByDescending<Workout> { it.date }.thenByDescending { it.id })
    var showAll by remember { mutableStateOf(false) }
    val prs = Exercises.records(ws)
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$first's WORKOUTS".uppercase(), style = MaterialTheme.typography.titleMedium)
            if (ws.isEmpty()) Text("No workouts in the last 6 weeks.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            (if (showAll) ws else ws.take(4)).forEach { w ->
                Column(Modifier.padding(top = 4.dp)) {
                    Text("${parseDate(w.date)?.pretty() ?: w.date} · ${w.name}", style = MaterialTheme.typography.titleSmall, color = Him)
                    w.lifts.forEach { Text(Exercises.describe(it, metric), style = MaterialTheme.typography.bodySmall) }
                    w.cardio.forEach { Text(Exercises.describe(it, metric), style = MaterialTheme.typography.bodySmall, color = Lofi.Mint) }
                    if (w.notes.isNotBlank()) Text("“${w.notes}”", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                }
            }
            if (ws.size > 4) TextButton(onClick = { showAll = !showAll }) {
                Text(if (showAll) "SHOW LESS" else "SHOW ALL ${ws.size}", style = MaterialTheme.typography.labelLarge, color = Him)
            }
            if (prs.isNotEmpty()) {
                Text("★ ${first.uppercase()}'S BEST LIFTS (6 WEEKS)", style = MaterialTheme.typography.titleSmall, color = Lofi.Peach, modifier = Modifier.padding(top = 6.dp))
                prs.sortedByDescending { it.e1rm }.take(6).forEach { r ->
                    Row {
                        Text(r.exercise, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text("${weightText(r.kg, metric)} × ${r.reps}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendRoutines(vm: MainViewModel, f: MainViewModel.Friend, first: String) {
    val rs = f.profile?.routines.orEmpty()
    if (rs.isEmpty()) return
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$first's ROUTINES".uppercase(), style = MaterialTheme.typography.titleMedium)
            rs.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.titleSmall, color = Him)
                        Text(r.exercises.joinToString(" · ") { "${it.exercise} ${it.sets}×${it.reps}" }, style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                    }
                    TextButton(onClick = {
                        val name = if (vm.routines.any { it.name.equals(r.name, true) }) "${r.name} ($first)" else r.name
                        vm.saveRoutine(r.copy(id = vm.newId(), name = name))
                    }) { Text("COPY", style = MaterialTheme.typography.labelLarge, color = Lofi.Peach) }
                }
            }
        }
    }
}

