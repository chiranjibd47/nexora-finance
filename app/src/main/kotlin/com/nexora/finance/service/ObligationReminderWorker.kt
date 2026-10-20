package com.nexora.finance.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nexora.finance.NexoraApplication
import com.nexora.finance.R
import com.nexora.finance.core.model.Money
import com.nexora.finance.domain.obligation.calculator.ObligationDateHelper
import com.nexora.finance.presentation.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class ObligationReminderWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val CHANNEL_ID = "payment_reminders_channel"
        const val CHANNEL_NAME = "Payment Reminders"
        private const val WORK_NAME = "ObligationReminderWork"

        fun schedulePeriodicReminders(context: Context) {
            val reminderRequest = PeriodicWorkRequestBuilder<ObligationReminderWorker>(
                12, TimeUnit.HOURS
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                reminderRequest
            )
        }
    }

    override suspend fun doWork(): Result {
        createNotificationChannel()

        val app = applicationContext as? NexoraApplication ?: return Result.success()
        val obligationRepo = app.obligationRepository

        val pendingPayments = app.database.obligationPaymentDao().getAllPendingPaymentsSync()
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

        for (payment in pendingPayments) {
            val obligation = app.database.obligationDao().getObligationById(payment.obligationId) ?: continue
            val days = ObligationDateHelper.daysUntilDue(payment.dueDate)

            // Parse reminder days configured for this obligation (default "7,3,1,0")
            val allowedReminderDays = obligation.reminderDaysBefore
                .split(",")
                .mapNotNull { it.trim().toLongOrNull() }

            val shouldNotify = when {
                days < 0 -> true // Always notify overdue
                days in allowedReminderDays -> true
                else -> false
            }

            if (!shouldNotify) continue

            val amountStr = Money.fromPaise(payment.amountDueMinorUnits).format()
            val formattedDate = dateFormat.format(Date(payment.dueDate))

            val (title, content) = when {
                days < 0L -> {
                    val daysAgo = kotlin.math.abs(days)
                    Pair(
                        "Overdue Payment: ${obligation.name}",
                        "$amountStr was due $daysAgo day(s) ago ($formattedDate). Please settle to avoid late fees."
                    )
                }
                days == 0L -> {
                    Pair(
                        "Payment Due Today: ${obligation.name}",
                        "$amountStr is due today! Tap to view or mark as paid."
                    )
                }
                days == 1L -> {
                    Pair(
                        "Payment Due Tomorrow: ${obligation.name}",
                        "$amountStr is due tomorrow ($formattedDate)."
                    )
                }
                else -> {
                    Pair(
                        "Upcoming: ${obligation.name} due in $days days",
                        "$amountStr is due on $formattedDate."
                    )
                }
            }

            postNotification(
                notificationId = (payment.id.hashCode() xor days.toInt().hashCode()),
                title = title,
                content = content
            )
        }

        return Result.success()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for upcoming and overdue bills, loans, and subscriptions"
                enableLights(true)
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun postNotification(notificationId: Int, title: String, content: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("navigate_to", "obligations")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Handled when POST_NOTIFICATIONS permission not granted
        }
    }
}

