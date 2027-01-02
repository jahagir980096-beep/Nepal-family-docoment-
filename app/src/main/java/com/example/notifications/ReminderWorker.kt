package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.SecurityPreferences
import com.example.data.local.VaultDatabase
import com.example.security.IntruderAlertManager
import com.example.util.NepaliCalendar
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Offline local reminder engine:
 * - Document Expiry schedule: 30, 15, 7, 5, 1, 0 days before expiry
 * - Family Birthday schedule: 7, 1, 0 days before birthday (BS or AD)
 */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val firedCount = runChecks(applicationContext)
            if (firedCount >= 0) Result.success() else Result.retry()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val CHANNEL_EXPIRY = "channel_expiry_alerts"
        const val CHANNEL_BIRTHDAY = "channel_birthday_alerts"
        private const val UNIQUE_WORK_NAME = "nepali_family_daily_reminders"

        val EXPIRY_SCHEDULE_DAYS = listOf(30L, 15L, 7L, 5L, 1L, 0L)
        val BIRTHDAY_SCHEDULE_DAYS = listOf(7L, 1L, 0L)

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                val expiryChannel = NotificationChannel(
                    CHANNEL_EXPIRY,
                    context.getString(R.string.channel_expiry_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.channel_expiry_desc)
                }
                val birthdayChannel = NotificationChannel(
                    CHANNEL_BIRTHDAY,
                    context.getString(R.string.channel_birthday_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.channel_birthday_desc)
                }
                nm.createNotificationChannel(expiryChannel)
                nm.createNotificationChannel(birthdayChannel)
            }
        }

        fun schedulePeriodicChecks(context: Context) {
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        suspend fun runChecks(context: Context, forceAllowToday: Boolean = false): Int {
            runCatching { IntruderAlertManager.purgeExpired(context) }
            ensureChannels(context)
            val prefs = SecurityPreferences(context)
            val settings = prefs.settingsFlow.first()
            val isNepali = settings.languageCode == "ne"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return 0
            }

            val db = VaultDatabase.getInstance(context)
            val dao = db.vaultDao()
            val sentKeys = prefs.getSentNotificationKeys()
            val todayIso = NepaliCalendar.todayAdIso()
            var sentCount = 0

            if (settings.expiryNotificationsEnabled) {
                val docs = dao.getAllDocumentsOnce()
                for (doc in docs) {
                    val expiry = doc.expiryDateAdIso ?: continue
                    val daysLeft = NepaliCalendar.daysFromToday(expiry) ?: continue
                    if (daysLeft in EXPIRY_SCHEDULE_DAYS) {
                        val key = "EXP_${doc.id}_${daysLeft}_$todayIso"
                        if (forceAllowToday || key !in sentKeys) {
                            val title = if (isNepali) {
                                if (daysLeft == 0L) "आज म्याद सकिँदैछ!" else "कागजात म्याद सूचना"
                            } else {
                                if (daysLeft == 0L) "Document Expires Today!" else "Document Expiry Reminder"
                            }
                            val body = if (isNepali) {
                                if (daysLeft == 0L) "${doc.name} को म्याद आज सकिन्छ।"
                                else "${doc.name} को म्याद ${NepaliCalendar.toNepaliDigits(daysLeft.toString())} दिनमा सकिन्छ।"
                            } else {
                                if (daysLeft == 0L) "${doc.name} expires today."
                                else "${doc.name} expires in $daysLeft day(s)."
                            }
                            postNotification(context, CHANNEL_EXPIRY, ("exp_${doc.id}_$daysLeft").hashCode(), title, body)
                            prefs.recordSentNotificationKey(key)
                            sentCount++
                        }
                    }
                }
            }

            if (settings.birthdayNotificationsEnabled) {
                val members = dao.getAllMembersOnce()
                for (member in members) {
                    val info = NepaliCalendar.nextBirthdayInfo(
                        dobAdIso = member.dobAdIso,
                        dobBsIso = member.dobBsIso,
                        useBs = settings.useBsForBirthdays || member.dobInputMode == "BS"
                    ) ?: continue
                    val daysUntil = info.second
                    if (daysUntil in BIRTHDAY_SCHEDULE_DAYS) {
                        val key = "BD_${member.id}_${daysUntil}_$todayIso"
                        if (forceAllowToday || key !in sentKeys) {
                            val title = if (isNepali) {
                                if (daysUntil == 0L) "जन्मदिनको शुभकामना!" else "आगामी जन्मदिन"
                            } else {
                                if (daysUntil == 0L) "Happy Birthday Today!" else "Upcoming Family Birthday"
                            }
                            val body = if (isNepali) {
                                if (daysUntil == 0L) "आज ${member.fullName} को जन्मदिन हो।"
                                else "${member.fullName} को जन्मदिन ${NepaliCalendar.toNepaliDigits(daysUntil.toString())} दिनमा छ।"
                            } else {
                                if (daysUntil == 0L) "Today is ${member.fullName}'s birthday!"
                                else "${member.fullName}'s birthday is in $daysUntil day(s)."
                            }
                            postNotification(context, CHANNEL_BIRTHDAY, ("bd_${member.id}_$daysUntil").hashCode(), title, body)
                            prefs.recordSentNotificationKey(key)
                            sentCount++
                        }
                    }
                }
            }

            return sentCount
        }

        private fun postNotification(
            context: Context,
            channelId: String,
            notificationId: Int,
            title: String,
            body: String
        ) {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(
                    if (channelId == CHANNEL_EXPIRY) NotificationCompat.PRIORITY_HIGH
                    else NotificationCompat.PRIORITY_DEFAULT
                )
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.notify(notificationId, notification)
        }
    }
}
