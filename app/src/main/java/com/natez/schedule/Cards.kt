package com.natez.schedule

import android.content.Context
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDateTime

object Cards {
    const val MIN_OFFSET = -3
    const val MAX_OFFSET = 13

    fun stateFor(ctx: Context, offset: Int): WidgetState {
        val prof = Prefs.profile(ctx)
        val lang = Prefs.lang(ctx)
        val bells = Prefs.bells(ctx)
        val now = LocalDateTime.now()
        val days = Prefs.days(ctx)
        val lessonsOf: (Int) -> List<Lesson> = { d -> Timetable.lessonsFor(days, d, prof, lang) }
        return if (offset == 0) Logic.compute(now, bells, lessonsOf)
        else Logic.dayCard(now.toLocalDate(), offset, bells, lessonsOf)
    }

    fun bind(ctx: Context, st: WidgetState): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget)
        rv.setTextViewText(R.id.tvStatus, st.label)
        val roomText = when {
            st.room.isEmpty() -> ""
            st.kind == Kind.DAY -> st.room
            else -> "каб. ${st.room}"
        }
        rv.setTextViewText(R.id.tvRoom, roomText)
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

        val noBar = st.kind == Kind.AFTER || st.kind == Kind.DAYOFF || st.kind == Kind.DAY
        if (noBar) {
            rv.setViewVisibility(R.id.progress, View.GONE)
        } else {
            rv.setViewVisibility(R.id.progress, View.VISIBLE)
            rv.setProgressBar(R.id.progress, 100, st.progress, false)
        }

        rv.setTextViewText(R.id.tvHome, st.home)
        rv.setViewVisibility(R.id.tvHome, if (st.home.isEmpty()) View.GONE else View.VISIBLE)

        val hasNext = st.next.isNotEmpty()
        rv.setTextViewText(R.id.tvNextHdr, st.listTitle)
        rv.setViewVisibility(R.id.tvNextHdr, if (hasNext) View.VISIBLE else View.GONE)
        rv.setTextViewText(R.id.tvNext, st.next.joinToString("\n"))
        rv.setViewVisibility(R.id.tvNext, if (hasNext) View.VISIBLE else View.GONE)
        return rv
    }
}
