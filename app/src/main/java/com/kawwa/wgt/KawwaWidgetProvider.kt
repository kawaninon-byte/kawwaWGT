package com.kawwa.wgt

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

/**
 * Нативный виджет kawwaWGT (4×2, Liquid Glass).
 * - Автоматически читает отредактированные уроки и звонки из ScheduleStorage.
 * - Клик по текущему предмету открывает редактор kawwaWGT.
 * - Кнопка «🔔 Звонки» показывает полное расписание звонков прямо в виджете.
 */
class KawwaWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_SELECT_DAY = "com.kawwa.wgt.ACTION_SELECT_DAY"
        const val ACTION_REFRESH = "com.kawwa.wgt.ACTION_REFRESH"
        const val ACTION_AUTO_UPDATE = "com.kawwa.wgt.ACTION_AUTO_UPDATE"
        const val ACTION_TOGGLE_BELLS = "com.kawwa.wgt.ACTION_TOGGLE_BELLS"
        const val EXTRA_DAY = "extra_day"
        private const val PREFS_NAME = "kawwa_widget_ui_prefs"
        private const val KEY_SELECTED_DAY = "selected_day"
        private const val KEY_SHOW_BELLS = "show_bells"

        private val ROW_BOX_IDS = intArrayOf(
            R.id.row_box_1, R.id.row_box_2, R.id.row_box_3, R.id.row_box_4,
            R.id.row_box_5, R.id.row_box_6, R.id.row_box_7
        )
        private val ROW_NUM_IDS = intArrayOf(
            R.id.row_num_1, R.id.row_num_2, R.id.row_num_3, R.id.row_num_4,
            R.id.row_num_5, R.id.row_num_6, R.id.row_num_7
        )
        private val ROW_NAME_IDS = intArrayOf(
            R.id.row_name_1, R.id.row_name_2, R.id.row_name_3, R.id.row_name_4,
            R.id.row_name_5, R.id.row_name_6, R.id.row_name_7
        )
        private val ROW_CAB_IDS = intArrayOf(
            R.id.row_cab_1, R.id.row_cab_2, R.id.row_cab_3, R.id.row_cab_4,
            R.id.row_cab_5, R.id.row_cab_6, R.id.row_cab_7
        )
        private val ROW_TIME_IDS = intArrayOf(
            R.id.row_time_1, R.id.row_time_2, R.id.row_time_3, R.id.row_time_4,
            R.id.row_time_5, R.id.row_time_6, R.id.row_time_7
        )

        private val TAB_IDS = mapOf(
            1 to R.id.tab_mon, 2 to R.id.tab_tue, 3 to R.id.tab_wed,
            4 to R.id.tab_thu, 5 to R.id.tab_fri, 6 to R.id.tab_sat, 0 to R.id.tab_sun
        )

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, KawwaWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                for (id in ids) updateWidget(context, manager, id)
                scheduleNextUpdate(context)
            }
        }

        fun scheduleNextUpdate(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, KawwaWidgetProvider::class.java).apply { action = ACTION_AUTO_UPDATE }
            val pi = PendingIntent.getBroadcast(
                context, 999, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val now = System.currentTimeMillis()
            val nextMinute = ((now / 60_000L) + 1L) * 60_000L + 500L
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, nextMinute, pi)
            } catch (_: SecurityException) {
                alarmManager.set(AlarmManager.RTC, nextMinute, pi)
            }
        }

        fun cancelScheduledUpdates(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, KawwaWidgetProvider::class.java).apply { action = ACTION_AUTO_UPDATE }
            val pi = PendingIntent.getBroadcast(
                context, 999, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }

        fun updateWidget(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_kawwa_4x2)
            val cal = Calendar.getInstance()
            val today = calendarDayToAppDay(cal.get(Calendar.DAY_OF_WEEK))
            val nowSec = cal.get(Calendar.HOUR_OF_DAY) * 3600 +
                cal.get(Calendar.MINUTE) * 60 +
                cal.get(Calendar.SECOND)

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val selectedDay = prefs.getInt(KEY_SELECTED_DAY, today)
            val showBells = prefs.getBoolean(KEY_SHOW_BELLS, false)

            val bells = ScheduleStorage.getBells(context)

            // Клик по кнопке ↻ обновляет виджет
            val refreshPi = PendingIntent.getBroadcast(
                context, 100,
                Intent(context, KawwaWidgetProvider::class.java).apply { action = ACTION_REFRESH },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_refresh, refreshPi)

            // Клик по названию урока открывает приложение kawwaWGT (редактор)
            val openAppPi = PendingIntent.getActivity(
                context, 120,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.tv_subject, openAppPi)

            // Клик по мини-виджету «🔔 Звонки»
            val bellsPi = PendingIntent.getBroadcast(
                context, 150,
                Intent(context, KawwaWidgetProvider::class.java).apply { action = ACTION_TOGGLE_BELLS },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_bells, bellsPi)
            if (showBells) {
                views.setInt(R.id.btn_bells, "setBackgroundResource", R.drawable.mini_bells_btn_active_bg)
                views.setTextViewText(R.id.btn_bells, "🔔 Звонки  ✕")
                views.setTextColor(R.id.btn_bells, Color.parseColor("#062E6F"))
            } else {
                views.setInt(R.id.btn_bells, "setBackgroundResource", R.drawable.mini_bells_btn_bg)
                views.setTextViewText(R.id.btn_bells, "🔔 Звонки  ▸")
                views.setTextColor(R.id.btn_bells, Color.parseColor("#E0F2FE"))
            }

            // Вкладки дней недели (Пн–Вс)
            for ((dayKey, tabId) in TAB_IDS) {
                val dayPi = PendingIntent.getBroadcast(
                    context, 200 + dayKey,
                    Intent(context, KawwaWidgetProvider::class.java).apply {
                        action = ACTION_SELECT_DAY
                        putExtra(EXTRA_DAY, dayKey)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(tabId, dayPi)

                if (!showBells && dayKey == selectedDay) {
                    views.setInt(tabId, "setBackgroundResource", R.drawable.tab_active_bg)
                    views.setTextColor(tabId, Color.parseColor("#062E6F"))
                } else {
                    views.setInt(tabId, "setBackgroundResource", R.drawable.ripple_tab)
                    views.setTextColor(tabId, if (dayKey == today) Color.parseColor("#A8C7FA") else Color.parseColor("#B8C0CC"))
                }
            }

            // Левая карточка: текущий урок / перемена / таймер
            val todayLessons = ScheduleStorage.getLessonsForDay(context, today)
            var activeLessonNum = -1

            if (todayLessons.isEmpty()) {
                views.setTextViewText(R.id.tv_status, "● ВЫХОДНОЙ")
                views.setTextColor(R.id.tv_status, Color.parseColor("#A5B4FC"))
                views.setTextViewText(R.id.tv_subject, "Уроков нет")
                views.setTextViewText(R.id.tv_room, "Отдых")
                views.setViewVisibility(R.id.chrono_timer, View.GONE)
                views.setViewVisibility(R.id.tv_timer_fallback, View.VISIBLE)
                views.setTextViewText(R.id.tv_timer_fallback, "Отличный день")
                views.setProgressBar(R.id.pb_lesson, 100, 100, false)
            } else {
                var found = false
                for (i in todayLessons.indices) {
                    val lesson = todayLessons[i]
                    val bell = bells[lesson.num] ?: continue
                    val startSec = ScheduleStorage.toMinutes(bell.start) * 60
                    val endSec = ScheduleStorage.toMinutes(bell.end) * 60

                    if (nowSec in startSec until endSec) {
                        found = true
                        activeLessonNum = lesson.num
                        val leftMs = (endSec - nowSec) * 1000L
                        val progress = ((nowSec - startSec) * 100) / maxOf(1, endSec - startSec)

                        views.setTextViewText(R.id.tv_status, "● ИДЁТ ${lesson.num} УРОК")
                        views.setTextColor(R.id.tv_status, Color.parseColor("#34D399"))
                        views.setTextViewText(R.id.tv_subject, lesson.name)
                        views.setTextViewText(R.id.tv_room, if (lesson.room.isNotEmpty()) "Каб. ${lesson.room} • ${bell.start}" else "${bell.start}–${bell.end}")

                        views.setViewVisibility(R.id.tv_timer_fallback, View.GONE)
                        views.setViewVisibility(R.id.chrono_timer, View.VISIBLE)
                        views.setChronometerCountDown(R.id.chrono_timer, true)
                        views.setChronometer(R.id.chrono_timer, SystemClock.elapsedRealtime() + leftMs, "До звонка %s", true)
                        views.setProgressBar(R.id.pb_lesson, 100, progress, false)
                        break
                    } else if (nowSec < startSec) {
                        found = true
                        activeLessonNum = lesson.num
                        val leftMs = (startSec - nowSec) * 1000L
                        val prevEndSec = if (i > 0) {
                            val prevBell = bells[todayLessons[i - 1].num]
                            if (prevBell != null) ScheduleStorage.toMinutes(prevBell.end) * 60 else startSec - 1800
                        } else startSec - 1800
                        val progress = (((nowSec - prevEndSec) * 100) / maxOf(60, startSec - prevEndSec)).coerceIn(0, 100)

                        views.setTextViewText(R.id.tv_status, if (i == 0) "● КО ${lesson.num}-МУ УРОКУ" else "● ПЕРЕМЕНА → ${lesson.num}")
                        views.setTextColor(R.id.tv_status, Color.parseColor("#FBBF24"))
                        views.setTextViewText(R.id.tv_subject, lesson.name)
                        views.setTextViewText(R.id.tv_room, if (lesson.room.isNotEmpty()) "Каб. ${lesson.room} • в ${bell.start}" else "Начало в ${bell.start}")

                        views.setViewVisibility(R.id.tv_timer_fallback, View.GONE)
                        views.setViewVisibility(R.id.chrono_timer, View.VISIBLE)
                        views.setChronometerCountDown(R.id.chrono_timer, true)
                        views.setChronometer(R.id.chrono_timer, SystemClock.elapsedRealtime() + leftMs, "Через %s", true)
                        views.setProgressBar(R.id.pb_lesson, 100, progress, false)
                        break
                    }
                }
                if (!found) {
                    views.setTextViewText(R.id.tv_status, "● ЗАВЕРШЕНО")
                    views.setTextColor(R.id.tv_status, Color.parseColor("#A8C7FA"))
                    views.setTextViewText(R.id.tv_subject, "Уроки окончены")
                    views.setTextViewText(R.id.tv_room, "Домой")
                    views.setViewVisibility(R.id.chrono_timer, View.GONE)
                    views.setViewVisibility(R.id.tv_timer_fallback, View.VISIBLE)
                    views.setTextViewText(R.id.tv_timer_fallback, "Хорошего отдыха")
                    views.setProgressBar(R.id.pb_lesson, 100, 100, false)
                }
            }

            // Правая колонка: звонки или уроки выбранного дня
            if (showBells) {
                views.setViewVisibility(R.id.tv_holiday, View.GONE)
                for (i in ROW_BOX_IDS.indices) {
                    val lessonNum = i + 1
                    val bell = bells[lessonNum]
                    if (bell != null) {
                        val isCurrent = (lessonNum == activeLessonNum)
                        views.setViewVisibility(ROW_BOX_IDS[i], View.VISIBLE)
                        views.setInt(ROW_BOX_IDS[i], "setBackgroundResource", if (isCurrent) R.drawable.lesson_item_active_bg else R.drawable.lesson_item_bg)
                        views.setTextViewText(ROW_NUM_IDS[i], "$lessonNum")
                        views.setTextColor(ROW_NUM_IDS[i], if (isCurrent) Color.WHITE else Color.parseColor("#A8C7FA"))
                        views.setTextViewText(ROW_NAME_IDS[i], "$lessonNum урок")
                        views.setTextColor(ROW_NAME_IDS[i], Color.WHITE)
                        views.setViewVisibility(ROW_CAB_IDS[i], View.GONE)
                        views.setTextViewText(ROW_TIME_IDS[i], "${bell.start}–${bell.end}")
                        views.setTextColor(ROW_TIME_IDS[i], if (isCurrent) Color.WHITE else Color.parseColor("#D3E3FD"))
                    } else {
                        views.setViewVisibility(ROW_BOX_IDS[i], View.GONE)
                    }
                }
            } else {
                val viewLessons = ScheduleStorage.getLessonsForDay(context, selectedDay)
                if (viewLessons.isEmpty()) {
                    views.setViewVisibility(R.id.tv_holiday, View.VISIBLE)
                    for (boxId in ROW_BOX_IDS) views.setViewVisibility(boxId, View.GONE)
                } else {
                    views.setViewVisibility(R.id.tv_holiday, View.GONE)
                    for (i in ROW_BOX_IDS.indices) {
                        if (i < viewLessons.size) {
                            val item = viewLessons[i]
                            val bell = bells[item.num]
                            val isCurrent = (selectedDay == today && item.num == activeLessonNum)

                            views.setViewVisibility(ROW_BOX_IDS[i], View.VISIBLE)
                            views.setInt(ROW_BOX_IDS[i], "setBackgroundResource", if (isCurrent) R.drawable.lesson_item_active_bg else R.drawable.lesson_item_bg)
                            views.setTextViewText(ROW_NUM_IDS[i], "${item.num}")
                            views.setTextColor(ROW_NUM_IDS[i], if (isCurrent) Color.parseColor("#A8C7FA") else Color.parseColor("#9AA4B2"))
                            views.setTextViewText(ROW_NAME_IDS[i], item.name)
                            views.setTextColor(ROW_NAME_IDS[i], if (isCurrent) Color.WHITE else Color.parseColor("#F1F5F9"))

                            if (item.room.isNotEmpty()) {
                                views.setViewVisibility(ROW_CAB_IDS[i], View.VISIBLE)
                                views.setTextViewText(ROW_CAB_IDS[i], item.room)
                            } else {
                                views.setViewVisibility(ROW_CAB_IDS[i], View.GONE)
                            }
                            views.setTextViewText(ROW_TIME_IDS[i], bell?.start ?: "")
                            views.setTextColor(ROW_TIME_IDS[i], if (isCurrent) Color.parseColor("#D3E3FD") else Color.parseColor("#B0B8C5"))
                        } else {
                            views.setViewVisibility(ROW_BOX_IDS[i], View.GONE)
                        }
                    }
                }
            }

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun calendarDayToAppDay(calDay: Int): Int = when (calDay) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 0
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNextUpdate(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelScheduledUpdates(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id)
        scheduleNextUpdate(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_SELECT_DAY -> {
                val day = intent.getIntExtra(EXTRA_DAY, 1)
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putInt(KEY_SELECTED_DAY, day).putBoolean(KEY_SHOW_BELLS, false).apply()
                updateAllWidgets(context)
            }
            ACTION_TOGGLE_BELLS -> {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putBoolean(KEY_SHOW_BELLS, !prefs.getBoolean(KEY_SHOW_BELLS, false)).apply()
                updateAllWidgets(context)
            }
            ACTION_REFRESH,
            ACTION_AUTO_UPDATE,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> updateAllWidgets(context)
        }
    }
}
