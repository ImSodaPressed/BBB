package com.bbb.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

private const val CH_TIMER = "rest_timer"
private const val CH_ALARM = "rest_over_warp"
private const val ID_TIMER = 4101
private const val ID_ALARM = 4102
private val VIBE = longArrayOf(0, 350, 150, 350, 150, 700)

private fun ctx(): Context = AndroidApp.context

private fun ensureChannels(c: Context) {
    if (Build.VERSION.SDK_INT < 26) return
    val nm = c.getSystemService(NotificationManager::class.java) ?: return
    nm.createNotificationChannel(NotificationChannel(CH_TIMER, "Rest timer", NotificationManager.IMPORTANCE_LOW).apply {
        description = "Countdown while you rest between sets"
        setShowBadge(false)
        setSound(null, null)
        enableVibration(false)
    })
    nm.createNotificationChannel(NotificationChannel(CH_ALARM, "Rest over alarm", NotificationManager.IMPORTANCE_HIGH).apply {
        description = "Warp Ready alarm when your rest is over"
        setSound(
            Uri.parse("android.resource://${c.packageName}/${R.raw.warp_ready}"),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        )
        enableVibration(true)
        vibrationPattern = VIBE
    })
}

private fun openApp(c: Context): PendingIntent = PendingIntent.getActivity(
    c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

private fun alarmIntent(c: Context, next: String = ""): PendingIntent = PendingIntent.getBroadcast(
    c, 0, Intent(c, RestAlarmReceiver::class.java).putExtra("next", next),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

private fun canNotify(c: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun play(c: Context, res: Int) {
    runCatching {
        MediaPlayer.create(c, res)?.apply {
            setOnCompletionListener { it.release() }
            start()
        }
    }
}

private fun vibrate(c: Context) {
    runCatching {
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        v?.vibrate(VibrationEffect.createWaveform(VIBE, -1))
    }
}

actual object RestAlarm {
    actual fun schedule(endMillis: Long, title: String, next: String) {
        val c = ctx()
        ensureChannels(c)
        if (canNotify(c)) {
            val n = NotificationCompat.Builder(c, CH_TIMER)
                .setSmallIcon(R.drawable.ic_stat_rest)
                .setContentTitle("Resting · $title")
                .setContentText("Next: $next")
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(endMillis)
                .setShowWhen(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openApp(c))
                .setTimeoutAfter((endMillis - System.currentTimeMillis() + 1500).coerceAtLeast(1000))
                .build()
            runCatching { NotificationManagerCompat.from(c).notify(ID_TIMER, n) }
        }
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(c, next)
        runCatching {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMillis, pi)
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMillis, pi)
        }
    }

    actual fun cancel() {
        val c = ctx()
        runCatching { c.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(c)) }
        NotificationManagerCompat.from(c).cancel(ID_TIMER)
        NotificationManagerCompat.from(c).cancel(ID_ALARM)
    }

    actual fun countdownDone() {
        if (!AndroidApp.visible) return   // the alarm receiver posts the alarm notification instead
        cancel()
        ring(ctx())
    }

    fun ring(c: Context) {
        play(c, R.raw.warp_ready)
        vibrate(c)
    }
}

/** Fires when the rest is over. App open: the in-app timer rings. App closed or phone locked: alarm notification. */
class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(ID_TIMER)
        if (AndroidApp.visible) return
        ensureChannels(context)
        if (!canNotify(context)) { RestAlarm.ring(context); return }
        val b = NotificationCompat.Builder(context, CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_rest)
            .setContentTitle("Rest over · back to work")
            .setContentText(intent.getStringExtra("next")?.takeIf { it.isNotBlank() }?.let { "Next: $it" } ?: "Time for your next set")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .setTimeoutAfter(60_000)
        if (Build.VERSION.SDK_INT < 26) {
            b.setSound(Uri.parse("android.resource://${context.packageName}/${R.raw.warp_ready}")).setVibrate(VIBE)
        }
        runCatching { nm.notify(ID_ALARM, b.build()) }
    }
}

actual object Sfx {
    actual fun levelUp() {
        val c = ctx()
        play(c, R.raw.level_up)
        runCatching {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(VibratorManager::class.java)?.defaultVibrator
            else @Suppress("DEPRECATION") c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 80, 60, 80, 200), -1))
        }
    }
}

@Composable
actual fun AskNotificationPermission() {
    if (Build.VERSION.SDK_INT < 33) return
    val c = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
