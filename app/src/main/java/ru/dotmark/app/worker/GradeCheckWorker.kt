package ru.dotmark.app.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ru.dotmark.app.DotMarkApp
import ru.dotmark.app.MainActivity
import ru.dotmark.app.data.api.DiaryEvent
import ru.dotmark.app.data.api.DiaryEventType
import ru.dotmark.app.data.local.SeenEventEntity
import ru.dotmark.app.domain.NotificationDiff
import java.util.concurrent.TimeUnit

class GradeCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DotMarkApp ?: return Result.success()
        val session = app.tokenStorage.current
        if (!session.isAuthenticated || session.isDemoMode) return Result.success()
        val settings = app.settingsStore.getSnapshot()
        if (!settings.notificationsEnabled) return Result.success()

        ensureChannels(applicationContext)

        return try {
            val eventsResult = app.repository.getEvents()
            if (eventsResult.fromCache && eventsResult.errorMessage != null) {
                return Result.retry()
            }
            val fetched = eventsResult.data
            if (fetched.isEmpty()) return Result.success()

            val existing = app.database.seenEventDao().getAllKeys().toSet()
            val diff = NotificationDiff.computeNewEvents(existing, fetched)

            // Always persist all fetched keys
            app.database.seenEventDao().insertAll(
                fetched.map { SeenEventEntity(it.key, it.type.name) }
            )

            if (!diff.shouldSeedOnly && diff.newEvents.isNotEmpty()) {
                diff.newEvents.take(5).forEachIndexed { idx, event ->
                    postEventNotification(applicationContext, event, idx)
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun postEventNotification(context: Context, event: DiaryEvent, offset: Int) {
        val isGrade = event.type == DiaryEventType.GRADE ||
            event.type == DiaryEventType.TERM_TOTAL ||
            event.type == DiaryEventType.YEAR_TOTAL
        val channelId = if (isGrade) CHANNEL_GRADES else CHANNEL_HOMEWORK
        val title = if (isGrade) {
            "Новая оценка: ${event.subjectName} — ${event.markValue.orEmpty()}"
        } else {
            "Новое ДЗ: ${event.subjectName}"
        }
        val text = if (isGrade) {
            listOf(event.title, event.comment.ifBlank { event.text })
                .filter { it.isNotBlank() }
                .joinToString(" · ")
        } else {
            event.text
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            event.key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(if (isGrade) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(event.key.hashCode() + offset, notification)
    }

    companion object {
        const val WORK_NAME = "dotmark_grade_check"
        const val CHANNEL_GRADES = "dotmark_grades"
        const val CHANNEL_HOMEWORK = "dotmark_homework"

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val grades = NotificationChannel(
                    CHANNEL_GRADES,
                    "Новые оценки",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Уведомления о новых оценках и итогах" }
                val hw = NotificationChannel(
                    CHANNEL_HOMEWORK,
                    "Домашние задания",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Уведомления о новых домашних заданиях" }
                nm.createNotificationChannel(grades)
                nm.createNotificationChannel(hw)
            }
        }

        fun schedule(context: Context, enabled: Boolean, intervalMinutes: Int) {
            ensureChannels(context)
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<GradeCheckWorker>(
                intervalMinutes.coerceAtLeast(15).toLong(),
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        fun runNow(context: Context) {
            ensureChannels(context)
            val req = OneTimeWorkRequestBuilder<GradeCheckWorker>().build()
            WorkManager.getInstance(context).enqueue(req)
        }
    }
}
