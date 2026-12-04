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
    fun lessonsFor(dayIdx: Int, prof: String, lang: String): List<Lesson> {
        if (dayIdx !in days.indices) return emptyList()
        return days[dayIdx].mapIndexedNotNull { i, opts ->
            opts.firstOrNull { (it.prof == null || it.prof == prof) && (it.lang == null || it.lang == lang) }
                ?.let { Lesson(i + 1, it.subject, it.room) }
        }
    }
}
