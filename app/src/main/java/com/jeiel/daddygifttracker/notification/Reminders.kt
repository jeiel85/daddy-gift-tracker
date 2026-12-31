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
import androidx.core.content.edit
import com.jeiel.daddygifttracker.LedgerApp
import com.jeiel.daddygifttracker.MainActivity
import com.jeiel.daddygifttracker.R
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.data.Settings
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.domain.ReminderTiming
import kotlinx.coroutines.launch

/** 알람 번호는 종류 × 100000 + id. 생일 1, 일정 당일 2는 1.1이 쓰던 번호와 같아 업데이트 뒤에도 겹치지 않는다. */
enum class ReminderType(val number: Int) {
    BIRTHDAY(1), SAME_DAY(2), DAY_BEFORE(3);

    fun code(id: Int) = number * 100_000 + id

    companion object {
        fun of(code: Int) = entries.firstOrNull { it.number == code / 100_000 }
    }
}

data class ReminderText(val title: String, val body: String)

object Reminders {
    const val CHANNEL_ID = "gyeongjosa_reminders_channel"
    private const val EXTRA_CODE = "id"
    private const val DAY = 86_400_000L

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "경조사 알림", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "다가오는 경조사와 생일을 알려 줍니다" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** 지금 장부와 설정대로라면 울려야 할 알람(번호 → 시각). */
    fun plan(ledger: Ledger, settings: Settings, now: Long): Map<Int, Long> = buildMap {
        ledger.schedules.filterNot { it.isDone }.forEach { s ->
            if (settings.notifySameDay) ReminderTiming.oneTimeTriggerMillis(s.date, now)?.let { put(ReminderType.SAME_DAY.code(s.id), it) }
            if (settings.notifyDayBefore) ReminderTiming.dayBeforeTriggerMillis(s.date, now)?.let { put(ReminderType.DAY_BEFORE.code(s.id), it) }
        }
        if (settings.notifyBirthday) ledger.people.forEach { p ->
            ReminderTiming.nextAnnualTriggerMillis(p.birthday, now)?.let { put(ReminderType.BIRTHDAY.code(p.id), it) }
        }
    }

    /** 예약된 알람을 장부에 맞춘다. */
    @Synchronized
    fun sync(context: Context, ledger: Ledger, settings: Settings, now: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        val before = prefs.all.mapNotNull { (key, value) -> key.toIntOrNull()?.let { it to (value as Long) } }.toMap()
        val plan = plan(ledger, settings, now)
        // 비정확 알람은 정한 시각보다 늦게 올 수 있다. 시각이 막 지난 알람을 다시 잡으면 오늘 알림이 사라지므로 그대로 둔다.
        val waiting = before.filterValues { it <= now && now - it < DAY }
        (before.keys - plan.keys - waiting.keys).forEach { cancel(context, it) }
        val next = plan - waiting.keys
        next.forEach { (code, at) -> schedule(context, code, at) }
        prefs.edit { clear(); (next + waiting).forEach { (code, at) -> putLong(code.toString(), at) } }
    }

    fun forget(context: Context, code: Int) =
        context.getSharedPreferences("alarms", Context.MODE_PRIVATE).edit { remove(code.toString()) }

    private fun pending(context: Context, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_CODE, code),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun schedule(context: Context, code: Int, at: Long) {
        // 정확한 알람 권한이 필요 없는 비정확 알람이다. 정한 시각 전후로 울린다.
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, code))
    }

    private fun cancel(context: Context, code: Int) {
        val intent = pending(context, code)
        context.getSystemService(AlarmManager::class.java).cancel(intent)
        intent.cancel()
    }

    /** 울릴 때 장부를 다시 읽어 글을 만든다. 그사이 지웠거나 끝낸 일이면 null. */
    fun text(code: Int, ledger: Ledger, settings: Settings, today: String): ReminderText? {
        val id = code % 100_000
        val type = ReminderType.of(code)
        return when (type) {
            ReminderType.BIRTHDAY -> ledger.people.firstOrNull { it.id == id && it.birthday.isNotBlank() }
                ?.takeIf { settings.notifyBirthday }
                ?.let { ReminderText("오늘 ${it.name} 님 생일", it.relationType.ifBlank { "생일" }) }
            ReminderType.SAME_DAY, ReminderType.DAY_BEFORE -> ledger.schedules.firstOrNull { it.id == id && !it.isDone }
                ?.takeIf { if (type == ReminderType.SAME_DAY) settings.notifySameDay else settings.notifyDayBefore }
                ?.let { s ->
                    val left = Days.between(today, s.date)
                    if (left < 0) return null
                    val whenText = when (left) { 0 -> "오늘"; 1 -> "내일"; else -> "${left}일 뒤" }
                    val who = ledger.people.firstOrNull { it.id == s.personId }?.name
                    ReminderText(
                        "$whenText ${listOfNotNull(who, s.title.ifBlank { s.kind }).distinct().joinToString(" · ")}",
                        listOf(Days.time(s.time), s.place).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { Days.long(s.date) },
                    )
                }
            null -> null
        }
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, code: Int, text: ReminderText) {
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, code,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setContentIntent(open)
            .setAutoCancel(true)
            // 잠금 화면에는 이름과 장소를 내보이지 않는다.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) manager.notify(code, notification)
        else Log.i("Reminders", "알림이 꺼져 있어 $code 를 보이지 않음")
    }

    fun codeOf(intent: Intent): Int = intent.getIntExtra(EXTRA_CODE, 0)
}

/** 브로드캐스트가 끝나기 전에 장부를 읽는다. */
private fun BroadcastReceiver.withLedger(context: Context, work: suspend (LedgerApp, Ledger) -> Unit) {
    val app = context.applicationContext as LedgerApp
    val pending = goAsync()
    app.scope.launch {
        try {
            work(app, app.repository.snapshot())
        } catch (e: Exception) {
            // 수신기에는 보여 줄 화면이 없다. 다음에 앱을 열면 다시 맞춘다.
            Log.e("Reminders", "알림을 처리하지 못함", e)
        } finally {
            pending.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = Reminders.codeOf(intent)
        withLedger(context) { app, ledger ->
            val settings = app.settings.settings.value
            Reminders.text(code, ledger, settings, Days.today())?.let { Reminders.show(app, code, it) }
            Reminders.forget(app, code)
            Reminders.sync(app, ledger, settings) // 생일은 내년 것을 잡는다
        }
    }
}

/** 재부팅과 앱 업데이트로 사라진 알람을 다시 예약한다. */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        withLedger(context) { app, ledger -> Reminders.sync(app, ledger, app.settings.settings.value) }
    }
}
