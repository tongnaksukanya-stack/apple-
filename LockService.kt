package com.guardmom.app

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class LockService : Service() {
    companion object {
        @Volatile var unlockedPkg: String? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private var current: String? = null
    private var lastLaunch = 0L

    private val tick = object : Runnable {
        override fun run() {
            try { check() } catch (_: Exception) {}
            handler.postDelayed(this, 400)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("guard", "การป้องกัน", NotificationManager.IMPORTANCE_LOW)
        )
        val n = NotificationCompat.Builder(this, "guard")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("รักษาความปลอดภัยจากแม่.exe")
            .setContentText("กำลังปกป้องแอปของคุณอยู่")
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun latest(): String? {
        val um = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val ev = um.queryEvents(now - 10_000, now) ?: return null
        val e = UsageEvents.Event()
        var p: String? = null
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) p = e.packageName
        }
        return p
    }

    private fun check() {
        latest()?.let { current = it }
        val cur = current ?: return
        if (cur == packageName) return
        val un = unlockedPkg
        if (un != null && cur != un) unlockedPkg = null
        val now = System.currentTimeMillis()
        if (cur in Prefs.locked(this) && cur != unlockedPkg && now - lastLaunch > 1500) {
            lastLaunch = now
            startActivity(
                Intent(this, LockActivity::class.java)
                    .putExtra("pkg", cur)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            )
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
