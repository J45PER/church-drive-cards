package com.churchdrive.app.house

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.churchdrive.app.R
import java.time.Instant
import java.time.ZoneId

/** The notifications of this phone's timers and alarms: a countdown while a timer runs, and the ringing one with its buttons. */
object ClockNotices {
    private const val RUNNING = "clock_running"
    private const val RINGING = "clock_ringing"
    private const val RUN_TAG = "clocktimer-"

    const val CANCEL = "com.churchdrive.app.clock.CANCEL"
    const val ADD_MINUTE = "com.churchdrive.app.clock.ADD_MINUTE"
    const val STOP = "com.churchdrive.app.clock.STOP"
    const val AGAIN = "com.churchdrive.app.clock.AGAIN"
    const val SNOOZE = "com.churchdrive.app.clock.SNOOZE"
    const val EXTRA_NAME = "clock_name"

    private fun channel(context: Context, id: String, name: String, importance: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(id) != null) return
        // Silent: a countdown makes no noise, and a ringing one is played by [ClockRingService].
        manager.createNotificationChannel(NotificationChannel(id, name, importance).apply { setSound(null, null); enableVibration(false) })
    }

    private fun open(context: Context): PendingIntent? = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
        PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun button(context: Context, action: String, id: String, name: String): PendingIntent = PendingIntent.getBroadcast(
        context, (action + id).hashCode(),
        Intent(context, ClockActionReceiver::class.java).setAction(action).putExtra(ClockRinger.EXTRA_ID, id).putExtra(EXTRA_NAME, name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** One countdown for each running timer in [items], with "+1 min" and "Cancel"; those of timers no longer running are taken away. */
    fun showRunning(context: Context, items: Collection<ClockRinger.Armed>) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val running = items.filter { it.kind == "timer" && it.at > System.currentTimeMillis() }
        val tags = running.map { RUN_TAG + it.id }.toSet()
        runCatching { manager.activeNotifications.filter { it.tag?.startsWith(RUN_TAG) == true && it.tag !in tags }.forEach { manager.cancel(it.tag, it.id) } }
        if (running.isEmpty() || !Permissions.canNotify(context)) return
        channel(context, RUNNING, "Running timers", NotificationManager.IMPORTANCE_DEFAULT)
        running.forEach { a ->
            val ends = Instant.ofEpochMilli(a.at).atZone(ZoneId.systemDefault()).toLocalTime()
            val tag = RUN_TAG + a.id
            val n = NotificationCompat.Builder(context, RUNNING)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(a.title).setContentText("Ends %02d:%02d".format(ends.hour, ends.minute))
                .setWhen(a.at).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                .setOngoing(true).setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH).setContentIntent(open(context))
                // Android 16: ask for the time left to show beside the clock in the status bar. Older phones ignore it.
                .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
                .addAction(0, "+1 min", button(context, ADD_MINUTE, a.id, a.name))
                .addAction(0, "Cancel", button(context, CANCEL, a.id, a.name))
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(tag, tag.hashCode(), n) }
        }
    }

    fun ringingId(id: String) = "clock-ring-$id".hashCode()

    /** The notification of one that is ringing: "Stop", and "+1 min" for a timer or "Snooze 10 min" for an alarm. */
    fun ringing(context: Context, id: String, kind: String, title: String, name: String, time: String): android.app.Notification {
        channel(context, RINGING, "Timer or alarm ringing", NotificationManager.IMPORTANCE_HIGH)
        val timer = kind == "timer"
        return NotificationCompat.Builder(context, RINGING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (timer) "Time is up" else time).setContentText(title)
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true).setContentIntent(open(context))
            // Android 14+ lets a ringing alarm's notification be swiped away while the sound plays on, with nothing left to stop it: swiping it away stops it.
            .setDeleteIntent(button(context, STOP, id, name))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Stop", button(context, STOP, id, name))
            .addAction(0, if (timer) "+1 min" else "Snooze 10 min", button(context, if (timer) AGAIN else SNOOZE, id, name))
            .build()
    }
}

/** The buttons on a timer's or an alarm's notifications. */
class ClockActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ClockRinger.EXTRA_ID) ?: return
        val name = intent.getStringExtra(ClockNotices.EXTRA_NAME).orEmpty()
        runCatching {
            when (intent.action) {
                ClockNotices.CANCEL -> ClockRinger.cancelId(context, id)
                ClockNotices.ADD_MINUTE -> ClockRinger.addMinute(context, id)
                ClockNotices.STOP -> ClockRingService.stop(context, id)
                ClockNotices.AGAIN -> { ClockRingService.stop(context, id); ClockRinger.minuteMore(context, name) }
                ClockNotices.SNOOZE -> { ClockRingService.stop(context, id); ClockRinger.snooze(context, name) }
            }
        }
    }
}

