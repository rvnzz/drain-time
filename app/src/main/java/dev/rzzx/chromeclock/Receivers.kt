package dev.rzzx.chromeclock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/** Перезапускает поминутный цикл после загрузки телефона. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        ClockWidgetProvider.updateAll(context)
        TickReceiver.scheduleNext(context)
    }
}

/** Тикает каждую минуту: перерисовывает все виджеты и ставит следующую тревогу. */
class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ClockWidgetProvider.updateAll(context)
        scheduleNext(context)
    }

    companion object {
        private const val REQUEST_CODE = 1001
        private const val TAG = "ChromeClock"

        fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            val pi = android.app.PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                Intent(context, TickReceiver::class.java),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            // Начало следующей минуты
            val next = (System.currentTimeMillis() / 60_000 + 1) * 60_000
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setWindow(android.app.AlarmManager.RTC_WAKEUP, next, 10_000L, pi)
                } else {
                    am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, next, pi)
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "exact alarm denied, falling back", e)
                am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, next, pi)
            }
        }
    }
}
