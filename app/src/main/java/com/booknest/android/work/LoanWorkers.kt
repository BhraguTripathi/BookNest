package com.booknest.android.work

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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.booknest.android.MainActivity
import com.booknest.android.R
import com.booknest.android.data.repository.ActiveLoan
import com.booknest.android.data.repository.InternetArchiveSessionManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private const val LOAN_NOTIFICATION_CHANNEL = "booknest_loan_reminders"

internal fun postLoanNotification(
    context: Context,
    notificationId: Int,
    title: String,
    body: String
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
    }

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    val channel = NotificationChannel(
        LOAN_NOTIFICATION_CHANNEL,
        "Borrowed Book Reminders",
        NotificationManager.IMPORTANCE_DEFAULT
    ).apply {
        description = "Reminders before a borrowed book expires and confirmation when auto-returned."
    }
    manager.createNotificationChannel(channel)

    val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        notificationId,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, LOAN_NOTIFICATION_CHANNEL)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        .build()

    runCatching {
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}

/**
 * Schedules background WorkManager jobs for borrowed books:
 * 1. Reminder notification 15 minutes before loan expiry.
 * 2. Automatic loan return on Internet Archive at the exact expiry timestamp.
 * 3. Periodic sweep for any overdue loans while the app is closed.
 */
@Singleton
class LoanWorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun scheduleForLoan(loan: ActiveLoan) {
        runCatching {
            val wm = WorkManager.getInstance(context)
            val now = System.currentTimeMillis()
            val delayUntilExpiryMs = (loan.expiresAtMs - now).coerceAtLeast(5_000L)
            val reminderLeadMs = 15L * 60L * 1000L
            val delayUntilReminderMs = loan.expiresAtMs - reminderLeadMs - now

            if (delayUntilReminderMs > 60_000L) {
                val reminderReq = OneTimeWorkRequestBuilder<LoanExpiryReminderWorker>()
                    .setInitialDelay(delayUntilReminderMs, TimeUnit.MILLISECONDS)
                    .setInputData(
                        workDataOf(
                            KEY_BOOK_ID to loan.bookId,
                            KEY_BOOK_TITLE to loan.bookTitle
                        )
                    )
                    .addTag(tagForBook(loan.bookId))
                    .build()

                wm.enqueueUniqueWork(
                    reminderWorkName(loan.bookId),
                    ExistingWorkPolicy.REPLACE,
                    reminderReq
                )
            }

            val returnConstraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val returnReq = OneTimeWorkRequestBuilder<LoanAutoReturnWorker>()
                .setInitialDelay(delayUntilExpiryMs, TimeUnit.MILLISECONDS)
                .setConstraints(returnConstraints)
                .setInputData(
                    workDataOf(
                        KEY_BOOK_ID to loan.bookId,
                        KEY_ITEM_ID to loan.itemId,
                        KEY_BOOK_TITLE to loan.bookTitle
                    )
                )
                .addTag(tagForBook(loan.bookId))
                .build()

            wm.enqueueUniqueWork(
                autoReturnWorkName(loan.bookId),
                ExistingWorkPolicy.REPLACE,
                returnReq
            )
        }
    }

    fun cancelForBook(bookId: String) {
        runCatching {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(reminderWorkName(bookId))
            wm.cancelUniqueWork(autoReturnWorkName(bookId))
            wm.cancelAllWorkByTag(tagForBook(bookId))
        }
    }

    fun ensurePeriodicSweep() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val sweepReq = PeriodicWorkRequestBuilder<LoanAutoReturnWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "booknest_periodic_loan_sweep",
                ExistingPeriodicWorkPolicy.KEEP,
                sweepReq
            )
        }
    }

    companion object {
        const val KEY_BOOK_ID = "book_id"
        const val KEY_ITEM_ID = "item_id"
        const val KEY_BOOK_TITLE = "book_title"

        private fun reminderWorkName(bookId: String) = "loan_reminder_$bookId"
        private fun autoReturnWorkName(bookId: String) = "loan_autoreturn_$bookId"
        private fun tagForBook(bookId: String) = "loan_book_$bookId"
    }
}

@HiltWorker
class LoanExpiryReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val iaSessionManager: InternetArchiveSessionManager
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val bookId = inputData.getString(LoanWorkScheduler.KEY_BOOK_ID).orEmpty()
        val bookTitle = inputData.getString(LoanWorkScheduler.KEY_BOOK_TITLE).orEmpty()
        if (bookId.isBlank()) return Result.success()

        val activeLoan = iaSessionManager.getActiveLoan(bookId) ?: return Result.success()
        postLoanNotification(
            context = applicationContext,
            notificationId = ("rem_$bookId").hashCode(),
            title = "Borrowed book expiring soon",
            body = "\"${bookTitle.ifBlank { activeLoan.bookTitle }}\" will automatically return in ~15 minutes."
        )
        return Result.success()
    }
}

@HiltWorker
class LoanAutoReturnWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val iaSessionManager: InternetArchiveSessionManager
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val expired = runCatching { iaSessionManager.processExpiredLoans() }
            .getOrElse { return Result.retry() }

        for (loan in expired) {
            postLoanNotification(
                context = applicationContext,
                notificationId = ("ret_${loan.bookId}").hashCode(),
                title = "Borrowed book returned",
                body = "\"${loan.bookTitle}\" reached the end of its ${loan.durationLabel} loan and was automatically returned."
            )
        }
        return Result.success()
    }
}
