package edu.zzu.campushelper.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

@Serializable
data class CourseItem(
  val id: String,
  val name: String,
  val location: String,
  val teacher: String = "",
  val dayOfWeek: Int, // 1 = 周一 .. 7 = 周日
  val startPeriod: Int, // 1..10
  val endPeriod: Int, // 1..10
  val startWeek: Int = 1,
  val endWeek: Int = 18,
  val weekParity: Int = 0, // 0 = 全周, 1 = 单周, 2 = 双周
  val weeksLabel: String = "", // 可选原始周次描述，如 "1-2,5-10周" 或 "2-16(双)周"
  val credit: Double = 3.0,
  val colorIndex: Int = 0,
) {
  fun isActiveInWeek(week: Int): Boolean {
    if (week !in startWeek..endWeek) return false
    return when (weekParity) {
      1 -> week % 2 == 1
      2 -> week % 2 == 0
      else -> true
    }
  }
}

@Serializable
enum class DdlCategory(val label: String) {
  HOMEWORK("作业"),
  LAB("实验"),
  EXAM("考试"),
  COMPETITION("竞赛/考证"),
}

@Serializable
data class DdlItem(
  val id: String,
  val title: String,
  val courseName: String = "",
  val category: DdlCategory = DdlCategory.HOMEWORK,
  val dueDateIso: String, // YYYY-MM-DD
  val note: String = "",
  val isDone: Boolean = false,
) {
  fun daysRemaining(today: LocalDate = LocalDate.now()): Long {
    val due = runCatching { LocalDate.parse(dueDateIso) }.getOrElse { today }
    return ChronoUnit.DAYS.between(today, due)
  }
}

@Serializable
enum class GpaMode(
  val label: String,
  val maxScale: Double,
  val formulaHint: String,
) {
  ZZU_4_STEP(
    label = "郑大 4.0 分段制",
    maxScale = 4.0,
    formulaHint = "90+=4.0 · 85+=3.7 · 82+=3.3 · 78+=3.0 · 75+=2.7 · 72+=2.3 · 68+=2.0 · 64+=1.5 · 60+=1.0",
  ),
  LINEAR_5(
    label = "5.0 线性制",
    maxScale = 5.0,
    formulaHint = "单科绩点 = (分数 - 50) / 10，满绩 5.0（90分=4.0，60分=1.0，<60为0）",
  ),
  LINEAR_4(
    label = "4.0 线性制",
    maxScale = 4.0,
    formulaHint = "单科绩点 = 分数 / 25，满绩 4.0（90分=3.6，60分=2.4，<60为0）",
  ),
}

@Serializable
data class GpaCourse(
  val id: String,
  val name: String,
  val credit: Double,
  val score: Int,
)

data class GpaSummary(
  val semesterGpa: Double,
  val cumulativeGpa: Double,
  val weightedAverageScore: Double,
  val semesterCredits: Double,
  val totalCredits: Double,
  val standingHint: String,
)

object GpaCalculator {
  fun scoreToPoint(score: Int, mode: GpaMode): Double {
    val clamped = score.coerceIn(0, 100)
    if (clamped < 60) return 0.0
    return when (mode) {
      GpaMode.ZZU_4_STEP -> when {
        clamped >= 90 -> 4.0
        clamped >= 85 -> 3.7
        clamped >= 82 -> 3.3
        clamped >= 78 -> 3.0
        clamped >= 75 -> 2.7
        clamped >= 72 -> 2.3
        clamped >= 68 -> 2.0
        clamped >= 64 -> 1.5
        else -> 1.0
      }
      GpaMode.LINEAR_5 -> ((clamped - 50) / 10.0).coerceIn(0.0, 5.0)
      GpaMode.LINEAR_4 -> (clamped / 25.0).coerceIn(0.0, 4.0)
    }
  }

  fun summarize(
    courses: List<GpaCourse>,
    mode: GpaMode,
    priorCredits: Double = 0.0,
    priorGpa: Double = 0.0,
  ): GpaSummary {
    val validCourses = courses.filter { it.credit > 0.0 }
    val semCredits = validCourses.sumOf { it.credit }
    val semWeightedPoints = validCourses.sumOf { scoreToPoint(it.score, mode) * it.credit }
    val semWeightedScore = validCourses.sumOf { it.score * it.credit }

    val semesterGpa = if (semCredits > 0.0) semWeightedPoints / semCredits else 0.0
    val weightedAverageScore = if (semCredits > 0.0) semWeightedScore / semCredits else 0.0

    val safePriorCredits = max(0.0, priorCredits)
    val safePriorGpa = priorGpa.coerceIn(0.0, mode.maxScale)
    val totalCredits = safePriorCredits + semCredits
    val cumulativeGpa = if (totalCredits > 0.0) {
      (safePriorCredits * safePriorGpa + semWeightedPoints) / totalCredits
    } else {
      0.0
    }

    val ratio = if (mode.maxScale > 0.0) cumulativeGpa / mode.maxScale else 0.0
    val standingHint = when {
      totalCredits == 0.0 -> "添加课程开始模拟绩点"
      ratio >= 0.90 -> "冲刺保研 / 国家奖学金强竞争区间"
      ratio >= 0.82 -> "优秀 · 校级奖学金稳定区间"
      ratio >= 0.72 -> "良好 · 重点突破高学分核心课可明显拉升"
      ratio >= 0.60 -> "稳步达标 · 建议优先拉高 3 学分以上课程分数"
      else -> "预警 · 优先确保核心课顺利通过"
    }

    return GpaSummary(
      semesterGpa = round2(semesterGpa),
      cumulativeGpa = round2(cumulativeGpa),
      weightedAverageScore = round1(weightedAverageScore),
      semesterCredits = round1(semCredits),
      totalCredits = round1(totalCredits),
      standingHint = standingHint,
    )
  }

