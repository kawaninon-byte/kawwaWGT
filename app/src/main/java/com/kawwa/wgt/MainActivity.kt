package com.kawwa.wgt

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.transition.TransitionManager
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

/**
 * Главный экран kawwaWGT:
 * - Редактирование, добавление и удаление уроков по дням недели.
 * - Редактор расписания звонков (1–7 уроки).
 * - Плавные анимации переключения дней, появления карточек и нажатий.
 * - Мгновенная синхронизация всех изменений с виджетом 4×2.
 */
class MainActivity : AppCompatActivity() {

    private var selectedDay: Int = 1
    private lateinit var tabsContainer: LinearLayout
    private lateinit var lessonsContainer: LinearLayout
    private lateinit var tvDayHeader: TextView

    private val dayTabs = listOf(
        1 to "Пн", 2 to "Вт", 3 to "Ср", 4 to "Чт", 5 to "Пт", 6 to "Сб", 0 to "Вс"
    )
    private val fullDayNames = mapOf(
        1 to "Понедельник", 2 to "Вторник", 3 to "Среда",
        4 to "Четверг", 5 to "Пятница", 6 to "Суббота", 0 to "Воскресенье"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        selectedDay = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 0
        }

        tabsContainer = findViewById(R.id.tabs_container)
        lessonsContainer = findViewById(R.id.lessons_container)
        tvDayHeader = findViewById(R.id.tv_day_header)

        val btnPin = findViewById<Button>(R.id.btn_pin_widget)
        val btnBells = findViewById<Button>(R.id.btn_edit_bells)
        val btnAdd = findViewById<Button>(R.id.btn_add_lesson)
        val btnReset = findViewById<TextView>(R.id.btn_reset_schedule)

        btnPin.setOnClickListener { view ->
            animateBounce(view)
            pinWidgetToHomeScreen()
        }

        btnBells.setOnClickListener { view ->
            animateBounce(view)
            showBellsEditorDialog()
        }

        btnAdd.setOnClickListener { view ->
            animateBounce(view)
            showLessonEditorDialog(null)
        }

        btnReset.setOnClickListener { view ->
            animateBounce(view)
            AlertDialog.Builder(this)
                .setTitle("Сбросить расписание?")
                .setMessage("Все уроки и звонки вернутся к исходному расписанию класса «М и И».")
                .setPositiveButton("Сбросить") { _, _ ->
                    ScheduleStorage.resetToDefault(this)
                    renderDayTabs()
                    renderLessons(animated = true)
                    Toast.makeText(this, "Расписание сброшено", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        renderDayTabs()
        renderLessons(animated = true)
    }

    private fun animateBounce(view: View) {
        view.animate()
            .scaleX(0.94f).scaleY(0.94f).setDuration(80)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }.start()
    }

    private fun renderDayTabs() {
        tabsContainer.removeAllViews()
        for ((dayKey, label) in dayTabs) {
            val tv = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                textSize = 12f
                setPadding(0, dp(9), 0, dp(9))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
                if (dayKey == selectedDay) {
                    setBackgroundResource(R.drawable.tab_active_bg)
                    setTextColor(Color.parseColor("#062E6F"))
                    paint.isFakeBoldText = true
                } else {
                    setBackgroundResource(R.drawable.ripple_tab)
                    setTextColor(Color.parseColor("#B8C0CC"))
                }
                setOnClickListener {
                    if (selectedDay != dayKey) {
                        selectedDay = dayKey
                        TransitionManager.beginDelayedTransition(tabsContainer)
                        renderDayTabs()
                        renderLessons(animated = true)
                    }
                }
            }
            tabsContainer.addView(tv)
        }
    }

    private fun renderLessons(animated: Boolean) {
        tvDayHeader.text = "${fullDayNames[selectedDay] ?: ""} • нажмите на урок для правки"
        lessonsContainer.removeAllViews()

        val lessons = ScheduleStorage.getLessonsForDay(this, selectedDay)
        val bells = ScheduleStorage.getBells(this)

        if (lessons.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "🌿 Уроков нет\nНажмите «+ Добавить урок», чтобы добавить занятие"
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                setPadding(dp(16), dp(36), dp(16), dp(36))
                setBackgroundResource(R.drawable.card_bg)
            }
            lessonsContainer.addView(emptyTv)
            if (animated) {
                emptyTv.alpha = 0f
                emptyTv.animate().alpha(1f).setDuration(260).start()
            }
            return
        }

