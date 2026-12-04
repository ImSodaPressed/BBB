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

enum class Tab(val label: String, val icon: PixelSprite, val inBar: Boolean = true) {
    TODAY("Today", Sprites.HOME),
    ADD("Food", Sprites.PLUS),
    TRAIN("Train", Sprites.DUMBBELL),
    BROS("Bros", Sprites.BROS),
    SETTINGS("Setup", Sprites.GEAR),
    IDEAS("Ideas", Sprites.BULB, inBar = false),
}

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
    var tab by rememberSaveable { mutableStateOf(if (vm.profile.configured) Tab.TODAY else Tab.SETTINGS) }
    val snackbar = remember { SnackbarHostState() }

    // iPhone: look for messages from your brother every 30 seconds while the app is open
    LaunchedEffect(vm.account.signedIn) {
        if (platformName == "Android" || !vm.account.signedIn) return@LaunchedEffect
        while (true) {
            vm.refreshFriends()
            delay(30_000)
        }
    }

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
                    shape = CutCornerShape(4.dp),
                    containerColor = Lofi.PanelHi,
                    contentColor = Lofi.Cream,
                    dismissActionContentColor = Lofi.Peach,
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Lofi.Panel) {
                Tab.entries.filter { it.inBar }.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t || (t == Tab.ADD && tab == Tab.IDEAS),
                        onClick = { tab = t },
                        icon = { Sprite(t.icon, Modifier.size(22.dp), tint = LocalContentColor.current) },
                        label = { Text(t.label.uppercase(), style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Lofi.Night,
                            indicatorColor = Lofi.Peach,
                            selectedTextColor = Lofi.Peach,
                            unselectedIconColor = Lofi.Muted,
                            unselectedTextColor = Lofi.Muted,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                Tab.TODAY -> TodayScreen(vm, onGoSettings = { tab = Tab.SETTINGS }, onAdd = { tab = Tab.ADD }, onTrain = { tab = Tab.TRAIN })
                Tab.ADD -> AddScreen(vm, onIdeas = { tab = Tab.IDEAS })
                Tab.IDEAS -> IdeasScreen(vm, onUse = { tab = Tab.ADD })
                Tab.TRAIN -> TrainScreen(vm)
                Tab.BROS -> BrosScreen(vm, onGoSettings = { tab = Tab.SETTINGS })
                Tab.SETTINGS -> SettingsScreen(vm, onSaved = { tab = Tab.TODAY })
            }
            vm.busy?.let { BusyOverlay(it) }
            device.listeningPrompt?.let { ListeningOverlay(it, onDone = { device.stopListening() }) }
        }
    }

    if (platformName != "Android") {
        vm.incomingMessages.firstOrNull()?.let { (from, m) -> MessagePopup(from, m, onOk = { vm.dismissMessage(m) }) }
    }

    vm.pending?.let { c ->
        PortionDialog(
            food = c,
            initialGrams = vm.pendingGrams,
            meal = vm.meal,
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
