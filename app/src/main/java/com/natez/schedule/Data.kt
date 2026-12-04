package com.natez.schedule

object Prof {
    const val FM = "fm"
    const val HB = "hb"
}

data class Opt(val subject: String, val room: String = "", val prof: String? = null, val lang: String? = null)

data class Lesson(val n: Int, val subject: String, val room: String)

/** Расписание 10В. Индекс дня: 0 = Пн ... 4 = Пт. Каждый урок = список вариантов (профиль / язык). */
object Timetable {
    private fun o(s: String, r: String = "", p: String? = null, l: String? = null) = Opt(s, r, p, l)
    private fun fm(s: String, r: String = "") = Opt(s, r, Prof.FM, null)
    private fun hb(s: String, r: String = "") = Opt(s, r, Prof.HB, null)
    private fun lang(en: String, de: String, fr: String) = listOf(
        Opt("Англ. яз.", en, null, "en"),
        Opt("Нем. яз.", de, null, "de"),
        Opt("Франц. яз.", fr, null, "fr")
    )

    val days: List<List<List<Opt>>> = listOf(
        // Понедельник
        listOf(
            listOf(o("Разговоры о важном")),
            listOf(o("Обществознание", "311")),
            listOf(o("География", "306")),
            listOf(hb("Алгебра", "114"), fm("Геометрия", "218")),
            listOf(o("Физкультура")),
            listOf(fm("Физика", "211"), hb("Биология", "313")),
            listOf(fm("Теория вероятности", "218"), hb("Алгебра", "114")),
            lang("321", "308", "219")
        ),
        // Вторник
        listOf(
            listOf(fm("Алгебра"), hb("Геометрия")),
            listOf(fm("Алгебра"), hb("Физика")),
            listOf(fm("Информатика"), hb("Химия")),
            listOf(fm("Физика"), hb("Химия")),
            listOf(o("История")),
            listOf(o("История")),
            listOf(hb("Биология"))
        ),
        // Среда
        listOf(
            listOf(o("Обществознание", "311")),
            listOf(o("Индивидуальный проект", "211")),
            listOf(fm("Алгебра", "218"), hb("Алгебра", "114")),
            listOf(fm("Физика", "211"), hb("Биология", "315")),
            listOf(o("Русский язык", "319")),
            listOf(o("Литература", "319")),
            lang("321", "308", "219")
        ),
        // Четверг
        listOf(
            listOf(fm("Геометрия", "218"), hb("Геометрия", "114")),
            listOf(fm("Геометрия", "218"), hb("Физика", "102")),
            listOf(o("Литература", "319")),
            listOf(o("Литература", "319")),
            listOf(fm("Химия", "306"), hb("Химия", "313")),
            listOf(fm("Физика", "211"), hb("Химия", "313")),
            listOf(fm("Биология", "315"))
        ),
        // Пятница
        listOf(
            lang("108", "308", "324"),
            listOf(fm("Алгебра", "218"), hb("Алгебра", "114")),
            listOf(o("Физкультура")),
            listOf(fm("Физика", "211"), hb("Биология", "325")),
            listOf(o("Русский язык", "319")),
            listOf(o("Информатика", "219")),
            listOf(o("ОБЖ", "303"))
        )
    )

    /** Реальные уроки дня для выбранного профиля и языка (пустые слоты пропускаются). */
    fun lessonsFor(days: List<List<List<Opt>>>, dayIdx: Int, prof: String, lang: String): List<Lesson> {
        if (dayIdx !in days.indices) return emptyList()
        return days[dayIdx].mapIndexedNotNull { i, opts ->
            opts.firstOrNull { (it.prof == null || it.prof == prof) && (it.lang == null || it.lang == lang) }
                ?.let { Lesson(i + 1, it.subject, it.room) }
        }
    }

    private val ROOM_RE = Regex("""^\d{1,4}[A-Za-zА-Яа-я]?$""")

    private fun profTag(p: String?): String? = when (p) {
        Prof.FM -> "фм"
        Prof.HB -> "хб"
        else -> null
    }

    private fun langTag(l: String?): String? = when (l) {
        "en" -> "анг"
        "de" -> "нем"
        "fr" -> "фр"
        else -> null
    }

    /** День -> текст, по строке на урок: "4: хб Алгебра 114 ; фм Геометрия 218". */
    fun dayToText(day: List<List<Opt>>): String =
        day.mapIndexedNotNull { i, opts ->
            if (opts.isEmpty()) null
            else "${i + 1}: " + opts.joinToString(" ; ") { o ->
                listOfNotNull(profTag(o.prof), langTag(o.lang), o.subject, if (o.room.isEmpty()) null else o.room)
                    .joinToString(" ")
            }
        }.joinToString("\n")

    /** Текст -> день. Возвращает (день, null) или (null, сообщение об ошибке). */
    fun parseDay(text: String): Pair<List<List<Opt>>?, String?> {
        val byN = sortedMapOf<Int, MutableList<Opt>>()
        var lineNo = 0
        for (raw in text.lines()) {
            lineNo++
            val line = raw.trim()
            if (line.isEmpty()) continue
            val colon = line.indexOf(':')
            if (colon <= 0) return null to "строка $lineNo: нужен формат «1: Предмет кабинет»"
            val n = line.substring(0, colon).trim().toIntOrNull()
                ?: return null to "строка $lineNo: перед двоеточием должен быть номер урока"
            if (n !in 1..15) return null to "строка $lineNo: номер урока от 1 до 15"
            val list = byN.getOrPut(n) { mutableListOf() }
            val rest = line.substring(colon + 1).trim()
            if (rest.isEmpty() || rest == "-") continue
            for (part in rest.split(';')) {
                val toks = part.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.toMutableList()
                if (toks.isEmpty()) continue
                var prof: String? = null
                var lang: String? = null
                while (toks.isNotEmpty()) {
                    val t = toks.first().lowercase()
                    when (t) {
                        "фм" -> prof = Prof.FM
                        "хб" -> prof = Prof.HB
                        "анг" -> lang = "en"
                        "нем" -> lang = "de"
                        "фр" -> lang = "fr"
                        else -> break
                    }
                    toks.removeAt(0)
                }
                var room = ""
                if (toks.size > 1 && ROOM_RE.matches(toks.last())) {
                    room = toks.removeAt(toks.size - 1)
                }
                val subject = toks.joinToString(" ")
                if (subject.isEmpty()) return null to "строка $lineNo: нет названия предмета"
                list.add(Opt(subject, room, prof, lang))
            }
        }
        if (byN.isEmpty()) return emptyList<List<Opt>>() to null
        val max = byN.lastKey()
        return (1..max).map { byN[it]?.toList() ?: emptyList() } to null
    }
}
