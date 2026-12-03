package com.jeiel.daddygifttracker.notification

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jeiel.daddygifttracker.MainActivity
import com.jeiel.daddygifttracker.R
import com.jeiel.daddygifttracker.domain.ReminderTiming

object NotificationHelper {
    const val CHANNEL_ID = "gyeongjosa_reminders_channel"
    private const val CHANNEL_NAME = "경조사 및 인맥 알림"
    private const val CHANNEL_DESC = "경조사 일정 및 인맥 챙김 알림 채널입니다."

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = CHANNEL_DESC
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    @SuppressLint("MissingPermission")
    fun showNotification(context: Context, id: Int, title: String, message: String) {
        // Create channel first
        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher) // Fallback to launcher icon
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(context)) {
            try {
                notify(id, builder.build())
            } catch (e: Exception) {
                Log.e("NotificationHelper", "Failed to display notification", e)
            }
        }
    }

    const val EXTRA_ANNUAL_DATE = "annualDate"

    /**
     * [triggerAtMillis]에 알림을 예약한다. [annualDate]가 있으면 알림이 울린 뒤
     * [AlarmReceiver]가 다음 해 같은 날로 다시 예약한다(생일).
     */
    fun scheduleAt(
        context: Context,
        requestCode: Int,
        title: String,
        message: String,
        triggerAtMillis: Long,
        annualDate: String? = null
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("id", requestCode)
            putExtra("title", title)
            putExtra("message", message)
            if (annualDate != null) putExtra(EXTRA_ANNUAL_DATE, annualDate)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 정확한 알람 권한(SCHEDULE_EXACT_ALARM)이 필요 없는 비정확 알람. 오전 9시 전후로 울린다.
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        Log.d("NotificationHelper", "Scheduled reminder $requestCode at $triggerAtMillis")
    }

    /** 이 요청 코드로 예약된 알람(PendingIntent)이 남아 있는지. 재부팅·강제 종료 후에는 false. */
    fun isScheduled(context: Context, requestCode: Int): Boolean =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) != null

    fun cancelReminder(context: Context, reminderId: Int) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, AlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reminderId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel() // isScheduled()가 취소된 알람을 예약됨으로 보지 않도록 PendingIntent도 해제
            Log.d("NotificationHelper", "Cancelled reminder with ID: $reminderId")
        } catch (e: Exception) {
            Log.e("NotificationHelper", "Error canceling alarm", e)
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 0)
        val title = intent.getStringExtra("title") ?: "알림"
        val message = intent.getStringExtra("message") ?: "일정을 확인할 시간입니다."

        NotificationHelper.showNotification(context, id, title, message)

        // 매년 반복 알림(생일)은 다음 해로 다시 예약한다.
        val annualDate = intent.getStringExtra(NotificationHelper.EXTRA_ANNUAL_DATE) ?: return
        val next = ReminderTiming.nextAnnualTriggerMillis(annualDate, System.currentTimeMillis()) ?: return
        NotificationHelper.scheduleAt(context, id, title, message, next, annualDate)
    }
}