        lessons.forEachIndexed { index, lesson ->
            val bell = bells[lesson.num]
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.lesson_item_bg)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8)
                }
                setOnClickListener { v ->
                    animateBounce(v)
                    showLessonEditorDialog(index)
                }
            }

            val numView = TextView(this).apply {
                text = "${lesson.num}"
                textSize = 15f
                setTextColor(Color.parseColor("#A8C7FA"))
                paint.isFakeBoldText = true
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(28), LinearLayout.LayoutParams.WRAP_CONTENT)
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(8)
                }
            }

            val nameView = TextView(this).apply {
                text = lesson.name
                textSize = 15f
                setTextColor(Color.WHITE)
                paint.isFakeBoldText = true
            }

            val timeText = if (bell != null) "${bell.start} – ${bell.end}" else "Без звонка"
            val roomText = if (lesson.room.isNotEmpty()) "Каб. ${lesson.room}  •  " else ""
            val metaView = TextView(this).apply {
                text = "$roomText$timeText"
                textSize = 11.5f
                setTextColor(Color.parseColor("#94A3B8"))
            }

            infoCol.addView(nameView)
            infoCol.addView(metaView)

            val editHint = TextView(this).apply {
                text = "✎"
                textSize = 15f
                setTextColor(Color.parseColor("#A8C7FA"))
                setPadding(dp(8), 0, 0, 0)
            }

            card.addView(numView)
            card.addView(infoCol)
            card.addView(editHint)
            lessonsContainer.addView(card)

            if (animated) {
                card.alpha = 0f
                card.translationY = dp(18).toFloat()
                card.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay((index * 38).toLong())
                    .setDuration(260)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
    }

    private fun showLessonEditorDialog(editIndex: Int?) {
        val currentList = ScheduleStorage.getLessonsForDay(this, selectedDay).toMutableList()
        val existing = if (editIndex != null && editIndex in currentList.indices) currentList[editIndex] else null

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(4))
        }

        val etNum = EditText(this).apply {
            hint = "Номер урока (1–7)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText((existing?.num ?: ((currentList.maxOfOrNull { it.num } ?: 0) + 1).coerceAtMost(7)).toString())
        }
        val etName = EditText(this).apply {
            hint = "Предмет (например: Алгебра)"
            setText(existing?.name ?: "")
        }
        val etRoom = EditText(this).apply {
            hint = "Кабинет (необязательно)"
            setText(existing?.room ?: "")
        }

        root.addView(etNum)
        root.addView(etName)
        root.addView(etRoom)

        val builder = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Новый урок" else "Изменить урок")
            .setView(root)
            .setPositiveButton("Сохранить") { _, _ ->
                val num = etNum.text.toString().toIntOrNull()?.coerceIn(1, 7) ?: 1
                val name = etName.text.toString().trim().ifEmpty { "Урок $num" }
                val room = etRoom.text.toString().trim()
                val updated = Lesson(num, name, room)

                if (editIndex != null && editIndex in currentList.indices) {
                    currentList[editIndex] = updated
                } else {
                    currentList.add(updated)
                }
                currentList.sortBy { it.num }
                ScheduleStorage.saveLessonsForDay(this, selectedDay, currentList)
                renderLessons(animated = true)
                Toast.makeText(this, "Сохранено и обновлено в виджете!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)

        if (editIndex != null) {
            builder.setNeutralButton("Удалить") { _, _ ->
                currentList.removeAt(editIndex)
                ScheduleStorage.saveLessonsForDay(this, selectedDay, currentList)
                renderLessons(animated = true)
                Toast.makeText(this, "Урок удалён", Toast.LENGTH_SHORT).show()
            }
        }

        builder.show()
    }

    private fun showBellsEditorDialog() {
        val currentBells = ScheduleStorage.getBells(this).toMutableMap()
        val scroll = ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }
        scroll.addView(container)

        val inputs = mutableMapOf<Int, Pair<EditText, EditText>>()

        for (i in 1..7) {
            val bell = currentBells[i] ?: Bell("08:00", "08:45")
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }

            val lbl = TextView(this).apply {
                text = "$i ур."
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(dp(46), LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            val etStart = EditText(this).apply {
                setText(bell.start)
                hint = "08:00"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val dash = TextView(this).apply {
                text = " – "
                textSize = 14f
            }
            val etEnd = EditText(this).apply {
                setText(bell.end)
                hint = "08:45"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            row.addView(lbl)
            row.addView(etStart)
            row.addView(dash)
            row.addView(etEnd)
            container.addView(row)
            inputs[i] = etStart to etEnd
        }

        AlertDialog.Builder(this)
            .setTitle("🔔 Расписание звонков")
            .setView(scroll)
            .setPositiveButton("Сохранить") { _, _ ->
                val newBells = mutableMapOf<Int, Bell>()
                for (i in 1..7) {
                    val (sView, eView) = inputs[i]!!
                    val s = normalizeTime(sView.text.toString(), currentBells[i]?.start ?: "08:00")
                    val e = normalizeTime(eView.text.toString(), currentBells[i]?.end ?: "08:45")
                    newBells[i] = Bell(s, e)
                }
                ScheduleStorage.saveBells(this, newBells)
                renderLessons(animated = false)
                Toast.makeText(this, "Звонки обновлены!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun normalizeTime(raw: String, fallback: String): String {
        val cleaned = raw.trim().replace('.', ':')
        val parts = cleaned.split(":")
        if (parts.size != 2) return fallback
        val h = parts[0].toIntOrNull() ?: return fallback
        val m = parts[1].toIntOrNull() ?: return fallback
        if (h !in 0..23 || m !in 0..59) return fallback
        return String.format("%02d:%02d", h, m)
    }

    private fun pinWidgetToHomeScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(AppWidgetManager::class.java)
            val provider = ComponentName(this, KawwaWidgetProvider::class.java)
            if (manager != null && manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(provider, null, null)
            } else {
                Toast.makeText(this, "Добавьте kawwaWGT через меню виджетов рабочего стола", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Удерживайте экран → Виджеты → kawwaWGT", Toast.LENGTH_LONG).show()
        }
        KawwaWidgetProvider.updateAllWidgets(this)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
