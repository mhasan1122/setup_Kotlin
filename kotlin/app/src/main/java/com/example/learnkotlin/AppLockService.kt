package com.example.learnkotlin

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat

class AppLockService : Service() {

    private lateinit var store: SecurityStore
    private lateinit var usageStatsManager: UsageStatsManager
    private lateinit var overlayLockManager: OverlayLockManager
    private val handler = Handler(Looper.getMainLooper())

    private var lastForegroundPkg: String? = null
    private var lastLockAttemptPkg: String? = null
    private var lastLockAttemptAt: Long = 0L
    private var isRunning = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                store.clearTemporaryUnlock()
                overlayLockManager.dismiss()
                lastForegroundPkg = null
                lastLockAttemptPkg = null
            }
        }
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            checkForegroundApp()
            handler.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = SecurityStore(this)
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        overlayLockManager = OverlayLockManager(this, store)
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())
        if (!isRunning) {
            isRunning = true
            handler.post(pollRunnable)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(pollRunnable)
        overlayLockManager.dismiss()
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun checkForegroundApp() {
        if (!store.isProtectionEnabled || !store.hasAnyCredential()) return

        val pkg = queryTopPackageName() ?: return

        if (pkg == packageName) {
            lastForegroundPkg = pkg
            return
        }

        if (overlayLockManager.isShowing) {
            if (!store.isPackageLocked(pkg) || store.isTemporarilyUnlocked(pkg)) {
                overlayLockManager.dismiss()
            }
            return
        }

        if (pkg != lastForegroundPkg && lastForegroundPkg != null && lastForegroundPkg != packageName) {
            if (!store.isPackageLocked(pkg)) {
                store.clearTemporaryUnlock()
            }
        }
        lastForegroundPkg = pkg

        if (store.isPackageLocked(pkg) && !store.isTemporarilyUnlocked(pkg)) {
            val now = System.currentTimeMillis()
            if (pkg == lastLockAttemptPkg && (now - lastLockAttemptAt) < LOCK_COOLDOWN_MS) {
                return
            }
            lastLockAttemptPkg = pkg
            lastLockAttemptAt = now
            triggerLockScreen(pkg)
        }
    }

    private fun queryTopPackageName(): String? {
        val now = System.currentTimeMillis()
        val events = usageStatsManager.queryEvents(now - 5_000L, now)
        val event = UsageEvents.Event()
        var recentPkg: String? = null
        var recentTime = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isResume = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                @Suppress("DEPRECATION")
                (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND)
            if (isResume && event.timeStamp >= recentTime) {
                recentTime = event.timeStamp
                recentPkg = event.packageName
            }
        }
        if (recentPkg != null) return recentPkg

        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            now - 60_000L,
            now
        )
        return stats?.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    private fun triggerLockScreen(pkg: String) {
        val lockIntent = LockScreenActivity.createAppLockIntent(this, pkg)
        var activityStarted = false

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                val pi = PendingIntent.getActivity(
                    this,
                    pkg.hashCode(),
                    lockIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                pi.send(this, 0, null, null, null, null, options.toBundle())
                activityStarted = true
            } else {
                startActivity(lockIntent)
                activityStarted = true
            }
        } catch (_: Exception) {
            activityStarted = false
        }

        if (Settings.canDrawOverlays(this)) {
            if (!activityStarted) {
                overlayLockManager.show(pkg)
            } else {
                handler.postDelayed({
                    val top = queryTopPackageName()
                    if (top == pkg && store.isPackageLocked(pkg) && !store.isTemporarilyUnlocked(pkg)) {
                        overlayLockManager.show(pkg)
                    }
                }, 320L)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Emerald Secure Protection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps locked apps protected in the background"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Emerald Secure Active")
            .setContentText("App protection is running")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "emerald_secure_monitor"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL_MS = 300L
        private const val LOCK_COOLDOWN_MS = 900L
    }
}
