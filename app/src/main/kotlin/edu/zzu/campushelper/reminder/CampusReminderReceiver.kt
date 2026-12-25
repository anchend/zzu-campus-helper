package edu.zzu.campushelper.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import edu.zzu.campushelper.MainActivity
import edu.zzu.campushelper.R
import edu.zzu.campushelper.core.AppLog
import edu.zzu.campushelper.data.CampusLocalStore
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.ExamItem
import edu.zzu.campushelper.model.ZzuScheduleMeta
import edu.zzu.campushelper.widget.CampusWidgetUpdater
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object CampusReminderScheduler {
  const val ACTION_DDL_DIGEST = "edu.zzu.campushelper.action.DDL_DIGEST"
  const val ACTION_CLASS_REMINDER = "edu.zzu.campushelper.action.CLASS_REMINDER"
  const val ACTION_EXAM_REMINDER = "edu.zzu.campushelper.action.EXAM_REMINDER"

  private const val CHANNEL_DDL = "zzu_ddl_reminders"
  private const val CHANNEL_CLASS = "zzu_class_reminders"
  private const val REQ_DDL_ALARM = 9101
  private const val REQ_CLASS_ALARM = 9102
  private const val REQ_EXAM_ALARM = 9103

  data class UpcomingClassTrigger(
    val course: CourseItem,
    val classStartDateTime: LocalDateTime,
    val remindAt: LocalDateTime,
  )

  data class UpcomingExamTrigger(
    val exam: ExamItem,
    val examStartDateTime: LocalDateTime,
    val remindAt: LocalDateTime,
    val isDayBeforeEve: Boolean,
  )

  fun sync(context: Context, state: CampusDataState) {
    val appCtx = context.applicationContext
    ensureChannels(appCtx)
    val alarmMgr = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

    // 1. Daily 08:30 DDL digest alarm
    val ddlPending = buildBroadcastPendingIntent(appCtx, ACTION_DDL_DIGEST, REQ_DDL_ALARM)
    if (state.ddlReminderEnabled) {
      val now = LocalDateTime.now()
      var nextDigest = LocalDateTime.of(now.toLocalDate(), LocalTime.of(8, 30))
      if (!nextDigest.isAfter(now.plusMinutes(1))) {
        nextDigest = nextDigest.plusDays(1)
      }
      val triggerMillis = nextDigest.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
      alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, ddlPending)
    } else {
      alarmMgr.cancel(ddlPending)
    }

    // 2. 20-minute pre-class reminder alarm
    val classPending = buildBroadcastPendingIntent(appCtx, ACTION_CLASS_REMINDER, REQ_CLASS_ALARM)
    if (state.classReminderEnabled) {
      val nextClass = findNextClassTrigger(state, LocalDateTime.now())
      if (nextClass != null) {
        val triggerMillis = nextClass.remindAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, classPending)
      } else {
        alarmMgr.cancel(classPending)
      }
    } else {
      alarmMgr.cancel(classPending)
    }

    // 3. Exam reminder alarm (eve 20:00 + 1 hour before exam) when reminders are enabled
    val examPending = buildBroadcastPendingIntent(appCtx, ACTION_EXAM_REMINDER, REQ_EXAM_ALARM)
    if (state.classReminderEnabled || state.ddlReminderEnabled) {
      val nextExam = findNextExamTrigger(state, LocalDateTime.now())
      if (nextExam != null) {
        val triggerMillis = nextExam.remindAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, examPending)
      } else {
        alarmMgr.cancel(examPending)
      }
    } else {
      alarmMgr.cancel(examPending)
    }
  }

  internal fun findNextExamTrigger(
    state: CampusDataState,
    now: LocalDateTime,
  ): UpcomingExamTrigger? {
    if (state.exams.isEmpty()) return null
    val triggers = mutableListOf<UpcomingExamTrigger>()
    for (exam in state.exams) {
      val date = exam.parsedDate() ?: continue
      val start = exam.parsedStartTime() ?: continue
      val examStart = LocalDateTime.of(date, start)
      val eveRemind = LocalDateTime.of(date.minusDays(1), LocalTime.of(20, 0))
      val oneHourRemind = examStart.minusHours(1)
      if (eveRemind.isAfter(now.plusSeconds(20))) {
        triggers += UpcomingExamTrigger(exam, examStart, eveRemind, isDayBeforeEve = true)
      }
      if (oneHourRemind.isAfter(now.plusSeconds(20))) {
        triggers += UpcomingExamTrigger(exam, examStart, oneHourRemind, isDayBeforeEve = false)
      }
    }
    return triggers.minByOrNull { it.remindAt }
  }

  internal fun findNextClassTrigger(
    state: CampusDataState,
    now: LocalDateTime,
  ): UpcomingClassTrigger? {
    if (state.courses.isEmpty()) return null
    for (dayOffset in 0L..14L) {
      val targetDate = now.toLocalDate().plusDays(dayOffset)
      val week = ZzuScheduleMeta.computeRealCurrentWeek(state.semesterStartDateIso, targetDate)
        ?: state.currentWeek
      val dayOfWeek = targetDate.dayOfWeek.value
      val candidates = state.courses
        .filter { it.dayOfWeek == dayOfWeek && it.isActiveInWeek(week) }
        .sortedBy { it.startPeriod }
      for (course in candidates) {
        val startTime = ZzuScheduleMeta.slotFor(course.startPeriod).startTime
        val classStart = LocalDateTime.of(targetDate, startTime)
        val remindAt = classStart.minusMinutes(20)
        if (remindAt.isAfter(now.plusSeconds(20))) {
          return UpcomingClassTrigger(course, classStart, remindAt)
        }
      }
    }
    return null
  }

  internal fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    nm.createNotificationChannel(
      NotificationChannel(
        CHANNEL_DDL,
        "DDL 临期早报提醒",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "每日早上推送 3 天内即将截止的作业、实验与考试"
      },
    )
    nm.createNotificationChannel(
      NotificationChannel(
        CHANNEL_CLASS,
        "课前 20 分钟上课提醒",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "上课前 20 分钟提醒课程名称与教学楼教室"
      },
    )
  }

  internal fun canPostNotifications(context: Context): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
  }

  internal fun postDdlDigestIfNeeded(context: Context, state: CampusDataState) {
    if (!state.ddlReminderEnabled || !canPostNotifications(context)) return
    ensureChannels(context)
    val today = LocalDate.now()
    val urgent = state.ddls
      .filterNot { it.isDone }
      .filter { it.daysRemaining(today) in -1L..3L }
      .sortedWith(compareBy({ it.daysRemaining(today) }, { it.dueMinuteOfDay() }))
    if (urgent.isEmpty()) return

    val first = urgent.first()
    val days = first.daysRemaining(today)
    val firstTag = when {
      days < 0L -> "已逾期"
      days == 0L -> "今天截止"
      days == 1L -> "明天截止"
      else -> "剩${days}天"
    }
    val summary = if (urgent.size == 1) {
      "[$firstTag] ${first.title}"
    } else {
      "[$firstTag] ${first.title} 等共 ${urgent.size} 项紧急任务待处理"
    }

    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(MainActivity.EXTRA_OPEN_TAB, 1)
    }
    val contentPi = PendingIntent.getActivity(
      context,
      9201,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_DDL)
      .setSmallIcon(R.drawable.ic_stat_notification)
      .setContentTitle("郑大助手 · 今日紧急 DDL 提醒")
      .setContentText(summary)
      .setContentIntent(contentPi)
      .setAutoCancel(true)
      .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(9201, notification)
    }
  }

  internal fun postUpcomingClassIfPresent(context: Context, state: CampusDataState) {
    if (!state.classReminderEnabled || !canPostNotifications(context)) return
    ensureChannels(context)
    val now = LocalDateTime.now()
    val today = now.toLocalDate()
    val week = ZzuScheduleMeta.computeRealCurrentWeek(state.semesterStartDateIso, today) ?: state.currentWeek
    val targetCourse = state.courses
      .filter { it.dayOfWeek == today.dayOfWeek.value && it.isActiveInWeek(week) }
      .firstOrNull { c ->
        val start = LocalDateTime.of(today, ZzuScheduleMeta.slotFor(c.startPeriod).startTime)
        start.isAfter(now.minusMinutes(5)) && start.isBefore(now.plusMinutes(35))
      } ?: return

    val startLabel = ZzuScheduleMeta.periodStartLabel(targetCourse.startPeriod)
    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(MainActivity.EXTRA_OPEN_TAB, 0)
    }
    val contentPi = PendingIntent.getActivity(
      context,
      9202,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_CLASS)
      .setSmallIcon(R.drawable.ic_stat_notification)
      .setContentTitle("即将上课 · ${targetCourse.name}")
      .setContentText("$startLabel（第${targetCourse.startPeriod}-${targetCourse.endPeriod}节）@ ${targetCourse.location}")
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setContentIntent(contentPi)
      .setAutoCancel(true)
      .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(9202, notification)
    }
  }

  internal fun resolveDueExamReminders(
    state: CampusDataState,
    now: LocalDateTime,
  ): List<Pair<ExamItem, String>> {
    return state.exams.mapNotNull { exam ->
      val date = exam.parsedDate() ?: return@mapNotNull null
      val start = exam.parsedStartTime() ?: return@mapNotNull null
      val examStart = LocalDateTime.of(date, start)
      val eve = LocalDateTime.of(date.minusDays(1), LocalTime.of(20, 0))
      val oneHour = examStart.minusHours(1)
      when {
        now.isAfter(oneHour.minusMinutes(15)) && now.isBefore(examStart.plusMinutes(5)) ->
          exam to "1 小时后开考（${exam.timeRangeLabel()}）"
        now.isAfter(eve.minusMinutes(15)) && now.isBefore(eve.plusMinutes(30)) ->
          exam to "明日考试（${exam.timeRangeLabel()}），请提前带好证件"
        else -> null
      }
    }
  }

  internal fun postUpcomingExamIfPresent(context: Context, state: CampusDataState) {
    if ((!state.classReminderEnabled && !state.ddlReminderEnabled) || !canPostNotifications(context)) return
    ensureChannels(context)
    val hits = resolveDueExamReminders(state, LocalDateTime.now())
    if (hits.isEmpty()) return

    hits.forEachIndexed { idx, (exam, leadText) ->
      val notifId = 9300 + ((exam.id.hashCode() and 0x07FF) + idx)
      val place = exam.locationWithSeat().ifBlank { "请核对考场信息" }
      val openIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_OPEN_TAB, 0)
      }
      val contentPi = PendingIntent.getActivity(
        context,
        notifId,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val notification = NotificationCompat.Builder(context, CHANNEL_CLASS)
        .setSmallIcon(R.drawable.ic_stat_notification)
        .setContentTitle("考试提醒 · ${exam.courseName}")
        .setContentText("$leadText · $place")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(contentPi)
        .setAutoCancel(true)
        .build()

      runCatching {
        NotificationManagerCompat.from(context).notify(notifId, notification)
      }
    }
  }

  private fun buildBroadcastPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
    val intent = Intent(context, CampusReminderReceiver::class.java).apply {
      this.action = action
    }
    return PendingIntent.getBroadcast(
      context,
      reqCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}

class CampusReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    AppLog.init(context)
    val state = runCatching { CampusLocalStore(context).load() }.getOrElse { return }
    when (intent?.action) {
      CampusReminderScheduler.ACTION_DDL_DIGEST -> {
        CampusReminderScheduler.postDdlDigestIfNeeded(context, state)
      }
      CampusReminderScheduler.ACTION_CLASS_REMINDER -> {
        CampusReminderScheduler.postUpcomingClassIfPresent(context, state)
      }
      CampusReminderScheduler.ACTION_EXAM_REMINDER -> {
        CampusReminderScheduler.postUpcomingExamIfPresent(context, state)
      }
    }
    CampusWidgetUpdater.refreshAll(context)
    CampusReminderScheduler.sync(context, state)
  }
}