  private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
  private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
}

@Serializable
enum class CampusArea(val label: String) {
  HEYUAN("荷园"),
  LIUYUAN("柳园"),
  JUYUAN("菊园"),
  SONGYUAN("松园"),
  COMMERCIAL_STREET("商业街"),
  OFF_CAMPUS("校外/正弘汇"),
}

@Serializable
enum class AppThemePalette(
  val label: String,
  val subtitle: String,
  val previewColorHex: Long,
) {
  ZZU_CRIMSON("郑大红", "经典校徽红 · 沉稳大方", 0xFF9B1B30),
  MEIHU_TEAL("眉湖青", "眉湖湖水青 · 清爽专注", 0xFF0F6B75),
  GINKGO_GOLD("银杏金", "主校区银杏秋 · 温暖治愈", 0xFFA65E00),
  LOTUS_SAKURA("荷韵粉", "荷园夏韵 · 柔和轻盈", 0xFFB83B68),
  LIBRARY_INDIGO("博雅蓝", "图书馆深空蓝 · 理性高效", 0xFF2952A3),
}

@Serializable
enum class ThemeModeOption(val label: String) {
  SYSTEM("跟随系统"),
  LIGHT("浅色"),
  DARK("深色"),
}

@Serializable
data class CanteenSpot(
  val id: String,
  val name: String,
  val area: CampusArea,
  val signatureDishes: String,
  val avgPrice: Int,
  val locationHint: String,
  val windowInfo: String = "",
  val isCustom: Boolean = false,
)

@Serializable
data class CampusDataState(
  val schemaVersion: Int = 3,
  val currentWeek: Int = 15,
  val semesterStartDateIso: String = "",
  val themePalette: AppThemePalette = AppThemePalette.ZZU_CRIMSON,
  val themeMode: ThemeModeOption = ThemeModeOption.SYSTEM,
  val useDynamicColor: Boolean = false,
  val courses: List<CourseItem> = emptyList(),
  val ddls: List<DdlItem> = emptyList(),
  val gpaCourses: List<GpaCourse> = emptyList(),
  val gpaMode: GpaMode = GpaMode.ZZU_4_STEP,
  val priorCredits: Double = 42.0,
  val priorGpa: Double = 3.45,
  val canteenSpots: List<CanteenSpot> = emptyList(),
  val recentDraws: List<String> = emptyList(),
)

data class PeriodSlot(
  val period: Int,
  val startTime: LocalTime,
  val endTime: LocalTime,
)

object ZzuScheduleMeta {
  val dayLabels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

  val mainCampusBuildings = listOf(
    "南核心教学楼",
    "北核心教学楼",
    "中核心教学楼",
    "信息工程学院楼",
    "图书馆",
    "中心体育馆",
    "工程训练中心",
  )

  // 郑州大学主校区作息时间（1-10节）
  val periodSlots = listOf(
    PeriodSlot(1, LocalTime.of(8, 0), LocalTime.of(8, 50)),
    PeriodSlot(2, LocalTime.of(9, 0), LocalTime.of(9, 50)),
    PeriodSlot(3, LocalTime.of(10, 10), LocalTime.of(11, 0)),
    PeriodSlot(4, LocalTime.of(11, 10), LocalTime.of(12, 0)),
    PeriodSlot(5, LocalTime.of(14, 0), LocalTime.of(14, 50)),
    PeriodSlot(6, LocalTime.of(15, 0), LocalTime.of(15, 50)),
    PeriodSlot(7, LocalTime.of(16, 10), LocalTime.of(17, 0)),
    PeriodSlot(8, LocalTime.of(17, 10), LocalTime.of(18, 0)),
    PeriodSlot(9, LocalTime.of(19, 0), LocalTime.of(19, 50)),
    PeriodSlot(10, LocalTime.of(20, 0), LocalTime.of(20, 50)),
  )

  fun formatPeriodRange(startPeriod: Int, endPeriod: Int): String {
    val start = periodSlots.firstOrNull { it.period == startPeriod }?.startTime
    val end = periodSlots.firstOrNull { it.period == endPeriod }?.endTime
    if (start == null || end == null) return "第${startPeriod}-${endPeriod}节"
    return "第${startPeriod}-${endPeriod}节 · %02d:%02d-%02d:%02d".format(
      start.hour,
      start.minute,
      end.hour,
      end.minute,
    )
  }

  fun periodStartLabel(period: Int): String {
    val slot = periodSlots.firstOrNull { it.period == period } ?: return ""
    return "%02d:%02d".format(slot.startTime.hour, slot.startTime.minute)
  }
}
