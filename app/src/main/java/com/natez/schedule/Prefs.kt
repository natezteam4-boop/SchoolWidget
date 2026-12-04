package com.natez.schedule

import android.content.Context

object Prefs {
    const val DEFAULT_BELLS = """1 08:30-09:15
2 09:30-10:15
3 10:30-11:15
4 11:30-12:15
5 12:25-13:10
6 13:25-14:10
7 14:20-15:05
8 15:15-16:00"""

    private fun sp(c: Context) = c.getSharedPreferences("sched", Context.MODE_PRIVATE)

    fun profile(c: Context): String = sp(c).getString("prof", Prof.FM) ?: Prof.FM
    fun lang(c: Context): String = sp(c).getString("lang", "en") ?: "en"
    fun bellsText(c: Context): String = sp(c).getString("bells", DEFAULT_BELLS) ?: DEFAULT_BELLS
    fun bells(c: Context): List<Bell> =
        Logic.parseBells(bellsText(c)) ?: Logic.parseBells(DEFAULT_BELLS)!!

    const val DAYS_COUNT = 6 // Пн..Сб

    fun dayText(c: Context, i: Int): String =
        sp(c).getString("day$i", null) ?: Timetable.dayToText(Timetable.days.getOrElse(i) { emptyList() })

    fun saveDays(c: Context, texts: List<String>) {
        val e = sp(c).edit()
        texts.forEachIndexed { i, t -> e.putString("day$i", t) }
        e.apply()
    }

    fun resetDays(c: Context) {
        val e = sp(c).edit()
        for (i in 0 until DAYS_COUNT) e.remove("day$i")
        e.apply()
    }

    fun days(c: Context): List<List<List<Opt>>> = (0 until DAYS_COUNT).map { i ->
        Timetable.parseDay(dayText(c, i)).first ?: Timetable.days.getOrElse(i) { emptyList() }
    }

    fun offset(c: Context): Int = sp(c).getInt("offset", 0)
    fun lastNav(c: Context): Long = sp(c).getLong("lastNav", 0L)
    fun setNav(c: Context, offset: Int, time: Long) {
        sp(c).edit().putInt("offset", offset).putLong("lastNav", time).apply()
    }

    fun save(c: Context, prof: String, lang: String, bells: String) {
        sp(c).edit().putString("prof", prof).putString("lang", lang).putString("bells", bells).apply()
    }
}
