package edu.zzu.campushelper.data

import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.ZzuScheduleMeta
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object CampusIcsExporter {
  private val ICS_DT_FMT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
  private val ICS_UTC_FMT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
  private val ICS_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd")

  fun exportScheduleAndDdlsToIcs(
    state: CampusDataState,
    today: LocalDate = LocalDate.now(),
  ): String {
    val mondayWeek1 = state.semesterStartDateIso
      .takeIf { it.isNotBlank() }
      ?.let { runCatching { LocalDate.parse(it.trim()).with(DayOfWeek.MONDAY) }.getOrNull() }
      ?: today.with(DayOfWeek.MONDAY).minusWeeks((state.currentWeek - 1).coerceAtLeast(0).toLong())

    val dtStamp = LocalDateTime.now(ZoneOffset.UTC).format(ICS_UTC_FMT)
    val sb = StringBuilder(8192)
    fun line(raw: String) {
      sb.append(raw).append("\r\n")
    }

    line("BEGIN:VCALENDAR")
    line("VERSION:2.0")
    line("PRODID:-//ZzuCampusHelper//Schedule & DDL//CN")
    line("CALSCALE:GREGORIAN")
    line("METHOD:PUBLISH")
    line("X-WR-CALNAME:郑大助手课表·考试·DDL")
    line("X-WR-TIMEZONE:Asia/Shanghai")

    // 1. Expand semester courses across active weeks 1..25
    for (course in state.courses) {
      val startSlot = ZzuScheduleMeta.slotFor(course.startPeriod)
      val endSlot = ZzuScheduleMeta.slotFor(course.endPeriod)
      for (week in 1..25) {
        if (!course.isActiveInWeek(week)) continue
        val dayOffset = (course.dayOfWeek - 1).coerceIn(0, 6).toLong()
        val classDate = mondayWeek1.plusWeeks((week - 1).toLong()).plusDays(dayOffset)
        val startDt = LocalDateTime.of(classDate, startSlot.startTime)
        val endDt = LocalDateTime.of(classDate, endSlot.endTime)
        val descParts = buildList {
          add("第${week}周 · 第${course.startPeriod}-${course.endPeriod}节")
          if (course.teacher.isNotBlank()) add("教师：${course.teacher}")
          if (course.weeksLabel.isNotBlank()) add("周次：${course.weeksLabel}")
        }.joinToString(" | ")

        line("BEGIN:VEVENT")
        line("UID:zzucampus-course-${course.id}-w$week@zzu.edu.cn")
        line("DTSTAMP:$dtStamp")
        line("DTSTART;TZID=Asia/Shanghai:${startDt.format(ICS_DT_FMT)}")
        line("DTEND;TZID=Asia/Shanghai:${endDt.format(ICS_DT_FMT)}")
        line("SUMMARY:${escapeIcs(course.name)}")
        if (course.location.isNotBlank()) {
          line("LOCATION:${escapeIcs(course.location)}")
        }
        line("DESCRIPTION:${escapeIcs(descParts)}")
        line("BEGIN:VALARM")
        line("ACTION:DISPLAY")
        line("DESCRIPTION:${escapeIcs("${course.name} 即将上课 @ ${course.location}")}")
        line("TRIGGER:-PT20M")
        line("END:VALARM")
        line("END:VEVENT")
      }
    }

    // 2. Export scheduled exams
    for (exam in state.exams) {
      val examDate = exam.parsedDate() ?: continue
      val startT = exam.parsedStartTime() ?: continue
      val endT = exam.parsedEndTime()?.takeIf { it.isAfter(startT) } ?: startT.plusHours(2)
      val startDt = LocalDateTime.of(examDate, startT)
      val endDt = LocalDateTime.of(examDate, endT)
      val place = exam.locationWithSeat()
      val desc = listOfNotNull(
        "考试时间：${exam.timeRangeLabel()}",
        place.takeIf { it.isNotBlank() }?.let { "考场：$it" },
        exam.note.takeIf { it.isNotBlank() }?.let { "备注：$it" },
      ).joinToString(" | ")
      val summaryTitle = "[考试] ${exam.courseName}"

      line("BEGIN:VEVENT")
      line("UID:zzucampus-exam-${exam.id}@zzu.edu.cn")
      line("DTSTAMP:$dtStamp")
      line("DTSTART;TZID=Asia/Shanghai:${startDt.format(ICS_DT_FMT)}")
      line("DTEND;TZID=Asia/Shanghai:${endDt.format(ICS_DT_FMT)}")
      line("SUMMARY:${escapeIcs(summaryTitle)}")
      if (place.isNotBlank()) {
        line("LOCATION:${escapeIcs(place)}")
      }
      line("DESCRIPTION:${escapeIcs(desc)}")
      line("BEGIN:VALARM")
      line("ACTION:DISPLAY")
      line("DESCRIPTION:${escapeIcs("考试提醒：${exam.courseName} @ ${place.ifBlank { "请核对考场" }}")}")
      line("TRIGGER:-PT1H")
      line("END:VALARM")
      line("END:VEVENT")
    }

    // 3. Export active DDLs
    for (ddl in state.ddls.filterNot { it.isDone }) {
      val dueDate = runCatching { LocalDate.parse(ddl.dueDateIso.trim()) }.getOrNull() ?: continue
      val dueTimeStr = ddl.effectiveDueTime()
      val parsedTime = dueTimeStr.takeIf { it.isNotBlank() }
        ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
      val summaryTitle = buildString {
        append("[${ddl.category.label}] ")
        if (ddl.courseName.isNotBlank()) append("${ddl.courseName} · ")
        append(ddl.title)
      }
      val desc = listOfNotNull(
        ddl.courseName.takeIf { it.isNotBlank() }?.let { "科目：$it" },
        ddl.location.takeIf { it.isNotBlank() }?.let { "地点/平台：$it" },
        ddl.displayNote().takeIf { it.isNotBlank() },
      ).joinToString(" | ")

      line("BEGIN:VEVENT")
      line("UID:zzucampus-ddl-${ddl.id}@zzu.edu.cn")
      line("DTSTAMP:$dtStamp")
      if (parsedTime != null) {
        val endDt = LocalDateTime.of(dueDate, parsedTime)
        val startDt = if (parsedTime.hour >= 1) endDt.minusHours(1) else LocalDateTime.of(dueDate, LocalTime.MIDNIGHT)
        line("DTSTART;TZID=Asia/Shanghai:${startDt.format(ICS_DT_FMT)}")
        line("DTEND;TZID=Asia/Shanghai:${endDt.format(ICS_DT_FMT)}")
      } else {
        line("DTSTART;VALUE=DATE:${dueDate.format(ICS_DATE_FMT)}")
        line("DTEND;VALUE=DATE:${dueDate.plusDays(1).format(ICS_DATE_FMT)}")
      }
      line("SUMMARY:${escapeIcs(summaryTitle)}")
      if (ddl.location.isNotBlank()) {
        line("LOCATION:${escapeIcs(ddl.location)}")
      }
      if (desc.isNotBlank()) {
        line("DESCRIPTION:${escapeIcs(desc)}")
      }
      line("BEGIN:VALARM")
      line("ACTION:DISPLAY")
      line("DESCRIPTION:${escapeIcs("DDL 截止提醒：$summaryTitle")}")
      line("TRIGGER:-PT2H")
      line("END:VALARM")
      line("END:VEVENT")
    }

    line("END:VCALENDAR")
    return sb.toString()
  }

  private fun escapeIcs(text: String): String = text
    .replace("\\", "\\\\")
    .replace(";", "\\;")
    .replace(",", "\\,")
    .replace("\r\n", "\\n")
    .replace("\n", "\\n")
}
