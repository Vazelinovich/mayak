package ru.isp46.mayak

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.IBinder

/**
 * Служба, которая следит за всеми маяками в фоне и показывает уведомления,
 * даже если окно «Маяка» закрыто.
 */
class PollerService : Service() {

    @Volatile
    private var running = false
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && ACTION_STOP == intent.action) {
            Prefs.of(this).edit().putBoolean(Prefs.KEY_LISTEN, false).apply()
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIF_SERVICE, buildServiceNotification(this))
        startWorker()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        worker?.interrupt()
        worker = null
        super.onDestroy()
    }

    private fun startWorker() {
        if (running) {
            return
        }
        running = true
        val thread = Thread({ loop() }, "mayak-poller")
        thread.isDaemon = true
        worker = thread
        thread.start()
    }

    private fun loop() {
        while (running) {
            try {
                pollAll()
            } catch (t: Throwable) {
                // сеть может пропадать — просто ждём следующего круга
            }
            var waited = 0
            while (waited < POLL_SECONDS && running) {
                try {
                    Thread.sleep(1000L)
                } catch (e: InterruptedException) {
                    return
                }
                waited++
            }
        }
    }

    private fun pollAll() {
        for (project in Projects.load(this)) {
            try {
                pollProject(project)
            } catch (t: Throwable) {
                // один недоступный канал не должен ломать остальные
            }
        }
    }

    private fun pollProject(project: Project) {
        val since = Prefs.since(this, project.topic)
        val url = NtfyClient.normalizeServer(project.server) + "/" + project.topic +
                "/json?poll=1&since=" + if (since > 0) since.toString() else "all"

        val body = NtfyClient.get(url, 15000)
        if (body.isBlank()) {
            return
        }

        val messages = NtfyClient.parse(body)
        if (messages.isEmpty()) {
            return
        }

        val seen: MutableSet<String> = HashSet(Prefs.seen(this, project.topic))
        val seenNow = HashSet(seen)
        var maxTime = since
        var fresh = 0
        var changed = false

        for (message in messages) {
            if (message.time > maxTime) {
                maxTime = message.time
            }

            if (message.isContext) {
                val percent = parsePercent(message.text)
                if (percent >= 0 && percent != project.contextPercent) {
                    project.contextPercent = percent
                    changed = true
                    UiBus.emitContext(project.id, percent)
                }
                continue
            }

            if (message.id.isEmpty() || seenNow.contains(message.id)) {
                continue
            }
            seenNow.add(message.id)

            project.lastTitle = message.title
            project.lastText = message.text
            project.lastTime = message.time * 1000L
            changed = true
            fresh++

            MessageStore.add(project.topic, message.title, message.text, message.time * 1000L)
            showMessage(this, project.name, message.text, message.priority)
            UiBus.emitMessage(project.id, message.title, message.text)
        }

        if (maxTime > since) {
            Prefs.setSince(this, project.topic, maxTime)
        }
        if (fresh > 0) {
            Prefs.setSeen(this, project.topic, trimSeen(seenNow))
        }
        if (changed) {
            Projects.upsert(this, project)
        }
    }

    private fun parsePercent(text: String): Int {
        val digits = text.filter { it.isDigit() }.take(3)
        if (digits.isEmpty()) {
            return -1
        }
        return digits.toInt().coerceIn(0, 100)
    }

    private fun trimSeen(set: MutableSet<String>): MutableSet<String> {
        if (set.size <= 250) {
            return set
        }
        val trimmed = HashSet<String>()
        for (item in set) {
            trimmed.add(item)
            if (trimmed.size >= 200) {
                break
            }
        }
        return trimmed
    }

    companion object {
        const val ACTION_STOP = "ru.isp46.mayak.STOP"
        private const val NOTIF_SERVICE = 1001
        private const val CH_SERVICE = "mayak_service"
        private const val CH_MSG = "mayak_messages"
        private const val POLL_SECONDS = 20

        @JvmStatic
        fun start(context: Context) {
            val intent = Intent(context, PollerService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        @JvmStatic
        fun stop(context: Context) {
            context.stopService(Intent(context, PollerService::class.java))
        }

        @JvmStatic
        fun createChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                return
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val serviceChannel = NotificationChannel(
                CH_SERVICE,
                "Работа маяка",
                NotificationManager.IMPORTANCE_LOW
            )
            serviceChannel.description = "Служба следит за каналами проектов"
            manager.createNotificationChannel(serviceChannel)

            val messageChannel = NotificationChannel(
                CH_MSG,
                "Сообщения от агента",
                NotificationManager.IMPORTANCE_HIGH
            )
            messageChannel.description = "Задачи, вопросы и сообщения об ошибках"
            messageChannel.enableVibration(true)
            manager.createNotificationChannel(messageChannel)
        }

        @JvmStatic
        fun buildServiceNotification(context: Context): Notification {
            val pending = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return Notification.Builder(context, CH_SERVICE)
                .setContentTitle("Маяк слушает проекты")
                .setContentText("Уведомления придут, даже если окно закрыто")
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setOngoing(true)
                .setContentIntent(pending)
                .build()
        }

        @JvmStatic
        fun showMessage(context: Context, projectName: String, text: String, priority: Int) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val pending = PendingIntent.getActivity(
                context,
                1,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = Notification.Builder(context, CH_MSG)
                .setContentTitle(if (projectName.isBlank()) "Сообщение от агента" else projectName)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setAutoCancel(true)
                .setContentIntent(pending)
            if (priority >= 4) {
                builder.setDefaults(Notification.DEFAULT_ALL)
            }
            manager.notify((System.currentTimeMillis() % 100000L).toInt(), builder.build())
        }
    }
}
