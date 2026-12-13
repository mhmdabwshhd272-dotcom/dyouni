package com.smartdebt.manager.utils.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.smartdebt.manager.MainActivity
import com.smartdebt.manager.R
import com.smartdebt.manager.domain.repository.DebtRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.Locale

@HiltWorker
class OverdueReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: DebtRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val overdue = repository.getOverdueDebts().first()
        if (overdue.isEmpty()) return Result.success()

        val customerNames = repository.getAllCustomers().first().associate { it.id to it.name }
        val first = overdue.first()
        val customerName = customerNames[first.customerId] ?: "عميل"
        val total = overdue.sumOf { it.amount }
        val amount = String.format(Locale.US, "%,d", first.amount)

        notify(
            title = applicationContext.getString(R.string.overdue_debt_title),
            text = if (overdue.size == 1) {
                "$customerName عليه دين متأخر بقيمة $amount د.ع"
            } else {
                "لديك ${overdue.size} ديناً متأخراً، وأقربها لـ $customerName بقيمة $amount د.ع"
            },
            totalLine = "الإجمالي المتأخر: ${String.format(Locale.US, "%,d", total)} د.ع"
        )
        return Result.success()
    }

    private fun notify(title: String, text: String, totalLine: String) {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_OVERDUE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text\n$totalLine"))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val NAME = "overdue_reminders"
        const val CHANNEL_OVERDUE = "overdue_debts"
        private const val NOTIFICATION_ID = 1001

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_OVERDUE,
                "تذكير بالديون المتأخرة",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "إشعارات يومية بالديون التي تجاوزت تاريخ الاستحقاق"
            }
            manager.createNotificationChannel(channel)
        }
    }
}
