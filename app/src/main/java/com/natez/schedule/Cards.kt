package com.natez.schedule

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.time.LocalDateTime

object Cards {
    const val FROM = -3
    const val TO = 13
    const val TODAY_INDEX = 3 // позиция offset 0 в списке

    fun today(ctx: Context): WidgetState = build(ctx)[TODAY_INDEX]

    fun build(ctx: Context): List<WidgetState> {
        val prof = Prefs.profile(ctx)
        val lang = Prefs.lang(ctx)
        val bells = Prefs.bells(ctx)
        val now = LocalDateTime.now()
        val lessonsOf: (Int) -> List<Lesson> = { d -> Timetable.lessonsFor(d, prof, lang) }
        return (FROM..TO).map { off ->
            if (off == 0) Logic.compute(now, bells, lessonsOf)
            else Logic.dayCard(now.toLocalDate(), off, bells, lessonsOf)
        }
    }

    fun bind(ctx: Context, st: WidgetState): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_item)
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

        rv.setOnClickFillInIntent(R.id.root, Intent())
        return rv
    }
}

class DaysService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = DaysFactory(applicationContext)
}

class DaysFactory(private val ctx: Context) : RemoteViewsService.RemoteViewsFactory {
    private var items: List<WidgetState> = emptyList()

    override fun onCreate() {
        items = Cards.build(ctx)
    }

    override fun onDataSetChanged() {
        items = Cards.build(ctx)
    }

    override fun onDestroy() {}
    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        if (position !in items.indices) return RemoteViews(ctx.packageName, R.layout.widget_item)
        return Cards.bind(ctx, items[position])
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
}
