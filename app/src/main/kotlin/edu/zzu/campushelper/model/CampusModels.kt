package edu.zzu.campushelper.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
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
  val startPeriod: Int, // 1..12
  val endPeriod: Int, // 1..12
  val startWeek: Int = 1,
  val endWeek: Int = 18,
  val weekParity: Int = 0, // 0 = 全周, 1 = 单周, 2 = 双周
  val weeksLabel: String = "", // 可选原始周次描述，如 "1-2,5-10周" 或 "2-16(双)周"
  val activeWeeks: List<Int> = emptyList(), // 精确周次列表（支持断续周、单双混合周与临时调课）
  val credit: Double = 3.0,
  val colorIndex: Int = 0,
) {
  fun resolvedActiveWeeks(): Set<Int> {
    if (activeWeeks.isNotEmpty()) {
      return activeWeeks.filter { it in 1..25 }.toSet()
    }
    if (weeksLabel.isNotBlank()) {
      val parsed = ZzuScheduleMeta.parseActiveWeeks(weeksLabel)
      if (parsed.isNotEmpty()) return parsed.toSet()
    }
    return emptySet()
  }

  fun isActiveInWeek(week: Int): Boolean {
    val exact = resolvedActiveWeeks()
    if (exact.isNotEmpty()) return week in exact
    if (week !in startWeek..endWeek) return false
    return when (weekParity) {
      1 -> week % 2 == 1
      2 -> week % 2 == 0
      else -> true
    }
  }

  fun weekSignature(): String {
    val exact = resolvedActiveWeeks()
    return if (exact.isNotEmpty()) {
      exact.sorted().joinToString(",")
    } else {
      "$startWeek-$endWeek:$weekParity"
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
  val dueTimeIso: String = "", // HH:mm（选填）
  val location: String = "", // 选填：考场 / 提交平台
  val note: String = "",
  val isDone: Boolean = false,
) {
  fun daysRemaining(today: LocalDate = LocalDate.now()): Long {
    val due = runCatching { LocalDate.parse(dueDateIso) }.getOrElse { today }
    return ChronoUnit.DAYS.between(today, due)
  }

  fun effectiveDueTime(): String {
    if (dueTimeIso.isNotBlank()) return dueTimeIso.trim()
    val match = LEGACY_TIME_REGEX.find(note)
    return match?.groupValues?.get(1).orEmpty()
  }

  fun displayNote(): String {
    if (note.isBlank()) return ""
    return note
      .lineSequence()
      .filterNot { line -> LEGACY_TIME_LINE_REGEX.matches(line.trim()) }
      .joinToString("\n")
      .trim()
  }

  fun dueMinuteOfDay(): Int {
    val t = effectiveDueTime()
    if (t.isBlank()) return 23 * 60 + 59
    val parsed = ZzuScheduleMeta.parseFlexibleLocalTime(t) ?: return 23 * 60 + 59
    return parsed.hour * 60 + parsed.minute
  }

  companion object {
    private val LEGACY_TIME_REGEX = Regex("""截止时间\s*(\d{2}:\d{2})""")
    private val LEGACY_TIME_LINE_REGEX = Regex("""^截止时间\s*\d{2}:\d{2}$""")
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
    formulaHint = "2024官方标准：90+=4.0 · 85+=3.7 · 80+=3.2 · 75+=2.7 · 70+=2.2 · 65+=1.7 · 60+=1.2 · <60=0",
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
  val isLocked: Boolean = false,
  val countInGpa: Boolean = true,
  val officialGradePoint: Double? = null,
  val semester: String = "",
)

data class GpaSummary(
  val semesterGpa: Double,
  val cumulativeGpa: Double,
  val weightedAverageScore: Double,
  val semesterCredits: Double,
  val gpaCredits: Double,
  val excludedCourseCount: Int,
  val totalCredits: Double,
  val standingHint: String,
)

data class SemesterGpaGroup(
  val semesterKey: String,
  val displayLabel: String,
  val courses: List<GpaCourse>,
  val summary: GpaSummary,
)

data class TargetGpaAdvice(
  val alreadyMet: Boolean,
  val achievable: Boolean,
  val requiredFutureGpa: Double,
  val message: String,
)

object GpaCalculator {
  /**
   * 郑州大学教务部 2024 年普通本科百分制成绩与绩点官方对照表（升序，用于提分提示与校验）。
   * 五级制对应：优/A=95(4.0)、良/B=85(3.7)、中/C=75(2.7)、及格/D=65(1.7)、不及格/E=0(0)。
   * 三级制对应：优=95(4.0)、通过=80(3.2)、不通过=0(0)。
   */
  val zzu2024Thresholds: List<Pair<Int, Double>> = listOf(
    60 to 1.2,
    65 to 1.7,
    70 to 2.2,
    75 to 2.7,
    80 to 3.2,
    85 to 3.7,
    90 to 4.0,
  )

  fun scoreToPoint(score: Int, mode: GpaMode): Double {
    val clamped = score.coerceIn(0, 100)
    if (clamped < 60) return 0.0
    return when (mode) {
      GpaMode.ZZU_4_STEP -> when {
        clamped >= 90 -> 4.0
        clamped >= 85 -> 3.7
        clamped >= 80 -> 3.2
        clamped >= 75 -> 2.7
        clamped >= 70 -> 2.2
        clamped >= 65 -> 1.7
        else -> 1.2
      }
      GpaMode.LINEAR_5 -> ((clamped - 50) / 10.0).coerceIn(0.0, 5.0)
      GpaMode.LINEAR_4 -> (clamped / 25.0).coerceIn(0.0, 4.0)
    }
  }

  fun nextZzuBracketHint(score: Int, mode: GpaMode): String? {
    if (mode != GpaMode.ZZU_4_STEP) return null
    val clamped = score.coerceIn(0, 100)
    val next = zzu2024Thresholds.firstOrNull { (threshold, _) ->
      clamped < threshold && threshold - clamped <= 3
    }
    return next?.let { (threshold, targetGp) ->
      "再提 ${threshold - clamped} 分冲到 $targetGp 档！"
    }
  }

  fun formatCredit(credit: Double): String {
    val rounded = round2(credit)
    return when {
      rounded % 1.0 == 0.0 -> "%.1f".format(rounded)
      (rounded * 10.0) % 1.0 == 0.0 -> "%.1f".format(rounded)
      else -> "%.2f".format(rounded)
    }
  }

  fun coursePoint(course: GpaCourse, mode: GpaMode): Double? {
    if (!course.countInGpa) return null
    if (mode == GpaMode.ZZU_4_STEP && course.isLocked && course.officialGradePoint != null) {
      return course.officialGradePoint.coerceIn(0.0, mode.maxScale)
    }
    return scoreToPoint(course.score, mode)
  }

  fun summarize(
    courses: List<GpaCourse>,
    mode: GpaMode,
    priorCredits: Double = 0.0,
    priorGpa: Double = 0.0,
  ): GpaSummary {
    val validCourses = courses.filter { it.credit > 0.0 }
    val countedCourses = validCourses.filter { it.countInGpa }
    val excludedCount = validCourses.size - countedCourses.size
    val semCredits = validCourses.sumOf { it.credit }
    val gpaCredits = countedCourses.sumOf { it.credit }
    val semWeightedPoints = countedCourses.sumOf { (coursePoint(it, mode) ?: 0.0) * it.credit }
    val semWeightedScore = countedCourses.sumOf { it.score * it.credit }

    val semesterGpa = if (gpaCredits > 0.0) semWeightedPoints / gpaCredits else 0.0
    val weightedAverageScore = if (gpaCredits > 0.0) semWeightedScore / gpaCredits else 0.0

    val safePriorCredits = max(0.0, priorCredits)
    val safePriorGpa = priorGpa.coerceIn(0.0, mode.maxScale)
    val totalCredits = safePriorCredits + gpaCredits
    val cumulativeGpa = if (totalCredits > 0.0) {
      (safePriorCredits * safePriorGpa + semWeightedPoints) / totalCredits
    } else {
      0.0
    }

    val ratio = if (mode.maxScale > 0.0) cumulativeGpa / mode.maxScale else 0.0
    val standingHint = when {
      totalCredits == 0.0 -> "添加计入绩点的课程开始测算"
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
      semesterCredits = round2(semCredits),
      gpaCredits = round2(gpaCredits),
      excludedCourseCount = excludedCount,
      totalCredits = round2(totalCredits),
      standingHint = standingHint,
    )
  }

  fun groupBySemester(courses: List<GpaCourse>, mode: GpaMode): List<SemesterGpaGroup> {
    if (courses.isEmpty()) return emptyList()
    return courses
      .groupBy { it.semester.trim() }
      .entries
      .sortedWith(
        compareByDescending<Map.Entry<String, List<GpaCourse>>> { it.key.isNotBlank() }
          .thenByDescending { it.key },
      )
      .map { (semKey, list) ->
        val label = semKey.ifBlank { "当前 / 未分学期" }
        SemesterGpaGroup(
          semesterKey = semKey,
          displayLabel = label,
          courses = list,
          summary = summarize(list, mode, priorCredits = 0.0, priorGpa = 0.0),
        )
      }
  }

  fun calculateTargetAdvice(
    courses: List<GpaCourse>,
    mode: GpaMode,
    priorCredits: Double,
    priorGpa: Double,
    targetGpa: Double,
    futureCredits: Double,
  ): TargetGpaAdvice {
    val safeTarget = targetGpa.coerceIn(0.0, mode.maxScale)
    val safeFuture = futureCredits.coerceAtLeast(0.0)
    val counted = courses.filter { it.credit > 0.0 && it.countInGpa }
    val currentPoints = max(0.0, priorCredits) * priorGpa.coerceIn(0.0, mode.maxScale) +
      counted.sumOf { (coursePoint(it, mode) ?: 0.0) * it.credit }
    val currentCredits = max(0.0, priorCredits) + counted.sumOf { it.credit }
    val currentGpa = if (currentCredits > 0.0) currentPoints / currentCredits else 0.0

    if (currentCredits > 0.0 && currentGpa >= safeTarget) {
      return TargetGpaAdvice(
        alreadyMet = true,
        achievable = true,
        requiredFutureGpa = 0.0,
        message = "当前累计绩点 %.2f 已达到目标 %.2f！继续稳住现有水准即可。".format(currentGpa, safeTarget),
      )
    }
    if (safeFuture <= 0.0) {
      return TargetGpaAdvice(
        alreadyMet = false,
        achievable = false,
        requiredFutureGpa = mode.maxScale,
        message = "请填写后续待修学分（如 18 学分），以测算拉升到 %.2f 所需的平均绩点。".format(safeTarget),
      )
    }
    val neededPoints = safeTarget * (currentCredits + safeFuture) - currentPoints
    val requiredGpa = (neededPoints / safeFuture).coerceAtLeast(0.0)
    val roundedReq = round2(requiredGpa)
    if (requiredGpa > mode.maxScale + 1e-6) {
      val maxPossible = (currentPoints + safeFuture * mode.maxScale) / (currentCredits + safeFuture)
      return TargetGpaAdvice(
        alreadyMet = false,
        achievable = false,
        requiredFutureGpa = roundedReq,
        message = "后续 %.1f 学分即便全部满绩（%.1f），累计绩点最高可达 %.2f；建议增加待修学分或适当调低阶段目标。".format(
          safeFuture,
          mode.maxScale,
          round2(maxPossible),
        ),
      )
    }
    val scoreHint = when (mode) {
      GpaMode.ZZU_4_STEP -> {
        val bracket = zzu2024Thresholds.firstOrNull { it.second >= requiredGpa }
        if (bracket != null) "（约对应郑大 ${bracket.first} 分 / ${bracket.second} 档及以上）" else ""
      }
      GpaMode.LINEAR_5 -> "（约对应加权均分 %.1f 分）".format((requiredGpa * 10.0 + 50.0).coerceIn(60.0, 100.0))
      GpaMode.LINEAR_4 -> "（约对应加权均分 %.1f 分）".format((requiredGpa * 25.0).coerceIn(60.0, 100.0))
    }
    return TargetGpaAdvice(
      alreadyMet = false,
      achievable = true,
      requiredFutureGpa = roundedReq,
      message = "后续 %.1f 学分平均绩点需达到 %.2f %s，即可将总 GPA 拉升至 %.2f！".format(
        safeFuture,
        roundedReq,
        scoreHint,
        safeTarget,
      ),
    )
  }

  private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
  private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
}

@Serializable
enum class ZzuCampus(
  val label: String,
  val shortLabel: String,
  val address: String,
  val subtitle: String,
  val lat: Double,
  val lon: Double,
  val amapKeyword: String,
  val baiduKeyword: String,
) {
  MAIN(
    label = "主校区",
    shortLabel = "主校区",
    address = "科学大道 100 号",
    subtitle = "荷园 · 柳园 · 菊园 · 松园 · 商业街 · 正弘汇",
    lat = 34.8170,
    lon = 113.5360,
    amapKeyword = "郑州大学主校区商业街美食",
    baiduKeyword = "郑州大学主校区美食",
  ),
  SOUTH(
    label = "南校区",
    shortLabel = "南校区",
    address = "大学北路 75 号",
    subtitle = "东苑 · 园中苑 · 学苑/清真 · 大学路商圈",
    lat = 34.7430,
    lon = 113.6388,
    amapKeyword = "郑州大学南校区美食",
    baiduKeyword = "郑州大学南校区美食",
  ),
  NORTH(
    label = "北校区",
    shortLabel = "北校区",
    address = "文化路 97 号",
    subtitle = "学一 · 学二 · 学三/清真 · 美食广场 · 文化路商圈",
    lat = 34.7817,
    lon = 113.6627,
    amapKeyword = "郑州大学北校区文化路美食",
    baiduKeyword = "郑州大学北校区美食",
  ),
  EAST(
    label = "东校区",
    shortLabel = "东校区",
    address = "大学北路 40 号",
    subtitle = "一楼教工/基础 · 二楼学生 · 三楼美食广场 · 医学院商圈",
    lat = 34.7570,
    lon = 113.6520,
    amapKeyword = "郑州大学东校区医学院美食",
    baiduKeyword = "郑州大学东校区美食",
  ),
}

@Serializable
enum class CampusArea(
  val label: String,
  val campus: ZzuCampus = ZzuCampus.MAIN,
) {
  // 主校区（科学大道 100 号）
  HEYUAN("荷园", ZzuCampus.MAIN),
  LIUYUAN("柳园", ZzuCampus.MAIN),
  JUYUAN("菊园", ZzuCampus.MAIN),
  SONGYUAN("松园", ZzuCampus.MAIN),
  COMMERCIAL_STREET("商业街", ZzuCampus.MAIN),
  OFF_CAMPUS("校外/正弘汇", ZzuCampus.MAIN),

  // 南校区（大学北路 75 号）
  SOUTH_DONGYUAN("东苑餐厅", ZzuCampus.SOUTH),
  SOUTH_YUANZHONGYUAN("园中苑", ZzuCampus.SOUTH),
  SOUTH_XUEYUAN("学苑/清真", ZzuCampus.SOUTH),
  SOUTH_OFF_CAMPUS("大学路商圈", ZzuCampus.SOUTH),

  // 北校区（文化路 97 号）
  NORTH_XUEYI("学一食堂", ZzuCampus.NORTH),
  NORTH_XUEER("学二食堂", ZzuCampus.NORTH),
  NORTH_XUESAN_HALAL("学三/清真", ZzuCampus.NORTH),
  NORTH_FOOD_PLAZA("美食广场", ZzuCampus.NORTH),
  NORTH_OFF_CAMPUS("文化路商圈", ZzuCampus.NORTH),

  // 东校区（大学北路 40 号）
  EAST_FLOOR1("一楼餐厅", ZzuCampus.EAST),
  EAST_FLOOR2("二楼学生餐厅", ZzuCampus.EAST),
  EAST_PLAZA3("三楼美食广场", ZzuCampus.EAST),
  EAST_OFF_CAMPUS("医学院商圈", ZzuCampus.EAST),
  ;

  companion object {
    fun areasFor(campus: ZzuCampus): List<CampusArea> = entries.filter { it.campus == campus }

    fun defaultCustomAreaFor(campus: ZzuCampus): CampusArea = when (campus) {
      ZzuCampus.MAIN -> COMMERCIAL_STREET
      ZzuCampus.SOUTH -> SOUTH_OFF_CAMPUS
      ZzuCampus.NORTH -> NORTH_FOOD_PLAZA
      ZzuCampus.EAST -> EAST_PLAZA3
    }
  }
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
  val campus: ZzuCampus = ZzuCampus.MAIN,
) {
  fun resolvedCampus(): ZzuCampus = area.campus
}

@Serializable
data class ExamItem(
  val id: String,
  val courseName: String,
  val dateIso: String,
  val startTime: String,
  val endTime: String,
  val location: String = "",
  val seatNumber: String = "",
  val note: String = "",
) {
  fun parsedDate(): LocalDate? = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull()

  fun parsedStartTime(): LocalTime? = ZzuScheduleMeta.parseFlexibleLocalTime(startTime)

  fun parsedEndTime(): LocalTime? = ZzuScheduleMeta.parseFlexibleLocalTime(endTime)

  fun daysUntil(today: LocalDate = LocalDate.now()): Long? =
    parsedDate()?.let { ChronoUnit.DAYS.between(today, it) }

  fun timeRangeLabel(): String = "${startTime.trim()}-${endTime.trim()}"

  fun locationWithSeat(): String = buildString {
    if (location.isNotBlank()) append(location.trim())
    if (seatNumber.isNotBlank()) {
      if (isNotEmpty()) append(" · ")
      append("座位 ").append(seatNumber.trim())
    }
  }
}

@Serializable
data class CampusDataState(
  val schemaVersion: Int = 5,
  val currentWeek: Int = 15,
  val semesterStartDateIso: String = "",
  val showWeekend: Boolean = true,
  val showNonCurrentWeekCourses: Boolean = false,
  val selectedCampus: ZzuCampus = ZzuCampus.MAIN,
  val excludeRecentCanteenDraws: Boolean = false,
  val ddlReminderEnabled: Boolean = false,
  val classReminderEnabled: Boolean = false,
  val themePalette: AppThemePalette = AppThemePalette.ZZU_CRIMSON,
  val themeMode: ThemeModeOption = ThemeModeOption.SYSTEM,
  val useDynamicColor: Boolean = false,
  val courses: List<CourseItem> = emptyList(),
  val exams: List<ExamItem> = emptyList(),
  val ddls: List<DdlItem> = emptyList(),
  val gpaCourses: List<GpaCourse> = emptyList(),
  val gpaMode: GpaMode = GpaMode.ZZU_4_STEP,
  val priorCredits: Double = 42.0,
  val priorGpa: Double = 3.45,
  val canteenSpots: List<CanteenSpot> = emptyList(),
  val recentDraws: List<String> = emptyList(),
) {
  val hasSamplePriorBaseline: Boolean
    get() = priorCredits == 42.0 && priorGpa == 3.45
}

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

  fun buildingsForCampus(campus: ZzuCampus): List<String> = when (campus) {
    ZzuCampus.MAIN -> mainCampusBuildings
    ZzuCampus.SOUTH -> listOf(
      "南校区综合教学楼",
      "南校区第一教学楼",
      "南校区第二教学楼",
      "南校区实验楼",
      "南校区图书馆",
      "南校区体育场",
    )
    ZzuCampus.NORTH -> listOf(
      "北校区工学院楼",
      "北校区主教学楼",
      "北校区实验中心",
      "北校区综合楼",
      "北校区图书馆",
      "北校区体育馆",
    )
    ZzuCampus.EAST -> listOf(
      "东校区医学教学楼",
      "东校区基础医学院楼",
      "东校区护理学院楼",
      "东校区实验中心",
      "东校区图书馆",
    )
  }

  // 郑州大学作息时间（1-10节常规 + 11-12节晚间扩展，杜绝越界）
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
    PeriodSlot(11, LocalTime.of(21, 0), LocalTime.of(21, 45)),
    PeriodSlot(12, LocalTime.of(21, 55), LocalTime.of(22, 40)),
  )

  fun slotFor(period: Int): PeriodSlot =
    periodSlots.firstOrNull { it.period == period }
      ?: periodSlots[(period - 1).coerceIn(0, periodSlots.lastIndex)]

  fun parseFlexibleLocalTime(raw: String): LocalTime? {
    val clean = raw.trim().replace('：', ':')
    if (clean.isBlank()) return null
    val match = Regex("""^(\d{1,2}):(\d{2})(?::(\d{2}))?$""").matchEntire(clean) ?: return null
    val hour = match.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
    val minute = match.groupValues[2].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    val second = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()?.takeIf { it in 0..59 } ?: 0
    return LocalTime.of(hour, minute, second)
  }

  fun maxDisplayPeriod(
    courses: List<CourseItem>,
    exams: List<ExamItem> = emptyList(),
  ): Int {
    val courseMax = courses.maxOfOrNull { it.endPeriod }?.coerceAtMost(12) ?: 10
    val examMax = exams.maxOfOrNull { exam ->
      val end = exam.parsedEndTime() ?: exam.parsedStartTime()?.plusHours(2)
      when {
        end == null -> 10
        end.isAfter(LocalTime.of(21, 45)) -> 12
        end.isAfter(LocalTime.of(20, 50)) -> 11
        else -> 10
      }
    } ?: 10
    return maxOf(10, courseMax, examMax)
  }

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

  fun computeRealCurrentWeek(
    semesterStartDateIso: String,
    today: LocalDate = LocalDate.now(),
  ): Int? {
    if (semesterStartDateIso.isBlank()) return null
    val start = runCatching { LocalDate.parse(semesterStartDateIso.trim()) }.getOrNull() ?: return null
    val mondayStart = start.with(DayOfWeek.MONDAY)
    val days = ChronoUnit.DAYS.between(mondayStart, today)
    return (Math.floorDiv(days, 7L) + 1L).toInt().coerceIn(1, 25)
  }

  fun resolveMondayOfWeekOne(
    semesterStartDateIso: String,
    fallbackCurrentWeek: Int = 1,
    today: LocalDate = LocalDate.now(),
  ): LocalDate {
    if (semesterStartDateIso.isNotBlank()) {
      val parsed = runCatching { LocalDate.parse(semesterStartDateIso.trim()) }.getOrNull()
      if (parsed != null) return parsed.with(DayOfWeek.MONDAY)
    }
    return today.with(DayOfWeek.MONDAY).minusWeeks((fallbackCurrentWeek - 1).coerceIn(0, 24).toLong())
  }

  /**
   * Computes the exact 1-based teaching/exam week for [date], or null if outside 1..25 or unconfigured
   * (unless [fallbackCurrentWeek] is supplied to anchor unconfigured schedules around [today]).
   */
  fun weekOfDate(
    semesterStartDateIso: String,
    date: LocalDate,
    fallbackCurrentWeek: Int? = null,
    today: LocalDate = LocalDate.now(),
  ): Int? {
    val mondayStart = if (semesterStartDateIso.isNotBlank()) {
      val start = runCatching { LocalDate.parse(semesterStartDateIso.trim()) }.getOrNull() ?: return null
      start.with(DayOfWeek.MONDAY)
    } else if (fallbackCurrentWeek != null) {
      resolveMondayOfWeekOne("", fallbackCurrentWeek, today)
    } else {
      return null
    }
    val days = ChronoUnit.DAYS.between(mondayStart, date)
    val week = (Math.floorDiv(days, 7L) + 1L).toInt()
    return week.takeIf { it in 1..25 }
  }

  /**
   * Automatically extends the navigable week ceiling to cover final exam weeks.
   */
  fun maxDisplayWeek(
    courses: List<CourseItem>,
    exams: List<ExamItem>,
    semesterStartDateIso: String,
    fallbackCurrentWeek: Int? = null,
    today: LocalDate = LocalDate.now(),
  ): Int {
    val maxCourseWeek = courses.flatMap { it.resolvedActiveWeeks() }.maxOrNull() ?: 18
    val maxExamWeek = exams.mapNotNull { exam ->
      exam.parsedDate()?.let { weekOfDate(semesterStartDateIso, it, fallbackCurrentWeek, today) }
    }.maxOrNull() ?: 0
    return maxOf(18, maxCourseWeek, maxExamWeek).coerceIn(18, 25)
  }

  /**
   * Maps an exact clock time onto continuous 0-based grid row coordinates (0f..maxPeriods.toFloat())
   * so exam blocks align with actual clock times instead of snapping to coarse class periods.
   */
  fun timeToGridPosition(time: LocalTime, maxPeriods: Int = 10): Float {
    val slots = periodSlots.take(maxPeriods.coerceIn(1, periodSlots.size))
    if (slots.isEmpty()) return 0f
    if (!time.isAfter(slots.first().startTime)) return 0f
    if (!time.isBefore(slots.last().endTime)) return slots.size.toFloat()

    for (i in slots.indices) {
      val slot = slots[i]
      if (!time.isBefore(slot.startTime) && !time.isAfter(slot.endTime)) {
        val totalMinutes = ChronoUnit.MINUTES.between(slot.startTime, slot.endTime).coerceAtLeast(1L)
        val elapsed = ChronoUnit.MINUTES.between(slot.startTime, time).coerceIn(0L, totalMinutes)
        return i + (elapsed.toFloat() / totalMinutes.toFloat())
      }
      val next = slots.getOrNull(i + 1)
      if (next != null && time.isAfter(slot.endTime) && time.isBefore(next.startTime)) {
        return (i + 1).toFloat()
      }
    }
    return slots.size.toFloat()
  }

  /**
   * 精确解析各类高校周次表达式，按分段分别处理单双周与断续周：
   * 支持 "1~16周"、"2~16(双)周"、"1~5(单),6~16(双)周"、"1~13,15~16周"、"14周"、"第3、5、7周" 等。
   */
  fun parseActiveWeeks(expr: String): List<Int> {
    val normalized = expr
      .replace("（", "(")
      .replace("）", ")")
      .replace("～", "-")
      .replace("~", "-")
      .replace("—", "-")
      .replace("–", "-")
      .replace("至", "-")
      .replace("到", "-")
      .replace("，", ",")
      .replace("、", ",")
      .replace("；", ",")
      .replace(";", ",")
      .replace("第", "")
      .replace(Regex("\\s+"), "")
      .trim()
    if (normalized.isBlank()) return emptyList()

    val result = linkedSetOf<Int>()
    val rangeRegex = Regex("""(\d{1,2})-(\d{1,2})""")
    val singleRegex = Regex("""\d{1,2}""")

    for (rawSeg in normalized.split(",")) {
      val seg = rawSeg.trim()
      if (seg.isEmpty()) continue
      val segParity = when {
        seg.contains("单") -> 1
        seg.contains("双") -> 2
        else -> 0
      }
      val cleanSeg = seg
        .replace("单", "")
        .replace("双", "")
        .replace("周", "")
        .replace("(", "")
        .replace(")", "")
      val rangeMatch = rangeRegex.find(cleanSeg)
      if (rangeMatch != null) {
        val a = rangeMatch.groupValues[1].toIntOrNull()?.coerceIn(1, 25) ?: continue
        val b = rangeMatch.groupValues[2].toIntOrNull()?.coerceIn(1, 25) ?: continue
        val lo = minOf(a, b)
        val hi = maxOf(a, b)
        for (w in lo..hi) {
          val ok = when (segParity) {
            1 -> w % 2 == 1
            2 -> w % 2 == 0
            else -> true
          }
          if (ok) result.add(w)
        }
      } else {
        singleRegex.findAll(cleanSeg).forEach { m ->
          val w = m.value.toIntOrNull()
          if (w != null && w in 1..25) result.add(w)
        }
      }
    }
    return result.sorted()
  }

  /**
   * 将精确周次列表压缩为简洁可读标签（如 [1..13, 15..16] -> "1-13,15-16周"，[2,4,6,8] -> "2-8(双)周"）。
   */
  fun formatActiveWeeksLabel(weeks: List<Int>): String {
    val sorted = weeks.filter { it in 1..25 }.distinct().sorted()
    if (sorted.isEmpty()) return ""
    if (sorted.size == 1) return "${sorted[0]}周"

    val allOdd = sorted.size >= 3 && sorted.all { it % 2 == 1 } &&
      (sorted.first()..sorted.last() step 2).toList() == sorted
    if (allOdd) return "${sorted.first()}-${sorted.last()}(单)周"

    val allEven = sorted.size >= 3 && sorted.all { it % 2 == 0 } &&
      (sorted.first()..sorted.last() step 2).toList() == sorted
    if (allEven) return "${sorted.first()}-${sorted.last()}(双)周"

    val parts = mutableListOf<String>()
    var runStart = sorted[0]
    var prev = sorted[0]
    for (i in 1 until sorted.size) {
      val cur = sorted[i]
      if (cur == prev + 1) {
        prev = cur
      } else {
        parts += if (runStart == prev) "$runStart" else "$runStart-$prev"
        runStart = cur
        prev = cur
      }
    }
    parts += if (runStart == prev) "$runStart" else "$runStart-$prev"
    return parts.joinToString(",") + "周"
  }

  /**
   * 计算指定周次的周一到周日日期列表（用于课表表头展示具体日期，自动对齐到该周周一）。
   */
  fun weekDates(semesterStartDateIso: String, week: Int): List<LocalDate>? {
    if (semesterStartDateIso.isBlank()) return null
    val start = runCatching { LocalDate.parse(semesterStartDateIso.trim()) }.getOrNull() ?: return null
    val mondayStart = start.with(DayOfWeek.MONDAY)
    val weekStart = mondayStart.plusWeeks((week - 1).toLong())
    return List(7) { offset -> weekStart.plusDays(offset.toLong()) }
  }

  /**
   * 当尚未手动配置开学日期时，以 [anchorCurrentWeek] 与 [today] 反推各周日期，确保考试卡片仍能落到对应网格列。
   */
  fun weekDatesOrFallback(
    semesterStartDateIso: String,
    week: Int,
    anchorCurrentWeek: Int,
    today: LocalDate = LocalDate.now(),
  ): List<LocalDate> {
    weekDates(semesterStartDateIso, week)?.let { return it }
    val mondayWeek1 = resolveMondayOfWeekOne("", anchorCurrentWeek, today)
    val weekStart = mondayWeek1.plusWeeks((week - 1).toLong())
    return List(7) { offset -> weekStart.plusDays(offset.toLong()) }
  }
}
