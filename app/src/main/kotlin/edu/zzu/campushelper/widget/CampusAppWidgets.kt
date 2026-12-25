package edu.zzu.campushelper.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import edu.zzu.campushelper.MainActivity
import edu.zzu.campushelper.R
import edu.zzu.campushelper.core.AppLog
import edu.zzu.campushelper.data.CampusLocalStore
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.ZzuScheduleMeta
import java.time.LocalDate
import java.time.LocalTime

object CampusWidgetUpdater {
  fun refreshAll(context: Context) {
    val appCtx = context.applicationContext
    runCatching {
      val state = CampusLocalStore(appCtx).load()
      val mgr = AppWidgetManager.getInstance(appCtx)

      val scheduleIds = mgr.getAppWidgetIds(ComponentName(appCtx, ScheduleAppWidgetProvider::class.java))
      if (scheduleIds.isNotEmpty()) {
        val views = buildScheduleRemoteViews(appCtx, state)
        scheduleIds.forEach { id -> mgr.updateAppWidget(id, views) }
      }

      val ddlIds = mgr.getAppWidgetIds(ComponentName(appCtx, DdlAppWidgetProvider::class.java))
      if (ddlIds.isNotEmpty()) {
        val views = buildDdlRemoteViews(appCtx, state)
        ddlIds.forEach { id -> mgr.updateAppWidget(id, views) }
      }
    }
  }

  internal fun buildScheduleRemoteViews(
    context: Context,
    state: CampusDataState,
    today: LocalDate = LocalDate.now(),
    nowTime: LocalTime = LocalTime.now(),
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.campus_widget_card)
    val realWeek = ZzuScheduleMeta.computeRealCurrentWeek(state.semesterStartDateIso, today) ?: state.currentWeek
    val dayOfWeek = today.dayOfWeek.value
    val dayLabel = ZzuScheduleMeta.dayLabels.getOrElse(dayOfWeek - 1) { "今天" }

    views.setTextViewText(R.id.widget_title, "郑大今日课表 · $dayLabel")
    views.setTextViewText(R.id.widget_badge, "第${realWeek}周")

    val todayExams = state.exams
      .filter { it.parsedDate() == today }
      .sortedBy { it.startTime }
    val upcomingExams = todayExams.filter {
      val end = it.parsedEndTime()
      end == null || end.isAfter(nowTime)
    }

    val todayCourses = state.courses
      .filter { it.isActiveInWeek(realWeek) && it.dayOfWeek == dayOfWeek }
      .sortedBy { it.startPeriod }

    val upcomingToday = todayCourses.filter {
      ZzuScheduleMeta.slotFor(it.endPeriod).endTime.isAfter(nowTime)
    }

    val displayLines = buildList {
      val examPool = if (upcomingExams.isNotEmpty()) upcomingExams else todayExams
      for (exam in examPool) {
        val place = exam.locationWithSeat().ifBlank { "待定考场" }
        add("[考] ${exam.timeRangeLabel()} ${exam.courseName} @$place")
      }
      val coursePool = if (upcomingToday.isNotEmpty()) upcomingToday else todayCourses
      for ((idx, c) in coursePool.withIndex()) {
        val startStr = ZzuScheduleMeta.periodStartLabel(c.startPeriod)
        val prefix = if (idx == 0 && c in upcomingToday && examPool.isEmpty()) "下节 " else ""
        add("$prefix${c.startPeriod}-${c.endPeriod}节($startStr) ${c.name} @${c.location}")
      }
    }.take(3)

    if (upcomingExams.isNotEmpty()) {
      views.setTextViewText(R.id.widget_badge, "今日${upcomingExams.size}场考")
    }

    if (displayLines.isEmpty()) {
      views.setTextViewText(R.id.widget_row1, "今天没有排课，好好休息或去图书馆充个电吧~")
      views.setTextViewText(R.id.widget_row2, "点击打开郑大助手查看整周课表")
      views.setViewVisibility(R.id.widget_row2, View.VISIBLE)
      views.setViewVisibility(R.id.widget_row3, View.GONE)
    } else {
      val rowIds = listOf(R.id.widget_row1, R.id.widget_row2, R.id.widget_row3)
      for (i in rowIds.indices) {
        val line = displayLines.getOrNull(i)
        if (line == null) {
          views.setViewVisibility(rowIds[i], View.GONE)
        } else {
          views.setTextViewText(rowIds[i], line)
          views.setViewVisibility(rowIds[i], View.VISIBLE)
        }
      }
    }

    views.setOnClickPendingIntent(R.id.widget_root, launchTabPendingIntent(context, tabIndex = 0, requestCode = 700))
    return views
  }

  internal fun buildDdlRemoteViews(
    context: Context,
    state: CampusDataState,
    today: LocalDate = LocalDate.now(),
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.campus_widget_card)
    val active = state.ddls
      .filterNot { it.isDone }
      .sortedWith(compareBy({ it.daysRemaining(today) }, { it.dueMinuteOfDay() }))
    val urgentCount = active.count { it.daysRemaining(today) <= 3L }

    views.setTextViewText(R.id.widget_title, "DDL 倒计时墙")
    views.setTextViewText(
      R.id.widget_badge,
      if (urgentCount > 0) "${urgentCount}项紧急" else "${active.size}项待办",
    )

    if (active.isEmpty()) {
      views.setTextViewText(R.id.widget_row1, "太棒了！当前没有任何待办 DDL")
      views.setTextViewText(R.id.widget_row2, "点击记录新的实验报告、作业或考试")
      views.setViewVisibility(R.id.widget_row2, View.VISIBLE)
      views.setViewVisibility(R.id.widget_row3, View.GONE)
    } else {
      val rowIds = listOf(R.id.widget_row1, R.id.widget_row2, R.id.widget_row3)
      for (i in rowIds.indices) {
        val d = active.getOrNull(i)
        if (d == null) {
          views.setViewVisibility(rowIds[i], View.GONE)
        } else {
          val days = d.daysRemaining(today)
          val time = d.effectiveDueTime()
          val tag = when {
            days < 0L -> "逾期${-days}天"
            days == 0L -> if (time.isNotBlank()) "今天$time" else "今天截止"
            days == 1L -> "明天"
            else -> "剩${days}天"
          }
          val courseTag = if (d.courseName.isNotBlank()) "${d.courseName} · " else ""
          views.setTextViewText(rowIds[i], "[$tag] $courseTag${d.title}")
          views.setViewVisibility(rowIds[i], View.VISIBLE)
        }
      }
    }

    views.setOnClickPendingIntent(R.id.widget_root, launchTabPendingIntent(context, tabIndex = 1, requestCode = 701))
    return views
  }

  private fun launchTabPendingIntent(context: Context, tabIndex: Int, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(MainActivity.EXTRA_OPEN_TAB, tabIndex)
    }
    return PendingIntent.getActivity(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}

class ScheduleAppWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
    AppLog.init(context)
    val state = runCatching { CampusLocalStore(context).load() }.getOrElse { CampusDataState() }
    val views = CampusWidgetUpdater.buildScheduleRemoteViews(context, state)
    appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
  }
}

class DdlAppWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
    AppLog.init(context)
    val state = runCatching { CampusLocalStore(context).load() }.getOrElse { CampusDataState() }
    val views = CampusWidgetUpdater.buildDdlRemoteViews(context, state)
    appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
  }
}
