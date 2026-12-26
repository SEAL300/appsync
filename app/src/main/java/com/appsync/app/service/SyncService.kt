package com.appsync.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.appsync.app.R

/**
 * Foreground service that keeps the process (and so the server and transfers) alive
 * while the screen is off or the app is closed. All state stays in SyncViewModel.
 */
class SyncService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val handler = Handler(Looper.getMainLooper())

    // Android 15+ stops "data sync" foreground services after ~6 hours. Stop cleanly a bit earlier.
    private val timeLimit = Runnable {
        stopHandler?.invoke()
        SyncNotifier.postResult(this, "Sharing stopped after 5½ hours (Android limits background transfers). Turn it on again to continue.")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        SyncNotifier.ensureChannels(this)
        acquireLocks()
        handler.postDelayed(timeLimit, SOFT_TIME_LIMIT_MS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CLOSE_WHEN_DONE) {
            closeWhenDoneHandler?.invoke()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            stopHandler?.invoke()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Running"
        val percent = intent?.getIntExtra(EXTRA_PERCENT, -1) ?: -1
        val armed = intent?.getBooleanExtra(EXTRA_CLOSE_ARMED, false) ?: false
        val notification = buildNotification(text, percent, armed)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY // state lives in memory; a restarted service would have nothing to do
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeLimit)
        releaseLocks()
        super.onDestroy()
    }

    private fun buildNotification(text: String, percent: Int, closeArmed: Boolean): Notification {
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, SyncService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val closeAction = PendingIntent.getService(
            this, 2,
            Intent(this, SyncService::class.java).setAction(ACTION_CLOSE_WHEN_DONE),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, SyncNotifier.CHANNEL_TRANSFERS)
            .setSmallIcon(R.drawable.ic_stat_sync)
            .setContentTitle("AppSync")
            .setContentText(text)
            .setContentIntent(SyncNotifier.contentIntent(this))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, if (closeArmed) "Keep open" else "Close when done", closeAction)
            .addAction(0, "Stop", stop)
        if (percent in 0..100) builder.setProgress(100, percent, false)
        return builder.build()
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AppSync:transfer").apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            else WifiManager.WIFI_MODE_FULL_HIGH_PERF
            wifiLock = wm?.createWifiLock(mode, "AppSync:wifi")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        runCatching { wifiLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
        wifiLock = null
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val SOFT_TIME_LIMIT_MS = 330L * 60 * 1000
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_PERCENT = "percent"
        private const val EXTRA_CLOSE_ARMED = "close_armed"
        const val ACTION_CLOSE_WHEN_DONE = "com.appsync.app.CLOSE_WHEN_DONE"
        const val ACTION_STOP = "com.appsync.app.STOP_SERVICE"

        /** Set by the ViewModel: called when the user taps "Stop" in the notification. */
        @Volatile var stopHandler: (() -> Unit)? = null

        /** Set by the ViewModel: called when the user taps "Close when done" in the notification. */
        @Volatile var closeWhenDoneHandler: (() -> Unit)? = null

        /** Starts the service (or refreshes its notification). [percent] < 0 hides the progress bar. */
        fun update(context: Context, text: String, percent: Int, closeArmed: Boolean = false) {
            val intent = Intent(context, SyncService::class.java)
                .putExtra(EXTRA_TEXT, text)
                .putExtra(EXTRA_PERCENT, percent)
                .putExtra(EXTRA_CLOSE_ARMED, closeArmed)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, SyncService::class.java)) }
        }
    }
}
