package com.natez.schedule

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class Kind { LESSON, BREAK, BEFORE, AFTER, DAYOFF, DAY }

/** Время в минутах от полуночи. */
data class Bell(val n: Int, val start: Int, val end: Int)

data class WidgetState(
    val kind: Kind,
    val label: String,
    val title: String,
    val room: String,
    val timeText: String,
    val countdownTo: Long?,
    val countdownFormat: String,
    val progress: Int,
    val home: String,
    val next: List<String>,
    val nextUpdate: Long,
    val listTitle: String = "Следующие:"
)

private data class Slot(val l: Lesson, val s: Int, val e: Int)

private fun fmtSec(sec: Int) = "%02d:%02d".format(sec / 3600, sec % 3600 / 60)

object Logic {
    private val DAYS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    private val MONTHS = listOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
    private val FULL = listOf("ПОНЕДЕЛЬНИК", "ВТОРНИК", "СРЕДА", "ЧЕТВЕРГ", "ПЯТНИЦА", "СУББОТА", "ВОСКРЕСЕНЬЕ")
    private val BELL_RE = Regex("""^\s*(\d+)\s*[.)]?\s+(\d{1,2}):(\d{2})\s*[-–—]\s*(\d{1,2}):(\d{2})\s*$""")

    /** Формат строк: "1 08:30-09:15". Возвращает null, если формат неверный. */
    fun parseBells(text: String): List<Bell>? {
        val res = mutableListOf<Bell>()
        for (line in text.lines()) {
            if (line.isBlank()) continue
            val m = BELL_RE.matchEntire(line) ?: return null
            val g = m.groupValues
            val h1 = g[2].toInt(); val m1 = g[3].toInt()
            val h2 = g[4].toInt(); val m2 = g[5].toInt()
            if (h1 > 23 || h2 > 23 || m1 > 59 || m2 > 59) return null
            val s = h1 * 60 + m1
            val e = h2 * 60 + m2
            if (e <= s) return null
            res.add(Bell(g[1].toInt(), s, e))
        }
        return if (res.isEmpty()) null else res
    }

    fun compute(now: LocalDateTime, bells: List<Bell>, lessonsOf: (Int) -> List<Lesson>): WidgetState {
        val zone = ZoneId.systemDefault()
        val today = now.toLocalDate()
        val t = now.toLocalTime().toSecondOfDay()

        fun ms(d: LocalDate, sec: Int): Long =
            d.atStartOfDay(zone).plusSeconds(sec.toLong()).toInstant().toEpochMilli()

        fun fmt(sec: Int) = "%02d:%02d".format(sec / 3600, sec % 3600 / 60)

        fun slots(d: LocalDate): List<Slot> = lessonsOf(d.dayOfWeek.value - 1).mapNotNull { l ->
            bells.firstOrNull { it.n == l.n }?.let { Slot(l, it.start * 60, it.end * 60) }
        }

        fun names(from: List<Slot>) = from.take(5).map { "${it.l.n}. ${it.l.subject}" }

        val nowMs = ms(today, t)
        val sl = slots(today)

        // Выходной или уроки закончились
        if (sl.isEmpty() || t >= sl.last().e) {
            var text = ""
            for (i in 1..7) {
                val d = today.plusDays(i.toLong())
                val s = slots(d)
                if (s.isNotEmpty()) {
                    text = "Дальше: ${DAYS[d.dayOfWeek.value - 1]}, ${fmt(s.first().s)} · ${s.first().l.subject}"
                    break
                }
            }
            val dayOff = sl.isEmpty()
            return WidgetState(
                if (dayOff) Kind.DAYOFF else Kind.AFTER,
                if (dayOff) "ВЫХОДНОЙ" else "ВСЁ",
                if (dayOff) "Уроков нет" else "Уроки закончились",
                "", text, null, "", 100, "", emptyList(),
                ms(today.plusDays(1), 300)
            )
        }

        val home = "Домой: ${fmt(sl.last().e)}"
        val first = sl.first()

        // До начала уроков
        if (t < first.s) {
            return WidgetState(
                Kind.BEFORE, "СКОРО", first.l.subject, first.l.room,
                "${fmt(first.s)} – ${fmt(first.e)}",
                ms(today, first.s), "до начала: %s", 0, home, names(sl.drop(1)),
                minOf(ms(today, first.s) + 1000, nowMs + 60_000)
            )
        }

        // Идёт урок
        val idx = sl.indexOfFirst { t >= it.s && t < it.e }
        if (idx >= 0) {
            val c = sl[idx]
            return WidgetState(
                Kind.LESSON, "УРОК ${c.l.n}", c.l.subject, c.l.room,
                "${fmt(c.s)} – ${fmt(c.e)}",
                ms(today, c.e), "до конца: %s", (t - c.s) * 100 / (c.e - c.s), home, names(sl.drop(idx + 1)),
                minOf(ms(today, c.e) + 1000, nowMs + 60_000)
            )
        }

        // Перемена или окно
        val ni = sl.indexOfFirst { it.s > t }
        val prev = sl[ni - 1]
        val nx = sl[ni]
        val label = if (nx.l.n - prev.l.n > 1) "ОКНО" else "ПЕРЕМЕНА"
        return WidgetState(
            Kind.BREAK, label, nx.l.subject, nx.l.room,
            "Урок ${nx.l.n}: ${fmt(nx.s)} – ${fmt(nx.e)}",
            ms(today, nx.s), "до урока: %s", (t - prev.e) * 100 / (nx.s - prev.e), home, names(sl.drop(ni + 1)),
            minOf(ms(today, nx.s) + 1000, nowMs + 60_000)
        )
    }

    /** Карточка целого дня (для свайпа): offset 1 = завтра, -1 = вчера. */
    fun dayCard(today: LocalDate, offset: Int, bells: List<Bell>, lessonsOf: (Int) -> List<Lesson>): WidgetState {
        val d = today.plusDays(offset.toLong())
        val wd = d.dayOfWeek.value - 1
        val label = when (offset) {
            -2 -> "ПОЗАВЧЕРА"
            -1 -> "ВЧЕРА"
            1 -> "ЗАВТРА"
            2 -> "ПОСЛЕЗАВТРА"
            else -> FULL[wd]
        }
        val dateText = "${DAYS[wd]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
        val ls = lessonsOf(wd)
        if (ls.isEmpty()) {
            return WidgetState(Kind.DAY, label, "Выходной", dateText, "", null, "", 100, "", emptyList(), 0L, "Уроки:")
        }
        val slots = ls.mapNotNull { l ->
            bells.firstOrNull { it.n == l.n }?.let { Slot(l, it.start * 60, it.end * 60) }
        }
        val timeText = if (slots.isEmpty()) "" else "${fmtSec(slots.first().s)} – ${fmtSec(slots.last().e)}"
        val home = if (slots.isEmpty()) "" else "Домой: ${fmtSec(slots.last().e)}"
        val n = ls.size
        val word = when {
            n % 100 in 11..14 -> "уроков"
            n % 10 == 1 -> "урок"
            n % 10 in 2..4 -> "урока"
            else -> "уроков"
        }
        val lines = ls.map { "${it.n}. ${it.subject}" + if (it.room.isEmpty()) "" else " ${it.room}" }
        return WidgetState(Kind.DAY, label, "$n $word", dateText, timeText, null, "", 100, home, lines, 0L, "Уроки:")
    }
}
