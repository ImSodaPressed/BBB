@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.bbb.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import platform.AVFAudio.AVAudioPlayer
import platform.AudioToolbox.AudioServicesPlaySystemSound
import platform.AudioToolbox.kSystemSoundID_Vibrate
import platform.Foundation.NSBundle
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationState
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

private const val REST_ID = "bbb.rest"

/** Keeps the player alive while it plays. */
private var player: AVAudioPlayer? = null

private fun playBundled(name: String) {
    val path = NSBundle.mainBundle.pathForResource(name, "wav") ?: return
    val p = AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = null)
    p.prepareToPlay()
    p.play()
    player = p
}

actual object RestAlarm {
    actual fun schedule(endMillis: Long, title: String, next: String) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removePendingNotificationRequestsWithIdentifiers(listOf(REST_ID))
        val content = UNMutableNotificationContent()
        content.setTitle("Rest over · back to work")
        content.setBody(if (next.isNotBlank()) "Next: $next" else "Time for your next set")
        content.setSound(UNNotificationSound.soundNamed("warp_ready.wav"))
        val secs = ((endMillis - nowMillis()) / 1000.0).coerceAtLeast(1.0)
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(secs, repeats = false)
        center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(REST_ID, content, trigger), withCompletionHandler = null)
    }

    actual fun cancel() {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removePendingNotificationRequestsWithIdentifiers(listOf(REST_ID))
        center.removeDeliveredNotificationsWithIdentifiers(listOf(REST_ID))
    }

    actual fun countdownDone() {
        if (UIApplication.sharedApplication.applicationState != UIApplicationState.UIApplicationStateActive) return
        cancel()
        playBundled("warp_ready")
        AudioServicesPlaySystemSound(kSystemSoundID_Vibrate)
    }
}

actual object Sfx {
    actual fun levelUp() {
        playBundled("level_up")
        AudioServicesPlaySystemSound(kSystemSoundID_Vibrate)
    }
}

@Composable
actual fun AskNotificationPermission() {
    LaunchedEffect(Unit) {
        UNUserNotificationCenter.currentNotificationCenter()
            .requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { _, _ -> }
    }
}
