package edu.zzu.campushelper

import edu.zzu.campushelper.model.GpaCalculator
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import org.junit.Assert.assertEquals
import org.junit.Test

class GpaCalculatorTest {
  @Test
  fun zzuStepScaleMatchesOfficialBrackets() {
    assertEquals(4.0, GpaCalculator.scoreToPoint(95, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(4.0, GpaCalculator.scoreToPoint(90, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(3.7, GpaCalculator.scoreToPoint(89, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(3.7, GpaCalculator.scoreToPoint(85, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(3.2, GpaCalculator.scoreToPoint(84, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(3.2, GpaCalculator.scoreToPoint(80, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(2.7, GpaCalculator.scoreToPoint(75, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(2.2, GpaCalculator.scoreToPoint(70, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(1.7, GpaCalculator.scoreToPoint(65, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(1.2, GpaCalculator.scoreToPoint(60, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(0.0, GpaCalculator.scoreToPoint(59, GpaMode.ZZU_4_STEP), 0.001)
  }

  @Test
  fun linearScalesComputeCorrectly() {
    assertEquals(4.0, GpaCalculator.scoreToPoint(90, GpaMode.LINEAR_5), 0.001)
    assertEquals(5.0, GpaCalculator.scoreToPoint(100, GpaMode.LINEAR_5), 0.001)
    assertEquals(0.0, GpaCalculator.scoreToPoint(59, GpaMode.LINEAR_5), 0.001)

    assertEquals(3.6, GpaCalculator.scoreToPoint(90, GpaMode.LINEAR_4), 0.001)
    assertEquals(4.0, GpaCalculator.scoreToPoint(100, GpaMode.LINEAR_4), 0.001)
    assertEquals(0.0, GpaCalculator.scoreToPoint(55, GpaMode.LINEAR_4), 0.001)
  }

  @Test
  fun summarizeComputesSemesterAndCumulativeGpa() {
    val courses = listOf(
      GpaCourse("1", "数据结构", 4.0, 90), // 4.0 * 4 = 16.0
      GpaCourse("2", "大学物理", 2.0, 82), // 3.2 * 2 = 6.4
      GpaCourse("3", "通识选修", 2.0, 95, countInGpa = false), // 不计绩点
    )
    // Semester GPA = 22.4 / 6.0 = 3.7333 -> 3.73
    // With prior 10 credits at 3.50 (35.0): total = 57.4 / 16.0 = 3.5875 -> 3.59
    val summary = GpaCalculator.summarize(
      courses = courses,
      mode = GpaMode.ZZU_4_STEP,
      priorCredits = 10.0,
      priorGpa = 3.50,
    )
    assertEquals(3.73, summary.semesterGpa, 0.001)
    assertEquals(3.59, summary.cumulativeGpa, 0.001)
    assertEquals(8.0, summary.semesterCredits, 0.001)
    assertEquals(6.0, summary.gpaCredits, 0.001)
    assertEquals(1, summary.excludedCourseCount)
    assertEquals(16.0, summary.totalCredits, 0.001)
  }
}