/** Rings (the phone's alarm sound, and vibration) until every timer or alarm that is ringing has been stopped, or for ten minutes. */
class ClockRingService : Service() {
    private data class Ringing(val id: String, val kind: String, val title: String, val name: String, val time: String)

    private val ringing = linkedMapOf<String, Ringing>()
    private fun publish() { ringingTimers = ringing.values.filter { it.kind == "timer" }.map { RingingTimer(it.id, it.title, it.name) } }
    private var player: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())
    private val giveUp = Runnable { ringing.keys.toList().forEach { remove(it) } }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra(ClockRinger.EXTRA_ID)
        if (id == null) { stopSelf(); return START_NOT_STICKY }
        val r = Ringing(id, intent.getStringExtra("kind").orEmpty(), intent.getStringExtra("title").orEmpty(), intent.getStringExtra(ClockNotices.EXTRA_NAME).orEmpty(), intent.getStringExtra("time").orEmpty())
        ringing[id] = r
        publish()
        instance = this
        if (!show(r)) {
            // Android won't let this run now (such as just after a restart): leave the notification, without the ringing.
            runCatching { NotificationManagerCompat.from(this).notify(ClockNotices.ringingId(id), note(r)) }
            ringing.remove(id)
            publish()
            stopSelf()
            return START_NOT_STICKY
        }
        play()
        main.removeCallbacks(giveUp)
        main.postDelayed(giveUp, RING_FOR_MS)
        return START_NOT_STICKY
    }

    private fun note(r: Ringing) = ClockNotices.ringing(this, r.id, r.kind, r.title, r.name, r.time)

    private fun show(r: Ringing): Boolean = runCatching {
        ServiceCompat.startForeground(this, ClockNotices.ringingId(r.id), note(r), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }.isSuccess

    private fun play() {
        if (player != null) return
        val alarm = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(alarm)
                setDataSource(this@ClockRingService, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                setWakeMode(this@ClockRingService, PowerManager.PARTIAL_WAKE_LOCK)
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull()
        @Suppress("DEPRECATION")
        runCatching { (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 800), 0), alarm) }
    }

    private fun remove(id: String) {
        if (ringing.remove(id) == null) return
        publish()
        val next = ringing.values.lastOrNull()
        if (next != null) show(next) else ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        NotificationManagerCompat.from(this).cancel(ClockNotices.ringingId(id))
        if (next == null) stopSelf()
    }

    override fun onDestroy() {
        main.removeCallbacks(giveUp)
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
        @Suppress("DEPRECATION")
        runCatching { (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel() }
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** A timer that is ringing now, for the Coming up card to show as "Time's up" with Stop. */
    data class RingingTimer(val id: String, val title: String, val name: String)

    companion object {
        /** Which timers are ringing on this phone right now (redraws whatever shows it). */
        var ringingTimers: List<RingingTimer> by androidx.compose.runtime.mutableStateOf(listOf())
            private set

        private const val RING_FOR_MS = 10 * 60_000L
        private var instance: ClockRingService? = null

        fun ring(context: Context, a: ClockRinger.Armed) {
            val intent = Intent(context, ClockRingService::class.java).putExtra(ClockRinger.EXTRA_ID, a.id).putExtra("kind", a.kind)
                .putExtra("title", a.title).putExtra(ClockNotices.EXTRA_NAME, a.name).putExtra("time", a.time)
            runCatching { ContextCompat.startForegroundService(context, intent) }.onFailure {
                runCatching { NotificationManagerCompat.from(context).notify(ClockNotices.ringingId(a.id), ClockNotices.ringing(context, a.id, a.kind, a.title, a.name, a.time)) }
            }
        }

        fun stop(context: Context, id: String) {
            instance?.remove(id)
            if (ringingTimers.any { it.id == id }) ringingTimers = ringingTimers.filter { it.id != id }
            NotificationManagerCompat.from(context).cancel(ClockNotices.ringingId(id))
        }

        /** Stops whatever of [kind] is ringing; true when something was. */
        fun stopKind(context: Context, kind: String): Boolean {
            val ids = instance?.ringing?.values?.filter { it.kind == kind }?.map { it.id }.orEmpty()
            ids.forEach { stop(context, it) }
            return ids.isNotEmpty()
        }
    }
}
