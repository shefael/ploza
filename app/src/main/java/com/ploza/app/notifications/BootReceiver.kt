package com.ploza.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ploza.app.data.PlozaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Replanifie les 9 rappels locaux AlarmManager après un redémarrage de l'appareil (sans SQLite).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val state = PlozaRepository.getInstance(appCtx).awaitInitialized()
                    ReminderScheduler.scheduleAll(appCtx, state.notificationPrefs)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
