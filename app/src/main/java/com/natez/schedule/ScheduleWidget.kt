package com.natez.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDateTime

class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        render(context, mgr, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TICK,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> refresh(context)
        }
    }

    companion object {
        const val ACTION_TICK = "com.natez.schedule.TICK"

        fun refresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidget::class.java))
            if (ids.isNotEmpty()) render(context, mgr, ids)
        }

        private fun render(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val prof = Prefs.profile(context)
            val lang = Prefs.lang(context)
            val st = Logic.compute(LocalDateTime.now(), Prefs.bells(context)) { d ->
                Timetable.lessonsFor(d, prof, lang)
            }

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            for (id in ids) {
                val rv = RemoteViews(context.packageName, R.layout.widget)
                rv.setTextViewText(R.id.tvStatus, st.label)
                rv.setTextViewText(R.id.tvRoom, if (st.room.isEmpty()) "" else "каб. ${st.room}")
                rv.setTextViewText(R.id.tvTitle, st.title)
                rv.setTextViewText(R.id.tvTime, st.timeText)

                if (st.countdownTo != null) {
                    val base = SystemClock.elapsedRealtime() + (st.countdownTo - System.currentTimeMillis())
                    rv.setViewVisibility(R.id.chrono, View.VISIBLE)
                    rv.setChronometerCountDown(R.id.chrono, true)
                    rv.setChronometer(R.id.chrono, base, st.countdownFormat, true)
                } else {
                    rv.setViewVisibility(R.id.chrono, View.GONE)
                }

                if (st.kind == Kind.AFTER || st.kind == Kind.DAYOFF) {
                    rv.setViewVisibility(R.id.progress, View.GONE)
                } else {
                    rv.setViewVisibility(R.id.progress, View.VISIBLE)
                    rv.setProgressBar(R.id.progress, 100, st.progress, false)
                }

                rv.setTextViewText(R.id.tvHome, st.home)
                rv.setViewVisibility(R.id.tvHome, if (st.home.isEmpty()) View.GONE else View.VISIBLE)

                val hasNext = st.next.isNotEmpty()
                rv.setViewVisibility(R.id.tvNextHdr, if (hasNext) View.VISIBLE else View.GONE)
                rv.setTextViewText(R.id.tvNext, st.next.joinToString("\n"))
                rv.setViewVisibility(R.id.tvNext, if (hasNext) View.VISIBLE else View.GONE)

                rv.setOnClickPendingIntent(R.id.root, open)
                mgr.updateAppWidget(id, rv)
            }

            schedule(context, st.nextUpdate)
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
