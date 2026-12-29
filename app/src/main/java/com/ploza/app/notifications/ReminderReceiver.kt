package com.ploza.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ploza.app.MainActivity
import com.ploza.app.R
import com.ploza.app.data.PlozaRepository
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.MilestoneStatus
import com.ploza.app.domain.NotificationType
import com.ploza.app.domain.PlannedStatus
import com.ploza.app.domain.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * F10 / CA-02 / CA-07 : Récepteur local pour les 9 rappels PLŌZA.
 * - Utilise goAsync() pour charger le store chiffré proprement même à froid.
 * - Icône vectorielle dédiée @drawable/ic_stat_ploza.
 * - Localisé FR / EN / SW.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = PlozaRepository.getInstance(appCtx)
                val state = repo.awaitInitialized()

                if (intent.action == ACTION_ZERO_SPEND) {
                    repo.recordZeroSpendToday()
                    val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.cancel(NOTIF_ID_EVENING)
                    return@launch
                }

                if (!canPostNotifications(appCtx)) return@launch

                val typeName = intent.getStringExtra(EXTRA_TYPE) ?: NotificationType.EVENING_CHECKIN.name
                val type = NotificationType.fromName(typeName)
                val today = repo.todayEpochDay()

                val shouldNotify = when (type) {
                    NotificationType.EVENING_CHECKIN -> !state.todayZeroSpendLogged
                    NotificationType.PLANNING_DUE -> state.plannedExpenses.any {
                        it.status == PlannedStatus.PENDING && it.dueEpochDay <= today
                    }
                    NotificationType.VAULT_RHYTHM -> state.milestones.any { ms ->
                        ms.status == MilestoneStatus.UPCOMING && ms.dueEpochDay == today &&
                            state.vaults.any { it.id == ms.vaultId && !it.isArchived }
                    }
                    NotificationType.VAULT_MISSED -> state.milestones.any { ms ->
                        (ms.status == MilestoneStatus.MISSED || (ms.status == MilestoneStatus.UPCOMING && ms.dueEpochDay == today - 1L)) &&
                            state.vaults.any { it.id == ms.vaultId && !it.isArchived }
                    }
                    NotificationType.VAULT_SOON_J7 -> state.vaults.any { v ->
                        !v.isArchived && v.deadlineEpochDay != null && (v.deadlineEpochDay - today) == 7L
                    }
                    NotificationType.GOAL_REACHED -> false
                    NotificationType.WEEKLY_RECONCILIATION -> true
                    NotificationType.RECONCILIATION_MISSED -> {
                        val lastUsd = state.lastReconciliationEpochDayUsd ?: Long.MIN_VALUE
                        val lastFc = state.lastReconciliationEpochDayFc ?: Long.MIN_VALUE
                        val latest = maxOf(lastUsd, lastFc)
                        (today - latest) > 2L && state.entries.isNotEmpty()
                    }
                    NotificationType.WEEKLY_REPORT -> state.entries.isNotEmpty()
                }
                if (!shouldNotify) return@launch

                dispatchNotification(appCtx, type, state.language)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "ploza_reminders_v2"
        const val EXTRA_TYPE = "extra_notif_type"
        const val EXTRA_OPEN_ROUTE = "extra_open_route"
        const val ACTION_ZERO_SPEND = "com.ploza.app.ACTION_ZERO_SPEND"
        const val ROUTE_EXPENSE = "entry/expense"
        const val ROUTE_PLANNING = "planning/upcoming"
        const val ROUTE_VAULTS = "vaults/list"
        const val ROUTE_DETECTIVE = "reconciliation/detective"
        const val ROUTE_REPORTS = "reports"
        private const val NOTIF_ID_EVENING = 1000

        fun canPostNotifications(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }

        fun notifyGoalReached(context: Context, vaultName: String, language: AppLanguage) {
            if (!canPostNotifications(context)) return
            val body = when (language) {
                AppLanguage.FR -> "Objectif atteint pour « $vaultName ». Déclarer l'achat ou archiver le coffre ?"
                AppLanguage.EN -> "Goal reached for '$vaultName'. Declare purchase or archive vault?"
                AppLanguage.SW -> "Lengo limefikiwa kwa '$vaultName'. Tangaza manunuzi au hifadhi hazina?"
            }
            dispatchNotification(context, NotificationType.GOAL_REACHED, language, body)
        }

        private fun dispatchNotification(
            context: Context,
            type: NotificationType,
            language: AppLanguage,
            customBody: String? = null
        ) {
            ensureChannel(context)
            val strings = stringsFor(language)
            val (typeTitle, _) = strings.notificationTitleAndHint(type)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(
                    EXTRA_OPEN_ROUTE,
                    when (type) {
                        NotificationType.EVENING_CHECKIN -> ROUTE_EXPENSE
                        NotificationType.PLANNING_DUE -> ROUTE_PLANNING
                        NotificationType.VAULT_RHYTHM,
                        NotificationType.VAULT_MISSED,
                        NotificationType.VAULT_SOON_J7,
                        NotificationType.GOAL_REACHED -> ROUTE_VAULTS
                        NotificationType.WEEKLY_RECONCILIATION,
                        NotificationType.RECONCILIATION_MISSED -> ROUTE_DETECTIVE
                        NotificationType.WEEKLY_REPORT -> ROUTE_REPORTS
                    }
                )
            }
            val contentPi = PendingIntent.getActivity(
                context,
                type.ordinal,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val body = customBody ?: localizedBody(type, language)

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_ploza)
                .setContentTitle("PLŌZA · $typeTitle")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentPi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)

            if (type == NotificationType.EVENING_CHECKIN) {
                val zeroIntent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_ZERO_SPEND
                }
                val zeroPi = PendingIntent.getBroadcast(
                    context,
                    9001,
                    zeroIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, strings.nothingSpentToday, zeroPi)
            }

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notifId = if (type == NotificationType.EVENING_CHECKIN) NOTIF_ID_EVENING else 1000 + type.ordinal
            nm.notify(notifId, builder.build())
        }

        private fun localizedBody(type: NotificationType, language: AppLanguage): String = when (language) {
            AppLanguage.FR -> when (type) {
                NotificationType.EVENING_CHECKIN -> "Pointer les dépenses du jour en 3 taps ou confirmer « Rien dépensé »."
                NotificationType.PLANNING_DUE -> "Une dépense planifiée arrive à échéance aujourd'hui."
                NotificationType.VAULT_RHYTHM -> "Une échéance de coffre est prête à être cochée manuellement."
                NotificationType.VAULT_MISSED -> "Échéance de coffre manquée hier : rythme restant recalculé."
                NotificationType.VAULT_SOON_J7 -> "Échéance finale d'un coffre dans 7 jours."
                NotificationType.GOAL_REACHED -> "Objectif 100 % atteint. Déclarer l'achat ou archiver ?"
                NotificationType.WEEKLY_RECONCILIATION -> "Contrôle Détective hebdomadaire : comparer réel et théorique (USD / FC)."
                NotificationType.RECONCILIATION_MISSED -> "Contrôle Détective non effectué hier : vérifier les soldes USD / FC."
                NotificationType.WEEKLY_REPORT -> "Récapitulatif hebdomadaire disponible : dépenses, top 3 et épargne."
            }
            AppLanguage.EN -> when (type) {
                NotificationType.EVENING_CHECKIN -> "Log today's expenses in 3 taps or confirm 'Nothing spent'."
                NotificationType.PLANNING_DUE -> "A scheduled expense is due today."
                NotificationType.VAULT_RHYTHM -> "A vault milestone is ready for manual check-off."
                NotificationType.VAULT_MISSED -> "Missed vault milestone yesterday: remaining rhythm recalculated."
                NotificationType.VAULT_SOON_J7 -> "Vault target deadline is 7 days away."
                NotificationType.GOAL_REACHED -> "100% goal reached. Declare purchase or archive?"
                NotificationType.WEEKLY_RECONCILIATION -> "Weekly Detective check: compare actual vs theoretical (USD / FC)."
                NotificationType.RECONCILIATION_MISSED -> "Yesterday's Detective check was missed: verify USD / FC balances."
                NotificationType.WEEKLY_REPORT -> "Weekly summary ready: total spent, top 3 categories & savings."
            }
            AppLanguage.SW -> when (type) {
                NotificationType.EVENING_CHECKIN -> "Ingiza matumizi ya leo kwa miguso 3 au thibitisha 'Hakuna matumizi'."
                NotificationType.PLANNING_DUE -> "Matumizi yaliyopangwa yamefika leo."
                NotificationType.VAULT_RHYTHM -> "Awamu ya hazina iko tayari kuwekwa tiki kwa mkono."
                NotificationType.VAULT_MISSED -> "Awamu ya hazina ilikosekana jana: mdundo mpya umehesabiwa."
                NotificationType.VAULT_SOON_J7 -> "Siku 7 zimesalia kufikia mwisho wa hazina."
                NotificationType.GOAL_REACHED -> "Lengo la 100% limefikiwa. Tangaza manunuzi au hifadhi?"
                NotificationType.WEEKLY_RECONCILIATION -> "Ukaguzi wa Mpelelezi: linganisha pesa halisi na daftari (USD / FC)."
                NotificationType.RECONCILIATION_MISSED -> "Ukaguzi wa jana ulikosekana: hakikisha salio la USD / FC."
                NotificationType.WEEKLY_REPORT -> "Ripoti ya wiki iko tayari: matumizi, makundi 3 makuu na akiba."
            }
        }

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "PLŌZA Reminders",
                        NotificationManager.IMPORTANCE_DEFAULT
                    )
                )
            }
        }
    }
}
