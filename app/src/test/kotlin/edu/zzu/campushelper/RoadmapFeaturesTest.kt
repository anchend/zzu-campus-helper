package edu.zzu.campushelper

import edu.zzu.campushelper.data.CampusIcsExporter
import edu.zzu.campushelper.data.CampusLocalStore
import edu.zzu.campushelper.data.ZzuPortalImporter
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.DdlItem
import edu.zzu.campushelper.model.GpaCalculator
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import edu.zzu.campushelper.model.ZzuCampus
import edu.zzu.campushelper.model.ZzuScheduleMeta
import edu.zzu.campushelper.reminder.CampusReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class RoadmapFeaturesTest {

  @Test
  fun extractsMultiSemesterGradesAndGroupsAccurately() {
    val pasted = """
      2024-2025学年第一学期  高等数学A(上)  5.0  92  4.0
      2024-2025学年第二学期  高等数学A(下)  5.0  86  3.7
      2025-2026-1  数据结构与算法  4.0  81  3.2
    """.trimIndent()
    val parsed = ZzuPortalImporter.parseGradesFromTextOrHtml(pasted)
    assertEquals(3, parsed.size)
    assertEquals("2024-2025-1", parsed[0].semester)
    assertEquals("2024-2025-2", parsed[1].semester)
    assertEquals("2025-2026-1", parsed[2].semester)

    val groups = GpaCalculator.groupBySemester(parsed, GpaMode.ZZU_4_STEP)
    assertEquals(3, groups.size)
    assertEquals("2025-2026-1", groups.first().semesterKey)
    assertEquals(3.20, groups.first().summary.semesterGpa, 0.01)
  }

  @Test
  fun targetGpaReverseCalculatorComputesRequiredFutureGpa() {
    val current = listOf(
      GpaCourse("1", "高数", 5.0, 82), // 3.2
      GpaCourse("2", "大物", 4.0, 76), // 2.7
    )
    // Total points = 5*3.2 + 4*2.7 = 16.0 + 10.8 = 26.8 over 9 credits -> 2.98 GPA
    val achievable = GpaCalculator.calculateTargetAdvice(
      courses = current,
      mode = GpaMode.ZZU_4_STEP,
      priorCredits = 0.0,
      priorGpa = 0.0,
      targetGpa = 3.50,
      futureCredits = 11.0,
    )
    // Need 3.50 * 20 = 70.0 -> 70.0 - 26.8 = 43.2 / 11 = 3.927 -> 3.93 (<= 4.0)
    assertTrue(achievable.achievable)
    assertFalse(achievable.alreadyMet)
    assertEquals(3.93, achievable.requiredFutureGpa, 0.01)

    val impossible = GpaCalculator.calculateTargetAdvice(
      courses = current,
      mode = GpaMode.ZZU_4_STEP,
      priorCredits = 0.0,
      priorGpa = 0.0,
      targetGpa = 3.95,
      futureCredits = 5.0,
    )
    assertFalse(impossible.achievable)
  }

  @Test
  fun backupJsonRoundTripAndLegacyDdlTimeMigrationWork() {
    val legacyState = CampusDataState(
      schemaVersion = 4,
      semesterStartDateIso = "2026-09-07",
      showWeekend = false,
      showNonCurrentWeekCourses = true,
      selectedCampus = ZzuCampus.NORTH,
      ddls = listOf(
        DdlItem(
          id = "d1",
          title = "数据库实验",
          courseName = "数据库系统",
          category = DdlCategory.LAB,
          dueDateIso = "2026-12-28",
          note = "截止时间 22:30\n学习通提交PDF",
        ),
      ),
    )
    val backupJson = CampusLocalStore.encodeBackupJson(legacyState)
    val restored = CampusLocalStore.decodeBackupJson(backupJson).getOrThrow()

    assertEquals(5, restored.schemaVersion)
    assertFalse(restored.showWeekend)
    assertTrue(restored.showNonCurrentWeekCourses)
    assertEquals(ZzuCampus.NORTH, restored.selectedCampus)
    val migratedDdl = restored.ddls.single()
    assertEquals("22:30", migratedDdl.dueTimeIso)
    assertEquals("学习通提交PDF", migratedDdl.note)
  }

  @Test
  fun icsCalendarExporterGeneratesValidRfc5545Events() {
    val state = CampusDataState(
      semesterStartDateIso = "2026-12-14",
      courses = listOf(
        CourseItem(
          id = "c1",
          name = "数据结构与算法",
          location = "南核心教学楼 2-204",
          teacher = "王老师",
          dayOfWeek = 2,
          startPeriod = 3,
          endPeriod = 4,
          activeWeeks = listOf(1, 3),
        ),
      ),
      ddls = listOf(
        DdlItem(
          id = "ddl1",
          title = "期末机试",
          courseName = "数据结构与算法",
          category = DdlCategory.EXAM,
          dueDateIso = "2026-12-29",
          dueTimeIso = "14:30",
          location = "信息工程学院机房302",
        ),
      ),
    )
    val ics = CampusIcsExporter.exportScheduleAndDdlsToIcs(state, LocalDate.parse("2026-12-15"))
    assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
    assertTrue(ics.contains("SUMMARY:数据结构与算法\r\n"))
    assertTrue(ics.contains("DTSTART;TZID=Asia/Shanghai:20261215T101000\r\n"))
    assertTrue(ics.contains("DTSTART;TZID=Asia/Shanghai:20261229T101000\r\n"))
    assertTrue(ics.contains("SUMMARY:[考试] 数据结构与算法 · 期末机试\r\n"))
    assertTrue(ics.contains("DTEND;TZID=Asia/Shanghai:20261229T143000\r\n"))
    assertTrue(ics.trimEnd().endsWith("END:VCALENDAR"))
  }

  @Test
  fun preClassReminderFindsUpcoming20MinTriggerAndCampusBuildingsCoverAllFourCampuses() {
    ZzuCampus.entries.forEach { campus ->
      assertTrue(ZzuScheduleMeta.buildingsForCampus(campus).isNotEmpty())
    }
    val state = CampusDataState(
      semesterStartDateIso = "2026-12-21",
      classReminderEnabled = true,
      courses = listOf(
        CourseItem(
          id = "c9",
          name = "操作系统",
          location = "北核 3-105",
          dayOfWeek = 5, // 2026-12-25 is Friday
          startPeriod = 5, // 14:00
          endPeriod = 6,
          activeWeeks = listOf(1),
        ),
      ),
    )
    val trigger = CampusReminderScheduler.findNextClassTrigger(
      state = state,
      now = LocalDateTime.parse("2026-12-25T10:00:00"),
    )
    assertNotNull(trigger)
    assertEquals("操作系统", trigger!!.course.name)
    assertEquals(LocalDateTime.parse("2026-12-25T13:40:00"), trigger.remindAt)
  }
}
