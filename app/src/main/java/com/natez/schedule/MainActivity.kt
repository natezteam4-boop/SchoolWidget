package com.natez.schedule

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val profValues = listOf(Prof.FM, Prof.HB)
    private val profNames = listOf("Физ-мат (ф/м)", "Хим-био (х/б)")
    private val langValues = listOf("en", "de", "fr")
    private val langNames = listOf("Английский", "Немецкий", "Французский")
    private val dayNames = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun title(t: String) = TextView(this).apply {
            text = t
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, pad, 0, pad / 2)
        }

        fun hint(t: String) = TextView(this).apply {
            text = t
            textSize = 13f
        }

        fun radios(names: List<String>, checked: Int): RadioGroup {
            val g = RadioGroup(this)
            names.forEachIndexed { i, n ->
                g.addView(RadioButton(this).apply {
                    text = n
                    id = View.generateViewId()
                    isChecked = i == checked
                })
            }
            return g
        }

        fun checkedIndex(g: RadioGroup): Int {
            val v = g.findViewById<View>(g.checkedRadioButtonId) ?: return 0
            return g.indexOfChild(v).coerceAtLeast(0)
        }

        fun editor(initial: String, lines: Int) = EditText(this).apply {
            setText(initial)
            typeface = Typeface.MONOSPACE
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = lines
            gravity = Gravity.TOP
        }

        // --- Профиль и язык
        root.addView(title("Профиль"))
        val rgProf = radios(profNames, profValues.indexOf(Prefs.profile(this)).coerceAtLeast(0))
        root.addView(rgProf)

        root.addView(title("Иностранный язык"))
        val rgLang = radios(langNames, langValues.indexOf(Prefs.lang(this)).coerceAtLeast(0))
        root.addView(rgLang)

        // --- Звонки
        root.addView(title("Звонки"))
        root.addView(hint("По строке на урок: номер, начало-конец. Пример: 5 12:25-13:10"))
        val etBells = editor(Prefs.bellsText(this), 8)
        root.addView(etBells)

        // --- Расписание уроков
        root.addView(title("Расписание уроков"))
        root.addView(
            hint(
                "Одна строка = один урок: «номер: предмет кабинет». Разные варианты на одном уроке через «;». " +
                    "Метки: фм, хб (профиль), анг, нем, фр (язык). Без метки урок для всех.\n" +
                    "Пример:\n4: хб Алгебра 114 ; фм Геометрия 218\n8: анг Англ. яз. 321 ; нем Нем. яз. 308"
            )
        )

        val dayTexts = Array(Prefs.DAYS_COUNT) { Prefs.dayText(this, it) }
        var cur = 0
        val etDay = editor(dayTexts[0], 10)
        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, dayNames)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                dayTexts[cur] = etDay.text.toString()
                cur = pos
                etDay.setText(dayTexts[pos])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        root.addView(spinner)
        root.addView(etDay)

        // --- Сохранить
        root.addView(Button(this).apply {
            text = "Сохранить всё"
            setOnClickListener {
                if (Logic.parseBells(etBells.text.toString()) == null) {
                    Toast.makeText(this@MainActivity, "Неверный формат звонков. Пример: 1 08:30-09:15", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                dayTexts[cur] = etDay.text.toString()
                for (i in dayTexts.indices) {
                    val err = Timetable.parseDay(dayTexts[i]).second
                    if (err != null) {
                        Toast.makeText(this@MainActivity, "${dayNames[i]}: $err", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                }
                Prefs.save(
                    this@MainActivity,
                    profValues[checkedIndex(rgProf)],
                    langValues[checkedIndex(rgLang)],
                    etBells.text.toString()
                )
                Prefs.saveDays(this@MainActivity, dayTexts.toList())
                ScheduleWidget.refresh(this@MainActivity)
                Toast.makeText(this@MainActivity, "Сохранено", Toast.LENGTH_SHORT).show()
            }
        })

        // --- Сброс расписания
        root.addView(Button(this).apply {
            text = "Сбросить уроки к стандартным (10В)"
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setMessage("Вернуть расписание уроков к стандартному? Твои правки уроков пропадут.")
                    .setPositiveButton("Сбросить") { _, _ ->
                        Prefs.resetDays(this@MainActivity)
                        for (i in dayTexts.indices) dayTexts[i] = Prefs.dayText(this@MainActivity, i)
                        etDay.setText(dayTexts[cur])
                        ScheduleWidget.refresh(this@MainActivity)
                        Toast.makeText(this@MainActivity, "Сброшено", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Отмена", null)
                    .show()
            }
        })

        // --- Помощь
        root.addView(title("Как поставить виджет"))
        root.addView(
            hint(
                "Долгий тап по рабочему столу → Виджеты → Расписание. На Xiaomi/MIUI открой настройки приложения " +
                    "и включи Автозапуск и «Нет ограничений» для батареи, иначе виджет может зависать."
            )
        )
        root.addView(Button(this).apply {
            text = "Настройки приложения"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                )
            }
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }
}
