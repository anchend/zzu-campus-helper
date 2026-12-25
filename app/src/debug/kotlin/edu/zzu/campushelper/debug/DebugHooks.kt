package edu.zzu.campushelper.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import edu.zzu.campushelper.core.AppLog
import edu.zzu.campushelper.data.CampusDefaults
import edu.zzu.campushelper.data.CampusLocalStore
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.DdlItem
import edu.zzu.campushelper.model.ExamItem
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.widget.CampusWidgetUpdater
import java.time.DayOfWeek
import java.time.LocalDate

object DebugHooks {
  fun buildDemoStateOrNull(today: LocalDate = LocalDate.now()): CampusDataState? {
    val thisMonday = today.with(DayOfWeek.MONDAY)
    val semesterMonday = thisMonday.minusWeeks(14) // Today is week 15
    val demoCourses = listOf(
      CourseItem(
        id = "demo_c1",
        name = "计算机网络",
        teacher = "林教授",
        location = "南核心教学楼 3-204",
        dayOfWeek = 1,
        startPeriod = 1,
        endPeriod = 2,
        weeksLabel = "1-18周",
        activeWeeks = (1..18).toList(),
        colorIndex = 0,
      ),
      CourseItem(
        id = "demo_c2",
        name = "操作系统原理",
        teacher = "陈老师",
        location = "中核心教学楼 2-108",
        dayOfWeek = 2,
        startPeriod = 3,
        endPeriod = 4,
        weeksLabel = "1-18周",
        activeWeeks = (1..18).toList(),
        colorIndex = 1,
      ),
      CourseItem(
        id = "demo_c3",
        name = "机器学习导论",
        teacher = "周老师",
        location = "信息工程学院楼 402",
        dayOfWeek = 3,
        startPeriod = 5,
        endPeriod = 6,
        weeksLabel = "1-18周",
        activeWeeks = (1..18).toList(),
        colorIndex = 2,
      ),
      CourseItem(
        id = "demo_c4",
        name = "软件工程实践",
        teacher = "王老师",
        location = "北核心教学楼 5-301",
        dayOfWeek = 4,
        startPeriod = 1,
        endPeriod = 2,
        weeksLabel = "1-18周",
        activeWeeks = (1..18).toList(),
        colorIndex = 3,
      ),
      CourseItem(
        id = "demo_c5",
        name = "学术英语写作",
        teacher = "赵老师",
        location = "南核心教学楼 1-405",
        dayOfWeek = 5,
        startPeriod = 3,
        endPeriod = 4,
        weeksLabel = "1-16周",
        activeWeeks = (1..16).toList(),
        colorIndex = 4,
      ),
    )

    val demoExams = listOf(
      ExamItem(
        id = "demo_exam_1",
        courseName = "计算机网络期末考",
        dateIso = thisMonday.plusDays(2).toString(),
        startTime = "14:30",
        endTime = "16:30",
        location = "南核心教学楼 3-201",
        seatNumber = "18号",
        note = "闭卷，携带校园卡与身份证",
      ),
      ExamItem(
        id = "demo_exam_2",
        courseName = "操作系统原理",
        dateIso = semesterMonday.plusWeeks(18).plusDays(1).toString(), // Week 19 exam week!
        startTime = "08:30",
        endTime = "10:30",
        location = "中核心教学楼 1-302",
        seatNumber = "07号",
        note = "期末考试周统一排考",
      ),
    )

    val demoDdls = listOf(
      DdlItem(
        id = "demo_ddl_1",
        title = "Socket 并发实验报告",
        courseName = "计算机网络",
        category = DdlCategory.LAB,
        dueDateIso = today.plusDays(1).toString(),
        dueTimeIso = "22:00",
        location = "线上教学平台提交",
      ),
      DdlItem(
        id = "demo_ddl_2",
        title = "课程设计答辩 PPT",
        courseName = "软件工程实践",
        category = DdlCategory.HOMEWORK,
        dueDateIso = today.plusDays(3).toString(),
        dueTimeIso = "18:00",
      ),
    )

    val demoGpa = listOf(
      GpaCourse("demo_g1", "计算机网络", 3.5, 92, semester = "2026-2027-1"),
      GpaCourse("demo_g2", "操作系统原理", 4.0, 88, semester = "2026-2027-1"),
      GpaCourse("demo_g3", "机器学习导论", 3.0, 94, semester = "2026-2027-1"),
      GpaCourse("demo_g4", "数据结构与算法", 4.0, 90, semester = "2025-2026-2"),
    )

    return CampusDataState(
      schemaVersion = 5,
      currentWeek = 15,
      semesterStartDateIso = semesterMonday.toString(),
      showWeekend = true,
      courses = demoCourses,
      exams = demoExams,
      ddls = demoDdls,
      gpaCourses = demoGpa,
      priorCredits = 36.0,
      priorGpa = 3.58,
      canteenSpots = CampusDefaults.defaultCanteenSpots(),
    )
  }
}

class DemoSeedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != ACTION_SEED_DEMO) return
    AppLog.init(context)
    val demo = DebugHooks.buildDemoStateOrNull() ?: return
    val saved = CampusLocalStore(context).forceSaveFromBackup(demo)
    CampusWidgetUpdater.refreshAll(context)
    AppLog.i("DemoSeedReceiver", "Seeded debug demo state (saved=$saved)")
  }

  companion object {
    const val ACTION_SEED_DEMO = "edu.zzu.campushelper.debug.SEED_DEMO"
  }
}
