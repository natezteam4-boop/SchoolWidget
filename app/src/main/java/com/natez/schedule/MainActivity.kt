package com.natez.schedule

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val profValues = listOf(Prof.FM, Prof.HB)
    private val profNames = listOf("Физ-мат (ф/м)", "Хим-био (х/б)")
    private val langValues = listOf("en", "de", "fr")
    private val langNames = listOf("Английский", "Немецкий", "Французский")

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

        root.addView(title("Профиль"))
        val rgProf = radios(profNames, profValues.indexOf(Prefs.profile(this)).coerceAtLeast(0))
        root.addView(rgProf)

        root.addView(title("Иностранный язык"))
        val rgLang = radios(langNames, langValues.indexOf(Prefs.lang(this)).coerceAtLeast(0))
        root.addView(rgLang)

        root.addView(title("Звонки"))
        root.addView(TextView(this).apply {
            text = "По строке на урок: номер, начало-конец. Пример: 5 12:25-13:10"
            textSize = 13f
        })
        val et = EditText(this).apply {
            setText(Prefs.bellsText(this@MainActivity))
            typeface = Typeface.MONOSPACE
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 8
            gravity = android.view.Gravity.TOP
        }
        root.addView(et)

        root.addView(Button(this).apply {
            text = "Сохранить"
            setOnClickListener {
                val text = et.text.toString()
                if (Logic.parseBells(text) == null) {
                    Toast.makeText(this@MainActivity, "Неверный формат звонков. Пример: 1 08:30-09:15", Toast.LENGTH_LONG).show()
                } else {
                    Prefs.save(
                        this@MainActivity,
                        profValues[checkedIndex(rgProf)],
                        langValues[checkedIndex(rgLang)],
                        text
                    )
                    ScheduleWidget.refresh(this@MainActivity)
                    Toast.makeText(this@MainActivity, "Сохранено", Toast.LENGTH_SHORT).show()
                }
            }
        })

        root.addView(title("Как поставить виджет"))
        root.addView(TextView(this).apply {
            text = "Долгий тап по рабочему столу → Виджеты → Расписание. На Xiaomi/MIUI открой настройки приложения и включи Автозапуск и «Нет ограничений» для батареи, иначе виджет может зависать."
            textSize = 13f
        })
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
