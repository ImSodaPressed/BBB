package com.bbb.app

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineDispatcher

/** Background dispatcher for network, disk and database work. */
expect val IO: CoroutineDispatcher

/** "Android" or "iOS". */
expect val platformName: String

/** e.g. "1.0 (build 12)". */
expect fun appVersion(): String

expect fun logError(message: String, t: Throwable? = null)

fun nowMillis(): Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

/** Thrown when the phone can't reach a server at all (no signal, DNS, timeout). */
class NetworkException(message: String) : Exception(message)

class HttpResult(val code: Int, val body: String)

/**
 * Blocking HTTP for background threads (call inside withContext(IO)). Throws [NetworkException]
 * when the request can't be made; any HTTP status is returned, not thrown.
 */
expect object Http {
    fun request(
        url: String,
        method: String = "GET",
        body: String? = null,
        contentType: String = "application/json",
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 25_000,
    ): HttpResult
}

/** Small key/value storage on the phone (JSON strings). */
expect object KeyValue {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

/** Read-only offline product index (SQLite) shipped with the app, or null if this build has none. */
expect suspend fun productDbPath(): String?

/** URI an image loader can open for a meal photo stored at [path]. */
expect fun photoUri(path: String): String

/** Deletes meal photos older than a day that nothing uses any more. */
expect fun cleanUpPhotos(inUse: Set<String>)

/** Things that open phone UI: barcode scanner, speech recognition, camera. */
interface DeviceActions {
    /** Camera barcode scanner; [onCode] gets the digits. */
    fun scanBarcode(onCode: (String) -> Unit, onError: (String) -> Unit)

    /** One phrase (a food name, ingredients). */
    fun hearOnce(prompt: String, onText: (String) -> Unit, onError: (String) -> Unit)

    /** Keeps listening through pauses until [stopListening]; [onText] gets what's heard so far. */
    fun startListening(onText: (String) -> Unit, onDone: (String) -> Unit, onError: (String) -> Unit)
    fun stopListening()

    /** Takes a meal photo with the camera; [onPath] gets the saved (already shrunk) JPEG's path. */
    fun takePhoto(onPath: (String) -> Unit, onError: (String) -> Unit)

    /** Reads the text in a photo on the phone itself (no internet): ML Kit on Android, Vision on iPhone. */
    fun readText(path: String, onLines: (List<TextLine>) -> Unit, onError: (String) -> Unit)

    /** Shown in an overlay while a one-phrase listen runs in the app (iPhone); null when not listening. */
    val listeningPrompt: String?
}

@Composable
expect fun rememberDeviceActions(): DeviceActions

/** Android's back button/gesture: inside a room it goes back to the Bridge. No-op on iPhone. */
@androidx.compose.runtime.Composable
expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)

/**
 * Rest timer outside the app: a countdown in the notification bar (Android) and the Warp Ready alarm
 * with vibration when the rest is over, even if the phone is locked or the app is in the background.
 */
expect object RestAlarm {
    /** Shows/updates the countdown and sets the alarm for [endMillis]. */
    fun schedule(endMillis: Long, title: String, next: String)
    fun cancel()
    /** Called by the in-app timer when it reaches zero: rings in the app if it's open (the system alarm covers the rest). */
    fun countdownDone()
}

/** Sound effects. */
expect object Sfx {
    fun levelUp()
}

/** Asks once for permission to show notifications (needed for the rest alarm). */
@Composable
expect fun AskNotificationPermission()
