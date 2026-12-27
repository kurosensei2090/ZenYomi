package eu.kanade.tachiyomi.ui.reader.translator

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.notificationBuilder

/**
 * Foreground service (`dataSync`) that keeps manga chapter translation running
 * reliably when the user switches to another app or turns off the screen.
 */
class MangaTranslationService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val state = MangaPanelTranslator.chapterTranslationState.value
        val notification = if (state != null) {
            MangaPanelTranslator.buildTranslationNotification(this, state)
        } else {
            notificationBuilder(Notifications.CHANNEL_DOWNLOADER_PROGRESS) {
                setSmallIcon(android.R.drawable.stat_sys_download)
                setContentTitle("Translating manga")
                setOngoing(true)
                setOnlyAlertOnce(true)
                setSilent(true)
            }.build()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                Notifications.ID_TRANSLATE_CHAPTER_PROGRESS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(Notifications.ID_TRANSLATE_CHAPTER_PROGRESS, notification)
        }

        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        acquireWakeLock()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZenYomi:MangaTranslation").apply {
                setReferenceCounted(false)
                acquire(60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
            wakeLock = null
        }
    }

    companion object {
        private const val ACTION_STOP = "eu.kanade.tachiyomi.ui.reader.translator.STOP_TRANSLATION_SERVICE"

        fun start(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, MangaTranslationService::class.java)
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            runCatching {
                appCtx.stopService(Intent(appCtx, MangaTranslationService::class.java))
            }
        }
    }
}
