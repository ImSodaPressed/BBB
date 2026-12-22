package com.bbb.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import coil3.ImageLoader
import kotlinx.coroutines.delay
import coil3.compose.setSingletonImageLoaderFactory
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import okio.FileSystem
import kotlinx.datetime.toLocalDateTime

val LocalDevice = staticCompositionLocalOf<DeviceActions> { error("DeviceActions not provided") }

/** One view model for the whole app, made once. */
private var appViewModel: MainViewModel? = null

@Composable
fun App() {
    setSingletonImageLoaderFactory { ctx ->
        ImageLoader.Builder(ctx)
            .memoryCache { MemoryCache.Builder().maxSizePercent(ctx, 0.25).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "food_photos")
                    .maxSizeBytes(150L * 1024 * 1024)
                    .build()
            }
            .crossfade(120)
            .build()
    }
    val vm = remember { appViewModel ?: MainViewModel().also { appViewModel = it } }
    val device = rememberDeviceActions()
    CompositionLocalProvider(LocalDevice provides device) {
        LofiTheme { AppContent(vm, device) }
    }
}

@Composable
private fun AppContent(vm: MainViewModel, device: DeviceActions) {
    var room by rememberSaveable { mutableStateOf(if (vm.profile.configured) Room.BRIDGE else Room.QUARTERS) }
    val tabs = remember { mutableStateMapOf<Room, Int>() }
    var gymRequest by remember { mutableStateOf<GymRequest?>(null) }
    var quickLog by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    fun open(r: Room, tab: Int = 0) { tabs[r] = tab; room = r }
    SystemBackHandler(enabled = room != Room.BRIDGE) { room = Room.BRIDGE }

    // iPhone: look for messages from your brother every 30 seconds while the app is open
    LaunchedEffect(vm.account.signedIn) {
        if (platformName == "Android" || !vm.account.signedIn) return@LaunchedEffect
        while (true) {
            vm.refreshFriends()
            delay(30_000)
        }
    }

    // XP: re-count whenever anything that finishes a mission changes
    LaunchedEffect(vm.entries, vm.workouts, vm.weights, vm.missions, vm.routines, vm.profile, today()) { vm.refreshXp() }

    LaunchedEffect(vm.message) {
        val m = vm.message ?: return@LaunchedEffect
        snackbar.showSnackbar(m, withDismissAction = true, duration = SnackbarDuration.Long)
        vm.message = null
    }

    Scaffold(
        containerColor = Lofi.Night,
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    data,
                    shape = RoundedCornerShape(12.dp),
                    containerColor = Lofi.PanelHi,
                    contentColor = Lofi.Cream,
                    dismissActionContentColor = Lofi.Peach,
                )
            }
        },
        bottomBar = { ShipBottomBar(atBridge = room == Room.BRIDGE, onBridge = { room = Room.BRIDGE }, onQuickLog = { quickLog = true }) },
    ) { pad ->
        // the header banners run up behind the status bar, so only the bottom bar's space is taken here
        val topInset = pad.calculateTopPadding()
        Box(Modifier.padding(bottom = pad.calculateBottomPadding()).fillMaxSize()) {
            val tab = tabs[room] ?: 0
            Column(Modifier.fillMaxSize()) {
                if (room != Room.BRIDGE) {
                    val kicker = if (room == Room.COMMS) "You and ${vm.broName?.substringBefore(' ') ?: "your bro"}" else room.kicker
                    Box(Modifier.fillMaxWidth()) {
                        BannerBackdrop(room, Modifier.matchParentSize())
                        Column(Modifier.padding(top = topInset, bottom = 4.dp)) {
                            RoomHeader(room, kicker, onBack = { room = Room.BRIDGE })
                            RoomTabs(room, tab) { tabs[room] = it }
                            if (room.dated(tab)) Box(Modifier.padding(horizontal = 12.dp)) { DateRow(vm) }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (room) {
                        Room.BRIDGE -> BridgeScreen(vm, topInset, onOpen = { r, t -> open(r, t) }, onGym = { req -> gymRequest = req; open(Room.GYM, 0) })
                        Room.GALLEY -> when (tab) {
                            0 -> GalleyMeals(vm, onAdd = { tabs[Room.GALLEY] = 1 })
                            1 -> AddScreen(vm, onIdeas = { tabs[Room.GALLEY] = 2 })
                            2 -> IdeasScreen(vm, onUse = { tabs[Room.GALLEY] = 1 })
                            else -> NutrientsContent(vm)
                        }
                        Room.GYM -> TrainScreen(vm, tab, gymRequest, onRequestDone = { gymRequest = null })
                        Room.MEDBAY -> MedBayScreen(vm, tab)
                        Room.COMMS -> BrosScreen(vm, tab, onGoSettings = { open(Room.QUARTERS) }, onCodes = { tabs[Room.COMMS] = 3 })
                        Room.LOG -> LogRoomScreen(vm, tab)
                        Room.QUARTERS -> SettingsScreen(vm, onSaved = { room = Room.BRIDGE })
                    }
                }
            }
            vm.busy?.let { BusyOverlay(it) }
            vm.levelUp?.let { (from, to) -> LevelUpOverlay(from, to, onDone = { vm.levelUp = null }) }
            if (vm.askTrainDays && vm.levelUp == null) TrainDaysPrompt(vm)
            device.listeningPrompt?.let { ListeningOverlay(it, onDone = { device.stopListening() }) }
        }
    }

    if (quickLog) {
        QuickLogSheet(
            vm,
            onDismiss = { quickLog = false },
            onFood = { quickLog = false; vm.meal = Meal.forNow(); open(Room.GALLEY, 1) },
            onMyMeals = { quickLog = false; open(Room.GALLEY, 1) },
            onWorkout = { quickLog = false; gymRequest = GymRequest.NewWorkout; open(Room.GYM, 0) },
            onRoutine = { r -> quickLog = false; gymRequest = GymRequest.StartRoutine(r); open(Room.GYM, 0) },
            onCardio = { quickLog = false; gymRequest = GymRequest.Cardio; open(Room.GYM, 0) },
            onWeigh = { quickLog = false; open(Room.MEDBAY, 0) },
            onMessage = if (platformName == "Android" && vm.account.signedIn) ({ quickLog = false; open(Room.COMMS, 2) }) else null,
        )
    }

    if (platformName != "Android") {
        vm.incomingMessages.firstOrNull()?.let { (from, m) -> MessagePopup(from, m, onOk = { vm.dismissMessage(m) }) }
    }

    vm.editingCustom?.let { old ->
        CustomFoodDialog(
            initial = old,
            startName = old.name,
            onDismiss = { vm.editingCustom = null },
            onSave = { c, addNow ->
                vm.saveCustomFood(c, replacing = old)
                vm.editingCustom = null
                if (addNow) {
                    vm.pickCustom(c)
                } else {
                    vm.message = "Saved changes to ${c.name}"
                }
            },
            onDelete = { vm.deleteCustomFood(old); vm.editingCustom = null; vm.message = "Deleted ${old.name}" },
        )
    }

    vm.pending?.let { c ->
        PortionDialog(
            food = c,
            initialGrams = vm.pendingGrams,
            meal = vm.meal,
            targets = vm.targets,
            onEditCustom = if (c.source == CUSTOM_SOURCE) ({ vm.editCustomFood(c) }) else null,
            onDismiss = { vm.pending = null },
            onConfirm = { food, grams ->
                vm.addEntry(food, grams)
                vm.pending = null
                vm.message = "+1 ${food.name} → ${vm.meal.label}"
            },
        )
    }
}

@Composable
fun BusyOverlay(text: String) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        PixelPanel(Modifier.padding(32.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelLoader()
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** iPhone: shown while listening for one phrase (Android shows Google's own popup instead). */
@Composable
private fun ListeningOverlay(prompt: String, onDone: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        PixelPanel(Modifier.padding(32.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Sprite(Sprites.MIC, Modifier.size(40.dp), tint = Lofi.Peach)
                Text(prompt, style = MaterialTheme.typography.titleMedium)
                Text("Listening…", style = MaterialTheme.typography.bodyLarge, color = Lofi.Muted)
                PixelButton("Done", onClick = onDone, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** A message from your brother (iPhone). */
@Composable
private fun MessagePopup(from: String, m: BroMessage, onOk: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = Lofi.Panel,
        icon = { Sprite(Sprites.BROS, Modifier.size(32.dp), tint = Lofi.Lavender) },
        title = { Text("MESSAGE FROM ${from.substringBefore(' ').uppercase()}", style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(m.text, style = MaterialTheme.typography.bodyLarge, color = Lofi.Cream)
                val t = kotlinx.datetime.Instant.fromEpochMilliseconds(m.sentAt)
                    .toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
                Text("${t.date.pretty()} · ${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            }
        },
        confirmButton = { TextButton(onClick = onOk) { Text("OK", style = MaterialTheme.typography.titleSmall, color = Lofi.Peach) } },
    )
}
