package com.natez.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        render(context, mgr, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_NAV -> {
                val delta = intent.getIntExtra(EXTRA_DELTA, 0)
                val cur = Prefs.offset(context)
                val next = if (delta == 0) 0 else (cur + delta).coerceIn(Cards.MIN_OFFSET, Cards.MAX_OFFSET)
                Prefs.setNav(context, next, System.currentTimeMillis())
                refresh(context)
            }
            ACTION_TICK -> {
                // через минуту без нажатий возвращаемся на сегодня
                if (Prefs.offset(context) != 0 &&
                    System.currentTimeMillis() - Prefs.lastNav(context) >= RESET_MS
                ) {
                    Prefs.setNav(context, 0, 0L)
                }
                refresh(context)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> refresh(context)
        }
    }

    companion object {
        const val ACTION_TICK = "com.natez.schedule.TICK"
        const val ACTION_NAV = "com.natez.schedule.NAV"
        const val EXTRA_DELTA = "delta"
        private const val RESET_MS = 60_000L

        fun refresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidget::class.java))
            if (ids.isNotEmpty()) render(context, mgr, ids)
        }

        private fun navIntent(context: Context, delta: Int, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, code,
                Intent(context, ScheduleWidget::class.java)
                    .setAction(ACTION_NAV)
                    .putExtra(EXTRA_DELTA, delta),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        private fun render(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val offset = Prefs.offset(context)
            val st = Cards.stateFor(context, offset)

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            for (id in ids) {
                val rv = Cards.bind(context, st)
                rv.setOnClickPendingIntent(R.id.root, open)
                rv.setOnClickPendingIntent(R.id.navPrev, navIntent(context, -1, 10))
                rv.setOnClickPendingIntent(R.id.navNext, navIntent(context, 1, 11))
                rv.setOnClickPendingIntent(R.id.navToday, navIntent(context, 0, 12))
                mgr.updateAppWidget(id, rv)
            }

            var whenMs = Cards.stateFor(context, 0).nextUpdate
            if (offset != 0) {
                whenMs = minOf(whenMs, Prefs.lastNav(context) + RESET_MS + 1000)
            }
            schedule(context, whenMs)
        }

        private fun schedule(context: Context, whenMs: Long) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                context, 1,
                Intent(context, ScheduleWidget::class.java).setAction(ACTION_TICK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
        }
    }
}
