package com.natez.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import java.time.LocalDate

class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        fullRender(context, mgr, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TICK -> tick(context)
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> refresh(context)
        }
    }

    companion object {
        const val ACTION_TICK = "com.natez.schedule.TICK"

        private fun ids(context: Context): Pair<AppWidgetManager, IntArray> {
            val mgr = AppWidgetManager.getInstance(context)
            return mgr to mgr.getAppWidgetIds(ComponentName(context, ScheduleWidget::class.java))
        }

        /** Полная перерисовка: карточки заново и возврат на «сегодня». */
        fun refresh(context: Context) {
            val (mgr, ids) = ids(context)
            if (ids.isNotEmpty()) fullRender(context, mgr, ids)
        }

        /** Лёгкое обновление раз в минуту: позиция свайпа сохраняется. */
        private fun tick(context: Context) {
            val (mgr, ids) = ids(context)
            if (ids.isEmpty()) return
            if (Prefs.lastDay(context) != LocalDate.now().toString()) {
                fullRender(context, mgr, ids)
            } else {
                mgr.notifyAppWidgetViewDataChanged(ids, R.id.stack)
                schedule(context, Cards.today(context).nextUpdate)
            }
        }

        private fun fullRender(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            for (id in ids) {
                val svc = Intent(context, DaysService::class.java)
                svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))

                val rv = RemoteViews(context.packageName, R.layout.widget)
                rv.setRemoteAdapter(R.id.stack, svc)
                rv.setEmptyView(R.id.stack, R.id.empty)
                rv.setPendingIntentTemplate(R.id.stack, open)
                rv.setDisplayedChild(R.id.stack, Cards.TODAY_INDEX)
                mgr.updateAppWidget(id, rv)
                mgr.notifyAppWidgetViewDataChanged(id, R.id.stack)
            }
            Prefs.setLastDay(context, LocalDate.now().toString())
            schedule(context, Cards.today(context).nextUpdate)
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
