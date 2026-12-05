package com.guardmom.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Prefs.serviceOn(c) && Prefs.hasCode(c)) {
            ContextCompat.startForegroundService(c, Intent(c, LockService::class.java))
        }
    }
}
