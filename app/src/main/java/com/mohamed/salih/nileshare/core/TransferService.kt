package com.mohamed.salih.nileshare.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Keeps the transfer alive while the screen is off or he switches apps. Without
 * it Android freezes the process mid-file and the progress bar just stops with
 * no message, which is the worst state the app can be in.
 */
class TransferService : Service() {

    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val text = intent?.getStringExtra(EXTRA_TEXT)?.takeIf { it.isNotBlank() } ?: "بينقل ملفات…"
        ensureChannel()
        val note = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("زاهري شير")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .build()
        try {
            startForeground(NOTIF_ID, note)
        } catch (e: Exception) {
            // A refused notification must not kill the transfer.
        }
        if (wake == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wake = try {
                pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nileshare:transfer")?.apply {
                    setReferenceCounted(false)
                    acquire(30 * 60 * 1000L)
                }
            } catch (e: Exception) {
                null
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        try {
            wake?.release()
        } catch (e: Exception) {
            // ignore
        }
        wake = null
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        try {
            val ch = NotificationChannel(CHANNEL, "النقل", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.createNotificationChannel(ch)
        } catch (e: Exception) {
            // ignore
        }
    }

    companion object {
        private const val CHANNEL = "transfer"
        private const val NOTIF_ID = 41
        private const val EXTRA_TEXT = "text"

        fun start(ctx: Context, text: String) {
            try {
                val intent = Intent(ctx, TransferService::class.java).putExtra(EXTRA_TEXT, text)
                ContextCompat.startForegroundService(ctx.applicationContext, intent)
            } catch (e: Exception) {
                // The transfer still runs; it is just not protected from the freezer.
            }
        }

        fun stop(ctx: Context) {
            try {
                ctx.applicationContext.stopService(Intent(ctx.applicationContext, TransferService::class.java))
            } catch (e: Exception) {
                // ignore
            }
        }
    }
}
