package com.kawwa.wgt

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Bell(val start: String, val end: String)
data class Lesson(val num: Int, val name: String, val room: String = "")

/**
 * Локальное хранилище расписания (SharedPreferences + JSON).
 * Позволяет редактировать уроки и звонки внутри приложения kawwaWGT
 * и мгновенно обновлять виджет 4×2.
 */
object ScheduleStorage {
    private const val PREFS = "kawwa_wgt_storage"
    private const val KEY_BELLS = "bells_json"
    private const val KEY_DAY_PREFIX = "day_lessons_"

    val defaultBells: Map<Int, Bell> = mapOf(
        1 to Bell("08:00", "08:45"),
        2 to Bell("08:55", "09:40"),
        3 to Bell("10:00", "10:45"),
        4 to Bell("11:05", "11:50"),
        5 to Bell("12:10", "12:55"),
        6 to Bell("13:05", "13:50"),
        7 to Bell("14:00", "14:45")
    )

    val defaultSchedule: Map<Int, List<Lesson>> = mapOf(
        1 to listOf(
            Lesson(1, "Разговоры о важном", "21"),
            Lesson(2, "Литература", "19"),
            Lesson(3, "ВиС", "15"),
            Lesson(4, "Физика (Б)", "22"),
            Lesson(5, "Англ. язык", "10"),
            Lesson(6, "Литература (э/к)"),
            Lesson(7, "Физкультура")
        ),
        2 to listOf(
            Lesson(1, "Программирование"),
            Lesson(2, "Обществ-е", "18"),
            Lesson(3, "Геометрия"),
            Lesson(4, "Информатика"),
            Lesson(5, "Русск. язык"),
            Lesson(6, "— (окно)"),
            Lesson(7, "ОБЗР")
        ),
        3 to listOf(
            Lesson(1, "Русск. яз", "20"),
            Lesson(2, "История", "18"),
            Lesson(3, "Англ. язык", "23"),
            Lesson(4, "Литература", "20"),
            Lesson(5, "Алгебра"),
            Lesson(6, "Алгебра")
        ),
        4 to listOf(
            Lesson(2, "Биология (Б)", "14"),
            Lesson(3, "География", "17"),
            Lesson(4, "Обществ-е", "18"),
            Lesson(5, "Геометрия", "15"),
            Lesson(6, "Работа с текстом", "20")
        ),
        5 to listOf(
            Lesson(1, "Химия (Б)", "22"),
            Lesson(2, "История", "18"),
            Lesson(3, "Алгебра", "15"),
            Lesson(4, "Англ. язык", "18"),
            Lesson(5, "ИП", "16"),
            Lesson(6, "Алгебра"),
            Lesson(7, "История (У)")
        ),
        6 to listOf(
            Lesson(1, "Основы пед. и псих."),
            Lesson(2, "Физкультура"),
            Lesson(3, "Геометрия"),
            Lesson(4, "Литер-ра")
        ),
        0 to emptyList()
    )

    fun getBells(context: Context): Map<Int, Bell> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BELLS, null)
            ?: return defaultBells
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<Int, Bell>()
            for (i in 1..7) {
                val b = obj.optJSONObject(i.toString())
                if (b != null) {
                    result[i] = Bell(b.optString("s", "08:00"), b.optString("e", "08:45"))
                } else {
                    result[i] = defaultBells[i]!!
                }
            }
            result
        } catch (_: Exception) {
            defaultBells
        }
    }

    fun saveBells(context: Context, bells: Map<Int, Bell>) {
        val obj = JSONObject()
        for ((k, v) in bells) {
            obj.put(k.toString(), JSONObject().put("s", v.start).put("e", v.end))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_BELLS, obj.toString()).apply()
        KawwaWidgetProvider.updateAllWidgets(context)
    }

    fun getLessonsForDay(context: Context, day: Int): List<Lesson> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DAY_PREFIX + day, null)
            ?: return defaultSchedule[day] ?: emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<Lesson>()
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                list.add(Lesson(item.optInt("n", i + 1), item.optString("t", ""), item.optString("r", "")))
            }
            list.sortedBy { it.num }
        } catch (_: Exception) {
            defaultSchedule[day] ?: emptyList()
        }
    }

    fun saveLessonsForDay(context: Context, day: Int, lessons: List<Lesson>) {
        val arr = JSONArray()
        for (l in lessons.sortedBy { it.num }) {
            arr.put(JSONObject().put("n", l.num).put("t", l.name).put("r", l.room))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_DAY_PREFIX + day, arr.toString()).apply()
        KawwaWidgetProvider.updateAllWidgets(context)
    }

    fun resetToDefault(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        KawwaWidgetProvider.updateAllWidgets(context)
    }

    fun toMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }
}
